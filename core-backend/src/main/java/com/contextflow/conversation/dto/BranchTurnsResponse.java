package com.contextflow.conversation.dto;

import java.util.List;
import lombok.Data;

@Data
public class BranchTurnsResponse {
    private TurnResponse anchor;
    private List<TurnResponse> items;
    private Long nextAfterSequence;
    private boolean hasMore;
}
