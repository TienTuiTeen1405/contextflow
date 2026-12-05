package com.contextflow.conversation.dto;

import java.util.UUID;
import lombok.Data;

@Data
public class ChapterView {
    private UUID id;
    private UUID mainStageId;
    private String title;
    private int displayOrder;
    private Long startSequenceNo;
    private Long endSequenceNo;
    private long sourceRevision;
}
