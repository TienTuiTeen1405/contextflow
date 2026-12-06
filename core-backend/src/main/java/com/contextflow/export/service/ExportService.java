package com.contextflow.export.service;

import com.contextflow.export.dto.ExportCreateRequest;
import com.contextflow.export.dto.ExportDownload;
import com.contextflow.export.dto.ExportJobResponse;
import java.util.UUID;

/** Export use cases of the current user. */
public interface ExportService {
    /** Generates the file before returning; repeating the same key returns the same job. */
    ExportJobResponse create(String idempotencyKey, ExportCreateRequest request);

    ExportJobResponse get(UUID exportId);

    /** Re-checks ownership and Project state before releasing the file. */
    ExportDownload download(UUID exportId);
}
