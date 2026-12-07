package com.contextflow.admin.encryption.service;

import com.contextflow.admin.encryption.dto.KekRotationResponse;

public interface KekRotationService {
    KekRotationResponse rotate();
}
