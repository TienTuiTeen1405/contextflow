package com.contextflow.conversation.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class StageCreateRequest {
    @Pattern(regexp = "(?s).*\\S.*")
    private String title;
}
