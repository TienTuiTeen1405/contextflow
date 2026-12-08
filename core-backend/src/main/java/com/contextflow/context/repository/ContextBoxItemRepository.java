package com.contextflow.context.repository;

import com.contextflow.context.dto.ContextBoxItemResponse;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ContextBoxItemRepository {
    private final JdbcTemplate jdbcTemplate;

    public void upsert(
            UUID projectId,
            UUID conversationId,
            String targetKind,
            UUID targetId,
            String summarySnippet) {
        int updated =
                jdbcTemplate.update(
                        """
                        UPDATE contextflow.context_box_items
                        SET conversation_id = coalesce(?, conversation_id),
                            summary_snippet = ?,
                            updated_at = now()
                        WHERE project_id = ? AND target_kind = ? AND target_id = ?
                          AND link_status = 'AVAILABLE'
                        """,
                        conversationId,
                        summarySnippet,
                        projectId,
                        targetKind,
                        targetId);
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                    INSERT INTO contextflow.context_box_items (
                        id, project_id, conversation_id, target_kind, target_id, summary_snippet, link_status
                    ) VALUES (?, ?, ?, ?, ?, ?, 'AVAILABLE')
                    """,
                    UUID.randomUUID(),
                    projectId,
                    conversationId,
                    targetKind,
                    targetId,
                    summarySnippet);
        }
    }

    public List<ContextBoxItemResponse> listByProject(UUID projectId, UUID conversationId) {
        StringBuilder sql =
                new StringBuilder(
                        """
                        SELECT cbi.id,
                               cbi.project_id,
                               cbi.conversation_id,
                               cbi.target_kind,
                               cbi.target_id,
                               cbi.summary_snippet,
                               cbi.link_status,
                               cbi.tombstone_id,
                               t.display_label AS tombstone_label,
                               cbi.created_at,
                               cbi.updated_at
                        FROM contextflow.context_box_items cbi
                        LEFT JOIN contextflow.tombstones t
                          ON t.project_id = cbi.project_id AND t.id = cbi.tombstone_id
                        WHERE cbi.project_id = ?
                        """);
        List<Object> params = new ArrayList<>();
        params.add(projectId);
        if (conversationId != null) {
            sql.append(" AND cbi.conversation_id = ? ");
            params.add(conversationId);
        }
        sql.append(" ORDER BY cbi.updated_at DESC, cbi.id ASC ");

        return jdbcTemplate.query(
                sql.toString(),
                (rs, rowNum) -> {
                    UUID tombstoneId = rs.getObject("tombstone_id", UUID.class);
                    String rawStatus = rs.getString("link_status");
                    String linkStatus =
                            ("UNAVAILABLE".equals(rawStatus) || tombstoneId != null)
                                    ? "UNAVAILABLE"
                                    : "AVAILABLE";
                    String summarySnippet =
                            "UNAVAILABLE".equals(linkStatus)
                                    ? null
                                    : rs.getString("summary_snippet");
                    Timestamp createdAt = rs.getTimestamp("created_at");
                    Timestamp updatedAt = rs.getTimestamp("updated_at");
                    return new ContextBoxItemResponse(
                            rs.getObject("id", UUID.class),
                            rs.getObject("project_id", UUID.class),
                            rs.getObject("conversation_id", UUID.class),
                            rs.getString("target_kind"),
                            rs.getObject("target_id", UUID.class),
                            summarySnippet,
                            linkStatus,
                            tombstoneId,
                            rs.getString("tombstone_label"),
                            createdAt != null ? createdAt.toInstant() : null,
                            updatedAt != null ? updatedAt.toInstant() : null);
                },
                params.toArray());
    }
}
