package com.contextflow.project.service;

import com.contextflow.project.dto.ProjectCreateRequest;
import com.contextflow.project.dto.ProjectPatchRequest;
import com.contextflow.project.dto.ProjectResponse;
import com.contextflow.project.dto.ProjectStatus;
import com.contextflow.project.dto.ProjectsPageResponse;
import java.util.UUID;

public interface ProjectService {
    ProjectsPageResponse list(int page, int size, ProjectStatus status);

    ProjectResponse create(ProjectCreateRequest request);

    ProjectResponse get(UUID projectId);

    ProjectResponse patch(UUID projectId, ProjectPatchRequest request);
}
