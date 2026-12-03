package com.contextflow.knowledge.service;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.knowledge.chunking.KnowledgeChunker;
import com.contextflow.knowledge.dto.KnowledgeItemType;
import com.contextflow.knowledge.repository.KnowledgeIngestionRepository;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class BranchKnowledgeService {
    private final JdbcTemplate jdbc;
    private final KnowledgeChunker chunker;
    private final KnowledgeIngestionRepository knowledge;

    public void withdrawMainTurns(UUID project, UUID branch, List<UUID> turnIds) {
        List<UUID> items =
                jdbc.queryForList(
                        """
                        UPDATE contextflow.knowledge_items SET is_active=false, soft_deleted_at=now(), updated_at=now(), source_branch_id=?
                        WHERE project_id=? AND source_turn_id=ANY(?) AND item_type='MAIN_TURN' AND is_active RETURNING id
                        """,
                        UUID.class,
                        branch,
                        project,
                        turnIds.toArray(UUID[]::new));
        for (UUID item : items) {
            jdbc.update(
                    """
                    UPDATE contextflow.embedding_outbox SET status='CANCELLED',worker_token=NULL,lease_expires_at=NULL,
                    error_category='SOURCE_INVALIDATED',last_error_code='RETROACTIVE_BRANCH',updated_at=now()
                    WHERE project_id=? AND knowledge_item_id=? AND status <> 'COMPLETED'
                    """,
                    project,
                    item);
            jdbc.update(
                    "UPDATE contextflow.knowledge_chunks SET is_active=false WHERE project_id=? AND knowledge_item_id=?",
                    project,
                    item);
        }
    }

    public UUID saveSelection(
            UUID project,
            UUID conversation,
            UUID stage,
            UUID branch,
            UUID turn,
            String content,
            boolean restore) {
        if (restore) {
            var existing = knowledge.findMainTurnKnowledgeItemId(project, turn);
            if (existing.isPresent()) {
                UUID item = existing.get();
                List<Long> revisions =
                        jdbc.queryForList(
                                """
                                UPDATE contextflow.knowledge_items SET is_active=true,soft_deleted_at=NULL,updated_at=now(),source_revision=source_revision+1
                                WHERE project_id=? AND id=? AND NOT is_active RETURNING source_revision
                                """,
                                Long.class,
                                project,
                                item);
                if (!revisions.isEmpty()) {
                    String original =
                            jdbc.queryForObject(
                                    "SELECT content FROM contextflow.knowledge_items WHERE project_id=? AND id=?",
                                    String.class,
                                    project,
                                    item);
                    index(
                            project,
                            stage,
                            item,
                            KnowledgeItemType.MAIN_TURN,
                            revisions.getFirst(),
                            original);
                }
                return item;
            }
        } else {
            List<UUID> existing =
                    jdbc.queryForList(
                            "SELECT id FROM contextflow.knowledge_items WHERE project_id=? AND source_turn_id=? AND item_type='SUB_BRANCH_SELECTION' AND is_active",
                            UUID.class,
                            project,
                            turn);
            if (!existing.isEmpty()) return existing.getFirst();
        }
        return save(
                project,
                conversation,
                stage,
                branch,
                turn,
                restore ? KnowledgeItemType.MAIN_TURN : KnowledgeItemType.SUB_BRANCH_SELECTION,
                "Turn selection",
                content);
    }

    public UUID save(
            UUID project,
            UUID conversation,
            UUID stage,
            UUID branch,
            UUID turn,
            KnowledgeItemType type,
            String title,
            String content) {
        if (content == null || content.isBlank())
            throw ApiProblem.invalid("Knowledge content is required.");
        UUID item =
                knowledge.insertKnowledgeItem(
                        project, type, conversation, stage, turn, branch, 1, title, content);
        index(project, stage, item, type, 1, content);
        return item;
    }

    /** The caller holds the saved quote row lock; concurrent keys share one active promotion. */
    public UUID promoteSnapshot(
            UUID project,
            UUID quoteRef,
            UUID conversation,
            UUID stage,
            UUID branch,
            UUID sourceTurn,
            UUID tombstone,
            String snapshot) {
        var previous =
                jdbc.queryForList(
                        """
                        SELECT id FROM contextflow.knowledge_items WHERE project_id=?
                        AND promoted_from_quote_ref_id=? AND is_active
                        """,
                        UUID.class,
                        project,
                        quoteRef);
        if (!previous.isEmpty()) return previous.getFirst();
        UUID item =
                save(
                        project,
                        conversation,
                        stage,
                        branch,
                        sourceTurn,
                        KnowledgeItemType.PROMOTED_QUOTE,
                        "Promoted quote",
                        snapshot);
        jdbc.update(
                "UPDATE contextflow.knowledge_items SET promoted_from_quote_ref_id=?,source_tombstone_id=? WHERE project_id=? AND id=?",
                quoteRef,
                tombstone,
                project,
                item);
        return item;
    }

    private void index(
            UUID project,
            UUID stage,
            UUID item,
            KnowledgeItemType type,
            long revision,
            String content) {
        var generation =
                knowledge
                        .findActiveIndexGeneration(project)
                        .orElseThrow(() -> ApiProblem.invalid("No active index generation."));
        for (var draft : chunker.chunk(content)) {
            UUID chunk =
                    knowledge.insertKnowledgeChunk(
                            project, item, generation.getId(), stage, type.name(), revision, draft);
            knowledge.insertOutboxItem(
                    project,
                    item,
                    chunk,
                    generation.getId(),
                    revision,
                    KnowledgeIngestionRepository.sha256Hex(draft.getContent()),
                    draft.getEstimatedTokens());
        }
    }
}
