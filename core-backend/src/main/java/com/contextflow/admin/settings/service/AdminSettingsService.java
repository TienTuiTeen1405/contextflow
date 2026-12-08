package com.contextflow.admin.settings.service;

import com.contextflow.admin.settings.dto.AdminSettingResponse;
import java.math.BigDecimal;
import java.util.List;

public interface AdminSettingsService {

    List<AdminSettingResponse> getSettings();

    AdminSettingResponse updateSetting(String key, BigDecimal value);
}
