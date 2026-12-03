package com.contextflow.conversation.repository;

import com.contextflow.conversation.entity.Chapter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChapterRepository extends JpaRepository<Chapter, UUID> {
    Optional<Chapter> findByProjectIdAndMainStageIdAndId(UUID projectId, UUID mainStageId, UUID id);

    @Query(
            """
            SELECT c FROM Chapter c, MainStage s WHERE s.id=c.mainStageId AND c.projectId=:projectId
              AND c.conversationId=:conversationId AND s.status IN (com.contextflow.conversation.dto.MainStageStatus.ACTIVE,
              com.contextflow.conversation.dto.MainStageStatus.LOCKED_READONLY)
            ORDER BY s.stageOrder,c.displayOrder,c.id
            """)
    List<Chapter> forOutline(UUID projectId, UUID conversationId);

    List<Chapter> findByProjectIdAndMainStageIdOrderByStartSequenceNoAscIdAsc(
            UUID projectId, UUID mainStageId);
}
