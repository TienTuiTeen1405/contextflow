package com.contextflow.project.controller;

import java.beans.PropertyEditorSupport;
import java.util.UUID;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

@ControllerAdvice(assignableTypes = {ProjectController.class, ProjectIntelligenceController.class})
class ProjectUuidBinder {
    @InitBinder({"projectId", "ruleId", "skillId"})
    void bindUuid(WebDataBinder binder) {
        binder.registerCustomEditor(
                UUID.class,
                new PropertyEditorSupport() {
                    @Override
                    public void setAsText(String text) {
                        UUID id = UUID.fromString(text);
                        // UUID.fromString also accepts shortened groups such as 1-1-1-1-1.
                        if (!id.toString().equalsIgnoreCase(text)) {
                            throw new IllegalArgumentException("Expected a canonical UUID.");
                        }
                        setValue(id);
                    }
                });
    }
}
