package com.contextflow.ai.service;

import com.contextflow.ai.dto.ContentBlockInput;
import com.contextflow.ai.service.ChatPrecheckResult.ResolvedMainRefData;
import com.contextflow.ai.service.ChatPrecheckResult.ResolvedQuoteData;
import com.contextflow.context.dto.ExplicitReferenceInputDto;
import com.contextflow.credential.dto.DeclaredTier;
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
public class QueuedChatInput {
    @Builder.Default private List<ContentBlockInput> userContentBlocks = new ArrayList<>();
    @Builder.Default private List<ResolvedQuoteData> resolvedQuotes = new ArrayList<>();
    @Builder.Default private List<ResolvedMainRefData> resolvedMainReferences = new ArrayList<>();

    @Builder.Default
    private List<ExplicitReferenceInputDto> resolvedExplicitReferences = new ArrayList<>();

    private UUID userCredentialId;
    private long userCredentialVersion;
    private DeclaredTier userTier;
    private UUID platformCredentialId;
    private Long platformCredentialVersion;
    private DeclaredTier platformTier;
    private DeclaredTier effectivePrivacyTierPlanned;
    private boolean mixedTierWarning;

    @Builder.Default private List<String> platformTasksInUnpaidTier = new ArrayList<>();

    private int softCapTokens;
}
