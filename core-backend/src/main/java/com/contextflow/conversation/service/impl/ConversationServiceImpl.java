package com.contextflow.conversation.service.impl;

import com.contextflow.ai.service.ChatMutationGuard;
import com.contextflow.ai.service.ContinuityEpochBootstrap;
import com.contextflow.ai.service.ContinuityEpochService;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.context.service.ContextBoxRecorder;
import com.contextflow.conversation.config.ConversationProperties;
import com.contextflow.conversation.dto.BranchCreateRequest;
import com.contextflow.conversation.dto.BranchTurnsResponse;
import com.contextflow.conversation.dto.ConversationCreateRequest;
import com.contextflow.conversation.dto.ConversationOutlineResponse;
import com.contextflow.conversation.dto.ConversationPatchRequest;
import com.contextflow.conversation.dto.ConversationResponse;
import com.contextflow.conversation.dto.ConversationStatus;
import com.contextflow.conversation.dto.ConversationStatusFilter;
import com.contextflow.conversation.dto.ConversationsPageResponse;
import com.contextflow.conversation.dto.MainStageStatus;
import com.contextflow.conversation.dto.StageCreateRequest;
import com.contextflow.conversation.dto.StageOutlineItem;
import com.contextflow.conversation.dto.SubBranchView;
import com.contextflow.conversation.dto.TurnResponse;
import com.contextflow.conversation.dto.TurnsPageResponse;
import com.contextflow.conversation.entity.Conversation;
import com.contextflow.conversation.entity.MainStage;
import com.contextflow.conversation.entity.SubBranch;
import com.contextflow.conversation.entity.Turn;
import com.contextflow.conversation.entity.TurnMainReference;
import com.contextflow.conversation.entity.TurnQuoteReference;
import com.contextflow.conversation.mapper.ChapterMapper;
import com.contextflow.conversation.mapper.ConversationMapper;
import com.contextflow.conversation.mapper.TurnMapper;
import com.contextflow.conversation.repository.ChapterRepository;
import com.contextflow.conversation.repository.ConversationRepository;
import com.contextflow.conversation.repository.MainStageRepository;
import com.contextflow.conversation.repository.ProjectAccessRecord;
import com.contextflow.conversation.repository.ProjectAccessRepository;
import com.contextflow.conversation.repository.SubBranchRepository;
import com.contextflow.conversation.repository.TurnMainReferenceRepository;
import com.contextflow.conversation.repository.TurnQuoteReferenceRepository;
import com.contextflow.conversation.repository.TurnRepository;
import com.contextflow.conversation.service.ConversationScope;
import com.contextflow.conversation.service.ConversationService;
import com.contextflow.identity.service.CurrentUserProvider;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {
    static final String FIRST_MAIN_STAGE_TITLE = "Main 1";
    static final int FIRST_MAIN_STAGE_ORDER = 1;

    /** DELETING conversations are hidden from every read. */
    private static final Set<ConversationStatus> LISTED_STATUSES =
            EnumSet.of(
                    ConversationStatus.ACTIVE,
                    ConversationStatus.ARCHIVED,
                    ConversationStatus.LOCKED_READONLY);

    private static final Sort CONVERSATION_ORDER =
            Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"));

    private final CurrentUserProvider currentUserProvider;
    private final ProjectAccessRepository projectAccessRepository;
    private final ConversationRepository conversationRepository;
    private final MainStageRepository mainStageRepository;
    private final TurnRepository turnRepository;
    private final TurnQuoteReferenceRepository turnQuoteReferenceRepository;
    private final TurnMainReferenceRepository turnMainReferenceRepository;
    private final ContinuityEpochBootstrap continuityEpochBootstrap;
    private final ChatMutationGuard chatMutationGuard;
    private final ContinuityEpochService epochs;
    private final ConversationScope scope;
    private final SubBranchRepository branches;
    private final ChapterRepository chapterRepository;
    private final ChapterMapper chapterMapper;
    private final ConversationProperties conversationProperties;
    private final ContextBoxRecorder contextBoxRecorder;

    private final ConversationMapper conversationMapper;
    private final TurnMapper turnMapper;

    @Override
    @Transactional(readOnly = true)
    public ConversationsPageResponse listConversations(
            UUID projectId, ConversationStatusFilter status, int page, int size) {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw ApiProblem.invalid("page is out of range.");
        }
        UUID userId = currentUserProvider.getCurrentUserId();
        requireAccessibleProject(userId, projectId, false);

        Collection<ConversationStatus> statuses =
                status == null ? LISTED_STATUSES : List.of(status.toConversationStatus());
        Page<Conversation> result =
                conversationRepository.findByProjectIdAndStatusIn(
                        projectId, statuses, PageRequest.of(page, size, CONVERSATION_ORDER));
        Map<UUID, UUID> currentMainStageIds =
                findCurrentMainStageIds(projectId, result.getContent());
        List<ConversationResponse> items =
                result.getContent().stream()
                        .map(conversation ->
                                conversationMapper.toResponse(
                                        conversation,
                                        currentMainStageIds.get(conversation.getId())))
                        .toList();
        return ConversationsPageResponse.builder()
                .items(items)
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .hasNext(result.hasNext())
                .build();
    }

    @Override
    @Transactional
    public ConversationResponse createConversation(
            UUID projectId, ConversationCreateRequest request) {
        UUID userId = currentUserProvider.getCurrentUserId();
        requireAccessibleProject(userId, projectId, true);

        Instant now = now();
        Conversation conversation =
                conversationRepository.saveAndFlush(
                        Conversation.builder()
                                .id(UUID.randomUUID())
                                .projectId(projectId)
                                .title(request.getTitle())
                                .status(ConversationStatus.ACTIVE)
                                .createdAt(now)
                                .updatedAt(now)
                                .build());
        MainStage mainStage =
                mainStageRepository.saveAndFlush(
                        MainStage.builder()
                                .id(UUID.randomUUID())
                                .projectId(projectId)
                                .conversationId(conversation.getId())
                                .stageOrder(FIRST_MAIN_STAGE_ORDER)
                                .title(FIRST_MAIN_STAGE_TITLE)
                                .status(MainStageStatus.ACTIVE)
                                .createdAt(now)
                                .build());
        // The epoch is inserted through JDBC in this same transaction; both parent rows were
        // flushed above so its foreign keys resolve. Any failure rolls back all three rows.
        continuityEpochBootstrap.initializeForMainStage(
                projectId, conversation.getId(), mainStage.getId());
        contextBoxRecorder.recordNavigationTarget(
                projectId,
                conversation.getId(),
                "MAIN_STAGE",
                mainStage.getId(),
                conversation.getTitle() + " — " + mainStage.getTitle());
        return conversationMapper.toResponse(conversation, mainStage.getId());
    }

    @Override
    @Transactional
    public ConversationResponse updateConversation(
            UUID projectId, UUID conversationId, ConversationPatchRequest request) {
        UUID userId = currentUserProvider.getCurrentUserId();
        requireAccessibleProject(userId, projectId, true);

        Conversation conversation =
                conversationRepository
                        .findByIdAndProjectIdForUpdate(conversationId, projectId)
                        .filter(found -> found.getStatus() != ConversationStatus.DELETING)
                        .orElseThrow(ApiProblem::missing);
        if (request.getTitle() == null && request.getStatus() == null) {
            throw ApiProblem.invalid("Provide a title or status.");
        }
        if (conversation.getStatus() != ConversationStatus.ACTIVE
                && !(conversation.getStatus() == ConversationStatus.ARCHIVED
                        && request.getStatus() == ConversationStatusFilter.ACTIVE
                        && request.getTitle() == null)) {
            throw ApiProblem.invalid("This conversation is read-only.");
        }
        if (request.getStatus() == ConversationStatusFilter.ARCHIVED) {
            chatMutationGuard.requireConversationIdle(conversationId);
        }
        if (request.getTitle() != null) {
            conversation.setTitle(request.getTitle());
        }
        if (request.getStatus() != null) {
            conversation.setStatus(request.getStatus().toConversationStatus());
        }
        conversation.setUpdatedAt(now());

        UUID mainStageId =
                mainStageRepository
                        .findFirstByProjectIdAndConversationIdOrderByStageOrderDesc(
                                projectId, conversationId)
                        .map(MainStage::getId)
                        .orElse(null);
        return conversationMapper.toResponse(conversation, mainStageId);
    }

    @Override
    @Transactional(readOnly = true)
    public TurnsPageResponse listMainStageTurns(
            UUID projectId, UUID stageId, Long afterSequence, Long beforeSequence, int limit) {
        if (afterSequence != null && beforeSequence != null) {
            throw ApiProblem.invalid("afterSequence and beforeSequence cannot be combined.");
        }
        UUID userId = currentUserProvider.getCurrentUserId();
        requireAccessibleProject(userId, projectId, false);
        MainStage stage = requireReadableStage(projectId, stageId);

        // Fetch one extra row to learn whether another page exists in the paging direction.
        Pageable window = PageRequest.ofSize(limit + 1);
        List<Turn> turns;
        Long cursorWhenEmpty;
        if (beforeSequence != null) {
            turns =
                    new ArrayList<>(
                            turnRepository.findMainTurnsBefore(
                                    projectId, stage.getId(), beforeSequence, window));
            cursorWhenEmpty = null;
        } else {
            long after = afterSequence == null ? 0L : afterSequence;
            turns =
                    new ArrayList<>(
                            turnRepository.findMainTurnsAfter(
                                    projectId, stage.getId(), after, window));
            cursorWhenEmpty = after;
        }
        boolean hasMore = turns.size() > limit;
        if (hasMore) {
            turns = new ArrayList<>(turns.subList(0, limit));
        }
        if (beforeSequence != null) {
            Collections.reverse(turns);
        }

        // Boxed explicitly: a mixed Long/long conditional would unbox a null cursor.
        Long nextAfterSequence =
                turns.isEmpty() ? cursorWhenEmpty : Long.valueOf(turns.getLast().getSequenceNo());
        return TurnsPageResponse.builder()
                .items(toTurnResponses(projectId, stage.getConversationId(), turns))
                .nextAfterSequence(nextAfterSequence)
                .hasMore(hasMore)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationOutlineResponse getConversationOutline(UUID projectId, UUID conversationId) {
        UUID userId = currentUserProvider.getCurrentUserId();
        requireAccessibleProject(userId, projectId, false);
        Conversation conversation = requireVisibleConversation(projectId, conversationId);

        List<StageOutlineItem> stages =
                mainStageRepository
                        .findByProjectIdAndConversationIdOrderByStageOrderAsc(
                                projectId, conversation.getId())
                        .stream()
                        .map(conversationMapper::toStageOutlineItem)
                        .toList();
        return ConversationOutlineResponse.builder()
                .conversationId(conversation.getId())
                .stages(stages)
                .chapters(
                        chapterRepository.forOutline(projectId, conversationId).stream()
                                .map(chapterMapper::toOutline)
                                .toList())
                .subBranches(
                        branches
                                .findByProjectIdAndConversationIdOrderByCreatedAtAscIdAsc(
                                        projectId, conversationId)
                                .stream()
                                .filter(b -> b.getStatus() != ConversationStatus.DELETING)
                                .map(conversationMapper::toOutlineItem)
                                .toList())
                .build();
    }

    /**
     * Missing, foreign and DELETED Projects are all reported as 404 so their existence is not
     * leaked; a DELETING Project is reported as 409. Writes lock the Project row in share mode.
     */
    private void requireAccessibleProject(UUID userId, UUID projectId, boolean forWrite) {
        ProjectAccessRecord project =
                (forWrite
                                ? projectAccessRepository.findByIdForShare(projectId)
                                : projectAccessRepository.findById(projectId))
                        .filter(found -> found.isVisibleTo(userId))
                        .orElseThrow(ApiProblem::missing);
        if (project.isDeleting()) {
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        }
        if (forWrite && !"ACTIVE".equals(project.getStatus())) {
            throw new ApiProblem(ErrorCode.CHAT_SCOPE_LOCKED, "Project is read-only.");
        }
    }

    private Conversation requireVisibleConversation(UUID projectId, UUID conversationId) {
        return conversationRepository
                .findByIdAndProjectId(conversationId, projectId)
                .filter(conversation -> conversation.getStatus() != ConversationStatus.DELETING)
                .orElseThrow(ApiProblem::missing);
    }

    private MainStage requireReadableStage(UUID projectId, UUID stageId) {
        MainStage stage =
                mainStageRepository
                        .findByIdAndProjectId(stageId, projectId)
                        .filter(found -> found.getStatus() != MainStageStatus.DELETING)
                        .orElseThrow(ApiProblem::missing);
        requireVisibleConversation(projectId, stage.getConversationId());
        return stage;
    }

    @Override
    @Transactional
    public StageOutlineItem createStage(
            UUID projectId,
            UUID conversationId,
            UUID stageId,
            StageCreateRequest request,
            boolean rollover) {
        scope.requireConversation(projectId, conversationId, true);
        MainStage parent = scope.stage(projectId, conversationId, stageId, !rollover);
        if (rollover) {
            chatMutationGuard.requireRouteIdle(projectId, stageId, null);
        }
        if (rollover && conversationProperties.isLockSourceOnRollover()) {
            parent.setStatus(MainStageStatus.LOCKED_READONLY);
        }
        int order =
                mainStageRepository
                                .findFirstByProjectIdAndConversationIdOrderByStageOrderDesc(
                                        projectId, conversationId)
                                .orElseThrow(ApiProblem::missing)
                                .getStageOrder()
                        + 1;
        UUID[] ancestors =
                Arrays.copyOf(
                        parent.getAncestorStageIds(), parent.getAncestorStageIds().length + 1);
        ancestors[ancestors.length - 1] = stageId;
        MainStage next =
                mainStageRepository.saveAndFlush(
                        MainStage.builder()
                                .id(UUID.randomUUID())
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .parentStageId(stageId)
                                .ancestorStageIds(ancestors)
                                .stageOrder(order)
                                .status(MainStageStatus.ACTIVE)
                                .title(
                                        request != null && request.getTitle() != null
                                                ? request.getTitle()
                                                : "Main " + order)
                                .createdAt(now())
                                .build());
        continuityEpochBootstrap.initializeForMainStage(projectId, conversationId, next.getId());
        contextBoxRecorder.recordNavigationTarget(
                projectId, conversationId, "MAIN_STAGE", next.getId(), next.getTitle());
        return conversationMapper.toStageOutlineItem(next);
    }

    @Override
    @Transactional
    public SubBranchView createBranch(
            UUID projectId, UUID conversationId, UUID stageId, BranchCreateRequest request) {
        scope.requireConversation(projectId, conversationId, true);
        scope.stage(projectId, conversationId, stageId, false);
        scope.mainAnchor(projectId, conversationId, stageId, request.getAnchorTurnId());
        SubBranch branch =
                branches.saveAndFlush(
                        SubBranch.builder()
                                .id(UUID.randomUUID())
                                .projectId(projectId)
                                .conversationId(conversationId)
                                .mainStageId(stageId)
                                .anchorTurnId(request.getAnchorTurnId())
                                .title(request.getTitle())
                                .status(ConversationStatus.ACTIVE)
                                .createdAt(now())
                                .build());
        epochs.ensureActiveEpoch(projectId, conversationId, stageId, branch.getId());
        contextBoxRecorder.recordNavigationTarget(
                projectId, conversationId, "SUB_BRANCH", branch.getId(), branch.getTitle());
        return conversationMapper.toView(branch);
    }

    @Override
    @Transactional
    public SubBranchView patchBranch(
            UUID projectId, UUID conversationId, UUID branchId, ConversationPatchRequest request) {
        scope.requireConversation(projectId, conversationId, true);
        SubBranch branch = scope.branch(projectId, conversationId, branchId, false);
        if (request.getTitle() == null && request.getStatus() == null)
            throw ApiProblem.invalid("Provide title or status.");
        if (branch.getStatus() != ConversationStatus.ACTIVE
                && !(branch.getStatus() == ConversationStatus.ARCHIVED
                        && request.getStatus() == ConversationStatusFilter.ACTIVE
                        && request.getTitle() == null)) throw ConversationScope.locked();
        if (request.getStatus() == ConversationStatusFilter.ARCHIVED)
            chatMutationGuard.requireRouteIdle(projectId, branch.getMainStageId(), branchId);
        if (request.getTitle() != null) {
            branch.setTitle(request.getTitle());
            contextBoxRecorder.recordNavigationTarget(
                    projectId, conversationId, "SUB_BRANCH", branch.getId(), branch.getTitle());
        }
        if (request.getStatus() != null)
            branch.setStatus(request.getStatus().toConversationStatus());
        return conversationMapper.toView(branch);
    }

    @Override
    @Transactional(readOnly = true)
    public BranchTurnsResponse branchTurns(
            UUID projectId, UUID conversationId, UUID branchId, long afterSequence, int limit) {
        scope.requireConversation(projectId, conversationId, false);
        SubBranch branch = scope.branch(projectId, conversationId, branchId, false);
        Turn anchor =
                scope.mainAnchor(
                        projectId,
                        conversationId,
                        branch.getMainStageId(),
                        branch.getAnchorTurnId());
        List<Turn> turns =
                turnRepository
                        .findByProjectIdAndSubBranchIdAndSequenceNoGreaterThanOrderBySequenceNoAsc(
                                projectId, branchId, afterSequence, PageRequest.ofSize(limit + 1));
        boolean more = turns.size() > limit;
        List<Turn> page = more ? turns.subList(0, limit) : turns;
        BranchTurnsResponse result = new BranchTurnsResponse();
        result.setAnchor(toTurnResponses(projectId, conversationId, List.of(anchor)).getFirst());
        result.setItems(toTurnResponses(projectId, conversationId, page));
        result.setNextAfterSequence(
                page.isEmpty() ? afterSequence : page.getLast().getSequenceNo());
        result.setHasMore(more);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public TurnsPageResponse listConversationStageTurns(
            UUID projectId,
            UUID conversationId,
            UUID stageId,
            Long afterSequence,
            Long beforeSequence,
            int limit) {
        scope.requireConversation(projectId, conversationId, false);
        scope.stage(projectId, conversationId, stageId, true);
        return listMainStageTurns(projectId, stageId, afterSequence, beforeSequence, limit);
    }

    private Map<UUID, UUID> findCurrentMainStageIds(
            UUID projectId, List<Conversation> conversations) {
        if (conversations.isEmpty()) {
            return Map.of();
        }
        List<UUID> conversationIds = conversations.stream().map(Conversation::getId).toList();
        return mainStageRepository
                .findLatestByProjectIdAndConversationIdIn(projectId, conversationIds)
                .stream()
                .collect(Collectors.toMap(MainStage::getConversationId, MainStage::getId));
    }

    /** Loads quotes and {@code @Main} references of the whole page in two queries (no N+1). */
    private List<TurnResponse> toTurnResponses(
            UUID projectId, UUID conversationId, List<Turn> turns) {
        if (turns.isEmpty()) {
            return List.of();
        }
        List<UUID> turnIds = turns.stream().map(Turn::getId).toList();
        Map<UUID, List<TurnQuoteReference>> quotesByTurn =
                turnQuoteReferenceRepository
                        .findByProjectIdAndConversationIdAndTurnIdInOrderByCreatedAtAscIdAsc(
                                projectId, conversationId, turnIds)
                        .stream()
                        .collect(Collectors.groupingBy(TurnQuoteReference::getTurnId));
        Map<UUID, List<TurnMainReference>> mainReferencesByTurn =
                turnMainReferenceRepository
                        .findByProjectIdAndConversationIdAndTurnIdInOrderByCreatedAtAscIdAsc(
                                projectId, conversationId, turnIds)
                        .stream()
                        .collect(Collectors.groupingBy(TurnMainReference::getTurnId));
        Map<UUID, Long> branchCounts =
                branches.countByAnchor(projectId, conversationId, turnIds).stream()
                        .collect(
                                Collectors.toMap(
                                        SubBranchRepository.AnchorCount::getAnchor,
                                        SubBranchRepository.AnchorCount::getTotal));
        return turns.stream()
                .map(turn ->
                        turnMapper.toResponse(
                                turn,
                                quotesByTurn.getOrDefault(turn.getId(), List.of()),
                                mainReferencesByTurn.getOrDefault(turn.getId(), List.of()),
                                branchCounts.getOrDefault(turn.getId(), 0L)))
                .toList();
    }

    /** PostgreSQL keeps microseconds; truncating keeps responses equal to the stored values. */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
