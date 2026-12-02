package com.contextflow.ai.dto;

import com.contextflow.common.api.ErrorCode;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestStatusResponse {
    private UUID requestId;
    private String status;
    private UUID turnId;
    private long lastEventId;
    private ErrorCode errorCode;
    private Instant createdAt;
    private Instant finishedAt;
}
