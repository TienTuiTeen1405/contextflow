package com.contextflow.knowledge.controller;

import com.contextflow.knowledge.dto.KnowledgeItemDetailResponse;
import com.contextflow.knowledge.dto.KnowledgeItemListResponse;
import com.contextflow.knowledge.dto.PromoteQuoteRequest;
import com.contextflow.knowledge.service.KnowledgeItemService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@RequiredArgsConstructor
@Validated
public class KnowledgeItemController {
    private final KnowledgeItemService knowledgeItems;

    @GetMapping("/knowledge-items")
    public KnowledgeItemListResponse list(
            @PathVariable UUID projectId,
            @RequestParam(required = false) String itemType,
            @RequestParam(required = false) String query) {
        return knowledgeItems.list(projectId, itemType, query);
    }

    @GetMapping("/knowledge-items/{itemId}")
    public KnowledgeItemDetailResponse get(
            @PathVariable UUID projectId, @PathVariable UUID itemId) {
        return knowledgeItems.get(projectId, itemId);
    }

    @DeleteMapping("/knowledge-items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID projectId, @PathVariable UUID itemId) {
        knowledgeItems.softDelete(projectId, itemId);
    }

    @PostMapping("/quotes/{quoteRefId}/promote")
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeItemDetailResponse promoteQuote(
            @PathVariable UUID projectId,
            @PathVariable UUID quoteRefId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PromoteQuoteRequest request) {
        return knowledgeItems.promoteQuote(projectId, quoteRefId, idempotencyKey, request);
    }
}
