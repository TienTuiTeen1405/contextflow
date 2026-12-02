package com.contextflow.credential.service;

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
public class PlannedChatPrivacy {
    private UUID userCredentialId;
    private long userCredentialVersion;
    private DeclaredTier userTier;
    private UUID platformCredentialId;
    private Long platformCredentialVersion;
    private DeclaredTier platformTier;
    private DeclaredTier effectivePrivacyTierPlanned;
    private boolean mixedTierWarning;

    @Builder.Default private List<String> platformTasksInUnpaidTier = new ArrayList<>();
}
