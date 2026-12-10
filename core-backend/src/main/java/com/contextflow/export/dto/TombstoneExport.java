package com.contextflow.export.dto;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Minimal metadata kept for a deleted source; never its content. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TombstoneExport {
    private String objectType;
    private String displayLabel;
    private Instant deletedAt;
}
