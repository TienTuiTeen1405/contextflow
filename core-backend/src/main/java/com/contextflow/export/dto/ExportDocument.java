package com.contextflow.export.dto;

import java.time.Instant;

/**
 * Root of an exported file. Documents are allowlists: only the fields declared on these classes can
 * reach a file, so internal columns and credentials have no path into an export.
 */
public interface ExportDocument {
    String VERSION = "1.0";

    String getExportVersion();

    Instant getExportedAt();
}
