package com.contextflow.ai.usage;

import com.contextflow.ai.dto.UsageSummaryResponse.ProjectUsageRow;
import com.contextflow.ai.dto.UsageSummaryResponse.RecentUsageRecordView;
import com.contextflow.ai.dto.UsageSummaryResponse.TaskTypeUsageRow;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UsageSummaryRepository {
    private final JdbcTemplate jdbcTemplate;

    public Optional<CounterTotals> findUserCounter(UUID userId, String periodKey) {
        return jdbcTemplate
                .query(
                        """
                        SELECT total_input_tokens, total_output_tokens, total_requests
                        FROM contextflow.user_usage_counters
                        WHERE user_id = ? AND period_key = ?
                        """,
                        (rs, idx) ->
                                new CounterTotals(
                                        rs.getLong("total_input_tokens"),
                                        rs.getLong("total_output_tokens"),
                                        rs.getLong("total_requests")),
                        userId,
                        periodKey)
                .stream()
                .findFirst();
    }

    public Optional<Long> findEffectiveMonthlyTokenLimit(UUID userId) {
        return jdbcTemplate
                .query(
                        """
                        SELECT max_monthly_tokens
                        FROM contextflow.usage_quota_limits
                        WHERE max_monthly_tokens IS NOT NULL
                            AND ((scope_type = 'USER' AND scope_id = ?) OR scope_type = 'GLOBAL_DEFAULT')
                        ORDER BY CASE WHEN scope_type = 'USER' THEN 0 ELSE 1 END
                        LIMIT 1
                        """,
                        (rs, idx) -> rs.getLong("max_monthly_tokens"),
                        userId)
                .stream()
                .findFirst();
    }

    public List<ProjectUsageRow> aggregateByProject(
            UUID userId, Instant fromInclusive, Instant toExclusive) {
        return jdbcTemplate.query(
                """
                SELECT u.contextflow_project_id,
                       COALESCE(p.name, '') AS project_name,
                       SUM(u.accounted_input_tokens) AS in_tokens,
                       SUM(u.accounted_output_tokens) AS out_tokens,
                       COUNT(*) AS reqs
                FROM contextflow.ai_usage_records u
                LEFT JOIN contextflow.projects p ON p.id = u.contextflow_project_id
                WHERE u.contextflow_user_id = ?
                    AND u.occurred_at >= ?
                    AND u.occurred_at < ?
                GROUP BY u.contextflow_project_id, p.name
                ORDER BY (SUM(u.accounted_input_tokens) + SUM(u.accounted_output_tokens)) DESC
                """,
                (rs, idx) -> {
                    long inTokens = rs.getLong("in_tokens");
                    long outTokens = rs.getLong("out_tokens");
                    return ProjectUsageRow.builder()
                            .projectId(rs.getObject("contextflow_project_id", UUID.class))
                            .projectName(rs.getString("project_name"))
                            .inputTokens(inTokens)
                            .outputTokens(outTokens)
                            .totalTokens(inTokens + outTokens)
                            .requests(rs.getLong("reqs"))
                            .build();
                },
                userId,
                Timestamp.from(fromInclusive),
                Timestamp.from(toExclusive));
    }

    public List<TaskTypeUsageRow> aggregateByTaskType(
            UUID userId, Instant fromInclusive, Instant toExclusive) {
        return jdbcTemplate.query(
                """
                SELECT task_type,
                       SUM(accounted_input_tokens) AS in_tokens,
                       SUM(accounted_output_tokens) AS out_tokens,
                       COUNT(*) AS reqs
                FROM contextflow.ai_usage_records
                WHERE contextflow_user_id = ?
                    AND occurred_at >= ?
                    AND occurred_at < ?
                GROUP BY task_type
                ORDER BY (SUM(accounted_input_tokens) + SUM(accounted_output_tokens)) DESC
                """,
                (rs, idx) -> {
                    long inTokens = rs.getLong("in_tokens");
                    long outTokens = rs.getLong("out_tokens");
                    return TaskTypeUsageRow.builder()
                            .taskType(rs.getString("task_type"))
                            .inputTokens(inTokens)
                            .outputTokens(outTokens)
                            .totalTokens(inTokens + outTokens)
                            .requests(rs.getLong("reqs"))
                            .build();
                },
                userId,
                Timestamp.from(fromInclusive),
                Timestamp.from(toExclusive));
    }

    public List<RecentUsageRecordView> findRecentRecords(
            UUID userId, Instant fromInclusive, Instant toExclusive, int limit) {
        return jdbcTemplate.query(
                """
                SELECT u.provider_call_id, u.correlation_id, u.contextflow_project_id,
                       u.task_type, u.model, u.owner_scope, u.credential_tier,
                       u.execution_status, u.usage_status,
                       u.accounted_input_tokens, u.accounted_output_tokens,
                       u.occurred_at, u.completed_at,
                       a.estimated_input_tokens
                FROM contextflow.ai_usage_records u
                LEFT JOIN contextflow.ai_execution_audits a
                    ON a.provider_call_id = u.provider_call_id
                WHERE u.contextflow_user_id = ?
                    AND u.occurred_at >= ?
                    AND u.occurred_at < ?
                ORDER BY u.occurred_at DESC, u.provider_call_id DESC
                LIMIT ?
                """,
                (rs, idx) -> {
                    long inTokens = rs.getLong("accounted_input_tokens");
                    long outTokens = rs.getLong("accounted_output_tokens");
                    Timestamp comp = rs.getTimestamp("completed_at");
                    Integer est = rs.getObject("estimated_input_tokens", Integer.class);
                    return RecentUsageRecordView.builder()
                            .providerCallId(rs.getObject("provider_call_id", UUID.class))
                            .correlationId(rs.getObject("correlation_id", UUID.class))
                            .projectId(rs.getObject("contextflow_project_id", UUID.class))
                            .taskType(rs.getString("task_type"))
                            .model(rs.getString("model"))
                            .ownerScope(rs.getString("owner_scope"))
                            .credentialTier(rs.getString("credential_tier"))
                            .executionStatus(rs.getString("execution_status"))
                            .usageStatus(rs.getString("usage_status"))
                            .inputTokens(inTokens)
                            .outputTokens(outTokens)
                            .totalTokens(inTokens + outTokens)
                            .estimatedInputTokens(est)
                            .occurredAt(rs.getTimestamp("occurred_at").toInstant())
                            .completedAt(comp != null ? comp.toInstant() : null)
                            .build();
                },
                userId,
                Timestamp.from(fromInclusive),
                Timestamp.from(toExclusive),
                limit);
    }

    @Data
    @AllArgsConstructor
    public static class CounterTotals {
        private final long inputTokens;
        private final long outputTokens;
        private final long requests;
    }
}
