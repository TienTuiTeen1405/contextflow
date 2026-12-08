package com.contextflow.admin.prompt.service;

import com.contextflow.admin.prompt.dto.AdminPromptTemplateCreateRequest;
import com.contextflow.admin.prompt.dto.AdminPromptTemplateResponse;
import com.contextflow.admin.prompt.dto.PromptTaskType;
import java.util.List;
import java.util.UUID;

public interface AdminPromptTemplateService {

    List<AdminPromptTemplateResponse> list(PromptTaskType taskType, Boolean activeOnly);

    AdminPromptTemplateResponse get(UUID id);

    AdminPromptTemplateResponse create(AdminPromptTemplateCreateRequest request);

    AdminPromptTemplateResponse activate(UUID id);
}
