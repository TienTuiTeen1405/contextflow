package com.contextflow.ai.controller;

import com.contextflow.ai.dto.CancelResultResponse;
import com.contextflow.ai.dto.ChatAcceptedResponse;
import com.contextflow.ai.dto.ChatCreateRequest;
import com.contextflow.ai.dto.RequestStatusResponse;
import com.contextflow.ai.service.ChatOrchestratorService;
import com.contextflow.ai.service.ChatSseService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class ChatController {
    private final ChatOrchestratorService chatOrchestratorService;
    private final ChatSseService chatSseService;

    @PostMapping("/chat-requests")
    public ResponseEntity<ChatAcceptedResponse> createChatRequest(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody ChatCreateRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(chatOrchestratorService.acceptChatRequest(idempotencyKey, request));
    }

    @GetMapping("/requests/{requestId}")
    public RequestStatusResponse getChatRequestStatus(@PathVariable UUID requestId) {
        return chatOrchestratorService.getRequestStatus(requestId);
    }

    @GetMapping(path = "/requests/{requestId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> streamChatRequestEvents(
            @PathVariable UUID requestId,
            @RequestParam(name = "cursor", required = false) String cursor,
            @RequestHeader(name = "Last-Event-ID", required = false) String lastEventId) {
        SseEmitter emitter = chatSseService.streamEvents(requestId, cursor, lastEventId);
        return ResponseEntity.ok()
                .header("Cache-Control", "no-cache, no-transform")
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }

    @PostMapping("/requests/{requestId}/cancel")
    public CancelResultResponse cancelChatRequest(@PathVariable UUID requestId) {
        return chatOrchestratorService.cancelChatRequest(requestId);
    }
}
