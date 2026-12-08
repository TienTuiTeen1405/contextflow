package com.contextflow.admin.prompt.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AdminPromptTemplateCreateRequest {

    @NotNull
    @JsonSetter(nulls = Nulls.FAIL)
    private PromptTaskType taskType;

    @NotBlank
    @JsonSetter(nulls = Nulls.FAIL)
    private String name;

    @NotBlank
    @JsonSetter(nulls = Nulls.FAIL)
    private String templateBody;

    @JsonSetter(nulls = Nulls.FAIL)
    private Boolean activate = false;
}
