package com.contextflow.admin.settings.repository;

import com.contextflow.admin.settings.dto.StoredPlatformSetting;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminPlatformSettingsRepository {

    public static final String KEY_MAX_INPUT_TOKENS_SOFT_CAP = "max_input_tokens_soft_cap";
    public static final String KEY_EXPLICIT_REF_CAP_RATIO = "explicit_ref_cap_ratio";
    public static final String KEY_EMBEDDING_WORKER_TPM_LIMIT = "embedding_worker_tpm_limit";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public List<StoredPlatformSetting> findAll() {
        return jdbcTemplate.query(
                """
                SELECT setting_key, setting_value::text AS value_text, description,
                       updated_by_user_id, updated_at
                FROM contextflow.platform_settings
                ORDER BY setting_key
                """,
                this::mapRow);
    }

    public Optional<StoredPlatformSetting> findByKey(String key) {
        List<StoredPlatformSetting> rows =
                jdbcTemplate.query(
                        """
                        SELECT setting_key, setting_value::text AS value_text, description,
                               updated_by_user_id, updated_at
                        FROM contextflow.platform_settings
                        WHERE setting_key = ?
                        """,
                        this::mapRow,
                        key);
        return rows.stream().findFirst();
    }

    public void upsert(String key, String valueJson, String description, UUID updatedByUserId) {
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.platform_settings (
                    setting_key, setting_value, description, updated_by_user_id, updated_at
                )
                VALUES (?, ?::jsonb, ?, ?, now())
                ON CONFLICT (setting_key) DO UPDATE
                SET setting_value = EXCLUDED.setting_value,
                    description = EXCLUDED.description,
                    updated_by_user_id = EXCLUDED.updated_by_user_id,
                    updated_at = now()
                """,
                key,
                valueJson,
                description,
                updatedByUserId);
    }

    public Optional<Integer> findEmbeddingWorkerTpmLimit() {
        List<String> rows =
                jdbcTemplate.query(
                        """
                        SELECT setting_value::text AS value_text
                        FROM contextflow.platform_settings
                        WHERE setting_key = ?
                        """,
                        (rs, rowNum) -> rs.getString("value_text"),
                        KEY_EMBEDDING_WORKER_TPM_LIMIT);
        if (rows.isEmpty() || rows.getFirst() == null) {
            return Optional.empty();
        }
        try {
            JsonNode node = objectMapper.readTree(rows.getFirst());
            if (node.isNumber()) {
                int value = node.asInt();
                return value > 0 ? Optional.of(value) : Optional.empty();
            }
            if (node.hasNonNull("value") && node.get("value").isNumber()) {
                int value = node.get("value").asInt();
                return value > 0 ? Optional.of(value) : Optional.empty();
            }
        } catch (JsonProcessingException ignored) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private StoredPlatformSetting mapRow(ResultSet rs, int rowNum) throws SQLException {
        String rawJson = rs.getString("value_text");
        JsonNode valueNode;
        try {
            valueNode = rawJson == null ? null : objectMapper.readTree(rawJson);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid JSONB value in platform_settings.", ex);
        }
        return new StoredPlatformSetting(
                rs.getString("setting_key"),
                valueNode,
                rs.getString("description"),
                rs.getObject("updated_by_user_id", UUID.class),
                rs.getTimestamp("updated_at").toInstant());
    }
}
