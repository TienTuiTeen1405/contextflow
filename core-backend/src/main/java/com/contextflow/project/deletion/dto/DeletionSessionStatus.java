package com.contextflow.project.deletion.dto;

public enum DeletionSessionStatus {
    PREPARING,
    READY_FOR_CONFIRM,
    EXECUTING,
    COMPLETED,
    ABORTED,
    CANCELLED
}
