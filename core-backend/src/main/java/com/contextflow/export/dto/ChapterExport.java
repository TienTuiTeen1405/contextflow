package com.contextflow.export.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Chapter of a Main Stage with its approved summary, if any. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChapterExport {
    private UUID id;
    private String title;
    private int displayOrder;
    private Long startSequenceNo;
    private Long endSequenceNo;
    private String approvedSummary;
}
