package com.jiangjiang.diagnosis.common.init;

import com.jiangjiang.diagnosis.domain.knowledge.service.VectorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 知识库加载器 (ETL Pipeline)
 * 在应用启动时自动扫描 classpath:kb/ 下的 Markdown 文件并导入 pgvector
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KbLoader implements ApplicationRunner {

    private final VectorService vectorService;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info(">>> [KbLoader] 开始初始化知识库 (ETL)...");

        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:kb/*.md");

        if (resources.length == 0) {
            log.warn(">>> [KbLoader] 未发现任何知识库文件 (classpath:kb/*.md)");
            return;
        }

        int totalDocs = 0;

        // 1. 先清空旧数据 (重建索引策略)
        // 实际生产中可能需要增量更新，MVP 阶段采用全量覆盖
        // vectorService.clearAll().block(); // 暂未实现 clearAll, 依赖 VectorStore 自身机制或后续补充

        for (Resource resource : resources) {
            String filename = resource.getFilename();
            log.info(">>> [KbLoader] Processing: {}", filename);

            try {
                String content = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
                Map<String, Object> metadata = Map.of(
                        "source", filename,
                        "category", determineCategory(filename),
                        "imported_at", System.currentTimeMillis());

                // 调用 VectorService 存储 (同步阻塞等待完成，确保启动后数据立即可用)
                vectorService.storeKnowledge(content, metadata).block();
                totalDocs++;

            } catch (Exception e) {
                log.error(">>> [KbLoader] Failed to import: {}", filename, e);
            }
        }

        log.info(">>> [KbLoader] 知识库初始化完成，共导入 {} 个文件。PGVector 就绪。", totalDocs);
    }

    private String determineCategory(String filename) {
        if (filename.contains("FAQ"))
            return "常见问题";
        if (filename.contains("故障"))
            return "故障排查";
        if (filename.contains("功能"))
            return "功能说明";
        if (filename.contains("合并"))
            return "业务专题";
        return "通用知识";
    }
}
