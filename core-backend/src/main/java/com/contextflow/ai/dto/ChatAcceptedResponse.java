package com.contextflow.ai.dto;

import com.contextflow.credential.dto.DeclaredTier;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatAcceptedResponse {
    private UUID requestId;
    private UUID correlationId;
    private String status;
    private DeclaredTier effectivePrivacyTierPlanned;
    private String eventsUrl;
    private String statusUrl;
    private String cancelUrl;
    private Instant createdAt;
}
