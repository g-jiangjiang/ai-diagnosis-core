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

        // 模拟查 ERP 数据库
        // 实际场景：注入 OrderRepository (R2DBC) 或 FeignClient
        String status = "已发货";
        String remark = "物流正常";

        // 模拟一些业务逻辑
        if (request.orderNo().contains("ERR")) {
            status = "异常挂起";
            remark = "库存不足，缺货 SKU: 100-200";
        } else if (request.orderNo().contains("PEND")) {
            status = "待审核";
            remark = "该订单金额超过 100万，需财务总监审批";
        }

        log.info("<<< [Tool] 业务返回: {} - {}", status, remark);
        return new Response(request.orderNo(), status, remark);
    }

    // 告诉 LLM 这个工具怎么用
    @JsonClassDescription("根据订单号查询订单详细状态和异常原因")
    public record Request(
            @JsonPropertyDescription("订单编号 (例如: SO-2024001, ORDER-999)") String orderNo) {
    }

    public record Response(String orderNo, String status, String systemRemark) {
    }
}