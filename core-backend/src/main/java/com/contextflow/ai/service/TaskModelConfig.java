package com.contextflow.ai.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskModelConfig {
    private String taskType;
    private String credentialOwnerScope;
    private String provider;
    private String apiInterface;
    private String primaryModel;
    private String fallbackModel;
    private boolean enabled;
    private byte[] compatibilityKey;
}
