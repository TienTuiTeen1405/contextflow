package com.contextflow.sot.service;

import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.service.ContinuityEpochService;
import com.contextflow.ai.service.TaskModelConfig;
import com.contextflow.conversation.repository.MainStageRepository;
import com.contextflow.conversation.repository.SubBranchRepository;
import com.contextflow.credential.service.CredentialDispatchService;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.contextflow.identity.UserIdentity;
import com.contextflow.knowledge.service.KnowledgeIngestionService;
import com.contextflow.sot.dto.SotDecisionCreateRequest;
import com.contextflow.sot.dto.SotEvidenceInput;
import com.contextflow.sot.entity.SotDecision;
import com.contextflow.sot.repository.SotDecisionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Slf4j
public class SotAutoDistillationService {
    private static final String DISTILL_TASK_TYPE = "MAIN_STAGE_CONDENSATION";
    private static final Pattern DEFAULT_MAIN_TITLE_RE =
            Pattern.compile("^main\\s+\\d+$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEFAULT_SUB_BRANCH_TITLE_RE =
            Pattern.compile(
                    "^(nhánh\\s+phụ|nhanh\\s+phu|nhánh|nhanh|sub[- ]?branch|branch)(\\s+(mới|moi|\\d+))?$",
                    Pattern.CASE_INSENSITIVE);

    private final SotDecisionRepository sotDecisionRepository;
    private final SotDecisionService sotDecisionService;
    private final CredentialDispatchService credentialDispatchService;
    private final ContinuityEpochService continuityEpochService;
    private final GenerateAiClient generateAiClient;
    private final KnowledgeIngestionService knowledgeIngestionService;
    private final MainStageRepository mainStageRepository;
    private final SubBranchRepository subBranchRepository;
    private final boolean autoDistillEnabled;
    private final ExecutorService executor =
            Executors.newSingleThreadExecutor(runnable -> {
                Thread t = new Thread(runnable, "sot-auto-distill");
                t.setDaemon(true);
                return t;
            });

    public SotAutoDistillationService(
            SotDecisionRepository sotDecisionRepository,
            SotDecisionService sotDecisionService,
            CredentialDispatchService credentialDispatchService,
            ContinuityEpochService continuityEpochService,
            GenerateAiClient generateAiClient,
            KnowledgeIngestionService knowledgeIngestionService,
            MainStageRepository mainStageRepository,
            SubBranchRepository subBranchRepository,
            @Value("${contextflow.sot.auto-distill-enabled:true}") boolean autoDistillEnabled) {
        this.sotDecisionRepository = sotDecisionRepository;
        this.sotDecisionService = sotDecisionService;
        this.credentialDispatchService = credentialDispatchService;
        this.continuityEpochService = continuityEpochService;
        this.generateAiClient = generateAiClient;
        this.knowledgeIngestionService = knowledgeIngestionService;
        this.mainStageRepository = mainStageRepository;
        this.subBranchRepository = subBranchRepository;
        this.autoDistillEnabled = autoDistillEnabled;
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    public void distillMainTurnAsync(
            UUID userId,
            UUID projectId,
            UUID mainStageId,
            UUID turnId,
            long sequenceNo,
            long sourceRevision,
            String userText,
            String assistantText) {
        if (!autoDistillEnabled) {
            return;
        }
        executor.submit(() ->
                runWithUserAuth(
                        userId,
                        "Auto SoT distillation failed for turn " + turnId,
                        () ->
                                distillMainTurnNow(
                                        projectId,
                                        mainStageId,
                                        turnId,
                                        sequenceNo,
                                        sourceRevision,
                                        userText,
                                        assistantText)));
    }

    public void distillConfirmedKnowledgeAsync(
            UUID userId,
            UUID projectId,
            UUID knowledgeItemId,
            String evidenceLabel,
            String content) {
        if (!autoDistillEnabled
                || knowledgeItemId == null
                || content == null
                || content.isBlank()) {
            return;
        }
        Runnable dispatch =
                () ->
                        executor.submit(() ->
                                runWithUserAuth(
                                        userId,
                                        "Auto SoT distillation failed for KB item "
                                                + knowledgeItemId,
                                        () ->
                                                distillConfirmedKnowledgeNow(
                                                        projectId,
                                                        knowledgeItemId,
                                                        evidenceLabel,
                                                        content)));
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            dispatch.run();
                        }
                    });
        } else {
            dispatch.run();
        }
    }

    public void autoTitleSubBranchAsync(
            UUID userId,
            UUID projectId,
            UUID conversationId,
            UUID subBranchId,
            long sequenceNo,
            String userText,
            String assistantText) {
        if (!autoDistillEnabled || sequenceNo > 2) {
            return;
        }
        executor.submit(() ->
                runWithUserAuth(
                        userId,
                        "Auto sub-branch titling failed for branch " + subBranchId,
                        () ->
                                autoTitleSubBranchNow(
                                        projectId,
                                        conversationId,
                                        subBranchId,
                                        sequenceNo,
                                        userText,
                                        assistantText)));
    }

    private void runWithUserAuth(UUID userId, String errorMessage, Runnable task) {
        var prevAuth = SecurityContextHolder.getContext().getAuthentication();
        try {
            SecurityContextHolder.getContext()
                    .setAuthentication(
                            new UsernamePasswordAuthenticationToken(
                                    (UserIdentity) () -> userId, null, List.of()));
            task.run();
        } catch (RuntimeException ex) {
            log.warn(errorMessage, ex);
        } finally {
            SecurityContextHolder.clearContext();
            if (prevAuth != null) {
                SecurityContextHolder.getContext().setAuthentication(prevAuth);
            }
        }
    }

    void distillMainTurnNow(
            UUID projectId,
            UUID mainStageId,
            UUID turnId,
            long sequenceNo,
            long sourceRevision,
            String userText,
            String assistantText) {
        Optional<DecryptedCredentialSnapshot> credOpt =
                credentialDispatchService.resolveActivePlatformCredentialForDispatch();
        if (credOpt.isEmpty()) {
            log.debug("Skipping auto SoT distillation for turn {}: no active platform key", turnId);
            return;
        }
        TaskModelConfig modelConfig;
        try {
            modelConfig = continuityEpochService.resolveChatModelConfig(DISTILL_TASK_TYPE);
        } catch (RuntimeException ex) {
            log.debug("Skipping auto SoT distillation for turn {}: {}", turnId, ex.getMessage());
            return;
        }

        ActiveSotContext sotContext = loadActiveSotContext(projectId);

        String turnText = "User: " + safeTrim(userText) + "\nAssistant: " + safeTrim(assistantText);
        JsonNode wire =
                generateAiClient.generateSotDistillation(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        credOpt.get().getApiKey(),
                        modelConfig.getPrimaryModel(),
                        modelConfig.getApiInterface(),
                        turnText,
                        sotContext.sources());

        JsonNode parsed = wire.path("parsed_json");
        if (!parsed.isObject()) {
            return;
        }

        String kbTitle = parsed.path("kb_title").asText("").trim();
        String kbSummary = parsed.path("kb_summary").asText("").trim();
        if (!kbTitle.isBlank() && !kbSummary.isBlank()) {
            try {
                knowledgeIngestionService.reingestDistilledMainTurn(
                        projectId, mainStageId, turnId, sourceRevision, kbTitle, kbSummary);
            } catch (RuntimeException ex) {
                log.warn("Auto KB distillation failed for turn {}", turnId, ex);
            }
        }

        String suggestedTitle = sanitizeSuggestedTitle(parsed.path("suggested_title").asText(""));
        if (suggestedTitle.isBlank()) {
            suggestedTitle = sanitizeSuggestedTitle(kbTitle);
        }
        if (!suggestedTitle.isBlank()) {
            maybeAutoRenameMainStage(projectId, mainStageId, suggestedTitle);
        }

        applyDistilledSotDecision(
                projectId,
                "auto-sot-" + turnId,
                new SotEvidenceInput("MAIN_TURN", turnId, "Turn #" + sequenceNo),
                parsed,
                sotContext.aliasToId());
    }

    void distillConfirmedKnowledgeNow(
            UUID projectId, UUID knowledgeItemId, String evidenceLabel, String content) {
        if (!autoDistillEnabled || knowledgeItemId == null || safeTrim(content).isBlank()) {
            return;
        }
        Optional<DecryptedCredentialSnapshot> credOpt =
                credentialDispatchService.resolveActivePlatformCredentialForDispatch();
        if (credOpt.isEmpty()) {
            log.debug(
                    "Skipping auto SoT distillation for KB item {}: no active platform key",
                    knowledgeItemId);
            return;
        }
        TaskModelConfig modelConfig;
        try {
            modelConfig = continuityEpochService.resolveChatModelConfig(DISTILL_TASK_TYPE);
        } catch (RuntimeException ex) {
            log.debug(
                    "Skipping auto SoT distillation for KB item {}: {}",
                    knowledgeItemId,
                    ex.getMessage());
            return;
        }

        ActiveSotContext sotContext = loadActiveSotContext(projectId);
        String noteText =
                "Confirmed Knowledge Note (user-approved decision update):\n" + safeTrim(content);
        JsonNode wire =
                generateAiClient.generateSotDistillation(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        credOpt.get().getApiKey(),
                        modelConfig.getPrimaryModel(),
                        modelConfig.getApiInterface(),
                        noteText,
                        sotContext.sources());
        JsonNode parsed = wire.path("parsed_json");
        if (!parsed.isObject()) {
            return;
        }

        String label =
                evidenceLabel == null || evidenceLabel.isBlank()
                        ? "Condensed Context Note"
                        : evidenceLabel;
        applyDistilledSotDecision(
                projectId,
                "auto-sot-kb-" + knowledgeItemId,
                new SotEvidenceInput("KB_ITEM", knowledgeItemId, label),
                parsed,
                sotContext.aliasToId());
    }

    private ActiveSotContext loadActiveSotContext(UUID projectId) {
        List<SotDecision> activeDecisions =
                sotDecisionRepository.findByProjectIdAndStatusOrderByConfirmedAtDesc(
                        projectId, "ACTIVE");
        Map<String, UUID> aliasToId = new LinkedHashMap<>();
        List<Map<String, Object>> activeSotSources = new ArrayList<>(activeDecisions.size());
        for (int i = 0; i < activeDecisions.size(); i++) {
            SotDecision d = activeDecisions.get(i);
            String alias = "sot_" + (i + 1);
            aliasToId.put(alias, d.getId());
            activeSotSources.add(
                    Map.of(
                            "source_ref",
                            alias,
                            "source_type",
                            "SOT_DECISION",
                            "authority",
                            "SOURCE_OF_TRUTH",
                            "source_revision",
                            String.valueOf(d.getSourceRevision()),
                            "source_link_status",
                            "AVAILABLE",
                            "content",
                            d.getTitle()
                                    + " ["
                                    + d.getScopeDescription()
                                    + "]: "
                                    + d.getDecisionContent()));
        }
        return new ActiveSotContext(aliasToId, activeSotSources);
    }

    private void applyDistilledSotDecision(
            UUID projectId,
            String idempotencyKey,
            SotEvidenceInput evidence,
            JsonNode parsed,
            Map<String, UUID> aliasToId) {
        if (!parsed.path("has_decision").asBoolean(false)) {
            return;
        }

        String action = parsed.path("action").asText("NONE").trim().toUpperCase(Locale.ROOT);
        String title = parsed.path("title").asText("").trim();
        String scopeDescription = parsed.path("scope_description").asText("").trim();
        if (scopeDescription.isBlank()) {
            scopeDescription = "Toàn dự án";
        }
        String decisionContent = parsed.path("decision_content").asText("").trim();
        String rationale = parsed.path("rationale").asText("").trim();
        if (rationale.isBlank()) {
            rationale = "Hệ thống tự động cô đọng từ quyết định trong hội thoại.";
        }
        String targetRef = parsed.path("target_decision_ref").asText("").trim();

        if ((!"CREATE".equals(action) && !"SUPERSEDE".equals(action))
                || title.isBlank()
                || decisionContent.isBlank()) {
            return;
        }

        SotDecisionCreateRequest request =
                new SotDecisionCreateRequest(
                        Boolean.TRUE,
                        title,
                        scopeDescription,
                        decisionContent,
                        rationale,
                        List.of(evidence));

        if ("SUPERSEDE".equals(action) && aliasToId.containsKey(targetRef)) {
            sotDecisionService.supersede(
                    projectId, aliasToId.get(targetRef), idempotencyKey, request);
        } else {
            sotDecisionService.create(projectId, idempotencyKey, request);
        }
    }

    private record ActiveSotContext(
            Map<String, UUID> aliasToId, List<Map<String, Object>> sources) {}

    void autoTitleSubBranchNow(
            UUID projectId,
            UUID conversationId,
            UUID subBranchId,
            long sequenceNo,
            String userText,
            String assistantText) {
        if (!autoDistillEnabled || sequenceNo > 2) {
            return;
        }
        var branchOpt =
                subBranchRepository.findByProjectIdAndConversationIdAndId(
                        projectId, conversationId, subBranchId);
        if (branchOpt.isEmpty() || !isDefaultSubBranchTitle(branchOpt.get().getTitle())) {
            return;
        }
        Optional<DecryptedCredentialSnapshot> credOpt =
                credentialDispatchService.resolveActivePlatformCredentialForDispatch();
        if (credOpt.isEmpty()) {
            log.debug(
                    "Skipping auto sub-branch titling for {}: no active platform key", subBranchId);
            return;
        }
        TaskModelConfig modelConfig;
        try {
            modelConfig = continuityEpochService.resolveChatModelConfig(DISTILL_TASK_TYPE);
        } catch (RuntimeException ex) {
            log.debug("Skipping auto sub-branch titling for {}: {}", subBranchId, ex.getMessage());
            return;
        }
        String turnText = "User: " + safeTrim(userText) + "\nAssistant: " + safeTrim(assistantText);
        JsonNode wire =
                generateAiClient.generateTitleSuggestion(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        credOpt.get().getApiKey(),
                        modelConfig.getPrimaryModel(),
                        modelConfig.getApiInterface(),
                        turnText);
        String suggestedTitle =
                sanitizeSuggestedTitle(wire.path("parsed_json").path("suggested_title").asText(""));
        if (suggestedTitle.isBlank()) {
            return;
        }
        var branch = branchOpt.get();
        if (isDefaultSubBranchTitle(branch.getTitle())) {
            branch.setTitle(suggestedTitle);
            subBranchRepository.save(branch);
        }
    }

    private void maybeAutoRenameMainStage(UUID projectId, UUID mainStageId, String suggestedTitle) {
        try {
            mainStageRepository
                    .findByIdAndProjectId(mainStageId, projectId)
                    .filter(stage -> isDefaultMainStageTitle(stage.getTitle()))
                    .ifPresent(stage -> {
                        stage.setTitle(suggestedTitle);
                        mainStageRepository.save(stage);
                    });
        } catch (RuntimeException ex) {
            log.warn("Auto Main Stage titling failed for stage {}", mainStageId, ex);
        }
    }

    static boolean isDefaultMainStageTitle(String title) {
        return title == null
                || title.isBlank()
                || DEFAULT_MAIN_TITLE_RE.matcher(title.trim()).matches();
    }

    static boolean isDefaultSubBranchTitle(String title) {
        return title == null
                || title.isBlank()
                || DEFAULT_SUB_BRANCH_TITLE_RE.matcher(title.trim()).matches();
    }

    static String sanitizeSuggestedTitle(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned =
                raw.replaceAll("[\\r\\n]+", " ")
                        .replaceAll("\\s+", " ")
                        .trim()
                        .replaceAll("^[\"'`“”]+|[\"'`“”]+$", "")
                        .trim();
        if (cleaned.isBlank()
                || isDefaultMainStageTitle(cleaned)
                || isDefaultSubBranchTitle(cleaned)) {
            return "";
        }
        return cleaned.length() > 60 ? cleaned.substring(0, 60).trim() : cleaned;
    }

    private static String safeTrim(String text) {
        return text == null ? "" : text.trim();
    }
}
