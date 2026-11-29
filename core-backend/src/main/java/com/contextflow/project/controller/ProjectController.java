package com.contextflow.project.controller;

import com.contextflow.project.dto.ProjectCreateRequest;
import com.contextflow.project.dto.ProjectPatchRequest;
import com.contextflow.project.dto.ProjectResponse;
import com.contextflow.project.dto.ProjectStatus;
import com.contextflow.project.dto.ProjectsPageResponse;
import com.contextflow.project.service.ProjectService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.beans.PropertyEditorSupport;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
@Validated
public class ProjectController {
    private final ProjectService projects;

    @InitBinder("projectId")
    void bindProjectId(WebDataBinder binder) {
        binder.registerCustomEditor(
                UUID.class,
                new PropertyEditorSupport() {
                    @Override
                    public void setAsText(String text) {
                        UUID id = UUID.fromString(text);
                        // UUID.fromString also accepts shortened groups such as 1-1-1-1-1.
                        if (!id.toString().equalsIgnoreCase(text)) {
                            throw new IllegalArgumentException("Expected a canonical UUID.");
                        }
                        setValue(id);
                    }
                });
    }

    @GetMapping
    public ProjectsPageResponse list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) ProjectStatus status) {
        return projects.list(page, size, status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse create(@Valid @RequestBody ProjectCreateRequest request) {
        return projects.create(request);
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@PathVariable UUID projectId) {
        return projects.get(projectId);
    }

    @PatchMapping("/{projectId}")
    public ProjectResponse patch(
            @PathVariable UUID projectId, @Valid @RequestBody ProjectPatchRequest request) {
        return projects.patch(projectId, request);
    }
}
