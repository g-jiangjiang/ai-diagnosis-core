package com.jiangjiang.diagnosis.domain.engine.service;

import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 诊断会话管理服务
 * 负责管理非持久化的诊断上下文 (DiagnosisContext)
 */
@Slf4j
@Service
public class DiagnosisSessionService {

    // MVP: In-Memory Storage. 生产环境应替换为 Redis
    private final Map<String, DiagnosisContext> sessionStore = new ConcurrentHashMap<>();

    /**
     * 创建新会话
     */
    public Mono<DiagnosisContext> createSession(Long userId, String tenantCode) {
        return Mono.fromSupplier(() -> {
            String sessionId = UUID.randomUUID().toString();
            DiagnosisContext ctx = DiagnosisContext.builder()
                    .sessionId(sessionId)
                    .userId(userId)
                    .tenantCode(tenantCode)
                    .metadata(new ConcurrentHashMap<>())
                    .build();

            sessionStore.put(sessionId, ctx);
            log.info("Created new diagnosis session: {}", sessionId);
            return ctx;
        });
    }

    /**
     * 获取会话
     */
    public Mono<DiagnosisContext> getSession(String sessionId) {
        return Mono.justOrEmpty(sessionStore.get(sessionId));
    }

    /**
     * 更新会话
     */
    public Mono<DiagnosisContext> updateSession(DiagnosisContext ctx) {
        return Mono.fromRunnable(() -> {
            if (ctx.getSessionId() != null) {
                // Merge or Replace? 这里简单做 Replace
                sessionStore.put(ctx.getSessionId(), ctx);
            }
        }).thenReturn(ctx);
    }

    public Mono<Void> removeSession(String sessionId) {
        return Mono.fromRunnable(() -> sessionStore.remove(sessionId)).then();
    }
}
