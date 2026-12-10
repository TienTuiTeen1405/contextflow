package com.contextflow.admin.taskmodel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminTaskModelUpdateRequest {

    @NotBlank private String primaryModel;

    private String fallbackModel;
}
