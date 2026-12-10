package com.contextflow.conversation.controller;

import com.contextflow.conversation.dto.*;
import com.contextflow.conversation.service.ChapterService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(
        "/api/v1/projects/{projectId}/conversations/{conversationId}/stages/{stageId}/chapters")
public class ChapterController {
    private final ChapterService chapters;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChapterView create(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID stageId,
            @Valid @RequestBody ChapterCreateRequest request) {
        return chapters.create(projectId, conversationId, stageId, request);
    }

    @PatchMapping("/{chapterId}")
    public ChapterView edit(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID stageId,
            @PathVariable UUID chapterId,
            @Valid @RequestBody ChapterEditRequest request) {
        return chapters.edit(projectId, conversationId, stageId, chapterId, request);
    }

    @PutMapping("/{chapterId}/summaries/{summaryId}/approve")
    public SummaryApprovalView approve(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID stageId,
            @PathVariable UUID chapterId,
            @PathVariable UUID summaryId,
            @RequestBody(required = false) SummaryApprovalRequest request) {
        return chapters.approve(
                projectId,
                conversationId,
                stageId,
                chapterId,
                summaryId,
                request == null ? null : request.getText());
    }
}
