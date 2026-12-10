package com.contextflow.conversation.dto;

import jakarta.validation.constraints.Positive;
import java.util.UUID;
import lombok.Data;

@Data
public class ChapterEditRequest {
    private String title;
    @Positive private Long startSequenceNo;
    @Positive private Long endSequenceNo;
    @Positive private Long splitAtSequenceNo;
    private String splitTitle;
    private UUID mergeWithChapterId;
    @Positive private Long expectedRevision;
}
