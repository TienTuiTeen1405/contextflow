package com.contextflow.admin.encryption.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class KekRotationJobResponse {
    private final UUID jobId;
    private final String jobType;
    private final String status;
    private final String targetKekVersion;
    private final Integer total;
    private final Integer rewrapped;
    private final Integer blocked;
    private final Integer skipped;
    private final String errorCode;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant finishedAt;
}
