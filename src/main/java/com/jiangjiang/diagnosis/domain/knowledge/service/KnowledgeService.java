package com.jiangjiang.diagnosis.domain.knowledge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 知识库检索服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final VectorStore vectorStore;

    /**
     * 搜索知识库
     * 
     * @param query 用户问题
     * @param topK  返回前K个最相关文档
     * @return 相关文档列表
     */
    public List<Document> search(String query, int topK) {
        log.info("知识库检索: query={}, topK={}", query, topK);

        try {
            SearchRequest request = SearchRequest.builder()
                    .query(query)
                    .topK(topK)
                    .similarityThreshold(0.6) // 相似度阈值，过滤不相关结果
                    .build();

            List<Document> results = vectorStore.similaritySearch(request);

            log.info("检索到 {} 个相关文档", results.size());
            return results;

        } catch (Exception e) {
            log.error("知识库检索失败: {}", e.getMessage(), e);
            return List.of();
        }
    }

    /**
     * 格式化文档为引用格式
     * 用于 RAG Prompt
     */
    public String formatDocuments(List<Document> documents) {
        if (documents.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < documents.size(); i++) {
            Document doc = documents.get(i);
            String source = (String) doc.getMetadata().getOrDefault("source", "未知来源");
            String category = (String) doc.getMetadata().getOrDefault("category", "");

            sb.append(String.format("【文档 %d - %s】\n", i + 1, source));
            if (!category.isEmpty()) {
                sb.append(String.format("分类：%s\n", category));
            }
            sb.append(doc.getText());
            sb.append("\n\n---\n\n");
        }

        return sb.toString().trim();
    }

    /**
     * 获取文档来源列表（用于引用）
     */
    public String getSourcesText(List<Document> documents) {
        if (documents.isEmpty()) {
            return "";
        }

        return documents.stream()
                .map(doc -> (String) doc.getMetadata().get("source"))
                .distinct()
                .collect(Collectors.joining("、"));
    }
}
