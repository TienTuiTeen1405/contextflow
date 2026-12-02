package com.contextflow.ai.service.impl;

import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.ai.service.ContinuityEpochService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContinuityEpochBootstrapImpl implements ContinuityEpochBootstrap {
    private final ContinuityEpochService continuityEpochService;

    @Override
    @Transactional
    public UUID initializeForMainStage(UUID projectId, UUID conversationId, UUID mainStageId) {
        return continuityEpochService
                .ensureActiveEpoch(projectId, conversationId, mainStageId, null)
                .getId();
    }
}
