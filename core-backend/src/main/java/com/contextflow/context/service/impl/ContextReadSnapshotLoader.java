package com.contextflow.context.service.impl;

import com.contextflow.admin.prompt.repository.PromptTemplateRepository;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.context.dto.ContextCompileRequest;
import com.contextflow.context.repository.ActiveWindowTurnRecord;
import com.contextflow.context.repository.ChapterSummaryRecord;
import com.contextflow.context.repository.ContextSourceRepository;
import com.contextflow.context.repository.CredentialTierSnapshotRecord;
import com.contextflow.context.repository.HistoryTurnRecord;
import com.contextflow.context.repository.ProjectScopeRecord;
import com.contextflow.context.repository.RuleRecord;
import com.contextflow.context.repository.SkillRecord;
import com.contextflow.context.repository.StageScopeRecord;
import com.contextflow.context.repository.UserIntelligenceRecord;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads all database metadata needed by {@link ContextCompilerServiceImpl} inside a short read-only
 * transaction so the JDBC connection is released before calling remote embedding / retrieval I/O.
 */
@Component
@RequiredArgsConstructor
public class ContextReadSnapshotLoader {
    private static final Comparator<RuleRecord> RULE_COMPARATOR =
            Comparator.comparingInt(RuleRecord::getPriority)
                    .thenComparing(
                            RuleRecord::getCreatedAt,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(
                            RuleRecord::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private static final Comparator<SkillRecord> SKILL_COMPARATOR =
            Comparator.comparingInt(SkillRecord::getPriority)
                    .thenComparing(
                            SkillRecord::getCreatedAt,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(
                            SkillRecord::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final ContextSourceRepository contextSourceRepository;
    private final PromptTemplateRepository promptTemplateRepository;

    @Transactional(readOnly = true)
    public ContextReadSnapshot load(UUID userId, ContextCompileRequest request) {
        ProjectScopeRecord project =
                loadOwnedActiveOrArchivedProject(userId, request.getProjectId());
        StageScopeRecord stage =
                contextSourceRepository
                        .findStageScope(
                                project.getId(),
                                request.getConversationId(),
                                request.getMainStageId(),
                                request.getSubBranchId())
                        .orElseThrow(ApiProblem::missing);
        assertStageScopeNotDeleting(stage);

        UserIntelligenceRecord user =
                contextSourceRepository
                        .findUserIntelligence(userId)
                        .orElseThrow(() ->
                                new ApiProblem(ErrorCode.UNAUTHENTICATED, "Account unavailable."));

        boolean personalEnabled = user.isPersonalIntelligenceEnabled();
        boolean projectEnabled = project.isProjectIntelligenceEnabled();

        List<SkillRecord> personalSkills =
                personalEnabled
                        ? contextSourceRepository.findEnabledPersonalSkills(userId).stream()
                                .sorted(SKILL_COMPARATOR)
                                .toList()
                        : List.of();

        List<RuleRecord> enabledProjectRules =
                projectEnabled
                        ? contextSourceRepository.findEnabledProjectRules(project.getId()).stream()
                                .sorted(RULE_COMPARATOR)
                                .toList()
                        : List.of();

        List<SkillRecord> projectSkills =
                projectEnabled
                        ? contextSourceRepository.findEnabledProjectSkills(project.getId()).stream()
                                .sorted(SKILL_COMPARATOR)
                                .toList()
                        : List.of();

        List<ActiveWindowTurnRecord> rawActiveWindow =
                contextSourceRepository.findActiveWindowTurns(
                        project.getId(),
                        stage.getConversationId(),
                        stage.getId(),
                        request.getSubBranchId(),
                        ContextCompilerServiceImpl.ACTIVE_WINDOW_LIMIT);
        List<ActiveWindowTurnRecord> activeWindow =
                capToRecent(rawActiveWindow, ContextCompilerServiceImpl.ACTIVE_WINDOW_LIMIT);

        Set<UUID> activeTurnIdSet = new HashSet<>(activeWindow.size());
        for (ActiveWindowTurnRecord turn : activeWindow) {
            activeTurnIdSet.add(turn.getTurnId());
        }

        List<HistoryTurnRecord> nonActiveHistory =
                contextSourceRepository.findNonActiveHistoryTurns(
                        stage, request.getSubBranchId(), activeTurnIdSet);
        List<ChapterSummaryRecord> approvedAncestorSummaries =
                contextSourceRepository.findApprovedAncestorChapterSummaries(stage);

        int softCapTokens =
                contextSourceRepository
                        .findConfiguredSoftCapTokens()
                        .orElse(ContextCompilerServiceImpl.DEFAULT_SOFT_CAP_TOKENS);
        CredentialTierSnapshotRecord tiers =
                contextSourceRepository.findActiveCredentialTiers(userId);
        String chatTaskType = request.getSubBranchId() == null ? "CHAT_MAIN" : "CHAT_SUB_BRANCH";
        String activePlatformPolicy =
                promptTemplateRepository.findActiveTemplateBody(chatTaskType).orElse(null);

        return ContextReadSnapshot.builder()
                .project(project)
                .stage(stage)
                .user(user)
                .personalSkills(personalSkills)
                .enabledProjectRules(enabledProjectRules)
                .projectSkills(projectSkills)
                .activeWindow(activeWindow)
                .nonActiveHistory(nonActiveHistory)
                .approvedAncestorSummaries(approvedAncestorSummaries)
                .softCapTokens(softCapTokens)
                .credentialTiers(tiers)
                .activePlatformPolicy(activePlatformPolicy)
                .build();
    }

    private ProjectScopeRecord loadOwnedActiveOrArchivedProject(UUID userId, UUID projectId) {
        ProjectScopeRecord project =
                contextSourceRepository
                        .findProjectScope(projectId)
                        .orElseThrow(ApiProblem::missing);
        if (!userId.equals(project.getOwnerUserId()) || "DELETED".equals(project.getStatus())) {
            throw ApiProblem.missing();
        }
        if ("DELETING".equals(project.getStatus())) {
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        }
        return project;
    }

    private static void assertStageScopeNotDeleting(StageScopeRecord stage) {
        if (isDeletingScopeStatus(stage.getConversationStatus())) {
            throw new ApiProblem(ErrorCode.CHAT_SCOPE_LOCKED, "Conversation is being deleted.");
        }
        if (isDeletingScopeStatus(stage.getStageStatus())) {
            throw new ApiProblem(ErrorCode.CHAT_SCOPE_LOCKED, "Main stage is being deleted.");
        }
        if (isDeletingScopeStatus(stage.getSubBranchStatus())) {
            throw new ApiProblem(ErrorCode.CHAT_SCOPE_LOCKED, "Sub-branch is being deleted.");
        }
    }

    private static boolean isDeletingScopeStatus(String status) {
        return "DELETING".equals(status) || "DELETION_PREPARING".equals(status);
    }

    private static List<ActiveWindowTurnRecord> capToRecent(
            List<ActiveWindowTurnRecord> turns, int limit) {
        if (turns.size() <= limit) {
            return turns;
        }
        return turns.subList(turns.size() - limit, turns.size());
    }
}
