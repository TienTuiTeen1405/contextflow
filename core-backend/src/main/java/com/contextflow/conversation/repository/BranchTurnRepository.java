package com.contextflow.conversation.repository;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BranchTurnRepository {
    private final JdbcTemplate jdbc;

    public List<Map<String, Object>> mainRange(
            UUID project, UUID stage, long anchor, List<UUID> ids) {
        if (new HashSet<>(ids).size() != ids.size()) throw ApiProblem.invalid("Duplicate turnIds.");
        return jdbc.queryForList(
                """
                SELECT t.id, t.sequence_no, t.source_revision, t.chapter_id,
                       EXISTS (SELECT 1 FROM contextflow.sub_branches b WHERE b.project_id=t.project_id AND b.anchor_turn_id=t.id) AS is_anchor
                FROM contextflow.turns t WHERE t.project_id=? AND t.main_stage_id=? AND t.sub_branch_id IS NULL
                  AND t.sequence_no BETWEEN (SELECT min(sequence_no) FROM contextflow.turns WHERE project_id=? AND main_stage_id=? AND sub_branch_id IS NULL AND id=ANY(?))
                                        AND (SELECT max(sequence_no) FROM contextflow.turns WHERE project_id=? AND main_stage_id=? AND sub_branch_id IS NULL AND id=ANY(?))
                  AND t.sequence_no > ?
                ORDER BY t.sequence_no
                """,
                project,
                stage,
                project,
                stage,
                ids.toArray(UUID[]::new),
                project,
                stage,
                ids.toArray(UUID[]::new),
                anchor);
    }

    public List<UUID> move(UUID project, UUID stage, UUID branch, List<UUID> ids) {
        List<UUID> chapters =
                jdbc.queryForList(
                        """
                        SELECT DISTINCT chapter_id FROM contextflow.turns WHERE project_id=? AND main_stage_id=?
                          AND sub_branch_id IS NULL AND id=ANY(?) AND chapter_id IS NOT NULL
                        """,
                        UUID.class,
                        project,
                        stage,
                        ids.toArray(UUID[]::new));
        int moved =
                jdbc.update(
                        """
                        UPDATE contextflow.turns SET sub_branch_id=?, chapter_id=NULL
                        WHERE project_id=? AND main_stage_id=? AND sub_branch_id IS NULL AND id=ANY(?)
                        """,
                        branch,
                        project,
                        stage,
                        ids.toArray(UUID[]::new));
        if (moved != ids.size())
            throw new ApiProblem(ErrorCode.CONFLICT_STALE_REVISION, "Turn selection changed.");
        return chapters;
    }

    public List<UUID> branchIds(UUID project, UUID branch) {
        return jdbc.queryForList(
                "SELECT id FROM contextflow.turns WHERE project_id=? AND sub_branch_id=? ORDER BY sequence_no",
                UUID.class,
                project,
                branch);
    }

    public boolean cameFromMain(UUID project, UUID turn) {
        return Boolean.TRUE.equals(
                jdbc.queryForObject(
                        """
                        SELECT r.sub_branch_id IS NULL FROM contextflow.turns t JOIN contextflow.ai_requests r ON r.id=t.request_id
                        WHERE t.project_id=? AND t.id=?
                        """,
                        Boolean.class,
                        project,
                        turn));
    }

    public String transcript(UUID project, UUID turn, boolean excludePrivateQuotes) {
        return jdbc.queryForObject(
                """
                SELECT concat_ws(E'\\n\\n', concat('User: ', (SELECT string_agg(CASE WHEN block->>'type'='TEXT' THEN block->>'text'
                         ELSE q.snapshot_text END, E'\\n' ORDER BY ord)
                       FROM jsonb_array_elements(t.user_content_blocks) WITH ORDINALITY AS parts(block,ord)
                       LEFT JOIN contextflow.turn_quote_references q ON q.turn_id=t.id AND q.project_id=t.project_id
                         AND q.id::text=coalesce(block->>'quoteRefId',block->>'quote_ref_id') AND (NOT ? OR NOT q.exclude_from_auto_kb))),
                       concat('Assistant: ', t.assistant_text))
                FROM contextflow.turns t WHERE t.project_id=? AND t.id=?
                """,
                String.class,
                excludePrivateQuotes,
                project,
                turn);
    }

    public void removeTurn(UUID project, UUID branch, UUID turn) {
        if (jdbc.update(
                        "DELETE FROM contextflow.turns WHERE project_id=? AND sub_branch_id=? AND id=?",
                        project,
                        branch,
                        turn)
                != 1) throw ApiProblem.missing();
    }
}
