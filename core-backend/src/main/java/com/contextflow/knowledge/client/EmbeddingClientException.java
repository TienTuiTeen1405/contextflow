package com.contextflow.knowledge.client;

import com.contextflow.knowledge.dto.EmbeddingUsageDto;
import com.contextflow.knowledge.dto.ProviderErrorCategory;
import java.time.Instant;
import lombok.Getter;

@Getter
public class EmbeddingClientException extends RuntimeException {
    private final ProviderErrorCategory errorCategory;
    private final String errorCode;
    private final boolean retryable;
    private final Integer retryAfterSeconds;
    private final boolean dispatched;
    private final Instant occurredAt;
    private final Instant completedAt;
    private final String usageStatus;
    private final EmbeddingUsageDto usage;

    public EmbeddingClientException(
            ProviderErrorCategory errorCategory,
            String errorCode,
            boolean retryable,
            Integer retryAfterSeconds,
            boolean dispatched,
            Instant occurredAt,
            Instant completedAt,
            String usageStatus,
            EmbeddingUsageDto usage,
            String message,
            Throwable cause) {
        super(message, cause);
        this.errorCategory = errorCategory;
        this.errorCode = errorCode;
        this.retryable = retryable;
        this.retryAfterSeconds = retryAfterSeconds;
        this.dispatched = dispatched;
        this.occurredAt = occurredAt;
        this.completedAt = completedAt;
        this.usageStatus = usageStatus;
        this.usage = usage;
    }

    public EmbeddingClientException(
            ProviderErrorCategory errorCategory,
            String errorCode,
            boolean retryable,
            Integer retryAfterSeconds,
            boolean dispatched,
            String message,
            Throwable cause) {
        this(
                errorCategory,
                errorCode,
                retryable,
                retryAfterSeconds,
                dispatched,
                null,
                null,
                null,
                null,
                message,
                cause);
    }

    public EmbeddingClientException(
            ProviderErrorCategory errorCategory,
            String errorCode,
            boolean retryable,
            Integer retryAfterSeconds,
            boolean dispatched,
            String message) {
        this(errorCategory, errorCode, retryable, retryAfterSeconds, dispatched, message, null);
    }
}
