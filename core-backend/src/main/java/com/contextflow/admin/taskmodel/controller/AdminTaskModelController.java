package com.contextflow.admin.taskmodel.controller;

import com.contextflow.admin.taskmodel.dto.AdminTaskModelResponse;
import com.contextflow.admin.taskmodel.dto.AdminTaskModelUpdateRequest;
import com.contextflow.admin.taskmodel.service.AdminTaskModelService;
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
@RequestMapping("/api/v1/admin/task-models")
@RequiredArgsConstructor
@ApiResponse(
        responseCode = "401",
        description = "UNAUTHENTICATED",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
@ApiResponse(
        responseCode = "403",
        description = "FORBIDDEN",
        content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
public class AdminTaskModelController {

    private final AdminTaskModelService service;

    @GetMapping
    @ApiResponse(
            responseCode = "200",
            description = "Task model registry",
            useReturnTypeSchema = true)
    public List<AdminTaskModelResponse> getTaskModels() {
        return service.getTaskModels();
    }

    @PutMapping("/{taskType}")
    @ApiResponse(
            responseCode = "200",
            description = "Task model configuration updated",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "VALIDATION_ERROR",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Task type not found",
            content = @Content(schema = @Schema(implementation = ErrorEnvelope.class)))
    public AdminTaskModelResponse updateTaskModel(
            @PathVariable String taskType,
            @Valid @RequestBody AdminTaskModelUpdateRequest request) {

        return service.updateTaskModel(
                taskType, request.getPrimaryModel(), request.getFallbackModel());
    }
}
