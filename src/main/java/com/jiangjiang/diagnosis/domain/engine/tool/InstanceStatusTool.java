package com.jiangjiang.diagnosis.domain.engine.tool;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.extern.slf4j.Slf4j;

import java.util.function.Function;

/**
 * L3 工具：查询实例状态
 * 这里的 Request/Response 结构会被自动转换为 JSON Schema 给 LLM
 */
@Slf4j
public class InstanceStatusTool implements Function<InstanceStatusTool.Request, InstanceStatusTool.Response> {

    @Override
    public Response apply(Request request) {
        log.info(">>> [Tool] AI called InstanceStatusTool with ID: {}", request.instanceId());

        try {
            // 1. 参数验证
            if (request.instanceId() == null || request.instanceId().trim().isEmpty()) {
                log.warn("实例ID为空");
                return errorResponse("实例ID不能为空");
            }

            // 2. 模拟超时场景
            if (request.instanceId().contains("TIMEOUT")) {
                log.error("实例查询超时: {}", request.instanceId());
                return errorResponse("实例服务繁忙，查询超时，请稍后重试或转人工处理");
            }

            // 3. 模拟 404 场景
            if (request.instanceId().contains("404") || request.instanceId().contains("NOTFOUND")) {
                log.warn("实例不存在: {}", request.instanceId());
                return errorResponse("未找到该实例，请检查实例ID是否正确");
            }

            // 4. 模拟 500 服务器错误
            if (request.instanceId().contains("500") || request.instanceId().contains("ERROR")) {
                log.error("实例服务错误: {}", request.instanceId());
                return errorResponse("实例服务暂时繁忙，请稍后重试或转人工处理");
            }

            // 5. 模拟调用后端 API
            String status = "RUNNING";
            String cpu = "35%";
            String memory = "2.1GB/4GB";
            String uptime = "3天12小时";
            String name = "生产环境-Web服务器";

            if (request.instanceId().endsWith("999")) {
                status = "STOPPED";
                cpu = "0%";
                uptime = "已停止";
                name = "已停止实例";
            } else if (request.instanceId().contains("HIGH")) {
                status = "RUNNING";
                cpu = "92%";
                memory = "3.8GB/4GB";
                name = "高负载实例（需关注）";
            } else if (request.instanceId().contains("ERR")) {
                status = "ERROR";
                cpu = "N/A";
                memory = "N/A";
                uptime = "未知";
                name = "异常实例";
            }

            log.info("<<< [Tool] Result: {}", status);
            return new Response(
                    request.instanceId(),
                    name,
                    status,
                    cpu,
                    memory,
                    uptime,
                    "2024-02-03T10:00:00Z",
                    true);

        } catch (Exception e) {
            log.error("实例查询异常: {}", request.instanceId(), e);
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
                "N/A",
                "N/A",
                "N/A",
                null,
                false);
    }

    // 入参定义
    @JsonClassDescription("查询云实例状态的请求参数")
    public record Request(
            @JsonPropertyDescription("实例ID, 例如: i-bp123456") String instanceId) {
    }

    // 出参定义（增强版）
    public record Response(
            String instanceId,
            String name,
            String status, // RUNNING, STOPPED, ERROR
            String cpu, // e.g. "45%"
            String memory, // e.g. "2.1GB/4GB"
            String uptime, // e.g. "3天12小时"
            String lastCheckTime,
            boolean success // 查询是否成功
    ) {
    }
}