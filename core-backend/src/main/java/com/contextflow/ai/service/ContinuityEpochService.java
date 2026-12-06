package com.contextflow.ai.service;

import com.contextflow.ai.repository.ContinuityEpochRepository;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.config.AiServiceProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContinuityEpochService {
    public static final String TASK_CHAT_MAIN = "CHAT_MAIN";
    public static final String TASK_CHAT_SUB_BRANCH = "CHAT_SUB_BRANCH";

    private final ContinuityEpochRepository repository;
    private final AiServiceProperties aiServiceProperties;

    @Transactional(readOnly = true)
    public TaskModelConfig resolveChatModelConfig(String taskType) {
        TaskModelConfig config =
                repository
                        .findTaskModel(taskType)
                        .orElseThrow(() ->
                                new ApiProblem(
                                        ErrorCode.PROVIDER_UNAVAILABLE,
                                        "Chat model configuration is unavailable."));
        if (!config.isEnabled()) {
            throw new ApiProblem(
                    ErrorCode.PROVIDER_UNAVAILABLE, "Chat model task is currently disabled.");
        }
        String provider = aiServiceProperties.resolveProviderName();
        config.setProvider(provider);
        String seed =
                provider + "|" + config.getApiInterface() + "|" + config.getPrimaryModel() + "|v1";
        config.setCompatibilityKey(sha256(seed));
        return config;
    }

    @Transactional
    public ContinuityEpochRecord ensureActiveEpoch(
            UUID projectId, UUID conversationId, UUID mainStageId, UUID subBranchId) {
        String taskType = subBranchId == null ? TASK_CHAT_MAIN : TASK_CHAT_SUB_BRANCH;
        TaskModelConfig config = resolveChatModelConfig(taskType);

        Optional<ContinuityEpochRecord> active =
                repository.findActiveForUpdate(mainStageId, subBranchId);
        if (active.isPresent()) {
            ContinuityEpochRecord current = active.get();
            if (Arrays.equals(current.getCompatibilityKey(), config.getCompatibilityKey())) {
                return current;
            }
            repository.invalidateEpoch(current.getId(), "COMPATIBILITY_MISMATCH");
        }
        long nextEpochNo = repository.findNextEpochNo(mainStageId, subBranchId);
        return repository.insertActiveEpoch(
                projectId, conversationId, mainStageId, subBranchId, nextEpochNo, config);
    }

    @Transactional
    public ContinuityEpochRecord replaceEpoch(
            UUID projectId, UUID conversationId, UUID stageId, UUID branchId, String reason) {
        repository
                .findActiveForUpdate(stageId, branchId)
                .ifPresent(old -> repository.invalidateEpoch(old.getId(), reason));
        return ensureActiveEpoch(projectId, conversationId, stageId, branchId);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }
}
