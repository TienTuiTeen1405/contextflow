package com.contextflow.admin.encryption.controller;

import com.contextflow.admin.encryption.dto.KekRotationJobResponse;
import com.contextflow.admin.encryption.service.KekRotationService;
import com.contextflow.common.api.CorrelationIdFilter;
import com.contextflow.common.api.ErrorEnvelope;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/encryption")
@RequiredArgsConstructor
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
@ApiResponse(
        responseCode = "403",
        description = "FORBIDDEN",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class KekRotationController {

    private final KekRotationService service;

    @PostMapping("/rotate-kek")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @ApiResponse(
            responseCode = "202",
            description = "KEK rotation job queued or already active",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "503",
            description = "PROVIDER_UNAVAILABLE",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public KekRotationJobResponse rotate(
            @RequestAttribute(CorrelationIdFilter.ATTRIBUTE) String correlationId) {
        return service.enqueueRotation(UUID.fromString(correlationId));
    }

    @GetMapping("/rotate-kek/{jobId}")
    @ApiResponse(
            responseCode = "200",
            description = "KEK rotation job status",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "404",
            description = "RESOURCE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public KekRotationJobResponse getJob(@PathVariable UUID jobId) {
        return service.getJob(jobId);
    }
}
