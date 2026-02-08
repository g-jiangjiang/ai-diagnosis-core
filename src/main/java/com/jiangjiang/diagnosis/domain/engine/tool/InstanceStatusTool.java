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

        // 模拟调用后端 API
        // 实际场景这里会注入 OpenFeign Client 或 WebClient 去调云厂商接口
        String status = "RUNNING";
        if (request.instanceId().endsWith("999")) {
            status = "STOPPED"; // 模拟故障实例
        }

        log.info("<<< [Tool] Result: {}", status);
        return new Response(request.instanceId(), status, "2024-02-03T10:00:00Z");
    }

    // 入参定义
    @JsonClassDescription("查询云实例状态的请求参数")
    public record Request(
            @JsonPropertyDescription("实例ID, 例如: i-bp123456") String instanceId) {
    }

    // 出参定义
    public record Response(String instanceId, String status, String lastCheckTime) {
    }
}