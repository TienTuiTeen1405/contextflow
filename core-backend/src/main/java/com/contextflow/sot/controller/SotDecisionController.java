package com.contextflow.sot.controller;

import com.contextflow.sot.dto.SotDecisionCreateRequest;
import com.contextflow.sot.dto.SotDecisionListResponse;
import com.contextflow.sot.dto.SotDecisionResponse;
import com.contextflow.sot.service.SotDecisionService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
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
@RequestMapping("/api/v1/projects/{projectId}/sot-decisions")
@RequiredArgsConstructor
@Validated
public class SotDecisionController {
    private final SotDecisionService sotDecisions;

    @GetMapping
    public SotDecisionListResponse list(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "false") boolean includeHistorical) {
        return sotDecisions.list(projectId, includeHistorical);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SotDecisionResponse create(
            @PathVariable UUID projectId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody SotDecisionCreateRequest request) {
        return sotDecisions.create(projectId, idempotencyKey, request);
    }

    @PostMapping("/{decisionId}/supersede")
    @ResponseStatus(HttpStatus.CREATED)
    public SotDecisionResponse supersede(
            @PathVariable UUID projectId,
            @PathVariable UUID decisionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody SotDecisionCreateRequest request) {
        return sotDecisions.supersede(projectId, decisionId, idempotencyKey, request);
    }

    @PostMapping("/{decisionId}/revoke")
    public SotDecisionResponse revoke(
            @PathVariable UUID projectId,
            @PathVariable UUID decisionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return sotDecisions.revoke(projectId, decisionId, idempotencyKey);
    }
}
