package com.contextflow.export.dto;

import com.contextflow.conversation.dto.ContentBlockResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Committed Turn: user content and final assistant text only. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TurnExport {
    private UUID id;
    private UUID chapterId;
    private long sequenceNo;
    private List<ContentBlockResponse> userContentBlocks;
    private List<QuoteExport> quotes;
    private List<MainReferenceExport> mainReferences;
    private String assistantText;
    private Instant createdAt;
}
