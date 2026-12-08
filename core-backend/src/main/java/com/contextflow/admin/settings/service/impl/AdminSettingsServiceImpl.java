package com.contextflow.admin.settings.service.impl;

import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.admin.settings.dto.AdminSettingResponse;
import com.contextflow.admin.settings.repository.AdminSettingsRepository;
import com.contextflow.admin.settings.service.AdminSettingsService;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.knowledge.worker.TokenBucketTpmLimiter;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class AdminSettingsServiceImpl implements AdminSettingsService {

    private static final String SOFT_CAP_KEY = "max_input_tokens_soft_cap";
    private static final String EXPLICIT_REF_RATIO_KEY = "explicit_ref_cap_ratio";
    private static final String EMBEDDING_TPM_KEY = "embedding_worker_tpm_limit";

    private static final BigDecimal DEFAULT_SOFT_CAP = BigDecimal.valueOf(32_000);
    private static final BigDecimal DEFAULT_EXPLICIT_REF_RATIO = new BigDecimal("0.30");
    private static final BigDecimal DEFAULT_EMBEDDING_TPM = BigDecimal.valueOf(20_000);

    private static final BigDecimal MAX_SOFT_CAP = BigDecimal.valueOf(128_000);
    private static final BigDecimal MIN_EMBEDDING_TPM = BigDecimal.valueOf(20_000);
    private static final BigDecimal MAX_EMBEDDING_TPM = BigDecimal.valueOf(24_000);

    private static final Map<String, SettingDefinition> DEFINITIONS =
            Map.of(
                    SOFT_CAP_KEY,
                    new SettingDefinition(
                            DEFAULT_SOFT_CAP, "Maximum input context soft cap in tokens."),
                    EXPLICIT_REF_RATIO_KEY,
                    new SettingDefinition(
                            DEFAULT_EXPLICIT_REF_RATIO,
                            "Maximum explicit reference budget as a ratio of the soft cap."),
                    EMBEDDING_TPM_KEY,
                    new SettingDefinition(
                            DEFAULT_EMBEDDING_TPM,
                            "Safe background embedding worker token limit per minute."));

    private static final List<String> SETTING_ORDER =
            List.of(SOFT_CAP_KEY, EXPLICIT_REF_RATIO_KEY, EMBEDDING_TPM_KEY);

    private final AdminAccessGuard adminAccessGuard;
    private final AdminSettingsRepository repository;
    private final TokenBucketTpmLimiter tpmLimiter;

    @Override
    @Transactional(readOnly = true)
    public List<AdminSettingResponse> getSettings() {
        adminAccessGuard.requireAdmin();

        Map<String, AdminSettingResponse> persisted =
                repository.findAll().stream()
                        .collect(Collectors.toMap(AdminSettingResponse::key, Function.identity()));

        return SETTING_ORDER.stream()
                .map(key -> {
                    AdminSettingResponse existing = persisted.get(key);
                    SettingDefinition definition = DEFINITIONS.get(key);

                    if (existing != null) {
                        return new AdminSettingResponse(
                                existing.key(),
                                existing.value(),
                                existing.description() != null
                                        ? existing.description()
                                        : definition.description(),
                                existing.updatedByUserId(),
                                existing.updatedAt());
                    }

                    return new AdminSettingResponse(
                            key, definition.defaultValue(), definition.description(), null, null);
                })
                .toList();
    }

    @Override
    @Transactional
    public AdminSettingResponse updateSetting(String key, BigDecimal value) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        SettingDefinition definition = DEFINITIONS.get(key);
        if (definition == null) {
            throw ApiProblem.invalid("Unsupported platform setting key.");
        }

        validateValue(key, value);

        BigDecimal normalizedValue = value.stripTrailingZeros();

        int updated =
                repository.upsert(key, normalizedValue, definition.description(), adminUserId);

        if (updated != 1) {
            throw new IllegalStateException("Platform setting could not be saved.");
        }

        AdminSettingResponse result = repository.findByKey(key);
        if (result == null) {
            throw new IllegalStateException("Saved platform setting could not be read.");
        }

        if (EMBEDDING_TPM_KEY.equals(key)) {
            int newTpmLimit = normalizedValue.intValueExact();

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            tpmLimiter.updateTokensPerMinute(newTpmLimit);
                        }
                    });
        }

        return result;
    }

    private void validateValue(String key, BigDecimal value) {
        if (value == null) {
            throw ApiProblem.invalid("Setting value is required.");
        }

        if (SOFT_CAP_KEY.equals(key)) {
            requireInteger(value, "Soft cap must be an integer.");

            if (value.signum() <= 0 || value.compareTo(MAX_SOFT_CAP) > 0) {
                throw ApiProblem.invalid("Soft cap must be between 1 and 128000 tokens.");
            }
            return;
        }

        if (EXPLICIT_REF_RATIO_KEY.equals(key)) {
            if (value.signum() <= 0 || value.compareTo(BigDecimal.ONE) > 0) {
                throw ApiProblem.invalid(
                        "Explicit reference ratio must be greater than 0 and at most 1.");
            }
            return;
        }

        if (EMBEDDING_TPM_KEY.equals(key)) {
            requireInteger(value, "Embedding TPM limit must be an integer.");

            if (value.compareTo(MIN_EMBEDDING_TPM) < 0 || value.compareTo(MAX_EMBEDDING_TPM) > 0) {
                throw ApiProblem.invalid("Embedding TPM limit must be between 20000 and 24000.");
            }
        }
    }

    private void requireInteger(BigDecimal value, String message) {
        if (value.stripTrailingZeros().scale() > 0) {
            throw ApiProblem.invalid(message);
        }
    }

    private record SettingDefinition(BigDecimal defaultValue, String description) {}
}
