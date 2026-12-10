package com.contextflow.context.service.impl;

import com.contextflow.context.repository.ActiveWindowTurnRecord;
import com.contextflow.context.repository.ChapterSummaryRecord;
import com.contextflow.context.repository.CredentialTierSnapshotRecord;
import com.contextflow.context.repository.HistoryTurnRecord;
import com.contextflow.context.repository.ProjectScopeRecord;
import com.contextflow.context.repository.RuleRecord;
import com.contextflow.context.repository.SkillRecord;
import com.contextflow.context.repository.StageScopeRecord;
import com.contextflow.context.repository.UserIntelligenceRecord;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

/**
 * Immutable read-only DB snapshot loaded before any network or retrieval I/O in Context Compiler.
 */
@Getter
@Builder
class ContextReadSnapshot {
    private final ProjectScopeRecord project;
    private final StageScopeRecord stage;
    private final UserIntelligenceRecord user;
    private final List<SkillRecord> personalSkills;
    private final List<RuleRecord> enabledProjectRules;
    private final List<SkillRecord> projectSkills;
    private final List<ActiveWindowTurnRecord> activeWindow;
    private final List<HistoryTurnRecord> nonActiveHistory;
    private final List<ChapterSummaryRecord> approvedAncestorSummaries;
    private final int softCapTokens;
    private final CredentialTierSnapshotRecord credentialTiers;
    private final String activePlatformPolicy;
}
