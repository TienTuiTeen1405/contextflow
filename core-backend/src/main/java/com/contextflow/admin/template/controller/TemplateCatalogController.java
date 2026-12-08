package com.contextflow.admin.template.controller;

import com.contextflow.admin.template.dto.IntelligenceTemplateResponse;
import com.contextflow.admin.template.dto.IntelligenceTemplateType;
import com.contextflow.admin.template.service.IntelligenceTemplateService;
import com.contextflow.common.api.ErrorEnvelope;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/templates")
@RequiredArgsConstructor
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class TemplateCatalogController {

    private final IntelligenceTemplateService service;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Active intelligence templates for copy-on-create",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public List<IntelligenceTemplateResponse> list(
            @RequestParam(required = false) IntelligenceTemplateType templateType) {
        return service.listForUser(templateType);
    }
}
