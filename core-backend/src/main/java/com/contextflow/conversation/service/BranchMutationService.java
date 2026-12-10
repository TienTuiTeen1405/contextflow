package com.contextflow.conversation.service;

import com.contextflow.conversation.dto.*;
import java.util.UUID;

public interface BranchMutationService {
    RetroactivePreview preview(
            UUID project, UUID conversation, UUID stage, RetroactiveBranchRequest request);

    SubBranchView split(
            UUID project,
            UUID conversation,
            UUID stage,
            RetroactiveBranchRequest request,
            String key);

    MutationResult delete(UUID project, UUID conversation, UUID branch, UUID turn, String key);

    MutationResult merge(
            UUID project, UUID conversation, UUID branch, TurnSelectionRequest request);
}
