package com.contextflow.admin.quota.service;

import com.contextflow.admin.quota.dto.AdminQuotaLimitResponse;
import com.contextflow.admin.quota.dto.AdminQuotaLimitUpsertRequest;
import com.contextflow.admin.quota.dto.QuotaScopeType;
import java.util.List;
import java.util.UUID;

public interface AdminQuotaLimitService {
    List<AdminQuotaLimitResponse> list(QuotaScopeType scopeType, UUID scopeId);

    AdminQuotaLimitResponse upsert(AdminQuotaLimitUpsertRequest request);

    void delete(UUID id);
}
