package com.contextflow.ai.service;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuityEpochRecord {
    private UUID id;
    private UUID projectId;
    private UUID conversationId;
    private UUID mainStageId;
    private UUID subBranchId;
    private String routeKind;
    private UUID routeId;
    private long epochNo;
    private String status;
    private String provider;
    private String apiInterface;
    private String model;
    private byte[] compatibilityKey;
}
