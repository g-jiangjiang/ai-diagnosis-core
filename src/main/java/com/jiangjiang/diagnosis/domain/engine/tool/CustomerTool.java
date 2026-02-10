package com.jiangjiang.diagnosis.domain.engine.tool;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.jiangjiang.diagnosis.domain.customer.entity.Customer;
import com.jiangjiang.diagnosis.domain.customer.service.CustomerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.function.Function;

/**
 * 业务工具：CRM 客户档案查询
 * 核心能力：根据名称、手机号或客户ID，查询客户在 CRM 系统中的实时状态。
 */
@Slf4j
@RequiredArgsConstructor
public class CustomerTool implements Function<CustomerTool.Request, CustomerTool.Response> {

        private final CustomerService customerService;

        @Override
        public Response apply(Request request) {
                log.info(">>> [Tool] AI 正在查询 CRM 客户数据: {}", request.keyword());

                try {
                        // 参数验证
                        if (request.keyword() == null || request.keyword().trim().isEmpty()) {
                                log.warn("客户关键词为空");
                                return errorResponse("参数错误：客户关键词不能为空");
                        }

                        // 调用 CustomerService 查询
                        // CRITICAL FIX: 绕过 Reactor "block() in non-blocking thread" 限制
                        // Spring AI Function 是同步接口，但在 WebFlux 下可能运行在 Netty 线程。
                        // 直接调用 .block() 会报错，必须 wrap 到 elastic 线程池执行。
                        List<Customer> customers = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                                return customerService.search(request.keyword())
                                                .collectList()
                                                .block();
                        }, x -> reactor.core.scheduler.Schedulers.boundedElastic().schedule(x)).join();

                        if (customers == null || customers.isEmpty()) {
                                log.warn("未找到客户: {}", request.keyword());
                                return errorResponse("未找到该客户，请检查客户名称或手机号是否正确。");
                        }

                        // 返回第一个匹配的客户
                        Customer customer = customers.get(0);

                        // 构建诊断信息
                        String diagnosis = buildDiagnosis(customer);

                        return new Response(
                                        customer.getId().toString(),
                                        customer.getName(),
                                        customer.getStatus(),
                                        customer.getLevel(),
                                        diagnosis,
                                        true);

                } catch (Exception e) {
                        log.error("客户查询异常: {}", request.keyword(), e);
                        // FIXED: 屏蔽底层异常堆栈(如 WebClientRequestException), 返回业务术语
                        return errorResponse("系统暂时无法获取该客户数据(CRM接口响应超时或异常)。请尝试：1.确认名称拼写正确 2.稍后再试");
                }
        }

        /**
         * 根据客户状态构建诊断信息
         */
        private String buildDiagnosis(Customer customer) {
                return switch (customer.getStatus()) {
                        case "FREEZED" ->
                                String.format("该客户因欠费超过 90 天已被系统自动冻结，无法进行开单、合并等操作。" +
                                                "所属公司：%s，客户级别：%s。",
                                                customer.getCompany(), customer.getLevel());

                        case "PUBLIC_POOL" ->
                                String.format("客户当前位于【公海池】，归属人为空。请先领取客户后再进行跟进或合并操作。" +
                                                "所属公司：%s，客户级别：%s。",
                                                customer.getCompany(), customer.getLevel());

                        case "ACTIVE" ->
                                String.format("客户状态正常，信用额度充足。所属公司：%s，客户级别：%s，归属销售：%s。",
                                                customer.getCompany(), customer.getLevel(),
                                                customer.getOwnerId() != null ? customer.getOwnerId() : "未分配");

                        default ->
                                String.format("客户状态：%s，所属公司：%s，客户级别：%s。",
                                                customer.getStatus(), customer.getCompany(), customer.getLevel());
                };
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
