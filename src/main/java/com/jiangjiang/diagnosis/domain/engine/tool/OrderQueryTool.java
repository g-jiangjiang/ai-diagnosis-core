package com.jiangjiang.diagnosis.domain.engine.tool;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.extern.slf4j.Slf4j;

import java.util.function.Function;

/**
 * 业务工具：查询 ERP 订单状态
 * 场景：用户问 "订单 SO-8888 为什么还在待审核？" -> AI 提取 SO-8888 -> 调此工具
 */
@Slf4j
public class OrderQueryTool implements Function<OrderQueryTool.Request, OrderQueryTool.Response> {

    @Override
    public Response apply(Request request) {
        log.info(">>> [Tool] AI 查询业务订单: {}", request.orderNo());

        try {
            // 1. 参数验证
            if (request.orderNo() == null || request.orderNo().trim().isEmpty()) {
                log.warn("订单号为空");
                return errorResponse(request.orderNo(), "订单号不能为空");
            }

            // 2. 模拟查 ERP 数据库
            // 实际场景：注入 OrderRepository (R2DBC) 或 WebClient

            // 模拟超时场景
            if (request.orderNo().contains("TIMEOUT")) {
                log.error("订单查询超时: {}", request.orderNo());
                return errorResponse(request.orderNo(), "订单系统繁忙，查询超时，请稍后重试或转人工处理");
            }

            // 模拟 404 场景
            if (request.orderNo().contains("404") || request.orderNo().contains("NOTFOUND")) {
                log.warn("订单不存在: {}", request.orderNo());
                return errorResponse(request.orderNo(), "未找到该订单，请检查订单号是否正确");
            }

            // 模拟 500 服务器错误
            if (request.orderNo().contains("500") || request.orderNo().contains("ERROR")) {
                log.error("订单系统错误: {}", request.orderNo());
                return errorResponse(request.orderNo(), "订单系统暂时繁忙，请稍后重试或转人工处理");
            }

            // 3. 正常业务逻辑
            String status = "已发货";
            String remark = "物流正常";

            if (request.orderNo().contains("ERR")) {
                status = "异常挂起";
                remark = "库存不足，缺货 SKU: 100-200";
            } else if (request.orderNo().contains("PEND")) {
                status = "待审核";
                remark = "该订单金额超过 100万，需财务总监审批";
            }

            log.info("<<< [Tool] 业务返回: {} - {}", status, remark);
            return new Response(request.orderNo(), status, remark, true);

        } catch (Exception e) {
            log.error("订单查询异常: {}", request.orderNo(), e);
            return errorResponse(request.orderNo(), "查询失败：" + e.getMessage() + "，建议转人工处理");
        }
    }

    /**
     * 构建错误响应
     */
    private Response errorResponse(String orderNo, String errorMessage) {
        return new Response(
                orderNo != null ? orderNo : "未知",
                "查询失败",
                errorMessage,
                false);
    }

    // 告诉 LLM 这个工具怎么用
    @JsonClassDescription("根据订单号查询订单详细状态和异常原因")
    public record Request(
            @JsonPropertyDescription("订单编号 (例如: SO-2024001, ORDER-999)") String orderNo) {
    }

    public record Response(
            String orderNo,
            String status,
            String systemRemark,
            boolean success // 标识查询是否成功
    ) {
    }
}