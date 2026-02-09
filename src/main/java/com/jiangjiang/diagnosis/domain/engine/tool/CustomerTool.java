package com.jiangjiang.diagnosis.domain.engine.tool;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.extern.slf4j.Slf4j;

import java.util.function.Function;

/**
 * 业务工具：CRM 客户档案查询
 * 核心能力：根据名称、手机号或客户ID，查询客户在 CRM 系统中的实时状态。
 */
@Slf4j
public class CustomerTool implements Function<CustomerTool.Request, CustomerTool.Response> {

        @Override
        public Response apply(Request request) {
                log.info(">>> [Tool] AI 正在查询 CRM 客户数据: {}", request.keyword());

                try {
                        // 1. 参数验证
                        if (request.keyword() == null || request.keyword().trim().isEmpty()) {
                                log.warn("客户关键词为空");
                                return errorResponse("参数错误：客户关键词不能为空");
                        }

                        // 2. 模拟超时场景
                        if (request.keyword().contains("TIMEOUT")) {
                                log.error("客户查询超时: {}", request.keyword());
                                return errorResponse("CRM系统繁忙，查询超时，请稍后重试或转人工处理");
                        }

                        // 3. 模拟 404 场景
                        if (request.keyword().contains("404") || request.keyword().contains("NOTFOUND")) {
                                log.warn("客户不存在: {}", request.keyword());
                                return errorResponse("未找到该客户，请检查客户信息是否正确");
                        }

                        // 4. 模拟 500 服务器错误
                        if (request.keyword().contains("500") || request.keyword().contains("ERROR")) {
                                log.error("CRM系统错误: {}", request.keyword());
                                return errorResponse("CRM系统暂时繁忙，请稍后重试或转人工处理");
                        }

                        // 5. 模拟 CRM 业务逻辑 (实际对接时这里查 customer 表)
                        // 场景 1: 客户被冻结
                        if (request.keyword().contains("张三")) {
                                return new Response(
                                                "CUST-1001", "张三", "FREEZED", "高风险用户",
                                                "该客户因欠费超过 90 天已被系统自动冻结，无法进行开单操作。",
                                                true);
                        }

                        // 场景 2: 客户在公海池 (Sales 搜不到私海)
                        if (request.keyword().contains("李四")) {
                                return new Response(
                                                "CUST-1002", "李四", "PUBLIC_POOL", "普通客户",
                                                "客户当前位于【公海池】，归属人为空。请先领取客户后再进行跟进。",
                                                true);
                        }

                        // 场景 3: 默认/其他 (动态回显，避免显得像幻觉)
                        // 如果搜的是 "9900-1122"，就返回 "9900-1122" 的信息，而不是写死的 "CUST-8888"
                        String mockId = "CUST-" + Math.abs(request.keyword().hashCode() % 10000);
                        return new Response(
                                        mockId, request.keyword(), "ACTIVE", "VIP",
                                        "客户状态正常，信用额度充足。",
                                        true);

                } catch (Exception e) {
                        log.error("客户查询异常: {}", request.keyword(), e);
                        return errorResponse("查询失败：" + e.getMessage() + "，建议转人工处理");
                }
        }

        /**
         * 构建错误响应
         */
        private Response errorResponse(String errorMessage) {
                return new Response(
                                "未知",
                                "查询失败",
                                "ERROR",
                                "不适用",
                                errorMessage,
                                false);
        }

        // 定义 LLM 可见的参数结构
        @JsonClassDescription("查询 CRM 客户信息的请求参数")
        public record Request(
                        @JsonPropertyDescription("搜索关键词，可以是客户名称、手机号或企业名称") String keyword) {
        }

        // 定义工具返回给 LLM 的数据结构
        public record Response(
                        String customerId,
                        String name,
                        String status, // ACTIVE, FREEZED, PUBLIC_POOL, ERROR
                        String level,
                        String systemDiagnosis, // 系统给出的底层原因（给 AI 参考用）
                        boolean success // 标识查询是否成功
        ) {
        }
}
