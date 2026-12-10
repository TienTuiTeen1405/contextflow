package com.contextflow.conversation.entity;

import com.contextflow.conversation.dto.ConversationStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.*;

@Entity
@Table(name = "sub_branches", schema = "contextflow")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class SubBranch {
    @Id private UUID id;
    private UUID projectId;
    private UUID conversationId;
    private UUID mainStageId;
    private UUID anchorTurnId;
    private String title;

    @Enumerated(EnumType.STRING)
    private ConversationStatus status;

    private Instant createdAt;
}
