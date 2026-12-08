package com.contextflow.admin.prompt.service.impl;

import com.contextflow.admin.prompt.dto.AdminPromptTemplateCreateRequest;
import com.contextflow.admin.prompt.dto.AdminPromptTemplateResponse;
import com.contextflow.admin.prompt.dto.PromptTaskType;
import com.contextflow.admin.prompt.repository.PromptTemplateRepository;
import com.contextflow.admin.prompt.service.AdminPromptTemplateService;
import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.common.api.ApiProblem;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminPromptTemplateServiceImpl implements AdminPromptTemplateService {

    private final AdminAccessGuard adminAccessGuard;
    private final PromptTemplateRepository repository;

    @Override
    @Transactional(readOnly = true)
    public List<AdminPromptTemplateResponse> list(PromptTaskType taskType, Boolean activeOnly) {
        adminAccessGuard.requireAdmin();
        return repository.findAll(taskType, Boolean.TRUE.equals(activeOnly));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminPromptTemplateResponse get(UUID id) {
        adminAccessGuard.requireAdmin();
        return repository.findById(id).orElseThrow(ApiProblem::missing);
    }

    @Override
    @Transactional
    public AdminPromptTemplateResponse create(AdminPromptTemplateCreateRequest request) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        if (request == null || request.getTaskType() == null) {
            throw ApiProblem.invalid("taskType is required.");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw ApiProblem.invalid("Prompt template name is required.");
        }
        if (request.getTemplateBody() == null || request.getTemplateBody().isBlank()) {
            throw ApiProblem.invalid("templateBody is required.");
        }

        PromptTaskType taskType = request.getTaskType();
        repository.lockTaskType(taskType);
        int nextVersion = repository.nextVersion(taskType);

        boolean shouldActivate = Boolean.TRUE.equals(request.getActivate());
        if (shouldActivate) {
            repository.deactivateActiveForTask(taskType, null);
        }

        return repository.insert(
                UUID.randomUUID(),
                taskType,
                nextVersion,
                request.getName().trim(),
                request.getTemplateBody(),
                shouldActivate,
                adminUserId);
    }

    @Override
    @Transactional
    public AdminPromptTemplateResponse activate(UUID id) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        AdminPromptTemplateResponse target =
                repository.findById(id).orElseThrow(ApiProblem::missing);
        repository.lockTaskType(target.getTaskType());
        repository.deactivateActiveForTask(target.getTaskType(), id);

        return repository.activateById(id, adminUserId).orElseThrow(ApiProblem::missing);
    }
}
