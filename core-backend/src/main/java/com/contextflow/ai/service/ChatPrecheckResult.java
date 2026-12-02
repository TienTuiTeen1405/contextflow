package com.contextflow.ai.service;

import com.contextflow.context.dto.ExplicitReferenceInputDto;
import com.contextflow.conversation.dto.QuoteSourceKind;
import com.contextflow.conversation.dto.ReferenceGranularity;
import com.contextflow.credential.service.PlannedChatPrivacy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatPrecheckResult {
    private PlannedChatPrivacy privacy;
    private ContinuityEpochRecord epoch;
    private int softCapTokens;

    @Builder.Default
    private List<ExplicitReferenceInputDto> resolvedExplicitReferences = new ArrayList<>();

    @Builder.Default private List<ResolvedQuoteData> resolvedQuotes = new ArrayList<>();

    @Builder.Default private List<ResolvedMainRefData> resolvedMainReferences = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResolvedQuoteData {
        private String quoteRefId;
        private QuoteSourceKind sourceKind;
        private UUID sourceId;
        private String sourceRevision;
        private long charStart;
        private long charEnd;
        private String prefixAnchor;
        private String suffixAnchor;
        private String contentHashSha256Hex;
        private String snapshotText;
        private boolean excludeFromAutoKb;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResolvedMainRefData {
        private ReferenceGranularity granularity;
        private UUID targetStageId;
        private UUID targetChapterId;
        private UUID targetTurnId;
        private String displayLabel;
    }
}
