package com.contextflow.admin.template.controller;

import com.contextflow.admin.template.dto.AdminTemplateCreateRequest;
import com.contextflow.admin.template.dto.AdminTemplatePatchRequest;
import com.contextflow.admin.template.dto.IntelligenceTemplateResponse;
import com.contextflow.admin.template.dto.IntelligenceTemplateType;
import com.contextflow.admin.template.service.IntelligenceTemplateService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/templates")
@RequiredArgsConstructor
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
@ApiResponse(
        responseCode = "403",
        description = "FORBIDDEN",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class AdminTemplateController {

    private final IntelligenceTemplateService service;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Intelligence templates list",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public List<IntelligenceTemplateResponse> list(
            @RequestParam(required = false) IntelligenceTemplateType templateType) {
        return service.listForAdmin(templateType);
    }

    @GetMapping("/{id}")
    @ApiResponse(
            responseCode = "200",
            description = "Intelligence template detail",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "404",
            description = "RESOURCE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public IntelligenceTemplateResponse get(@PathVariable UUID id) {
        return service.getForAdmin(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(
            responseCode = "201",
            description = "Intelligence template created",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public IntelligenceTemplateResponse create(
            @Valid @RequestBody AdminTemplateCreateRequest request) {
        return service.create(request);
    }

    @PatchMapping("/{id}")
    @ApiResponse(
            responseCode = "200",
            description = "Intelligence template updated",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    @ApiResponse(
            responseCode = "404",
            description = "RESOURCE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public IntelligenceTemplateResponse patch(
            @PathVariable UUID id, @Valid @RequestBody AdminTemplatePatchRequest request) {
        return service.patch(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(responseCode = "204", description = "Intelligence template deleted")
    @ApiResponse(
            responseCode = "404",
            description = "RESOURCE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
