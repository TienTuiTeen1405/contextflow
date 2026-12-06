package com.contextflow.conversation.repository;

import com.contextflow.conversation.entity.Chapter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChapterLayoutRepository {
    private final JdbcTemplate jdbc;

    public boolean availableRange(UUID project, UUID stage, long start, long end, UUID self) {
        return Boolean.TRUE.equals(
                jdbc.queryForObject(
                        """
                        SELECT (SELECT count(*) FROM contextflow.turns
                                WHERE project_id=? AND main_stage_id=? AND sub_branch_id IS NULL AND sequence_no IN (?,?))=?
                           AND NOT EXISTS(SELECT 1 FROM contextflow.chapters WHERE project_id=? AND main_stage_id=? AND id<>?
                                          AND start_sequence_no<=? AND end_sequence_no>=?)
                        """,
                        Boolean.class,
                        project,
                        stage,
                        start,
                        end,
                        start == end ? 1 : 2,
                        project,
                        stage,
                        self,
                        end,
                        start));
    }

    public Long preceding(UUID project, UUID stage, long splitAt) {
        return jdbc.queryForObject(
                "SELECT max(sequence_no) FROM contextflow.turns WHERE project_id=? AND main_stage_id=? AND sub_branch_id IS NULL AND sequence_no<?",
                Long.class,
                project,
                stage,
                splitAt);
    }

    public boolean areAdjacent(UUID project, UUID stage, long leftEnd, long rightStart) {
        return Boolean.TRUE.equals(
                jdbc.queryForObject(
                        """
                        SELECT NOT EXISTS(SELECT 1 FROM contextflow.turns WHERE project_id=? AND main_stage_id=?
                                          AND sub_branch_id IS NULL AND sequence_no>? AND sequence_no<?)
                        """,
                        Boolean.class,
                        project,
                        stage,
                        leftEnd,
                        rightStart));
    }

    public void applyRange(Chapter ch) {
        jdbc.update(
                "UPDATE contextflow.turns SET chapter_id=NULL WHERE project_id=? AND chapter_id=? AND sequence_no NOT BETWEEN ? AND ?",
                ch.getProjectId(),
                ch.getId(),
                ch.getStartSequenceNo(),
                ch.getEndSequenceNo());
        jdbc.update(
                """
                UPDATE contextflow.turns SET chapter_id=? WHERE project_id=? AND main_stage_id=? AND sub_branch_id IS NULL
                    AND sequence_no BETWEEN ? AND ? AND chapter_id IS DISTINCT FROM ?
                """,
                ch.getId(),
                ch.getProjectId(),
                ch.getMainStageId(),
                ch.getStartSequenceNo(),
                ch.getEndSequenceNo(),
                ch.getId());
    }

    public void supersede(UUID project, UUID chapter) {
        jdbc.update(
                "UPDATE contextflow.chapter_summaries SET approval_status='SUPERSEDED' WHERE project_id=? AND chapter_id=? AND approval_status<>'SUPERSEDED'",
                project,
                chapter);
    }

    public void refreshAfterMove(UUID project, UUID chapter) {
        jdbc.update(
                """
                UPDATE contextflow.chapters SET (start_sequence_no,end_sequence_no)=
                  (SELECT min(sequence_no),max(sequence_no) FROM contextflow.turns WHERE project_id=? AND chapter_id=? AND sub_branch_id IS NULL),
                  source_revision=source_revision+1,updated_at=now() WHERE project_id=? AND id=?
                """,
                project,
                chapter,
                project,
                chapter);
        supersede(project, chapter);
    }

    /** Preserve external navigation to a removed chapter without retaining any summary content. */
    public void markMerged(UUID project, UUID chapter) {
        UUID tombstone = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO contextflow.tombstones(id,project_id,object_type,original_object_id,display_label) VALUES (?,?,'CHAPTER',?,'Merged chapter')",
                tombstone,
                project,
                chapter);
        jdbc.update(
                "UPDATE contextflow.turn_main_references SET link_status='UNAVAILABLE',tombstone_id=? WHERE project_id=? AND target_chapter_id=?",
                tombstone,
                project,
                chapter);
        jdbc.update(
                "UPDATE contextflow.context_box_items SET link_status='UNAVAILABLE',summary_snippet='',tombstone_id=? WHERE project_id=? AND target_kind='CHAPTER' AND target_id=?",
                tombstone,
                project,
                chapter);
        jdbc.update(
                """
                UPDATE contextflow.turn_quote_references SET link_status='UNAVAILABLE',tombstone_id=?
                WHERE project_id=? AND source_kind='CHAPTER_SUMMARY' AND source_id IN
                  (SELECT id FROM contextflow.chapter_summaries WHERE project_id=? AND chapter_id=?)
                """,
                tombstone,
                project,
                project,
                chapter);
    }

    public UUID insertDraft(
            UUID project, UUID conversation, UUID stage, UUID chapter, long revision, String text) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.chapter_summaries(id,project_id,conversation_id,main_stage_id,chapter_id,version,summary_text,approval_status,source_revision_snapshot)
                SELECT ?,?,?,?,?,coalesce(max(version),0)+1,?,'DRAFT',? FROM contextflow.chapter_summaries WHERE project_id=? AND chapter_id=?
                """,
                id,
                project,
                conversation,
                stage,
                chapter,
                text,
                revision,
                project,
                chapter);
        return id;
    }

    public List<Map<String, Object>> summary(UUID project, UUID chapter, UUID id) {
        return jdbc.queryForList(
                "SELECT summary_text,approval_status,source_revision_snapshot FROM contextflow.chapter_summaries WHERE project_id=? AND chapter_id=? AND id=? FOR UPDATE",
                project,
                chapter,
                id);
    }

    public void approve(
            UUID project, UUID chapter, UUID summary, String status, String text, UUID user) {
        jdbc.update(
                "UPDATE contextflow.chapter_summaries SET approval_status='SUPERSEDED' WHERE project_id=? AND chapter_id=? AND approval_status IN ('USER_APPROVED','USER_EDITED')",
                project,
                chapter);
        jdbc.update(
                "UPDATE contextflow.chapter_summaries SET approval_status=?,summary_text=?,approved_at=now(),approved_by_user_id=? WHERE project_id=? AND id=?",
                status,
                text,
                user,
                project,
                summary);
    }
}
