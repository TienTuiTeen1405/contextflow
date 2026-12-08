package com.contextflow.admin.settings.service.impl;

import com.contextflow.admin.security.AdminAccessGuard;
import com.contextflow.admin.settings.dto.AdminPlatformSettingResponse;
import com.contextflow.admin.settings.dto.AdminPlatformSettingUpdateRequest;
import com.contextflow.admin.settings.dto.StoredPlatformSetting;
import com.contextflow.admin.settings.repository.AdminPlatformSettingsRepository;
import com.contextflow.admin.settings.service.AdminPlatformSettingsService;
import com.contextflow.common.api.ApiProblem;
import com.contextflow.context.budget.ContextBudgetManager;
import com.contextflow.knowledge.worker.KnowledgeOutboxProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.IntNode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminPlatformSettingsServiceImpl implements AdminPlatformSettingsService {

    private static final int MAX_SOFT_CAP_TOKENS = 128_000;
    private static final int MIN_TPM_LIMIT = 20_000;
    private static final int MAX_TPM_LIMIT = 24_000;
    private static final double DEFAULT_EXPLICIT_REF_CAP_RATIO = 0.30d;

    private static final List<String> SUPPORTED_KEYS =
            List.of(
                    AdminPlatformSettingsRepository.KEY_MAX_INPUT_TOKENS_SOFT_CAP,
                    AdminPlatformSettingsRepository.KEY_EXPLICIT_REF_CAP_RATIO,
                    AdminPlatformSettingsRepository.KEY_EMBEDDING_WORKER_TPM_LIMIT);

    private final AdminAccessGuard adminAccessGuard;
    private final AdminPlatformSettingsRepository repository;
    private final KnowledgeOutboxProperties outboxProperties;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<AdminPlatformSettingResponse> listSettings() {
        adminAccessGuard.requireAdmin();

        Map<String, StoredPlatformSetting> storedByKey =
                repository.findAll().stream()
                        .collect(
                                Collectors.toMap(
                                        StoredPlatformSetting::getSettingKey,
                                        Function.identity(),
                                        (left, right) -> left));

        return SUPPORTED_KEYS.stream().map(key -> toResponse(key, storedByKey.get(key))).toList();
    }

    @Override
    @Transactional
    public AdminPlatformSettingResponse updateSetting(
            String key, AdminPlatformSettingUpdateRequest request) {
        UUID adminUserId = adminAccessGuard.requireAdmin();

        if (key == null || !SUPPORTED_KEYS.contains(key)) {
            throw ApiProblem.invalid("Unsupported platform setting key.");
        }
        if (request == null || request.getValue() == null) {
            throw ApiProblem.invalid("Setting value is required.");
        }

        JsonNode normalizedValue = normalizeAndValidate(key, request.getValue());
        String description =
                request.getDescription() != null && !request.getDescription().isBlank()
                        ? request.getDescription().trim()
                        : defaultDescription(key);

        String valueJson;
        try {
            valueJson = objectMapper.writeValueAsString(normalizedValue);
        } catch (JsonProcessingException ex) {
            throw ApiProblem.invalid("Setting value could not be serialized.");
        }

        repository.upsert(key, valueJson, description, adminUserId);

        StoredPlatformSetting saved =
                repository
                        .findByKey(key)
                        .orElseThrow(
                                () -> new IllegalStateException("Saved platform setting missing."));
        return toResponse(key, saved);
    }

    private JsonNode normalizeAndValidate(String key, JsonNode rawValue) {
        if (!rawValue.isNumber()) {
            throw ApiProblem.invalid("Setting value must be a valid number.");
        }
        return switch (key) {
            case AdminPlatformSettingsRepository.KEY_MAX_INPUT_TOKENS_SOFT_CAP -> {
                if (!rawValue.isIntegralNumber()) {
                    throw ApiProblem.invalid("max_input_tokens_soft_cap must be an integer.");
                }
                if (!rawValue.canConvertToLong()) {
                    throw ApiProblem.invalid("Setting integer is outside the supported range.");
                }
                long val = rawValue.asLong();
                if (val <= 0 || val > MAX_SOFT_CAP_TOKENS) {
                    throw ApiProblem.invalid(
                            "max_input_tokens_soft_cap must be between 1 and "
                                    + MAX_SOFT_CAP_TOKENS
                                    + ".");
                }
                yield IntNode.valueOf((int) val);
            }
            case AdminPlatformSettingsRepository.KEY_EXPLICIT_REF_CAP_RATIO -> {
                BigDecimal val = rawValue.decimalValue();
                if (val.compareTo(BigDecimal.ZERO) <= 0
                        || val.compareTo(BigDecimal.ONE) > 0) {
                    throw ApiProblem.invalid(
                            "explicit_ref_cap_ratio must be strictly greater than 0 and at most 1.0.");
                }

                double normalized = val.doubleValue();
                if (!Double.isFinite(normalized) || normalized <= 0.0d) {
                    throw ApiProblem.invalid(
                            "explicit_ref_cap_ratio must be representable as a finite positive number.");
                }
                yield DoubleNode.valueOf(normalized);
            }
            case AdminPlatformSettingsRepository.KEY_EMBEDDING_WORKER_TPM_LIMIT -> {
                if (!rawValue.isIntegralNumber()) {
                    throw ApiProblem.invalid("embedding_worker_tpm_limit must be an integer.");
                }
                if (!rawValue.canConvertToLong()) {
                    throw ApiProblem.invalid("Setting integer is outside the supported range.");
                }
                long val = rawValue.asLong();
                if (val < MIN_TPM_LIMIT || val > MAX_TPM_LIMIT) {
                    throw ApiProblem.invalid(
                            "embedding_worker_tpm_limit must be between "
                                    + MIN_TPM_LIMIT
                                    + " and "
                                    + MAX_TPM_LIMIT
                                    + ".");
                }
                yield IntNode.valueOf((int) val);
            }
            default -> throw ApiProblem.invalid("Unsupported platform setting key.");
        };
    }

    private AdminPlatformSettingResponse toResponse(String key, StoredPlatformSetting stored) {
        JsonNode defaultValue = defaultValue(key);
        boolean configured = stored != null;
        return AdminPlatformSettingResponse.builder()
                .settingKey(key)
                .settingValue(configured ? stored.getSettingValue() : defaultValue)
                .defaultValue(defaultValue)
                .description(
                        configured && stored.getDescription() != null
                                ? stored.getDescription()
                                : defaultDescription(key))
                .configured(configured)
                .updatedByUserId(configured ? stored.getUpdatedByUserId() : null)
                .updatedAt(configured ? stored.getUpdatedAt() : null)
                .build();
    }

    private JsonNode defaultValue(String key) {
        return switch (key) {
            case AdminPlatformSettingsRepository.KEY_MAX_INPUT_TOKENS_SOFT_CAP ->
                    IntNode.valueOf(ContextBudgetManager.DEFAULT_SOFT_CAP_TOKENS);
            case AdminPlatformSettingsRepository.KEY_EXPLICIT_REF_CAP_RATIO ->
                    DoubleNode.valueOf(DEFAULT_EXPLICIT_REF_CAP_RATIO);
            case AdminPlatformSettingsRepository.KEY_EMBEDDING_WORKER_TPM_LIMIT ->
                    IntNode.valueOf(outboxProperties.getTokensPerMinute());
            default -> throw new IllegalArgumentException("Unknown setting key: " + key);
        };
    }

    private static String defaultDescription(String key) {
        return switch (key) {
            case AdminPlatformSettingsRepository.KEY_MAX_INPUT_TOKENS_SOFT_CAP ->
                    "Soft cap for compiled input tokens per context package.";
            case AdminPlatformSettingsRepository.KEY_EXPLICIT_REF_CAP_RATIO ->
                    "Maximum ratio of soft-cap tokens allocated to explicit references and quotes.";
            case AdminPlatformSettingsRepository.KEY_EMBEDDING_WORKER_TPM_LIMIT ->
                    "Tokens-per-minute throttle limit for the background embedding outbox worker.";
            default -> "";
        };
    }
}
