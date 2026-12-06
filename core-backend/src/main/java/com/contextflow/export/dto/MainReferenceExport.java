package com.contextflow.export.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** {@code @Main} reference that was sent with a Turn. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MainReferenceExport {
    private String granularity;
    private String displayLabel;
    private String linkStatus;
}
