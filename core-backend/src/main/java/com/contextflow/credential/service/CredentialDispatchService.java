package com.contextflow.credential.service;

import java.util.Optional;
import java.util.UUID;

public interface CredentialDispatchService {
    PlannedChatPrivacy planAndValidateChatPrivacy(UUID userId);

    DecryptedCredentialSnapshot decryptUserCredentialForDispatch(
            UUID userId, UUID credentialId, long credentialVersion);

    boolean isUserCredentialCommittable(UUID userId, UUID credentialId, long credentialVersion);

    Optional<DecryptedCredentialSnapshot> resolveActivePlatformCredentialForDispatch();
}
