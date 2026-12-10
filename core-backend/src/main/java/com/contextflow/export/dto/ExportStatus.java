package com.contextflow.export.dto;

/** Lifecycle of an export job ({@code export_jobs.status}). */
public enum ExportStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED,
    EXPIRED,
    PURGED
}
