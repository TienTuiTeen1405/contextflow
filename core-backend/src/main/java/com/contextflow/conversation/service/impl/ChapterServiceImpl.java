package com.contextflow.conversation.service.impl;

import com.contextflow.common.api.*;
import com.contextflow.context.service.ContextBoxRecorder;
import com.contextflow.conversation.dto.*;
import com.contextflow.conversation.entity.Chapter;
import com.contextflow.conversation.mapper.ChapterMapper;
import com.contextflow.conversation.repository.ChapterLayoutRepository;
import com.contextflow.conversation.repository.ChapterRepository;
import com.contextflow.conversation.service.ChapterService;
import com.contextflow.conversation.service.ConversationScope;
import com.contextflow.identity.service.CurrentUserProvider;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class ChapterServiceImpl implements ChapterService {
    private final ChapterRepository chapters;
    private final ChapterLayoutRepository layout;
    private final ChapterMapper mapper;
    private final ConversationScope scope;
    private final CurrentUserProvider identity;
    private final ContextBoxRecorder contextBoxRecorder;

    @Override
    public ChapterView create(
            UUID project, UUID conversation, UUID stage, ChapterCreateRequest req) {
        requireWritable(project, conversation, stage);
        Chapter chapter =
                insert(
                        project,
                        conversation,
                        stage,
                        req.getTitle(),
                        req.getStartSequenceNo(),
                        req.getEndSequenceNo());
        orderChapters(project, stage);
        return mapper.toView(chapter);
    }

    @Override
    public ChapterView edit(
            UUID project, UUID conversation, UUID stage, UUID id, ChapterEditRequest req) {
        requireWritable(project, conversation, stage);
        Chapter current = lookup(project, stage, id);
        if (req.getExpectedRevision() != null
                && req.getExpectedRevision() != current.getSourceRevision()) throw stale();
        boolean split = req.getSplitAtSequenceNo() != null;
        boolean merge = req.getMergeWithChapterId() != null;
        boolean resize = req.getStartSequenceNo() != null || req.getEndSequenceNo() != null;
        if ((req.getSplitTitle() != null) != split
                || (merge && split)
                || ((merge || split) && resize))
            throw ApiProblem.invalid(
                    "Use one layout operation per request. Splitting requires a title for the new chapter.");
        if (!split && !merge && !resize && req.getTitle() == null)
            throw ApiProblem.invalid("Provide a chapter change.");
        if (req.getTitle() != null) current.setTitle(title(req.getTitle()));
        if (merge) merge(current, req.getMergeWithChapterId());
        if (resize) {
            Long start =
                    req.getStartSequenceNo() != null
                            ? req.getStartSequenceNo()
                            : current.getStartSequenceNo();
            Long end =
                    req.getEndSequenceNo() != null
                            ? req.getEndSequenceNo()
                            : current.getEndSequenceNo();
            setRange(current, start, end);
        }
        if (split) split(current, req.getSplitAtSequenceNo(), req.getSplitTitle());
        current.setSourceRevision(current.getSourceRevision() + 1);
        current.setUpdatedAt(Instant.now());
        layout.supersede(project, id);
        chapters.flush();
        orderChapters(project, stage);
        if (req.getTitle() != null) {
            contextBoxRecorder.recordNavigationTarget(
                    project, conversation, "CHAPTER", current.getId(), current.getTitle());
        }
        return mapper.toView(current);
    }

    private void split(Chapter current, long splitAt, String nextTitle) {
        Long originalEnd = current.getEndSequenceNo();
        if (current.getStartSequenceNo() == null
                || splitAt <= current.getStartSequenceNo()
                || splitAt > originalEnd)
            throw ApiProblem.invalid(
                    "Split boundary must be inside the chapter after its first turn.");
        setRange(
                current,
                current.getStartSequenceNo(),
                layout.preceding(current.getProjectId(), current.getMainStageId(), splitAt));
        chapters.flush();
        insert(
                current.getProjectId(),
                current.getConversationId(),
                current.getMainStageId(),
                nextTitle,
                splitAt,
                originalEnd);
    }

    private void merge(Chapter current, UUID otherId) {
        if (otherId.equals(current.getId()))
            throw ApiProblem.invalid("Select a different adjacent chapter.");
        UUID project = current.getProjectId(), stage = current.getMainStageId();
        Chapter other = lookup(project, stage, otherId);
        if (current.getStartSequenceNo() == null || other.getStartSequenceNo() == null)
            throw ApiProblem.invalid("Only non-empty adjacent chapters can be merged.");
        Chapter first = current.getStartSequenceNo() < other.getStartSequenceNo() ? current : other;
        Chapter second = first == current ? other : current;
        if (!layout.areAdjacent(
                project, stage, first.getEndSequenceNo(), second.getStartSequenceNo()))
            throw ApiProblem.invalid("Selected chapters must be adjacent in the Main timeline.");
        long start = first.getStartSequenceNo(), end = second.getEndSequenceNo();
        layout.markMerged(project, otherId);
        chapters.delete(other);
        chapters.flush();
        setRange(current, start, end);
    }

    private Chapter insert(
            UUID project, UUID conversation, UUID stage, String title, Long start, Long end) {
        Instant now = Instant.now();
        Chapter chapter =
                Chapter.builder()
                        .id(UUID.randomUUID())
                        .projectId(project)
                        .conversationId(conversation)
                        .mainStageId(stage)
                        .title(title(title))
                        .displayOrder(1)
                        .sourceRevision(1)
                        .createdAt(now)
                        .updatedAt(now)
                        .build();
        validateRange(chapter, start, end);
        chapter.setStartSequenceNo(start);
        chapter.setEndSequenceNo(end);
        Chapter saved = chapters.saveAndFlush(chapter);
        layout.applyRange(saved);
        contextBoxRecorder.recordNavigationTarget(
                project, conversation, "CHAPTER", saved.getId(), saved.getTitle());
        return saved;
    }

    private static String title(String title) {
        if (title == null || title.isBlank()) throw ApiProblem.invalid("Title must not be blank.");
        return title;
    }

    private void setRange(Chapter chapter, Long start, Long end) {
        validateRange(chapter, start, end);
        chapter.setStartSequenceNo(start);
        chapter.setEndSequenceNo(end);
        layout.applyRange(chapter);
    }

    private void validateRange(Chapter chapter, Long start, Long end) {
        if (start == null
                || end == null
                || start > end
                || !layout.availableRange(
                        chapter.getProjectId(),
                        chapter.getMainStageId(),
                        start,
                        end,
                        chapter.getId()))
            throw ApiProblem.invalid(
                    "Choose a consecutive range of live Main turns outside other chapters.");
    }

    private void orderChapters(UUID project, UUID stage) {
        int order = 1;
        for (Chapter chapter :
                chapters.findByProjectIdAndMainStageIdOrderByStartSequenceNoAscIdAsc(
                        project, stage)) chapter.setDisplayOrder(order++);
    }

    private Chapter lookup(UUID project, UUID stage, UUID id) {
        return chapters.findByProjectIdAndMainStageIdAndId(project, stage, id)
                .orElseThrow(ApiProblem::missing);
    }

    private void requireWritable(UUID project, UUID conversation, UUID stage) {
        scope.requireConversation(project, conversation, true);
        scope.stage(project, conversation, stage, false);
    }

    private static ApiProblem stale() {
        return new ApiProblem(
                ErrorCode.CONFLICT_STALE_REVISION, "Chapter content or summary state changed.");
    }

    @Override
    public void refreshAfterMove(UUID project, List<UUID> ids) {
        ids.stream().distinct().forEach(id -> layout.refreshAfterMove(project, id));
    }

    @Override
    public UUID createDraft(
            UUID project,
            UUID conversation,
            UUID stage,
            UUID chapter,
            long sourceRevision,
            String text) {
        // Job worker holds the conversation row lock before validating all source revisions.
        Chapter source = lookup(project, stage, chapter);
        if (!source.getConversationId().equals(conversation)) throw ApiProblem.missing();
        if (source.getSourceRevision() != sourceRevision) throw stale();
        if (text == null || text.isBlank()) throw ApiProblem.invalid("Draft text is required.");
        return layout.insertDraft(project, conversation, stage, chapter, sourceRevision, text);
    }

    @Override
    public SummaryApprovalView approve(
            UUID project, UUID conversation, UUID stage, UUID chapter, UUID summary, String text) {
        requireWritable(project, conversation, stage);
        Chapter source = lookup(project, stage, chapter);
        var row =
                layout.summary(project, chapter, summary).stream()
                        .findFirst()
                        .orElseThrow(ApiProblem::missing);
        if (((Number) row.get("source_revision_snapshot")).longValue()
                != source.getSourceRevision()) throw stale();
        String previous = (String) row.get("summary_text");
        String content = text == null ? previous : text;
        if (content.isBlank()) throw ApiProblem.invalid("Summary text must not be blank.");
        String status = (String) row.get("approval_status");
        if ("DRAFT".equals(status)) {
            status = previous.equals(content) ? "USER_APPROVED" : "USER_EDITED";
            layout.approve(project, chapter, summary, status, content, identity.getCurrentUserId());
            contextBoxRecorder.recordNavigationTarget(
                    project,
                    conversation,
                    "CHAPTER",
                    source.getId(),
                    source.getTitle() + ": " + content);
        } else if (!List.of("USER_EDITED", "USER_APPROVED").contains(status)
                || !previous.equals(content)) throw stale();
        SummaryApprovalView result = new SummaryApprovalView();
        result.setSummaryId(summary);
        result.setText(content);
        result.setApprovalStatus(status);
        return result;
    }
}
