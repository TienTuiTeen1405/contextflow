package com.contextflow.ai.controller;

import com.contextflow.ai.dto.*;
import com.contextflow.ai.service.*;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/projects/{projectId}/conversations/{conversationId}")
public class WorkspaceGenerationController {
    private final WorkspaceGenerationService jobs;

    @PostMapping("/sub-branches/{branchId}/condense")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public JobAcceptedResponse condense(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID branchId,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody CondenseRequest request) {
        var task =
                request.getMode() == CondenseRequest.Mode.ALL
                        ? GenerationTask.SUB_BRANCH_CONDENSE_ALL
                        : GenerationTask.SUB_BRANCH_CHERRY_PICK_CONDENSE;
        return jobs.start(projectId, conversationId, null, branchId, task, request, key);
    }

    @GetMapping("/sub-branches/{branchId}/condense/{jobId}")
    public WorkspaceJobView getBranchDraft(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID branchId,
            @PathVariable UUID jobId) {
        return jobs.get(projectId, conversationId, branchId, jobId);
    }

    @PostMapping("/sub-branches/{branchId}/condense/{jobId}/confirm")
    public KnowledgeConfirmationResponse confirm(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID branchId,
            @PathVariable UUID jobId,
            @RequestBody(required = false) NoteConfirmationRequest request) {
        return jobs.confirm(projectId, conversationId, branchId, jobId, request);
    }

    @PostMapping("/stages/{stageId}/chapters/detect-topics")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public JobAcceptedResponse detect(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID stageId,
            @RequestHeader("Idempotency-Key") String key) {
        return jobs.start(
                projectId,
                conversationId,
                stageId,
                stageId,
                GenerationTask.CHAPTER_TOPIC_DETECTION,
                null,
                key);
    }

    @PostMapping("/stages/{stageId}/chapters/{chapterId}/summaries/generate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public JobAcceptedResponse summary(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID stageId,
            @PathVariable UUID chapterId,
            @RequestHeader("Idempotency-Key") String key) {
        return jobs.start(
                projectId,
                conversationId,
                stageId,
                chapterId,
                GenerationTask.CHAPTER_SUMMARY_GENERATION,
                null,
                key);
    }

    @GetMapping("/jobs/{jobId}")
    public WorkspaceJobView get(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID jobId) {
        return jobs.get(projectId, conversationId, null, jobId);
    }
}
