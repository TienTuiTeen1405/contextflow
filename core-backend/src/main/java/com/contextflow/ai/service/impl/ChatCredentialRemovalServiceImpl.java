package com.contextflow.ai.service.impl;

import com.contextflow.ai.repository.ChatCredentialRemovalRepository;
import com.contextflow.ai.service.ActiveStreamCancelRegistry;
import com.contextflow.ai.service.ChatCredentialRemovalService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class ChatCredentialRemovalServiceImpl implements ChatCredentialRemovalService {
    private final ChatCredentialRemovalRepository repository;
    private final ActiveStreamCancelRegistry cancelRegistry;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelAfterRemoval(UUID userId, UUID credentialId, long credentialVersion) {
        repository.invalidateDependentEpochs(userId, credentialId, credentialVersion);
        List<UUID> cancelledIds = repository.cancelOpenRequests(userId);
        if (cancelledIds.isEmpty()) {
            return;
        }
        Runnable abortAction = () -> cancelledIds.forEach(cancelRegistry::cancel);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            abortAction.run();
                        }
                    });
        } else {
            abortAction.run();
        }
    }
}
