package com.contextflow.ai.controller;

import com.contextflow.ai.dto.ChatAcceptedResponse;
import com.contextflow.ai.dto.ChatCreateRequest;
import com.contextflow.ai.service.ChatOrchestratorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class ChatController {
    private final ChatOrchestratorService chatOrchestratorService;

    @PostMapping("/chat-requests")
    public ResponseEntity<ChatAcceptedResponse> createChatRequest(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody ChatCreateRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(chatOrchestratorService.acceptChatRequest(idempotencyKey, request));
    }
}
