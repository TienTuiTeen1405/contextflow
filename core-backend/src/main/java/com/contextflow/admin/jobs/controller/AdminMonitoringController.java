package com.contextflow.admin.jobs.controller;

import com.contextflow.admin.jobs.dto.AdminAiJobsPageResponse;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxPageResponse;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxResumeRequest;
import com.contextflow.admin.jobs.dto.AdminEmbeddingOutboxResumeResponse;
import com.contextflow.admin.jobs.service.AdminMonitoringService;
import com.contextflow.common.api.ErrorEnvelope;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Validated
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
@ApiResponse(
        responseCode = "403",
        description = "FORBIDDEN",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class AdminMonitoringController {

    private final AdminMonitoringService service;

    @GetMapping("/jobs")
    @ApiResponse(responseCode = "200", description = "AI jobs page", useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminAiJobsPageResponse listJobs(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String jobType,
            @RequestParam(required = false) UUID projectId) {
        return service.listAiJobs(page, size, status, jobType, projectId);
    }

    @GetMapping("/embedding-outbox")
    @ApiResponse(
            responseCode = "200",
            description = "Embedding outbox page",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminEmbeddingOutboxPageResponse listEmbeddingOutbox(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID projectId) {
        return service.listEmbeddingOutbox(page, size, status, projectId);
    }

    @PostMapping("/embedding-outbox/resume")
    @ApiResponse(
            responseCode = "200",
            description = "Blocked embedding outbox rows resumed",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminEmbeddingOutboxResumeResponse resumeBlockedOutbox(
            @Valid @RequestBody(required = false) AdminEmbeddingOutboxResumeRequest request) {
        return service.resumeBlockedOutbox(request);
    }
}
