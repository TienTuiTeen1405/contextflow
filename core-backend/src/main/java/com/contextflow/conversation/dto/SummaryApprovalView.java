package com.contextflow.conversation.dto;

import java.util.UUID;
import lombok.Data;

@Data
public class SummaryApprovalView {
    private UUID summaryId;
    private String approvalStatus;
    private String text;
}
