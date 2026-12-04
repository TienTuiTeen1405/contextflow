package com.contextflow.export.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Quote snapshot that was sent with a Turn. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuoteExport {
    private UUID quoteRefId;
    private String sourceKind;
    private String snapshotText;
    private String linkStatus;
    private TombstoneExport sourceTombstone;
}
