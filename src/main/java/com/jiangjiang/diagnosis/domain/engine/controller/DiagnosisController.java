package com.jiangjiang.diagnosis.domain.engine.controller;

import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisContext;
import com.jiangjiang.diagnosis.domain.engine.model.DiagnosisEvent;
import com.jiangjiang.diagnosis.domain.engine.service.DiagnosisOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/diagnosis")
@RequiredArgsConstructor
public class DiagnosisController {

    private final DiagnosisOrchestrator diagnosisOrchestrator;

    /**
     * Chat endpoint for AI diagnosis
     * Accepts user message and returns streaming AI response
     */
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<DiagnosisEvent> chat(@RequestBody ChatRequest request) {
        log.info("Received chat request: userId={}, tenantCode={}, message={}",
                request.getUserId(), request.getTenantCode(), request.getMessage());

        String rawMessage = request.getMessage();
        String pureMessage = rawMessage;
        if (rawMessage != null && rawMessage.contains("===对话记录===")) {
            pureMessage = rawMessage.split("===对话记录===")[0].trim();
        }

        DiagnosisContext ctx = DiagnosisContext.builder()
                .sessionId(request.getSessionId() != null ? request.getSessionId() : UUID.randomUUID().toString())
                .userId(request.getUserId())
                .tenantCode(request.getTenantCode() != null ? request.getTenantCode() : "DEFAULT")
                .isVip(request.getIsVip())
                .rawUserMessage(rawMessage)
                .userMessage(pureMessage)
                .aiAnalysisInput(request.getAiAnalysis()) // Front: aiAnalysis -> Context: aiAnalysisInput
                .aiAnalysisSummaryInput(request.getAiAnalysisSummary())
                .userProblemInput(request.getUserProblem())
                .suggestedSolutionInput(request.getSuggestedSolution())
                .possibleRootCauseInput(request.getPossibleRootCause())
                .confidenceScoreInput(request.getConfidenceScore())
                .build();

        return diagnosisOrchestrator.diagnoseStream(ctx);
    }

    /**
     * Request body for chat endpoint
     */
    @lombok.Data
    public static class ChatRequest {
        private String sessionId;
        private Long userId;
        private String tenantCode;
        private Boolean isVip;
        private String message;
        // Optional: AI Analysis result from frontend
        private String aiAnalysis; // Keep as generic "analysis" or detail
        private String aiAnalysisSummary;
        // Optional: Structured user problem
        private String userProblem;
        private String suggestedSolution;
        private String possibleRootCause;
        private Double confidenceScore;
    }
}
