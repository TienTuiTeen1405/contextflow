package com.contextflow.ai.repository;

import com.contextflow.ai.service.GenerationTask;
import com.contextflow.common.api.ApiProblem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class GenerationJobRepository {
    private static final String JOB_TYPES =
            "('SUB_BRANCH_CHERRY_PICK_CONDENSE','SUB_BRANCH_CONDENSE_ALL','CHAPTER_TOPIC_DETECTION','CHAPTER_SUMMARY_GENERATION')";
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public void insert(
            UUID id,
            UUID project,
            UUID user,
            UUID target,
            GenerationTask task,
            ObjectNode payload,
            byte[] hash) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_jobs(id,project_id,initiated_by_user_id,correlation_id,job_type,target_scope_type,target_scope_id,status,result_payload,source_fingerprint)
                VALUES (?,?,?,?,?,?,?,'PENDING',CAST(? AS jsonb),?)
                """,
                id,
                project,
                user,
                UUID.randomUUID(),
                task.name(),
                task.scope(),
                target,
                payload.toString(),
                hash);
    }

    public GenerationJob find(UUID project, UUID id, boolean lock) {
        return jdbc
                .query(
                        "SELECT * FROM contextflow.ai_jobs WHERE project_id=? AND id=? AND job_type IN "
                                + JOB_TYPES
                                + (lock ? " FOR UPDATE" : ""),
                        this::map,
                        project,
                        id)
                .stream()
                .findFirst()
                .orElseThrow(ApiProblem::missing);
    }

    public Optional<GenerationJob> claim() {
        jdbc.update(
                "UPDATE contextflow.ai_jobs SET status='FAILED',error_code='WORKER_LEASE_EXPIRED',worker_token=NULL,lease_expires_at=NULL,finished_at=now(),updated_at=now() WHERE status='PROCESSING' AND lease_expires_at<=now() AND job_type IN "
                        + JOB_TYPES);
        return jdbc
                .query(
                        """
                        WITH next AS (
                          SELECT id FROM contextflow.ai_jobs WHERE status='PENDING' AND job_type IN %s
                          ORDER BY created_at,id LIMIT 1 FOR UPDATE SKIP LOCKED)
                        UPDATE contextflow.ai_jobs j SET status='PROCESSING',worker_token=?,lease_expires_at=now()+interval '120 seconds',
                          attempt_number=attempt_number+1,updated_at=now() FROM next WHERE j.id=next.id RETURNING j.*
                        """
                                .formatted(JOB_TYPES),
                        this::map,
                        UUID.randomUUID())
                .stream()
                .findFirst();
    }

    private GenerationJob map(ResultSet r, int idx) throws SQLException {
        try {
            String data = r.getString("result_payload");
            return GenerationJob.builder()
                    .id(r.getObject("id", UUID.class))
                    .projectId(r.getObject("project_id", UUID.class))
                    .userId(r.getObject("initiated_by_user_id", UUID.class))
                    .targetId(r.getObject("target_scope_id", UUID.class))
                    .correlationId(r.getObject("correlation_id", UUID.class))
                    .workerToken(r.getObject("worker_token", UUID.class))
                    .task(GenerationTask.valueOf(r.getString("job_type")))
                    .fingerprint(r.getBytes("source_fingerprint"))
                    .payload(
                            data == null
                                    ? mapper.createObjectNode()
                                    : (ObjectNode) mapper.readTree(data))
                    .status(r.getString("status"))
                    .errorCode(r.getString("error_code"))
                    .build();
        } catch (JsonProcessingException e) {
            throw new SQLException("Invalid stored AI job data.", e);
        }
    }

    public List<GenerateSourceTurn> sourceTurns(
            UUID project, UUID conv, UUID stage, UUID branch, UUID chapter, List<UUID> selected) {
        List<Object> args = new ArrayList<>(Arrays.asList(project, conv, stage, branch));
        String sql =
                """
                SELECT t.id,t.sequence_no,t.source_revision,
                       concat_ws(E'\\n\\n', concat('User: ', (SELECT string_agg(CASE WHEN b->>'type'='TEXT' THEN b->>'text' ELSE q.snapshot_text END,
                       E'\\n' ORDER BY ord) FROM jsonb_array_elements(t.user_content_blocks) WITH ORDINALITY AS parts(b,ord)
                       LEFT JOIN contextflow.turn_quote_references q ON q.turn_id=t.id AND q.project_id=t.project_id
                        AND q.id::text=coalesce(b->>'quoteRefId',b->>'quote_ref_id'))), concat('Assistant: ', t.assistant_text)) AS content
                FROM contextflow.turns t WHERE t.project_id=? AND t.conversation_id=? AND t.main_stage_id=?
                    AND t.sub_branch_id IS NOT DISTINCT FROM CAST(? AS uuid)
                """;
        if (chapter != null) {
            sql += " AND t.chapter_id=?";
            args.add(chapter);
        }
        if (selected != null) {
            sql += " AND t.id=ANY(?)";
            args.add(selected.toArray(UUID[]::new));
        }
        return jdbc.query(
                sql + " ORDER BY t.sequence_no",
                (r, i) ->
                        new GenerateSourceTurn(
                                r.getObject(1, UUID.class),
                                r.getLong(2),
                                r.getLong(3),
                                r.getString(4)),
                args.toArray());
    }

    public long chapterRevision(UUID project, UUID conv, UUID stage, UUID chapter) {
        return jdbc
                .queryForList(
                        "SELECT source_revision FROM contextflow.chapters WHERE project_id=? AND conversation_id=? AND main_stage_id=? AND id=?",
                        Long.class,
                        project,
                        conv,
                        stage,
                        chapter)
                .stream()
                .findFirst()
                .orElseThrow(ApiProblem::missing);
    }

    public void finish(GenerationJob job, ObjectNode payload, String state) {
        jdbc.update(
                "UPDATE contextflow.ai_jobs SET status=?,result_payload=CAST(? AS jsonb),worker_token=NULL,lease_expires_at=NULL,updated_at=now(),finished_at=now() WHERE id=?",
                state,
                payload.toString(),
                job.getId());
    }

    public void fail(GenerationJob job, String code) {
        jdbc.update(
                "UPDATE contextflow.ai_jobs SET status='FAILED',error_code=?,worker_token=NULL,lease_expires_at=NULL,updated_at=now(),finished_at=now() WHERE id=? AND status='PROCESSING' AND worker_token=?",
                code,
                job.getId(),
                job.getWorkerToken());
    }

    public void storeSteps(GenerationJob job, UUID stage, String steps) {
        jdbc.update(
                """
                INSERT INTO contextflow.ai_job_provider_steps(id,project_id,job_id,source_scope_type,source_scope_id,native_output_steps)
                VALUES(?,?,?,?,?,CAST(? AS json))
                """,
                UUID.randomUUID(),
                job.getProjectId(),
                job.getId(),
                job.getTask().isCondense() ? "SUB_BRANCH" : "MAIN_STAGE",
                job.getTask().isCondense() ? job.getTargetId() : stage,
                steps);
    }
}
