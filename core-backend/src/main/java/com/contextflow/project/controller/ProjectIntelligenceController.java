package com.contextflow.project.controller;

import com.contextflow.project.dto.ProjectIntelligenceResponse;
import com.contextflow.project.dto.ProjectIntelligenceUpdateRequest;
import com.contextflow.project.dto.ProjectRuleCreateRequest;
import com.contextflow.project.dto.ProjectRulePatchRequest;
import com.contextflow.project.dto.ProjectRuleResponse;
import com.contextflow.project.dto.ProjectSkillCreateRequest;
import com.contextflow.project.dto.ProjectSkillPatchRequest;
import com.contextflow.project.dto.ProjectSkillResponse;
import com.contextflow.project.service.ProjectIntelligenceService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@RequiredArgsConstructor
public class ProjectIntelligenceController {
    private final ProjectIntelligenceService intelligence;

    @GetMapping("/intelligence")
    public ProjectIntelligenceResponse get(@PathVariable UUID projectId) {
        return intelligence.get(projectId);
    }

    @PutMapping("/intelligence")
    public ProjectIntelligenceResponse update(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectIntelligenceUpdateRequest request) {
        return intelligence.update(projectId, request);
    }

    @PostMapping("/rules")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectRuleResponse createRule(
            @PathVariable UUID projectId, @Valid @RequestBody ProjectRuleCreateRequest request) {
        return intelligence.createRule(projectId, request);
    }

    @PatchMapping("/rules/{ruleId}")
    public ProjectRuleResponse patchRule(
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId,
            @Valid @RequestBody ProjectRulePatchRequest request) {
        return intelligence.patchRule(projectId, ruleId, request);
    }

    @DeleteMapping("/rules/{ruleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRule(@PathVariable UUID projectId, @PathVariable UUID ruleId) {
        intelligence.deleteRule(projectId, ruleId);
    }

    @PostMapping("/skills")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectSkillResponse createSkill(
            @PathVariable UUID projectId, @Valid @RequestBody ProjectSkillCreateRequest request) {
        return intelligence.createSkill(projectId, request);
    }

    @PatchMapping("/skills/{skillId}")
    public ProjectSkillResponse patchSkill(
            @PathVariable UUID projectId,
            @PathVariable UUID skillId,
            @Valid @RequestBody ProjectSkillPatchRequest request) {
        return intelligence.patchSkill(projectId, skillId, request);
    }

    @DeleteMapping("/skills/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSkill(@PathVariable UUID projectId, @PathVariable UUID skillId) {
        intelligence.deleteSkill(projectId, skillId);
    }
}
