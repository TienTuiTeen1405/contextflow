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
    public List<AdminPromptTemplateResponse> list(PromptTaskType taskType) {
        adminAccessGuard.requireAdmin();
        return repository.findAll(taskType);
    }

    @Override
    @Transactional
    public AdminPromptTemplateResponse create(AdminPromptTemplateCreateRequest request) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        PromptTaskType taskType = request.getTaskType();
        repository.lockTaskType(taskType);
        int nextVersion = repository.nextVersion(taskType);

        return repository.insert(
                UUID.randomUUID(),
                taskType,
                nextVersion,
                request.getName().trim(),
                request.getTemplateBody(),
                false,
                adminUserId);
    }

    @Override
    @Transactional
    public AdminPromptTemplateResponse activate(UUID id) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        AdminPromptTemplateResponse target =
                repository.findById(id).orElseThrow(ApiProblem::missing);
        repository.lockTaskType(target.getTaskType());
        repository.deactivateActiveForTask(target.getTaskType());

        return repository.activateById(id, adminUserId).orElseThrow(ApiProblem::missing);
    }
}
