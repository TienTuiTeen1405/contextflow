package com.contextflow.context.controller;

import com.contextflow.context.dto.ContextBoxListResponse;
import com.contextflow.context.dto.DualPaneSourceResponse;
import com.contextflow.context.dto.MainReferenceCandidatesResponse;
import com.contextflow.context.dto.ProjectSearchResponse;
import com.contextflow.context.service.WorkspaceNavigationService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@RequiredArgsConstructor
@Validated
public class WorkspaceNavigationController {
    private final WorkspaceNavigationService navigation;

    @GetMapping("/context-box")
    public ContextBoxListResponse listContextBox(
            @PathVariable UUID projectId, @RequestParam(required = false) UUID conversationId) {
        return navigation.listContextBox(projectId, conversationId);
    }

    @GetMapping("/search")
    public ProjectSearchResponse search(
            @PathVariable UUID projectId,
            @RequestParam("q") @NotBlank String query,
            @RequestParam(required = false) List<String> types,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
        return navigation.search(projectId, query, types, limit);
    }

    @GetMapping("/conversations/{convId}/main-reference-candidates")
    public MainReferenceCandidatesResponse listMainReferenceCandidates(
            @PathVariable UUID projectId, @PathVariable UUID convId) {
        return navigation.listMainReferenceCandidates(projectId, convId);
    }

    @GetMapping("/sources/{sourceKind}/{sourceId}")
    public DualPaneSourceResponse getDualPaneSource(
            @PathVariable UUID projectId,
            @PathVariable String sourceKind,
            @PathVariable UUID sourceId) {
        return navigation.getDualPaneSource(projectId, sourceKind, sourceId);
    }
}
