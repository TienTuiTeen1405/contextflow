package com.contextflow.admin.template.service;

import com.contextflow.admin.template.dto.AdminTemplateCreateRequest;
import com.contextflow.admin.template.dto.AdminTemplatePatchRequest;
import com.contextflow.admin.template.dto.IntelligenceTemplateResponse;
import com.contextflow.admin.template.dto.IntelligenceTemplateType;
import java.util.List;
import java.util.UUID;

public interface IntelligenceTemplateService {

    List<IntelligenceTemplateResponse> listForAdmin(IntelligenceTemplateType templateType);

    IntelligenceTemplateResponse getForAdmin(UUID id);

    IntelligenceTemplateResponse create(AdminTemplateCreateRequest request);

    IntelligenceTemplateResponse patch(UUID id, AdminTemplatePatchRequest request);

    void delete(UUID id);

    List<IntelligenceTemplateResponse> listForUser(IntelligenceTemplateType templateType);
}
