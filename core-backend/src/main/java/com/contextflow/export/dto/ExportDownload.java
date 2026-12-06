package com.contextflow.export.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.core.io.Resource;

/** A file that passed every access check and may be streamed to its owner. */
@Getter
@AllArgsConstructor
public class ExportDownload {
    private final Resource file;
    private final String fileName;
    private final ExportFormat format;
}
