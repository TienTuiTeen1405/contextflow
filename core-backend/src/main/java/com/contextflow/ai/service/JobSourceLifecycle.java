package com.contextflow.ai.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class JobSourceLifecycle {
    private final JdbcTemplate jdbc;

    public void purge(UUID project, UUID branch, List<UUID> turns, boolean entireBranch) {
        String[] sources = turns.stream().map(UUID::toString).toArray(String[]::new);
        // A single provider output can describe several turns. Purge that whole output if any
        // source disappears.
        List<UUID> jobs =
                jdbc.queryForList(
                        """
                        SELECT j.id FROM contextflow.ai_jobs j WHERE j.project_id=? AND j.target_scope_type='SUB_BRANCH' AND j.target_scope_id=?
                          AND (? OR EXISTS (SELECT 1 FROM jsonb_array_elements_text(j.result_payload->'turnIds') AS src(id) WHERE src.id=ANY(?)))
                        FOR UPDATE
                        """,
                        UUID.class,
                        project,
                        branch,
                        entireBranch,
                        sources);
        jdbc.update(
                """
                DELETE FROM contextflow.ai_job_provider_steps WHERE project_id=? AND (job_id=ANY(?)
                  OR (source_scope_type='TURN' AND source_scope_id=ANY(?)) OR (? AND source_scope_type='SUB_BRANCH' AND source_scope_id=?))
                """,
                project,
                jobs.toArray(UUID[]::new),
                turns.toArray(UUID[]::new),
                entireBranch,
                branch);
        jdbc.update(
                """
                UPDATE contextflow.ai_jobs SET result_payload=NULL,worker_token=NULL,lease_expires_at=NULL,
                status=CASE WHEN status='COMPLETED' THEN status ELSE 'CANCELLED' END,finished_at=now(),updated_at=now()
                WHERE project_id=? AND id=ANY(?)
                """,
                project,
                jobs.toArray(UUID[]::new));
    }
}
