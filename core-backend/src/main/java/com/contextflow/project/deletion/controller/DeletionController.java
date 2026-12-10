package com.contextflow.project.deletion.controller;

import com.contextflow.project.deletion.dto.ConfirmDeletionKnowledgeRequest;
import com.contextflow.project.deletion.dto.DeletionAcceptedResponse;
import com.contextflow.project.deletion.dto.DeletionSessionResponse;
import com.contextflow.project.deletion.dto.DeletionSkipRequest;
import com.contextflow.project.deletion.dto.ProjectDeletionPreviewResponse;
import com.contextflow.project.deletion.dto.ProjectDeletionRequest;
import com.contextflow.project.deletion.service.DeletionExecutionService;
import com.contextflow.project.deletion.service.DeletionSessionService;
import com.contextflow.project.deletion.service.ProjectDeletionService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@RequiredArgsConstructor
public class DeletionController {
    private final ProjectDeletionService projectDeletionService;
    private final DeletionSessionService deletionSessionService;
    private final DeletionExecutionService deletionExecutionService;

    @GetMapping("/deletion-preview")
    public ProjectDeletionPreviewResponse previewProjectDeletion(@PathVariable UUID projectId) {
        return projectDeletionService.preview(projectId);
    }

    @DeleteMapping
    public ResponseEntity<DeletionAcceptedResponse> deleteProject(
            @PathVariable UUID projectId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody ProjectDeletionRequest request) {
        return ResponseEntity.accepted()
                .body(projectDeletionService.initiateDelete(projectId, idempotencyKey, request));
    }

    @PostMapping("/conversations/{conversationId}/stages/{stageId}/deletion-sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public DeletionSessionResponse startMainStageDeletion(
            @PathVariable UUID projectId,
            @PathVariable UUID conversationId,
            @PathVariable UUID stageId) {
        return deletionSessionService.startMainStageSession(projectId, conversationId, stageId);
    }

    @PostMapping("/conversations/{conversationId}/deletion-sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public DeletionSessionResponse startConversationDeletion(
            @PathVariable UUID projectId, @PathVariable UUID conversationId) {
        return deletionSessionService.startConversationSession(projectId, conversationId);
    }

    @GetMapping("/deletion-sessions/{sessionId}")
    public DeletionSessionResponse getDeletionSession(
            @PathVariable UUID projectId, @PathVariable UUID sessionId) {
        return deletionSessionService.getSession(projectId, sessionId);
    }

    @PostMapping("/deletion-sessions/{sessionId}/stages/{stageId}/retry")
    public DeletionSessionResponse retryStageCondensation(
            @PathVariable UUID projectId,
            @PathVariable UUID sessionId,
            @PathVariable UUID stageId) {
        return deletionSessionService.retryStage(projectId, sessionId, stageId);
    }

    @PostMapping("/deletion-sessions/{sessionId}/stages/{stageId}/confirm-knowledge")
    public DeletionSessionResponse confirmStageKnowledge(
            @PathVariable UUID projectId,
            @PathVariable UUID sessionId,
            @PathVariable UUID stageId,
            @Valid @RequestBody ConfirmDeletionKnowledgeRequest request) {
        return deletionSessionService.confirmKnowledge(projectId, sessionId, stageId, request);
    }

    @PostMapping("/deletion-sessions/{sessionId}/stages/{stageId}/skip")
    public DeletionSessionResponse skipStage(
            @PathVariable UUID projectId,
            @PathVariable UUID sessionId,
            @PathVariable UUID stageId,
            @Valid @RequestBody DeletionSkipRequest request) {
        return deletionSessionService.skipStage(projectId, sessionId, stageId, request);
    }

    @PostMapping("/deletion-sessions/{sessionId}/cancel")
    public DeletionSessionResponse cancelDeletionSession(
            @PathVariable UUID projectId, @PathVariable UUID sessionId) {
        return deletionSessionService.cancelSession(projectId, sessionId);
    }

    @PostMapping("/deletion-sessions/{sessionId}/execute")
    public DeletionSessionResponse executeDeletionSession(
            @PathVariable UUID projectId,
            @PathVariable UUID sessionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return deletionExecutionService.executeSession(projectId, sessionId, idempotencyKey);
    }
}
