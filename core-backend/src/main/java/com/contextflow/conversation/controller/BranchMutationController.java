package com.contextflow.conversation.controller;

import com.contextflow.conversation.dto.*;
import com.contextflow.conversation.service.BranchMutationService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/projects/{projectId}/conversations/{conversationId}")
public class BranchMutationController {
    private final BranchMutationService service;

    @PostMapping("/stages/{stageId}/retroactive-branch/preview")
    public RetroactivePreview preview(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID stageId,
            @Valid @RequestBody RetroactiveBranchRequest request) {
        return service.preview(projectId, conversationId, stageId, request);
    }

    @PostMapping("/stages/{stageId}/retroactive-branch")
    @ResponseStatus(HttpStatus.CREATED)
    public SubBranchView split(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID stageId,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody RetroactiveBranchRequest request) {
        return service.split(projectId, conversationId, stageId, request, key);
    }

    @DeleteMapping("/sub-branches/{branchId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBranch(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID branchId,
            @RequestHeader("Idempotency-Key") String key) {
        service.delete(projectId, conversationId, branchId, null, key);
    }

    @DeleteMapping("/sub-branches/{branchId}/turns/{turnId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTurn(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID branchId,
            @PathVariable UUID turnId,
            @RequestHeader("Idempotency-Key") String key) {
        service.delete(projectId, conversationId, branchId, turnId, key);
    }

    @PostMapping("/sub-branches/{branchId}/merge-selection")
    public MutationResult merge(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID branchId,
            @Valid @RequestBody TurnSelectionRequest request) {
        return service.merge(projectId, conversationId, branchId, request);
    }
}
