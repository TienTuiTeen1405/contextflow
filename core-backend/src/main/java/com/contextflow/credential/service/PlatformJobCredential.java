package com.contextflow.credential.service;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.dto.DisclosureScope;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.repository.AiCredentialRepository;
import com.contextflow.credential.repository.PrivacyDisclosureAcknowledgementRepository;
import com.contextflow.credential.service.impl.CredentialDispatchServiceImpl;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlatformJobCredential {
    private final AiCredentialRepository credentials;
    private final PrivacyDisclosureAcknowledgementRepository receipts;
    private final CredentialDispatchService dispatch;

    @Transactional(readOnly = true)
    public AiCredential preflight(UUID user) {
        AiCredential platform =
                credentials
                        .findActivePlatformCredential()
                        .orElseThrow(PlatformJobCredential::unavailable);
        if (platform.getDeclaredTier().requiresDisclosure()
                && receipts.findReceipt(
                                user,
                                platform.getId(),
                                platform.getCredentialVersion(),
                                CredentialDispatchServiceImpl.DISCLOSURE_VERSION,
                                DisclosureScope.WORKSPACE_OPERATION)
                        .filter(r -> r.getEffectiveTier() == platform.getDeclaredTier())
                        .isEmpty()) {
            var details =
                    JsonNodeFactory.instance
                            .objectNode()
                            .put("credentialId", platform.getId().toString())
                            .put("credentialVersion", platform.getCredentialVersion())
                            .put("scope", "WORKSPACE_OPERATION")
                            .put("ownerScope", "PLATFORM")
                            .put("effectiveTier", platform.getDeclaredTier().name())
                            .put(
                                    "disclosureVersion",
                                    CredentialDispatchServiceImpl.DISCLOSURE_VERSION);
            throw new ApiProblem(
                    ErrorCode.DISCLOSURE_REQUIRED,
                    "Acknowledge the Platform Credential disclosure before generating.",
                    details);
        }
        return platform;
    }

    @Transactional(readOnly = true)
    public DecryptedCredentialSnapshot resolve(UUID user, UUID expectedId, long version) {
        var platform = preflight(user);
        if (!platform.getId().equals(expectedId) || platform.getCredentialVersion() != version)
            throw unavailable();
        return dispatch.resolveActivePlatformCredentialForDispatch()
                .filter(s ->
                        expectedId.equals(s.getCredentialId())
                                && s.getCredentialVersion() == version)
                .orElseThrow(PlatformJobCredential::unavailable);
    }

    private static ApiProblem unavailable() {
        return new ApiProblem(
                ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE,
                "An active platform generation credential is required.");
    }
}
