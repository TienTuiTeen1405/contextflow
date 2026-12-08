package com.contextflow.admin.settings.controller;

import com.contextflow.admin.settings.dto.AdminPlatformSettingResponse;
import com.contextflow.admin.settings.dto.AdminPlatformSettingUpdateRequest;
import com.contextflow.admin.settings.service.AdminPlatformSettingsService;
import com.contextflow.common.api.ErrorEnvelope;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/settings")
@RequiredArgsConstructor
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
@ApiResponse(
        responseCode = "403",
        description = "FORBIDDEN",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class AdminPlatformSettingsController {

    private final AdminPlatformSettingsService service;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Platform settings",
            useReturnTypeSchema = true)
    public List<AdminPlatformSettingResponse> listSettings() {
        return service.listSettings();
    }

    @PutMapping("/{key}")
    @ApiResponse(
            responseCode = "200",
            description = "Platform setting updated",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminPlatformSettingResponse updateSetting(
            @PathVariable String key,
            @Valid @RequestBody AdminPlatformSettingUpdateRequest request) {
        return service.updateSetting(key, request);
    }
}
