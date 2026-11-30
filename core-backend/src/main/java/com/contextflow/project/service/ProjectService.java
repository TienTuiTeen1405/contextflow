package com.contextflow.project.service;

import com.contextflow.project.dto.ProjectCreateRequest;
import com.contextflow.project.dto.ProjectPatchRequest;
import com.contextflow.project.dto.ProjectResponse;
import com.contextflow.project.dto.ProjectStatus;
import com.contextflow.project.dto.ProjectsPageResponse;
import com.contextflow.project.entity.Project;
import java.util.UUID;

public interface ProjectService {
    ProjectsPageResponse list(int page, int size, ProjectStatus status);

    ProjectResponse create(ProjectCreateRequest request);

    ProjectResponse get(UUID projectId);

    Project requireAccessible(UUID projectId);

    Project requireAccessibleForUpdate(UUID projectId);

    ProjectResponse patch(UUID projectId, ProjectPatchRequest request);
}
