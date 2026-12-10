package com.contextflow.knowledge.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class TombstoneService {
    private final JdbcTemplate jdbc;

    public UUID markDeleted(UUID project, String kind, UUID source) {
        UUID tombstone = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO contextflow.tombstones(id,project_id,object_type,original_object_id,display_label)
                VALUES (?,?,?,?,?)
                """,
                tombstone,
                project,
                kind,
                source,
                "Deleted " + kind);
        jdbc.update(
                """
                UPDATE contextflow.context_box_items SET link_status='UNAVAILABLE',summary_snippet='',tombstone_id=?,updated_at=now()
                WHERE project_id=? AND target_kind=? AND target_id=?
                """,
                tombstone,
                project,
                kind,
                source);
        if ("TURN".equals(kind)) {
            jdbc.update(
                    "UPDATE contextflow.turn_quote_references SET link_status='UNAVAILABLE',tombstone_id=? WHERE project_id=? AND source_kind IN ('MAIN_TURN','SUB_BRANCH_TURN') AND source_id=?",
                    tombstone,
                    project,
                    source);
            jdbc.update(
                    "UPDATE contextflow.turn_main_references SET link_status='UNAVAILABLE',tombstone_id=? WHERE project_id=? AND target_turn_id=?",
                    tombstone,
                    project,
                    source);
            jdbc.update(
                    "UPDATE contextflow.sot_decision_evidences SET evidence_status='UNAVAILABLE',tombstone_id=? WHERE project_id=? AND evidence_kind IN ('MAIN_TURN','SUB_BRANCH_TURN') AND evidence_source_id=?",
                    tombstone,
                    project,
                    source);
            jdbc.update(
                    "UPDATE contextflow.knowledge_items SET source_tombstone_id=? WHERE project_id=? AND source_turn_id=?",
                    tombstone,
                    project,
                    source);
        } else {
            jdbc.update(
                    "UPDATE contextflow.knowledge_items SET source_tombstone_id=? WHERE project_id=? AND source_branch_id=? AND source_tombstone_id IS NULL",
                    tombstone,
                    project,
                    source);
        }
        return tombstone;
    }
}
