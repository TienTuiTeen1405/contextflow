package com.contextflow.conversation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConversationPatchRequest {
    @Pattern(regexp = "(?s).*\\S.*")
    @JsonSetter(nulls = Nulls.FAIL)
    @Schema(example = "Tiêu đề mới")
    private String title;

    @JsonSetter(nulls = Nulls.FAIL)
    private ConversationStatusFilter status;
}
