package com.jiangjiang.diagnosis.domain.engine.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

public record DiagnosisResult(
        @JsonProperty(required = true, value = "analysis_summary")
        @JsonPropertyDescription("A brief summary of the issue")
        String analysisSummary,

        @JsonProperty(required = true, value = "root_cause")
        @JsonPropertyDescription("The most likely root cause")
        String rootCause,

        @JsonProperty(required = true, value = "suggested_solution")
        @JsonPropertyDescription("Step-by-step solution in Markdown")
        String suggestedSolution,

        @JsonProperty(required = true, value = "confidence_score")
        @JsonPropertyDescription("Confidence score between 0.0 and 1.0")
        Double confidenceScore
) {}