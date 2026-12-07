package com.contextflow.admin.credential.service;

import com.contextflow.admin.credential.dto.AdminPlatformCredentialResponse;
import com.contextflow.admin.credential.dto.AdminPlatformCredentialUpsertRequest;
import com.contextflow.admin.credential.dto.AdminPlatformCredentialVerifyRequest;
import com.contextflow.credential.dto.CredentialVerifyResponse;
import java.util.UUID;

public interface AdminPlatformCredentialService {

    AdminPlatformCredentialResponse get();

    CredentialVerifyResponse verify(
            AdminPlatformCredentialVerifyRequest request, UUID correlationId);

    AdminPlatformCredentialResponse upsert(
            AdminPlatformCredentialUpsertRequest request, UUID correlationId);

    void delete();
}
