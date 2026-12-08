package com.contextflow.admin.prompt.controller;

import com.contextflow.admin.prompt.dto.AdminPromptTemplateCreateRequest;
import com.contextflow.admin.prompt.dto.AdminPromptTemplateResponse;
import com.contextflow.admin.prompt.dto.PromptTaskType;
import com.contextflow.admin.prompt.service.AdminPromptTemplateService;
import com.contextflow.common.api.ErrorEnvelope;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/prompt-templates")
@RequiredArgsConstructor
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
@ApiResponse(
        responseCode = "403",
        description = "FORBIDDEN",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class AdminPromptTemplateController {

    private final AdminPromptTemplateService service;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Prompt templates list",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public List<AdminPromptTemplateResponse> list(
            @RequestParam(required = false) PromptTaskType taskType,
            @RequestParam(required = false) Boolean activeOnly) {
        return service.list(taskType, activeOnly);
    }

    @GetMapping("/{id}")
    @ApiResponse(
            responseCode = "200",
            description = "Prompt template detail",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "404",
            description = "RESOURCE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminPromptTemplateResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(
            responseCode = "201",
            description = "Prompt template version created",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminPromptTemplateResponse create(
            @Valid @RequestBody AdminPromptTemplateCreateRequest request) {
        return service.create(request);
    }

    @PostMapping("/{id}/activate")
    @ApiResponse(
            responseCode = "200",
            description = "Prompt template version activated",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "404",
            description = "RESOURCE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminPromptTemplateResponse activate(@PathVariable UUID id) {
        return service.activate(id);
    }
}
