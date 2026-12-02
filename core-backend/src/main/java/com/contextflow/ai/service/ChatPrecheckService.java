package com.contextflow.ai.service;

import com.contextflow.ai.dto.ChatCreateRequest;
import com.contextflow.ai.dto.ContentBlockInput;
import com.contextflow.ai.dto.MainReferenceInputDto;
import com.contextflow.ai.dto.QuoteInputDto;
import com.contextflow.ai.repository.ChatPrecheckRepository;
import com.contextflow.ai.repository.ChatPrecheckRepository.MainRefSourceData;
import com.contextflow.ai.repository.ChatPrecheckRepository.QuoteSourceData;
import com.contextflow.ai.service.ChatPrecheckResult.ResolvedMainRefData;
import com.contextflow.ai.service.ChatPrecheckResult.ResolvedQuoteData;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.common.idempotency.OperationReceiptService;
import com.contextflow.context.budget.ContextBudgetManager;
import com.contextflow.context.budget.LocalTokenEstimator;
import com.contextflow.context.dto.ContentBlockDto;
import com.contextflow.context.dto.ExplicitReferenceInputDto;
import com.contextflow.context.repository.ActiveWindowTurnRecord;
import com.contextflow.context.repository.ContextSourceRepository;
import com.contextflow.context.repository.ProjectScopeRecord;
import com.contextflow.context.repository.StageScopeRecord;
import com.contextflow.credential.service.CredentialDispatchService;
import com.contextflow.credential.service.PlannedChatPrivacy;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChatPrecheckService {
    private static final double DEFAULT_EXPLICIT_REF_CAP_RATIO = 0.30d;
    private static final int ACTIVE_WINDOW_LIMIT = 8;
    private static final DateTimeFormatter PERIOD_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneOffset.UTC);

    private final ContextSourceRepository contextSourceRepository;
    private final ChatPrecheckRepository precheckRepository;
    private final CredentialDispatchService credentialDispatchService;
    private final ContinuityEpochService continuityEpochService;
    private final LocalTokenEstimator tokenEstimator;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional
    public ChatPrecheckResult validateAndResolve(UUID userId, ChatCreateRequest request) {
        boolean hasContent =
                request.getUserContentBlocks().stream()
                        .anyMatch(b ->
                                "QUOTE_REF".equals(b.getType())
                                        || (b.getText() != null && !b.getText().isBlank()));
        if (!hasContent) {
            throw ApiProblem.invalid("User message content cannot be blank.");
        }
        StageScopeRecord stage = requireWritableScope(userId, request);
        checkQuotaLimits(userId, request.getProjectId());

        PlannedChatPrivacy privacy = credentialDispatchService.planAndValidateChatPrivacy(userId);
        int softCap =
                contextSourceRepository
                        .findConfiguredSoftCapTokens()
                        .orElse(ContextBudgetManager.DEFAULT_SOFT_CAP_TOKENS);

        List<ResolvedQuoteData> resolvedQuotes = new ArrayList<>();
        List<ResolvedMainRefData> resolvedMains = new ArrayList<>();
        List<ExplicitReferenceInputDto> explicitRefs =
                validateExplicitReferences(request, softCap, resolvedQuotes, resolvedMains);

        checkNativeContinuityLimit(
                request.getProjectId(),
                stage.getConversationId(),
                request.getMainStageId(),
                request.getSubBranchId(),
                request.getUserContentBlocks(),
                softCap);

        ContinuityEpochRecord epoch =
                continuityEpochService.ensureActiveEpoch(
                        request.getProjectId(),
                        stage.getConversationId(),
                        request.getMainStageId(),
                        request.getSubBranchId());

        return ChatPrecheckResult.builder()
                .privacy(privacy)
                .epoch(epoch)
                .softCapTokens(softCap)
                .resolvedExplicitReferences(explicitRefs)
                .resolvedQuotes(resolvedQuotes)
                .resolvedMainReferences(resolvedMains)
                .build();
    }

    private StageScopeRecord requireWritableScope(UUID userId, ChatCreateRequest request) {
        ProjectScopeRecord project =
                contextSourceRepository
                        .findProjectScope(request.getProjectId())
                        .filter(p ->
                                userId.equals(p.getOwnerUserId())
                                        && !"DELETED".equals(p.getStatus()))
                        .orElseThrow(ApiProblem::missing);
        if ("DELETING".equals(project.getStatus())) {
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        }
        if (!"ACTIVE".equals(project.getStatus())) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED, "Project is read-only and cannot accept chat.");
        }

        StageScopeRecord stage =
                contextSourceRepository
                        .findStageScope(
                                request.getProjectId(),
                                request.getConversationId(),
                                request.getMainStageId(),
                                request.getSubBranchId())
                        .orElseThrow(ApiProblem::missing);

        if (!"ACTIVE".equals(stage.getConversationStatus())
                || !"ACTIVE".equals(stage.getStageStatus())
                || (request.getSubBranchId() != null
                        && !"ACTIVE".equals(stage.getSubBranchStatus()))) {
            throw new ApiProblem(
                    ErrorCode.CHAT_SCOPE_LOCKED,
                    "Conversation, main stage, or sub-branch is locked or deleting.");
        }
        return stage;
    }

    private void checkQuotaLimits(UUID userId, UUID projectId) {
        Instant now = clock.instant();
        String periodKey = PERIOD_FMT.format(now);
        Instant monthStart =
                LocalDate.ofInstant(now, ZoneOffset.UTC)
                        .withDayOfMonth(1)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant();

        precheckRepository
                .findEffectiveUserMonthlyLimit(userId)
                .ifPresent(limit -> {
                    long used = precheckRepository.findUserMonthlyTokens(userId, periodKey);
                    if (used >= limit) {
                        throw new ApiProblem(
                                ErrorCode.APP_USAGE_LIMIT_EXCEEDED,
                                "Monthly user token quota exceeded.");
                    }
                });
        precheckRepository
                .findProjectMonthlyLimit(projectId)
                .ifPresent(limit -> {
                    long used = precheckRepository.findProjectMonthlyTokens(projectId, monthStart);
                    if (used >= limit) {
                        throw new ApiProblem(
                                ErrorCode.APP_USAGE_LIMIT_EXCEEDED,
                                "Monthly project token quota exceeded.");
                    }
                });
    }

    private List<ExplicitReferenceInputDto> validateExplicitReferences(
            ChatCreateRequest request,
            int softCap,
            List<ResolvedQuoteData> resolvedQuotesOut,
            List<ResolvedMainRefData> resolvedMainsOut) {
        List<QuoteInputDto> quotes = request.getQuotes() == null ? List.of() : request.getQuotes();
        List<MainReferenceInputDto> mainRefs =
                request.getMainReferences() == null ? List.of() : request.getMainReferences();

        Set<String> declaredQuoteIds = new HashSet<>();
        for (QuoteInputDto q : quotes) {
            if (!declaredQuoteIds.add(q.getQuoteRefId())) {
                throw new ApiProblem(
                        ErrorCode.INVALID_EXPLICIT_REFERENCE,
                        "Duplicate quoteRefId: " + q.getQuoteRefId());
            }
        }
        for (ContentBlockInput block : request.getUserContentBlocks()) {
            if ("QUOTE_REF".equals(block.getType())
                    && !declaredQuoteIds.contains(block.getQuoteRefId())) {
                throw new ApiProblem(
                        ErrorCode.INVALID_EXPLICIT_REFERENCE,
                        "Referenced quote block not declared in quotes[]: "
                                + block.getQuoteRefId());
            }
        }

        List<ExplicitReferenceInputDto> compiledInputs = new ArrayList<>();
        ArrayNode breakdown = objectMapper.createArrayNode();
        int totalTokens = 0;

        for (QuoteInputDto q : quotes) {
            QuoteSourceData source = validateSingleQuote(request.getProjectId(), q);
            resolvedQuotesOut.add(
                    ResolvedQuoteData.builder()
                            .quoteRefId(q.getQuoteRefId())
                            .sourceKind(q.getSourceKind())
                            .sourceId(q.getSourceId())
                            .sourceRevision(q.getSourceRevision())
                            .charStart(q.getLocator().getCharStart())
                            .charEnd(q.getLocator().getCharEnd())
                            .prefixAnchor(q.getLocator().getPrefixAnchor())
                            .suffixAnchor(q.getLocator().getSuffixAnchor())
                            .contentHashSha256Hex(q.getContentHashSha256Hex())
                            .snapshotText(q.getSnapshotText())
                            .excludeFromAutoKb(source.isExcludeFromAutoKb())
                            .build());
            compiledInputs.add(
                    ExplicitReferenceInputDto.builder()
                            .kind("QUOTE")
                            .localId(q.getQuoteRefId())
                            .sourceType(q.getSourceKind().name())
                            .sourceId(q.getSourceId())
                            .snapshotText(q.getSnapshotText())
                            .sourceRevision(q.getSourceRevision())
                            .authority("EXPLICIT_REFERENCE")
                            .build());

            int tokens = tokenEstimator.estimateTokens(q.getSnapshotText());
            totalTokens += tokens;
            breakdown
                    .addObject()
                    .put("kind", "QUOTE")
                    .put("id", q.getQuoteRefId())
                    .put("estimatedTokens", tokens);
        }

        int mainIdx = 1;
        for (MainReferenceInputDto ref : mainRefs) {
            MainRefSourceData source =
                    resolveSingleMainRef(request.getProjectId(), request.getConversationId(), ref);
            resolvedMainsOut.add(
                    ResolvedMainRefData.builder()
                            .granularity(ref.getGranularity())
                            .targetStageId(ref.getTargetStageId())
                            .targetChapterId(ref.getTargetChapterId())
                            .targetTurnId(ref.getTargetTurnId())
                            .displayLabel(source.getDisplayLabel())
                            .build());
            String localId = "main_ref_" + mainIdx++;
            compiledInputs.add(
                    ExplicitReferenceInputDto.builder()
                            .kind("MAIN_REF")
                            .localId(localId)
                            .sourceType("MAIN_" + ref.getGranularity().name())
                            .targetStageId(ref.getTargetStageId())
                            .targetChapterId(ref.getTargetChapterId())
                            .targetTurnId(ref.getTargetTurnId())
                            .snapshotText(source.getSnapshotText())
                            .sourceRevision(source.getSourceRevision())
                            .authority("EXPLICIT_REFERENCE")
                            .build());

            int tokens = tokenEstimator.estimateTokens(source.getSnapshotText());
            totalTokens += tokens;
            breakdown
                    .addObject()
                    .put("kind", "MAIN_REF")
                    .put("id", localId)
                    .put("estimatedTokens", tokens);
        }

        double ratio = precheckRepository.findExplicitRefCapRatio(DEFAULT_EXPLICIT_REF_CAP_RATIO);
        int maxAllowed = Math.max(1, (int) Math.floor(softCap * ratio));
        if (totalTokens > maxAllowed) {
            ObjectNode details = objectMapper.createObjectNode();
            details.put("estimatedTokens", totalTokens);
            details.put("maxAllowedTokens", maxAllowed);
            details.set("referenceBreakdown", breakdown);
            throw new ApiProblem(
                    ErrorCode.EXPLICIT_REFERENCE_BUDGET_EXCEEDED,
                    "Explicit references exceed the Tier-2 token budget limit.",
                    details);
        }
        return compiledInputs;
    }

    private QuoteSourceData validateSingleQuote(UUID projectId, QuoteInputDto q) {
        String expectedHash = OperationReceiptService.sha256HexLfNormalized(q.getSnapshotText());
        if (!expectedHash.equals(q.getContentHashSha256Hex())) {
            throw new ApiProblem(
                    ErrorCode.INVALID_EXPLICIT_REFERENCE,
                    "Quote content hash does not match snapshotText.");
        }
        QuoteSourceData source =
                precheckRepository
                        .findQuoteSource(projectId, q.getSourceKind(), q.getSourceId())
                        .orElseThrow(() ->
                                new ApiProblem(
                                        ErrorCode.INVALID_EXPLICIT_REFERENCE,
                                        "Quote source not found or deleted."));
        if (!q.getSourceRevision().equals(source.getSourceRevision())) {
            throw new ApiProblem(
                    ErrorCode.INVALID_EXPLICIT_REFERENCE, "Quote source revision is stale.");
        }
        String canonicalText = normalizeLf(source.getText());
        long startL = q.getLocator().getCharStart();
        long endL = q.getLocator().getCharEnd();
        if (endL > canonicalText.length() || startL < 0 || endL <= startL) {
            throw new ApiProblem(
                    ErrorCode.INVALID_EXPLICIT_REFERENCE, "Quote locator offsets out of bounds.");
        }
        int start = (int) startL;
        int end = (int) endL;
        String sliced = canonicalText.substring(start, end);
        if (!sliced.equals(normalizeLf(q.getSnapshotText()))) {
            throw new ApiProblem(
                    ErrorCode.INVALID_EXPLICIT_REFERENCE,
                    "Quote locator range does not match snapshotText.");
        }
        String prefix = normalizeLf(q.getLocator().getPrefixAnchor());
        if (!prefix.isEmpty()
                && (start < prefix.length()
                        || !canonicalText.startsWith(prefix, start - prefix.length()))) {
            throw new ApiProblem(
                    ErrorCode.INVALID_EXPLICIT_REFERENCE, "Quote prefix anchor mismatch.");
        }
        String suffix = normalizeLf(q.getLocator().getSuffixAnchor());
        if (!suffix.isEmpty()
                && (end + suffix.length() > canonicalText.length()
                        || !canonicalText.startsWith(suffix, end))) {
            throw new ApiProblem(
                    ErrorCode.INVALID_EXPLICIT_REFERENCE, "Quote suffix anchor mismatch.");
        }
        return source;
    }

    private MainRefSourceData resolveSingleMainRef(
            UUID projectId, UUID conversationId, MainReferenceInputDto ref) {
        return switch (ref.getGranularity()) {
            case STAGE ->
                    precheckRepository
                            .findMainStageRef(projectId, conversationId, ref.getTargetStageId())
                            .orElseThrow(() ->
                                    new ApiProblem(
                                            ErrorCode.INVALID_EXPLICIT_REFERENCE,
                                            "Referenced @Main stage is unavailable."));
            case CHAPTER ->
                    precheckRepository
                            .findChapterRef(
                                    projectId,
                                    conversationId,
                                    ref.getTargetStageId(),
                                    ref.getTargetChapterId())
                            .orElseThrow(() ->
                                    new ApiProblem(
                                            ErrorCode.INVALID_EXPLICIT_REFERENCE,
                                            "Referenced @Main chapter is unavailable."));
            case TURN ->
                    precheckRepository
                            .findMainTurnRef(
                                    projectId,
                                    conversationId,
                                    ref.getTargetStageId(),
                                    ref.getTargetTurnId())
                            .orElseThrow(() ->
                                    new ApiProblem(
                                            ErrorCode.INVALID_EXPLICIT_REFERENCE,
                                            "Referenced @Main turn is unavailable."));
        };
    }

    private void checkNativeContinuityLimit(
            UUID projectId,
            UUID conversationId,
            UUID mainStageId,
            UUID subBranchId,
            List<ContentBlockInput> userBlocks,
            int softCap) {
        List<ActiveWindowTurnRecord> activeWindow =
                contextSourceRepository.findActiveWindowTurns(
                        projectId, conversationId, mainStageId, subBranchId, ACTIVE_WINDOW_LIMIT);
        if (activeWindow.isEmpty()) {
            return;
        }
        int tokens = 0;
        for (ContentBlockInput b : userBlocks) {
            if ("TEXT".equals(b.getType())) {
                tokens += tokenEstimator.estimateTokens(b.getText());
            }
        }
        for (ActiveWindowTurnRecord turn : activeWindow) {
            if (turn.getRawUserContentBlocks() != null) {
                for (ContentBlockDto b : turn.getRawUserContentBlocks()) {
                    if ("TEXT".equals(b.getType())) {
                        tokens += tokenEstimator.estimateTokens(b.getText());
                    }
                }
            }
            if (turn.getNativeOutputSteps() != null && !turn.getNativeOutputSteps().isEmpty()) {
                for (Map<String, Object> step : turn.getNativeOutputSteps()) {
                    Object textVal = step.get("text");
                    if (textVal != null) {
                        tokens += tokenEstimator.estimateTokens(textVal.toString());
                    }
                }
            }
        }
        if (tokens > softCap) {
            throw new ApiProblem(
                    subBranchId == null
                            ? ErrorCode.STAGE_CONTEXT_LIMIT
                            : ErrorCode.BRANCH_CONTEXT_LIMIT,
                    subBranchId == null
                            ? "Active main stage continuity exceeds token soft cap; rollover suggested."
                            : "Active sub-branch continuity exceeds token soft cap; start a new branch.");
        }
    }

    private static String normalizeLf(String text) {
        return text == null ? "" : text.replace("\r\n", "\n");
    }
}
