package com.contextflow.admin.template.service.impl;

import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.admin.template.dto.AdminTemplateCreateRequest;
import com.contextflow.admin.template.dto.AdminTemplatePatchRequest;
import com.contextflow.admin.template.dto.IntelligenceTemplateResponse;
import com.contextflow.admin.template.dto.IntelligenceTemplateType;
import com.contextflow.admin.template.repository.IntelligenceTemplateRepository;
import com.contextflow.admin.template.service.IntelligenceTemplateService;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.identity.service.CurrentUserProvider;
import com.contextflow.project.dto.RuleEnforcementLevel;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IntelligenceTemplateServiceImpl implements IntelligenceTemplateService {

    private final AdminAccessGuard adminAccessGuard;
    private final CurrentUserProvider currentUserProvider;
    private final IntelligenceTemplateRepository repository;

    @Override
    @Transactional(readOnly = true)
    public List<IntelligenceTemplateResponse> listForAdmin(IntelligenceTemplateType templateType) {
        adminAccessGuard.requireAdmin();
        return repository.findAll(templateType);
    }

    @Override
    @Transactional(readOnly = true)
    public IntelligenceTemplateResponse getForAdmin(UUID id) {
        adminAccessGuard.requireAdmin();
        return repository.findById(id).orElseThrow(ApiProblem::missing);
    }

    @Override
    @Transactional
    public IntelligenceTemplateResponse create(AdminTemplateCreateRequest request) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        if (request == null || request.getTemplateType() == null) {
            throw ApiProblem.invalid("templateType is required.");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw ApiProblem.invalid("Template name is required.");
        }
        if (request.getContent() == null || request.getContent().isBlank()) {
            throw ApiProblem.invalid("Template content is required.");
        }

        IntelligenceTemplateType templateType = request.getTemplateType();
        RuleEnforcementLevel defaultEnforcementLevel = request.getDefaultEnforcementLevel();
        if (templateType == IntelligenceTemplateType.PROJECT_RULE) {
            if (defaultEnforcementLevel == null) {
                throw ApiProblem.invalid(
                        "defaultEnforcementLevel is required for PROJECT_RULE templates.");
            }
        } else if (defaultEnforcementLevel != null) {
            throw ApiProblem.invalid(
                    "defaultEnforcementLevel is only allowed for PROJECT_RULE templates.");
        }

        return repository.insert(
                UUID.randomUUID(),
                templateType,
                request.getName().trim(),
                request.getDescription(),
                request.getContent(),
                defaultEnforcementLevel,
                adminUserId);
    }

    @Override
    @Transactional
    public IntelligenceTemplateResponse patch(UUID id, AdminTemplatePatchRequest request) {
        adminAccessGuard.requireAdmin();

        if (request == null || !request.isUpdatePresent()) {
            throw ApiProblem.invalid("At least one template field is required.");
        }

        IntelligenceTemplateResponse existing =
                repository.findById(id).orElseThrow(ApiProblem::missing);

        String nextName = existing.getName();
        if (request.getName() != null) {
            if (request.getName().isBlank()) {
                throw ApiProblem.invalid("Template name is required.");
            }
            nextName = request.getName().trim();
        }

        String nextDescription =
                request.hasDescription() ? request.getDescription() : existing.getDescription();

        String nextContent = existing.getContent();
        if (request.getContent() != null) {
            if (request.getContent().isBlank()) {
                throw ApiProblem.invalid("Template content is required.");
            }
            nextContent = request.getContent();
        }

        RuleEnforcementLevel nextEnforcementLevel = existing.getDefaultEnforcementLevel();
        if (request.getDefaultEnforcementLevel() != null) {
            if (existing.getTemplateType() != IntelligenceTemplateType.PROJECT_RULE) {
                throw ApiProblem.invalid(
                        "defaultEnforcementLevel is only allowed for PROJECT_RULE templates.");
            }
            nextEnforcementLevel = request.getDefaultEnforcementLevel();
        }

        return repository
                .update(id, nextName, nextDescription, nextContent, nextEnforcementLevel)
                .orElseThrow(ApiProblem::missing);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        adminAccessGuard.requireAdmin();
        if (repository.deleteById(id) == 0) {
            throw ApiProblem.missing();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntelligenceTemplateResponse> listForUser(IntelligenceTemplateType templateType) {
        currentUserProvider.getCurrentUserId();
        return repository.findAll(templateType);
    }
}
