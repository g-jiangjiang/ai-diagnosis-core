package com.jiangjiang.diagnosis.domain.knowledge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库初始化器
 * 应用启动时自动扫描 kb/ 目录下的 .md 文件并向量化存储
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeInitializer implements ApplicationRunner {

    private final VectorStore vectorStore;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info("=== 开始初始化知识库 ===");

        try {
            // 1. 扫描 kb/ 目录下所有 .md 文件
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath:kb/*.md");

            if (resources.length == 0) {
                log.warn("未找到知识库文档（kb/*.md），跳过初始化");
                return;
            }

            List<Document> allDocuments = new ArrayList<>();

            // 2. 处理每个文档
            for (Resource resource : resources) {
                String filename = resource.getFilename();
                log.info("正在处理文档: {}", filename);

                try {
                    // 读取文档内容
                    byte[] bytes = resource.getInputStream().readAllBytes();
                    String content = new String(bytes, StandardCharsets.UTF_8);

                    // 创建 Document 并添加元数据
                    Map<String, Object> metadata = new HashMap<>();
                    metadata.put("source", filename);
                    metadata.put("type", "knowledge_base");
                    metadata.put("category", getCategoryFromFilename(filename));

                    Document doc = new Document(content, metadata);

                    // 文本分割（避免单个文档过长）
                    // 参数：500 tokens per chunk, 300 min length, 5 min overlap, 50 max overlap
                    TokenTextSplitter splitter = new TokenTextSplitter(500, 300, 5, 50, true);
                    List<Document> chunks = splitter.apply(List.of(doc));

                    allDocuments.addAll(chunks);
                    log.info("文档 {} 分割为 {} 个片段", filename, chunks.size());

                } catch (Exception e) {
                    log.error("处理文档 {} 失败: {}", filename, e.getMessage(), e);
                }
            }

            // 3. 批量向量化并存储到 pgvector
            if (!allDocuments.isEmpty()) {
                vectorStore.add(allDocuments);
                log.info("=== 知识库初始化完成，共导入 {} 个文档片段 ===", allDocuments.size());
            } else {
                log.warn("没有成功处理任何文档");
            }

        } catch (Exception e) {
            log.error("知识库初始化失败", e);
            // 不抛出异常，避免影响应用启动
        }
    }

    /**
     * 根据文件名提取分类
     */
    private String getCategoryFromFilename(String filename) {
        if (filename.contains("功能"))
            return "功能介绍";
        if (filename.contains("FAQ") || filename.contains("问题"))
            return "常见问题";
        if (filename.contains("故障") || filename.contains("排查"))
            return "故障排查";
        return "其他";
    }
}
