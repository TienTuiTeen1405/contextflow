package com.contextflow.admin.encryption.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class KekRotationResponse {
    private final String targetKekVersion;
    private final int total;
    private final int rewrapped;
    private final int blocked;
    private final int skipped;
}
