package com.jiangjiang.diagnosis.domain.knowledge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class VectorService {

    private final VectorStore vectorStore;

    /**
     * 存储知识
     */
    public Mono<Void> storeKnowledge(String content, Map<String, Object> metadata) {
        return Mono.fromRunnable(() -> {
            log.info(">>> [RAG] Start embedding knowledge...");
            Document rawDoc = new Document(content, metadata);
            // 优化：显式指定分块大小 (500 tokens) 和重叠 (50 tokens)
            // 避免单个 Chunk 过大导致 RAG 召回时挤占 Prompt 空间
            TokenTextSplitter splitter = new TokenTextSplitter(500, 300, 5, 50, true);
            // 这里的 apply 可能返回 List<Document>
            List<Document> splitDocs = splitter.apply(List.of(rawDoc));
            vectorStore.add(splitDocs);
            log.info("<<< [RAG] Stored {} chunks.", splitDocs.size());
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    /**
     * 检索相似文档
     */
    public Mono<List<Document>> searchSimilar(String query) {
        // 显式指定泛型 <List<Document>> 解决类型不匹配问题
        return Mono.<List<Document>>fromCallable(() -> {

            SearchRequest request = SearchRequest.builder()
                    .query(query)
                    .topK(2)
                    .similarityThreshold(0.65)
                    .build();
            ;

            return vectorStore.similaritySearch(request);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> clearAll() {
        return Mono.empty();
    }
}