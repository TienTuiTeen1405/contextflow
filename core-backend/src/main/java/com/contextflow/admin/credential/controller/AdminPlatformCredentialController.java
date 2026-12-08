package com.contextflow.admin.credential.controller;

import com.contextflow.admin.credential.dto.AdminPlatformCredentialResponse;
import com.contextflow.admin.credential.dto.AdminPlatformCredentialUpsertRequest;
import com.contextflow.admin.credential.dto.AdminPlatformCredentialVerifyRequest;
import com.contextflow.admin.credential.service.AdminPlatformCredentialService;
import com.contextflow.common.api.CorrelationIdFilter;
import com.contextflow.common.api.ErrorEnvelope;
import com.contextflow.credential.dto.CredentialVerifyResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/platform-credential")
@RequiredArgsConstructor
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
@ApiResponse(
        responseCode = "403",
        description = "FORBIDDEN",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class AdminPlatformCredentialController {

    private final AdminPlatformCredentialService service;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Platform Credential status",
            useReturnTypeSchema = true)
    public AdminPlatformCredentialResponse get() {
        return service.get();
    }

    @PostMapping("/verify")
    @ApiResponse(
            responseCode = "200",
            description = "Verification result",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    @ApiResponse(
            responseCode = "503",
            description = "PROVIDER_UNAVAILABLE",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public CredentialVerifyResponse verify(
            @Valid @RequestBody AdminPlatformCredentialVerifyRequest request,
            @RequestAttribute(CorrelationIdFilter.ATTRIBUTE) String correlationId) {
        return service.verify(request, UUID.fromString(correlationId));
    }

    @PutMapping
    @ApiResponse(
            responseCode = "200",
            description = "Platform Credential configured",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    @ApiResponse(
            responseCode = "503",
            description = "PLATFORM_CREDENTIAL_UNAVAILABLE or PROVIDER_UNAVAILABLE",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminPlatformCredentialResponse upsert(
            @Valid @RequestBody AdminPlatformCredentialUpsertRequest request,
            @RequestAttribute(CorrelationIdFilter.ATTRIBUTE) String correlationId) {
        return service.upsert(request, UUID.fromString(correlationId));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(responseCode = "204", description = "Platform Credential removed or absent")
    public void delete() {
        service.delete();
    }
}
