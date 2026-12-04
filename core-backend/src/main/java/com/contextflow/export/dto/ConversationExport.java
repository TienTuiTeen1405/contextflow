package com.contextflow.export.dto;

import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Conversation header. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationExport {
    private UUID id;
    private String title;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}
