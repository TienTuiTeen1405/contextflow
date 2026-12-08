package com.contextflow.admin.quota.controller;

import com.contextflow.admin.quota.dto.AdminQuotaLimitResponse;
import com.contextflow.admin.quota.dto.AdminQuotaLimitUpsertRequest;
import com.contextflow.admin.quota.dto.QuotaScopeType;
import com.contextflow.admin.quota.service.AdminQuotaLimitService;
import com.contextflow.common.api.ErrorEnvelope;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/quota-limits")
@RequiredArgsConstructor
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
@ApiResponse(
        responseCode = "403",
        description = "FORBIDDEN",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class AdminQuotaLimitController {

    private final AdminQuotaLimitService service;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Configured quota limits",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public List<AdminQuotaLimitResponse> list(
            @RequestParam(required = false) QuotaScopeType scopeType,
            @RequestParam(required = false) UUID scopeId) {
        return service.list(scopeType, scopeId);
    }

    @PutMapping
    @ApiResponse(
            responseCode = "200",
            description = "Quota limit saved",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    @ApiResponse(
            responseCode = "404",
            description = "RESOURCE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminQuotaLimitResponse upsert(
            @Valid @RequestBody AdminQuotaLimitUpsertRequest request) {
        return service.upsert(request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(responseCode = "204", description = "Quota limit deleted")
    @ApiResponse(
            responseCode = "404",
            description = "RESOURCE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
