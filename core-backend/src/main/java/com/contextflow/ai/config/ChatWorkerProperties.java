package com.contextflow.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties("contextflow.ai.worker")
public class ChatWorkerProperties {
    private boolean schedulingEnabled = true;
    private long pollDelayMs = 250L;
    private int leaseSeconds = 90;
    private int leaseRenewSeconds = 20;
    private int deltaMaxChars = 200;
    private long deltaMaxDelayMs = 200L;
    private int streamTimeoutSeconds = 120;
    private Integer maxOutputTokens;
    private int workerThreads = 4;
}
