package com.contextflow.export.dto;

import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Sub-Branch and its Turns. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubBranchExport {
    private UUID id;
    private UUID anchorTurnId;
    private String title;
    private String status;
    private List<TurnExport> turns;
}
