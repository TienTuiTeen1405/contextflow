package com.contextflow.conversation.dto;

import java.time.Instant;
import java.util.UUID;
import lombok.Data;

@Data
public class SubBranchView {
    private UUID id;
    private UUID mainStageId;
    private UUID anchorTurnId;
    private String title;
    private ConversationStatus status;
    private Instant createdAt;
}
