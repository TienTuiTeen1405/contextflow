package com.contextflow.admin.encryption.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ClaimedKekRotationJob {
    private final UUID jobId;
    private final UUID workerToken;
    private final String targetKekVersion;
}
