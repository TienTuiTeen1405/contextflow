package com.contextflow.project.service;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.project.dto.ProjectIntelligenceResponse;
import com.contextflow.project.dto.ProjectIntelligenceUpdateRequest;
import com.contextflow.project.dto.ProjectRuleCreateRequest;
import com.contextflow.project.dto.ProjectRulePatchRequest;
import com.contextflow.project.dto.ProjectRuleResponse;
import com.contextflow.project.dto.ProjectSkillCreateRequest;
import com.contextflow.project.dto.ProjectSkillPatchRequest;
import com.contextflow.project.dto.ProjectSkillResponse;
import com.contextflow.project.entity.Project;
import com.contextflow.project.entity.ProjectRule;
import com.contextflow.project.entity.ProjectSkill;
import com.contextflow.project.mapper.ProjectIntelligenceMapper;
import com.contextflow.project.repository.ProjectRuleRepository;
import com.contextflow.project.repository.ProjectSkillRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectIntelligenceService {
    private final ProjectService projects;
    private final ProjectRuleRepository rules;
    private final ProjectSkillRepository skills;
    private final ProjectIntelligenceMapper mapper;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProjectIntelligenceResponse get(UUID projectId) {
        return readIntelligence(projects.requireAccessible(projectId));
    }

    public ProjectIntelligenceResponse update(
            UUID projectId, ProjectIntelligenceUpdateRequest request) {
        Project project = projects.requireAccessibleForUpdate(projectId);
        mapper.update(request, project);
        return readIntelligence(project);
    }

    private ProjectIntelligenceResponse readIntelligence(Project project) {
        UUID projectId = project.getId();
        return mapper.toResponse(
                project,
                rules.findByProjectIdOrderByEnforcementLevelAscPriorityAscIdAsc(projectId),
                skills.findByProjectIdOrderByPriorityAscIdAsc(projectId));
    }

    public ProjectRuleResponse createRule(UUID projectId, ProjectRuleCreateRequest request) {
        projects.requireAccessibleForUpdate(projectId);
        return mapper.toResponse(rules.save(mapper.create(projectId, request)));
    }

    public ProjectRuleResponse patchRule(
            UUID projectId, UUID ruleId, ProjectRulePatchRequest request) {
        projects.requireAccessibleForUpdate(projectId);
        ProjectRule rule = requireRule(projectId, ruleId);
        mapper.update(request, rule);
        return mapper.toResponse(rule);
    }

    public void deleteRule(UUID projectId, UUID ruleId) {
        projects.requireAccessibleForUpdate(projectId);
        rules.delete(requireRule(projectId, ruleId));
    }

    private ProjectRule requireRule(UUID projectId, UUID ruleId) {
        return rules.findByIdAndProjectId(ruleId, projectId).orElseThrow(ApiProblem::missing);
    }

    public ProjectSkillResponse createSkill(UUID projectId, ProjectSkillCreateRequest request) {
        projects.requireAccessibleForUpdate(projectId);
        return mapper.toResponse(skills.save(mapper.create(projectId, request)));
    }

    public ProjectSkillResponse patchSkill(
            UUID projectId, UUID skillId, ProjectSkillPatchRequest request) {
        projects.requireAccessibleForUpdate(projectId);
        ProjectSkill skill = requireSkill(projectId, skillId);
        mapper.update(request, skill);
        return mapper.toResponse(skill);
    }

    public void deleteSkill(UUID projectId, UUID skillId) {
        projects.requireAccessibleForUpdate(projectId);
        skills.delete(requireSkill(projectId, skillId));
    }

    private ProjectSkill requireSkill(UUID projectId, UUID skillId) {
        return skills.findByIdAndProjectId(skillId, projectId).orElseThrow(ApiProblem::missing);
    }
}
