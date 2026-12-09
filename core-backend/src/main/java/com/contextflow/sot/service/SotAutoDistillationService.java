package com.contextflow.sot.service;

import com.contextflow.ai.client.GenerateAiClient;
import com.contextflow.ai.service.ContinuityEpochService;
import com.contextflow.ai.service.TaskModelConfig;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SotAutoDistillationService {
    private static final String DISTILL_TASK_TYPE = "MAIN_STAGE_CONDENSATION";

    private final SotDecisionRepository sotDecisionRepository;
    private final SotDecisionService sotDecisionService;
    private final CredentialDispatchService credentialDispatchService;
    private final ContinuityEpochService continuityEpochService;
    private final GenerateAiClient generateAiClient;
    private final KnowledgeIngestionService knowledgeIngestionService;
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
            @Value("${contextflow.sot.auto-distill-enabled:true}") boolean autoDistillEnabled) {
        this.sotDecisionRepository = sotDecisionRepository;
        this.sotDecisionService = sotDecisionService;
        this.credentialDispatchService = credentialDispatchService;
        this.continuityEpochService = continuityEpochService;
        this.generateAiClient = generateAiClient;
        this.knowledgeIngestionService = knowledgeIngestionService;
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
        executor.submit(() -> {
            var prevAuth = SecurityContextHolder.getContext().getAuthentication();
            try {
                SecurityContextHolder.getContext()
                        .setAuthentication(
                                new UsernamePasswordAuthenticationToken(
                                        (UserIdentity) () -> userId, null, List.of()));
                distillMainTurnNow(
                        projectId,
                        mainStageId,
                        turnId,
                        sequenceNo,
                        sourceRevision,
                        userText,
                        assistantText);
            } catch (RuntimeException ex) {
                log.warn("Auto SoT distillation failed for turn {}", turnId, ex);
            } finally {
                SecurityContextHolder.clearContext();
                if (prevAuth != null) {
                    SecurityContextHolder.getContext().setAuthentication(prevAuth);
                }
            }
        });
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

        String turnText = "User: " + safeTrim(userText) + "\nAssistant: " + safeTrim(assistantText);
        JsonNode wire =
                generateAiClient.generateSotDistillation(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        credOpt.get().getApiKey(),
                        modelConfig.getPrimaryModel(),
                        modelConfig.getApiInterface(),
                        turnText,
                        activeSotSources);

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
                        List.of(new SotEvidenceInput("MAIN_TURN", turnId, "Turn #" + sequenceNo)));
        String idempotencyKey = "auto-sot-" + turnId;

        if ("SUPERSEDE".equals(action) && aliasToId.containsKey(targetRef)) {
            sotDecisionService.supersede(
                    projectId, aliasToId.get(targetRef), idempotencyKey, request);
        } else {
            sotDecisionService.create(projectId, idempotencyKey, request);
        }
    }

    private static String safeTrim(String text) {
        return text == null ? "" : text.trim();
    }
}
