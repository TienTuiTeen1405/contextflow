package com.contextflow.admin.taskmodel.service;

import com.contextflow.admin.taskmodel.dto.AdminTaskModelResponse;
import java.util.List;

public interface AdminTaskModelService {

    List<AdminTaskModelResponse> getTaskModels();

    AdminTaskModelResponse updateTaskModel(
            String taskType, String primaryModel, String fallbackModel);
}
