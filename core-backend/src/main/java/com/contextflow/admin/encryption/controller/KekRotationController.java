package com.contextflow.admin.encryption.controller;

import com.contextflow.admin.encryption.dto.KekRotationResponse;
import com.contextflow.admin.encryption.service.KekRotationService;
import com.contextflow.common.api.ErrorEnvelope;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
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
    @ApiResponse(
            responseCode = "200",
            description = "KEK rotation completed",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "503",
            description = "PROVIDER_UNAVAILABLE",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public KekRotationResponse rotate() {
        return service.rotate();
    }
}
