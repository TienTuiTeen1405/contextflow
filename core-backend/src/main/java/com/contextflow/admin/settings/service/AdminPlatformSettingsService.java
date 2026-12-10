package com.contextflow.admin.settings.service;

import com.contextflow.admin.settings.dto.AdminPlatformSettingResponse;
import com.contextflow.admin.settings.dto.AdminPlatformSettingUpdateRequest;
import java.util.List;

public interface AdminPlatformSettingsService {
    List<AdminPlatformSettingResponse> listSettings();

    AdminPlatformSettingResponse updateSetting(
            String key, AdminPlatformSettingUpdateRequest request);
}
