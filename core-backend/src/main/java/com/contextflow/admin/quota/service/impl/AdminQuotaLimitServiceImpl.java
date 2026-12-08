package com.contextflow.admin.quota.service.impl;

import com.contextflow.admin.quota.dto.AdminQuotaLimitResponse;
import com.contextflow.admin.quota.dto.AdminQuotaLimitUpsertRequest;
import com.contextflow.admin.quota.dto.QuotaScopeType;
import com.contextflow.admin.quota.repository.AdminQuotaLimitRepository;
import com.contextflow.admin.quota.service.AdminQuotaLimitService;
import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.common.api.ApiProblem;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminQuotaLimitServiceImpl implements AdminQuotaLimitService {

    private final AdminAccessGuard adminAccessGuard;
    private final AdminQuotaLimitRepository repository;

    @Override
    @Transactional(readOnly = true)
    public List<AdminQuotaLimitResponse> list(QuotaScopeType scopeType, UUID scopeId) {
        adminAccessGuard.requireAdmin();
        if (scopeType == QuotaScopeType.GLOBAL_DEFAULT && scopeId != null) {
            throw ApiProblem.invalid("GLOBAL_DEFAULT quota limit cannot filter by scopeId.");
        }
        return repository.findAll(scopeType, scopeId);
    }

    @Override
    @Transactional
    public AdminQuotaLimitResponse upsert(AdminQuotaLimitUpsertRequest request) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        if (request == null || request.getScopeType() == null) {
            throw ApiProblem.invalid("scopeType is required.");
        }

        QuotaScopeType scopeType = request.getScopeType();
        UUID scopeId = request.getScopeId();

        if (scopeType == QuotaScopeType.GLOBAL_DEFAULT) {
            if (scopeId != null) {
                throw ApiProblem.invalid("GLOBAL_DEFAULT quota limit must not specify scopeId.");
            }
        } else {
            if (scopeId == null) {
                throw ApiProblem.invalid("scopeId is required for USER or PROJECT quota limit.");
            }
            boolean exists =
                    scopeType == QuotaScopeType.USER
                            ? repository.userExists(scopeId)
                            : repository.projectExists(scopeId);
            if (!exists) {
                throw ApiProblem.missing();
            }
        }

        return repository.upsert(
                UUID.randomUUID(),
                scopeType,
                scopeId,
                request.getMaxMonthlyTokens(),
                request.getMaxProjectRules(),
                request.getMaxProjectSkills(),
                request.getMaxStorageBytes(),
                adminUserId);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        adminAccessGuard.requireAdmin();
        if (repository.deleteById(id) == 0) {
            throw ApiProblem.missing();
        }
    }
}
