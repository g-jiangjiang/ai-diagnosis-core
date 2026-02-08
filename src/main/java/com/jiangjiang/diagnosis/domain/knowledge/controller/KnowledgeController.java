package com.jiangjiang.diagnosis.domain.knowledge.controller;

import com.jiangjiang.diagnosis.common.model.Result;
import com.jiangjiang.diagnosis.domain.knowledge.service.VectorService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final VectorService vectorService;

    // 接收参数的 DTO
    @Data
    public static class KnowledgeRequest {
        private String content; // 知识内容
        private String category; // 分类
    }

    // POST /api/v1/knowledge
    @PostMapping
    public Mono<Result<Void>> addKnowledge(@RequestBody KnowledgeRequest request) {
        // 构建元数据
        Map<String, Object> metadata = Map.of(
                "category", request.getCategory() == null ? "general" : request.getCategory(),
                "created_at", System.currentTimeMillis());

        return vectorService.storeKnowledge(request.getContent(), metadata)
                .thenReturn(Result.success(null));
    }
}