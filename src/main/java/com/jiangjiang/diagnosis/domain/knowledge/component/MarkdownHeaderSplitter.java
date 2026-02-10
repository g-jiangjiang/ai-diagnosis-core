package com.jiangjiang.diagnosis.domain.knowledge.component;

import org.springframework.ai.document.Document;
import java.util.function.Function;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.util.StringUtils;

/**
 * 基于 Markdown 标题的文档切分器
 * 专门针对 FAQ 等结构化文档，保证语义块的完整性
 */
public class MarkdownHeaderSplitter implements Function<List<Document>, List<Document>> {

    private final Pattern headerPattern;

    public MarkdownHeaderSplitter() {
        // 默认匹配 ### 标题 (FAQ 常用格式)
        this(Pattern.compile("(?m)^###\\s+(.*)$"));
    }

    public MarkdownHeaderSplitter(Pattern headerPattern) {
        this.headerPattern = headerPattern;
    }

    @Override
    public List<Document> apply(List<Document> documents) {
        List<Document> splitDocuments = new ArrayList<>();
        for (Document doc : documents) {
            splitDocuments.addAll(splitDocument(doc));
        }
        return splitDocuments;
    }

    private List<Document> splitDocument(Document doc) {
        String content = doc.getText();
        if (!StringUtils.hasText(content)) {
            return Collections.emptyList();
        }

        List<Document> chunks = new ArrayList<>();
        Matcher matcher = headerPattern.matcher(content);

        int lastEnd = 0;
        String currentHeader = "";

        while (matcher.find()) {
            int start = matcher.start();
            // 处理上一段内容 (Header 之前的内容)
            if (start > lastEnd) {
                String sectionContent = content.substring(lastEnd, start).trim();
                // 只有非空且不仅仅是换行符的内容才保留
                if (!sectionContent.isEmpty()) {
                    chunks.add(createChunk(doc, sectionContent, currentHeader));
                }
            }

            // 更新当前 Header
            currentHeader = matcher.group(1).trim();
            lastEnd = matcher.end();
        }

        // 处理最后一段内容
        if (lastEnd < content.length()) {
            String sectionContent = content.substring(lastEnd).trim();
            if (!sectionContent.isEmpty()) {
                chunks.add(createChunk(doc, sectionContent, currentHeader));
            }
        }

        return chunks;
    }

    private Document createChunk(Document origin, String content, String header) {
        Map<String, Object> metadata = new HashMap<>(origin.getMetadata());

        // 构造完整文本：包含 Header 以保留上下文语义
        String fullText;
        if (StringUtils.hasText(header)) {
            metadata.put("header", header);
            fullText = String.format("### %s\n%s", header, content);
        } else {
            fullText = content;
        }

        // 生成确定性 ID (Based on content hash) 防止重复导入
        String id = UUID.nameUUIDFromBytes(fullText.getBytes(StandardCharsets.UTF_8)).toString();

        return new Document(id, fullText, metadata);
    }
}
