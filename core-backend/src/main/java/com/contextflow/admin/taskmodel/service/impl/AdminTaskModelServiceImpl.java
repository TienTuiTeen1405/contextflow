package com.contextflow.admin.taskmodel.service.impl;

import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.admin.taskmodel.dto.AdminTaskModelResponse;
import com.contextflow.admin.taskmodel.repository.AdminTaskModelRepository;
import com.contextflow.admin.taskmodel.service.AdminTaskModelService;
import com.contextflow.common.api.ApiProblem;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminTaskModelServiceImpl implements AdminTaskModelService {

    private final AdminAccessGuard adminAccessGuard;
    private final AdminTaskModelRepository repository;

    @Override
    @Transactional(readOnly = true)
    public List<AdminTaskModelResponse> getTaskModels() {
        adminAccessGuard.requireAdmin();
        return repository.findAll();
    }

    @Override
    @Transactional
    public AdminTaskModelResponse updateTaskModel(
            String taskType, String primaryModel, String fallbackModel) {

        UUID adminUserId = adminAccessGuard.requireAdmin();

        if (taskType == null || taskType.isBlank()) {
            throw ApiProblem.invalid("Task type is required.");
        }

        if (primaryModel == null || primaryModel.isBlank()) {
            throw ApiProblem.invalid("Primary model is required.");
        }

        if (fallbackModel != null && fallbackModel.isBlank()) {
            throw ApiProblem.invalid("Fallback model must not be blank.");
        }

        String normalizedPrimaryModel = primaryModel.trim();
        String normalizedFallbackModel = fallbackModel == null ? null : fallbackModel.trim();

        if (repository.findByTaskType(taskType) == null) {
            throw ApiProblem.missing();
        }

        int updated =
                repository.updateModels(
                        taskType, normalizedPrimaryModel, normalizedFallbackModel, adminUserId);

        if (updated == 0) {
            throw ApiProblem.missing();
        }

        return repository.findByTaskType(taskType);
    }
}
