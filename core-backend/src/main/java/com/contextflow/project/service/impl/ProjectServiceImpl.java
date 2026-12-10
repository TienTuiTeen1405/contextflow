package com.contextflow.project.service.impl;

import com.contextflow.admin.template.dto.IntelligenceTemplateResponse;
import com.contextflow.admin.template.dto.IntelligenceTemplateType;
import com.contextflow.admin.template.repository.IntelligenceTemplateRepository;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.knowledge.service.IndexGenerationBootstrap;
import com.contextflow.project.dto.ProjectCreateRequest;
import com.contextflow.project.dto.ProjectPatchRequest;
import com.contextflow.project.dto.ProjectResponse;
import com.contextflow.project.dto.ProjectStatus;
import com.contextflow.project.dto.ProjectsPageResponse;
import com.contextflow.project.dto.RuleEnforcementLevel;
import com.contextflow.project.entity.Project;
import com.contextflow.project.entity.ProjectRule;
import com.contextflow.project.entity.ProjectSkill;
import com.contextflow.project.mapper.ProjectMapper;
import com.contextflow.project.repository.ProjectRepository;
import com.contextflow.project.repository.ProjectRuleRepository;
import com.contextflow.project.repository.ProjectSkillRepository;
import com.contextflow.project.service.ProjectService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectServiceImpl implements ProjectService {
    private static final List<ProjectStatus> VISIBLE =
            List.of(ProjectStatus.ACTIVE, ProjectStatus.ARCHIVED);
    private static final Sort LIST_ORDER =
            Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"));

    private final ProjectRepository projects;
    private final CurrentUserProvider currentUserProvider;
    private final IndexGenerationBootstrap indexGenerationBootstrap;
    private final ProjectMapper mapper;
    private final IntelligenceTemplateRepository intelligenceTemplates;
    private final ProjectRuleRepository projectRules;
    private final ProjectSkillRepository projectSkills;

    @Override
    public ProjectsPageResponse list(int page, int size, ProjectStatus status) {
        UUID owner = currentUserProvider.getCurrentUserId();
        PageRequest pageable = PageRequest.of(page, size, LIST_ORDER);
        if (status != null && !VISIBLE.contains(status)) {
            return new ProjectsPageResponse(Page.empty(pageable));
        }
        Page<Project> result =
                projects.findByOwnerUserIdAndStatusIn(
                        owner, status == null ? VISIBLE : List.of(status), pageable);
        return new ProjectsPageResponse(result.map(mapper::toResponse));
    }

    @Override
    @Transactional
    public ProjectResponse create(ProjectCreateRequest request) {
        ResolvedTemplates resolved =
                resolveTemplates(request.getRuleTemplateIds(), request.getSkillTemplateIds());
        Project project = mapper.toEntity(request);
        project.setOwnerUserId(currentUserProvider.getCurrentUserId());
        Instant now = Instant.now();
        project.setCreatedAt(now);
        project.setUpdatedAt(now);
        // The bootstrap uses JDBC and its foreign key needs the JPA insert to be flushed.
        projects.saveAndFlush(project);
        indexGenerationBootstrap.initializeForProject(project.getId());
        copyTemplates(project.getId(), resolved);
        return mapper.toResponse(project);
    }

    @Override
    public ProjectResponse get(UUID projectId) {
        return mapper.toResponse(requireAccessible(projectId));
    }

    @Override
    public Project requireAccessible(UUID projectId) {
        UUID owner = currentUserProvider.getCurrentUserId();
        return requireAccessible(projects.findByIdAndOwnerUserId(projectId, owner));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Project requireAccessibleForUpdate(UUID projectId) {
        UUID owner = currentUserProvider.getCurrentUserId();
        return requireAccessible(projects.findForUpdateByIdAndOwnerUserId(projectId, owner));
    }

    @Override
    @Transactional
    public ProjectResponse patch(UUID projectId, ProjectPatchRequest request) {
        Project project = requireAccessibleForUpdate(projectId);
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw ApiProblem.invalid("Archived projects cannot be edited.");
        }
        boolean hasTemplates =
                (request.getRuleTemplateIds() != null && !request.getRuleTemplateIds().isEmpty())
                        || (request.getSkillTemplateIds() != null
                                && !request.getSkillTemplateIds().isEmpty());
        if (request.getName() == null && !request.hasDescription() && !hasTemplates) {
            throw ApiProblem.invalid("Provide a name, description, or templates to apply.");
        }
        if (request.getName() != null && request.getName().isBlank()) {
            throw ApiProblem.invalid("Project name must not be blank.");
        }
        ResolvedTemplates resolved =
                resolveTemplates(request.getRuleTemplateIds(), request.getSkillTemplateIds());
        mapper.update(request, project);
        copyTemplates(project.getId(), resolved);
        project.setUpdatedAt(Instant.now());
        return mapper.toResponse(project);
    }

    private ResolvedTemplates resolveTemplates(
            List<UUID> ruleTemplateIds, List<UUID> skillTemplateIds) {
        List<IntelligenceTemplateResponse> rules =
                resolveTemplatesByType(
                        ruleTemplateIds,
                        IntelligenceTemplateType.PROJECT_RULE,
                        "Referenced rule template does not exist: ",
                        "Template is not a PROJECT_RULE: ");
        List<IntelligenceTemplateResponse> skills =
                resolveTemplatesByType(
                        skillTemplateIds,
                        IntelligenceTemplateType.PROJECT_SKILL,
                        "Referenced skill template does not exist: ",
                        "Template is not a PROJECT_SKILL: ");
        return new ResolvedTemplates(rules, skills);
    }

    private List<IntelligenceTemplateResponse> resolveTemplatesByType(
            List<UUID> requestedIds,
            IntelligenceTemplateType expectedType,
            String missingMessagePrefix,
            String mismatchMessagePrefix) {
        if (requestedIds == null || requestedIds.isEmpty()) {
            return List.of();
        }
        Set<UUID> deduplicated = new LinkedHashSet<>(requestedIds);
        Map<UUID, IntelligenceTemplateResponse> byId =
                intelligenceTemplates.findAllByIds(deduplicated).stream()
                        .collect(
                                Collectors.toMap(
                                        IntelligenceTemplateResponse::getId, Function.identity()));
        List<IntelligenceTemplateResponse> resolved = new ArrayList<>(deduplicated.size());
        for (UUID id : deduplicated) {
            IntelligenceTemplateResponse template = byId.get(id);
            if (template == null) {
                throw ApiProblem.invalid(missingMessagePrefix + id);
            }
            if (template.getTemplateType() != expectedType) {
                throw ApiProblem.invalid(mismatchMessagePrefix + id);
            }
            resolved.add(template);
        }
        return resolved;
    }

    private void copyTemplates(UUID projectId, ResolvedTemplates resolved) {
        if (!resolved.rules().isEmpty()) {
            List<ProjectRule> copies = new ArrayList<>(resolved.rules().size());
            for (IntelligenceTemplateResponse template : resolved.rules()) {
                ProjectRule rule = new ProjectRule();
                rule.setProjectId(projectId);
                rule.setName(template.getName());
                rule.setContent(template.getContent());
                rule.setEnforcementLevel(
                        template.getDefaultEnforcementLevel() != null
                                ? template.getDefaultEnforcementLevel()
                                : RuleEnforcementLevel.OVERRIDABLE);
                rule.setPriority(100);
                rule.setEnabled(true);
                copies.add(rule);
            }
            projectRules.saveAll(copies);
        }
        if (!resolved.skills().isEmpty()) {
            List<ProjectSkill> copies = new ArrayList<>(resolved.skills().size());
            for (IntelligenceTemplateResponse template : resolved.skills()) {
                ProjectSkill skill = new ProjectSkill();
                skill.setProjectId(projectId);
                skill.setName(template.getName());
                skill.setDescription(template.getDescription());
                skill.setContent(template.getContent());
                skill.setPriority(100);
                skill.setEnabled(true);
                copies.add(skill);
            }
            projectSkills.saveAll(copies);
        }
    }

    private record ResolvedTemplates(
            List<IntelligenceTemplateResponse> rules, List<IntelligenceTemplateResponse> skills) {}

    private Project requireAccessible(Optional<Project> result) {
        Project project =
                result.filter(p -> p.getStatus() != ProjectStatus.DELETED)
                        .orElseThrow(ApiProblem::missing);
        if (project.getStatus() == ProjectStatus.DELETING) {
            throw new ApiProblem(ErrorCode.PROJECT_DELETING, "Project is being deleted.");
        }
        return project;
    }
}
