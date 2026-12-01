package com.contextflow.identity.dto;

import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SkillResponse {

    private UUID id;
    private String name;
    private String description;
    private String content;
    private int priority;
    private boolean isEnabled;
}
