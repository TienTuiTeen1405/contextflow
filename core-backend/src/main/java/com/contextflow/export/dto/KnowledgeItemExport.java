package com.contextflow.export.dto;

import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One live Project Knowledge Base item. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeItemExport {
    private UUID id;
    private String itemType;
    private String status;
    private String title;
    private String content;
    private UUID sourceConversationId;
    private UUID sourceStageId;
    private UUID sourceTurnId;
    private UUID sourceBranchId;
    private UUID promotedFromQuoteRefId;
    private long sourceRevision;
    private String sourceLinkStatus;
    private TombstoneExport sourceTombstone;
    private Instant createdAt;
    private Instant updatedAt;
}
