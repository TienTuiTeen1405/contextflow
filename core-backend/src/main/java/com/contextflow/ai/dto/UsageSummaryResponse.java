package com.contextflow.ai.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageSummaryResponse {
    private String periodYm;
    private long totalInputTokens;
    private long totalOutputTokens;
    private long totalTokens;
    private long totalRequests;
    private QuotaView quota;
    private List<ProjectUsageRow> byProject;
    private List<TaskTypeUsageRow> byTaskType;
    private List<RecentUsageRecordView> recentRecords;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuotaView {
        private Long maxMonthlyTokens;
        private Long quotaRemainingTokens;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProjectUsageRow {
        private UUID projectId;
        private String projectName;
        private long inputTokens;
        private long outputTokens;
        private long totalTokens;
        private long requests;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TaskTypeUsageRow {
        private String taskType;
        private long inputTokens;
        private long outputTokens;
        private long totalTokens;
        private long requests;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentUsageRecordView {
        private UUID providerCallId;
        private UUID correlationId;
        private UUID projectId;
        private String taskType;
        private String model;
        private String ownerScope;
        private String credentialTier;
        private String executionStatus;
        private String usageStatus;
        private long inputTokens;
        private long outputTokens;
        private long totalTokens;
        private Integer estimatedInputTokens;
        private Instant occurredAt;
        private Instant completedAt;
    }
}
