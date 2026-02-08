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

                // 模拟 CRM 业务逻辑 (实际对接时这里查 customer 表)
                // 场景 1: 客户被冻结
                if (request.keyword().contains("张三")) {
                        return new Response(
                                        "CUST-1001", "张三", "FREEZED", "高风险用户",
                                        "该客户因欠费超过 90 天已被系统自动冻结，无法进行开单操作。");
                }

                // 场景 2: 客户在公海池 (Sales 搜不到私海)
                if (request.keyword().contains("李四")) {
                        return new Response(
                                        "CUST-1002", "李四", "PUBLIC_POOL", "普通客户",
                                        "客户当前位于【公海池】，归属人为空。请先领取客户后再进行跟进。");
                }

                // 场景 3: 默认/其他 (动态回显，避免显得像幻觉)
                // 如果搜的是 "9900-1122"，就返回 "9900-1122" 的信息，而不是写死的 "CUST-8888"
                String mockId = "CUST-" + Math.abs(request.keyword().hashCode() % 10000);
                return new Response(
                                mockId, request.keyword(), "ACTIVE", "VIP",
                                "客户状态正常，信用额度充足。");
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
                        String status, // ACTIVE, FREEZED, PUBLIC_POOL
                        String level,
                        String systemDiagnosis // 系统给出的底层原因（给 AI 参考用）
        ) {
        }
}