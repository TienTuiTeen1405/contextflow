package com.contextflow.ai.repository;

import com.contextflow.ai.dto.ContentBlockInput;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommitOutcome {
    private UUID turnId;
    private long sequenceNo;
    private long sourceRevision;
    private List<ContentBlockInput> rewrittenBlocks;
    private Map<String, UUID> quoteIdByClientRef;
    private AiRequestEventRecord completedEvent;
}
