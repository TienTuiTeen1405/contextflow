package com.contextflow.knowledge.port;

public interface EmbeddingUsageRecorder {
    void recordEmbeddingCall(EmbeddingUsageRecordRequest request);
}
