package com.contextflow.project.service.impl;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.knowledge.service.IndexGenerationBootstrap;
import com.contextflow.project.dto.ProjectCreateRequest;
import com.contextflow.project.dto.ProjectPatchRequest;
import com.contextflow.project.dto.ProjectResponse;
import com.contextflow.project.dto.ProjectStatus;
import com.contextflow.project.dto.ProjectsPageResponse;
import com.contextflow.project.entity.Project;
import com.contextflow.project.mapper.ProjectMapper;
import com.contextflow.project.repository.ProjectRepository;
import com.contextflow.project.service.ProjectService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
        Project project = mapper.toEntity(request);
        project.setOwnerUserId(currentUserProvider.getCurrentUserId());
        Instant now = Instant.now();
        project.setCreatedAt(now);
        project.setUpdatedAt(now);
        // The bootstrap uses JDBC and its foreign key needs the JPA insert to be flushed.
        projects.saveAndFlush(project);
        indexGenerationBootstrap.initializeForProject(project.getId());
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
        if (request.getName() == null && !request.hasDescription()) {
            throw ApiProblem.invalid("Provide a name or description.");
        }
        if (request.getName() != null && request.getName().isBlank()) {
            throw ApiProblem.invalid("Project name must not be blank.");
        }
        mapper.update(request, project);
        project.setUpdatedAt(Instant.now());
        return mapper.toResponse(project);
    }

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
