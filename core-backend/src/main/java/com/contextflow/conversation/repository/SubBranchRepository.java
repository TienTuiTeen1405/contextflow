package com.contextflow.conversation.repository;

import com.contextflow.conversation.entity.SubBranch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubBranchRepository extends JpaRepository<SubBranch, UUID> {
    interface AnchorCount {
        UUID getAnchor();

        long getTotal();
    }

    @org.springframework.data.jpa.repository.Query(
            """
            SELECT b.anchorTurnId AS anchor, COUNT(b) AS total FROM SubBranch b
            WHERE b.projectId = :projectId AND b.conversationId = :conversationId
              AND b.anchorTurnId IN :turnIds AND b.status <> com.contextflow.conversation.dto.ConversationStatus.DELETING
            GROUP BY b.anchorTurnId
            """)
    List<AnchorCount> countByAnchor(UUID projectId, UUID conversationId, List<UUID> turnIds);

    Optional<SubBranch> findByProjectIdAndConversationIdAndId(
            UUID projectId, UUID conversationId, UUID id);

    List<SubBranch> findByProjectIdAndConversationIdOrderByCreatedAtAscIdAsc(
            UUID projectId, UUID conversationId);
}
