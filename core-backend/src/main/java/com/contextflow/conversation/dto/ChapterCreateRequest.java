package com.contextflow.conversation.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class ChapterCreateRequest {
    @NotBlank private String title;
    @NotNull @Positive private Long startSequenceNo;
    @NotNull @Positive private Long endSequenceNo;
}
