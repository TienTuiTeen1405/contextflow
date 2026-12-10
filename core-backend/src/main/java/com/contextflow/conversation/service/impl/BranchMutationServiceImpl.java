package com.contextflow.conversation.service.impl;

import com.contextflow.ai.service.*;
import com.contextflow.common.api.*;
import com.contextflow.common.idempotency.*;
import com.contextflow.context.service.ContextBoxRecorder;
import com.contextflow.conversation.dto.*;
import com.contextflow.conversation.entity.SubBranch;
import com.contextflow.conversation.repository.*;
import com.contextflow.conversation.service.*;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.knowledge.service.*;
import com.contextflow.sot.service.SotAutoDistillationService;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BranchMutationServiceImpl implements BranchMutationService {
    private final ConversationScope scope;
    private final BranchTurnRepository turns;
    private final ChapterService chapters;
    private final SubBranchRepository branches;
    private final ConversationService conversations;
    private final BranchKnowledgeService knowledge;
    private final ContinuityEpochService epochs;
    private final ChatMutationGuard chats;
    private final JobSourceLifecycle jobs;
    private final TombstoneService tombstones;
    private final WorkspaceOperation operations;
    private final OperationReceiptService hashing;
    private final ContextBoxRecorder contextBoxRecorder;
    private final CurrentUserProvider currentUserProvider;
    private final SotAutoDistillationService sotAutoDistillationService;

    @Override
    @Transactional(readOnly = true)
    public RetroactivePreview preview(
            UUID project, UUID conversation, UUID stage, RetroactiveBranchRequest request) {
        scope.requireConversation(project, conversation, false);
        return inspect(project, conversation, stage, request, false);
    }

    private RetroactivePreview inspect(
            UUID project,
            UUID conversation,
            UUID stage,
            RetroactiveBranchRequest request,
            boolean confirm) {
        scope.stage(project, conversation, stage, false);
        var anchor = scope.mainAnchor(project, conversation, stage, request.getAnchorTurnId());
        var rows = turns.mainRange(project, stage, anchor.getSequenceNo(), request.getTurnIds());
        String fingerprint =
                HexFormat.of()
                        .formatHex(
                                hashing.canonicalHash(
                                        List.of(
                                                project,
                                                conversation,
                                                stage,
                                                anchor.getId(),
                                                anchor.getSourceRevision(),
                                                request.getTitle(),
                                                rows)));
        if (confirm && !fingerprint.equals(request.getFingerprint()))
            throw new ApiProblem(
                    ErrorCode.CONFLICT_STALE_REVISION,
                    "Preview the current source turns before confirming.");
        if (!rows.stream().map(row -> row.get("id")).toList().equals(request.getTurnIds()))
            throw ApiProblem.invalid(
                    "Select consecutive Main turns in timeline order after the anchor.");
        if (rows.stream().anyMatch(row -> Boolean.TRUE.equals(row.get("is_anchor"))))
            throw ApiProblem.invalid("Selection contains another branch's anchor.");
        RetroactivePreview result = new RetroactivePreview();
        result.setAnchorTurnId(anchor.getId());
        result.setTurnIds(request.getTurnIds());
        result.setTitle(request.getTitle());
        result.setFingerprint(fingerprint);
        return result;
    }

    @Override
    @Transactional
    public SubBranchView split(
            UUID project,
            UUID conversation,
            UUID stage,
            RetroactiveBranchRequest request,
            String key) {
        scope.requireConversation(project, conversation, true);
        return operations.execute(
                project,
                "RETROACTIVE_BRANCH",
                key,
                List.of(project, conversation, stage, request),
                201,
                SubBranchView.class,
                () -> {
                    if (request.getFingerprint() == null)
                        throw ApiProblem.invalid("fingerprint is required.");
                    chats.requireRouteIdle(project, stage, null);
                    inspect(project, conversation, stage, request, true);
                    BranchCreateRequest create = new BranchCreateRequest();
                    create.setTitle(request.getTitle());
                    create.setAnchorTurnId(request.getAnchorTurnId());
                    SubBranchView branch =
                            conversations.createBranch(project, conversation, stage, create);
                    List<UUID> affectedChapters =
                            turns.move(project, stage, branch.getId(), request.getTurnIds());
                    chapters.refreshAfterMove(project, affectedChapters);
                    knowledge.withdrawMainTurns(project, branch.getId(), request.getTurnIds());
                    epochs.replaceEpoch(project, conversation, stage, null, "RETROACTIVE_BRANCH");
                    return branch;
                });
    }

    @Override
    @Transactional
    public MutationResult delete(
            UUID project, UUID conversation, UUID branch, UUID turn, String key) {
        scope.requireConversation(project, conversation, true);
        boolean entire = turn == null;
        String op = entire ? "DELETE_SUB_BRANCH" : "DELETE_BRANCH_TURN";
        return operations.execute(
                project,
                op,
                key,
                Arrays.asList(project, conversation, branch, turn),
                204,
                MutationResult.class,
                () -> {
                    SubBranch source = scope.branch(project, conversation, branch, false);
                    if (!entire && source.getStatus() != ConversationStatus.ACTIVE)
                        throw ConversationScope.locked();
                    chats.requireRouteIdle(project, source.getMainStageId(), branch);
                    List<UUID> ids = turns.branchIds(project, branch);
                    if (!entire && !ids.contains(turn)) throw ApiProblem.missing();
                    List<UUID> removed = entire ? ids : List.of(turn);
                    jobs.purge(project, branch, removed, entire);
                    for (UUID id : removed) tombstones.markDeleted(project, "TURN", id);
                    if (entire) {
                        tombstones.markDeleted(project, "SUB_BRANCH", branch);
                        branches.delete(source);
                        branches.flush();
                    } else {
                        turns.removeTurn(project, branch, turn);
                        epochs.replaceEpoch(
                                project,
                                conversation,
                                source.getMainStageId(),
                                branch,
                                "BRANCH_TURN_DELETED");
                    }
                    MutationResult result = new MutationResult();
                    result.setId(entire ? branch : turn);
                    return result;
                });
    }

    @Override
    @Transactional
    public MutationResult merge(
            UUID project, UUID conversation, UUID branch, TurnSelectionRequest request) {
        scope.requireConversation(project, conversation, true);
        var source = scope.branch(project, conversation, branch, true);
        Set<UUID> available = new HashSet<>(turns.branchIds(project, branch));
        if (!available.containsAll(request.getTurnIds())) throw ApiProblem.missing();
        if (new HashSet<>(request.getTurnIds()).size() != request.getTurnIds().size())
            throw ApiProblem.invalid("Duplicate turnIds.");
        List<UUID> items = new ArrayList<>();
        UUID userId = currentUserProvider.getCurrentUserId();
        for (UUID turn : request.getTurnIds()) {
            boolean restored = turns.cameFromMain(project, turn);
            String transcript = turns.transcript(project, turn, restored);
            UUID itemId =
                    knowledge.saveSelection(
                            project,
                            conversation,
                            source.getMainStageId(),
                            branch,
                            turn,
                            transcript,
                            restored);
            items.add(itemId);
            contextBoxRecorder.recordNavigationTarget(
                    project, conversation, "TURN", turn, transcript);
            sotAutoDistillationService.distillConfirmedKnowledgeAsync(
                    userId, project, itemId, "Sub-Branch Merge", transcript);
        }
        MutationResult result = new MutationResult();
        result.setKnowledgeItemIds(items);
        return result;
    }
}
