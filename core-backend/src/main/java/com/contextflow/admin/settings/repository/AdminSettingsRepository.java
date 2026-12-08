package com.contextflow.admin.settings.repository;

import com.contextflow.admin.settings.dto.AdminSettingResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminSettingsRepository {

    private static final String SELECT_COLUMNS =
            """
            SELECT setting_key,
                   setting_value::text AS value_text,
                   description,
                   updated_by_user_id,
                   updated_at
            FROM contextflow.platform_settings
            """;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public List<AdminSettingResponse> findAll() {
        return jdbcTemplate.query(
                SELECT_COLUMNS
                        + """
                        WHERE setting_key IN (?, ?, ?)
                        ORDER BY setting_key
                        """,
                this::mapRow,
                "max_input_tokens_soft_cap",
                "explicit_ref_cap_ratio",
                "embedding_worker_tpm_limit");
    }

    public AdminSettingResponse findByKey(String key) {
        List<AdminSettingResponse> results =
                jdbcTemplate.query(SELECT_COLUMNS + " WHERE setting_key = ?", this::mapRow, key);

        return results.isEmpty() ? null : results.getFirst();
    }

    public int upsert(String key, BigDecimal value, String description, UUID updatedByUserId) {

        return jdbcTemplate.update(
                """
                INSERT INTO contextflow.platform_settings (
                    setting_key,
                    setting_value,
                    description,
                    updated_by_user_id,
                    updated_at
                )
                VALUES (?, CAST(? AS jsonb), ?, ?, now())
                ON CONFLICT (setting_key)
                DO UPDATE SET
                    setting_value = EXCLUDED.setting_value,
                    description = EXCLUDED.description,
                    updated_by_user_id = EXCLUDED.updated_by_user_id,
                    updated_at = now()
                """,
                key,
                value.toPlainString(),
                description,
                updatedByUserId);
    }

    private AdminSettingResponse mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new AdminSettingResponse(
                rs.getString("setting_key"),
                parseNumericValue(rs.getString("value_text")),
                rs.getString("description"),
                rs.getObject("updated_by_user_id", UUID.class),
                rs.getTimestamp("updated_at").toInstant());
    }

    private BigDecimal parseNumericValue(String jsonValue) throws SQLException {
        try {
            JsonNode node = objectMapper.readTree(jsonValue);

            if (node != null && node.isNumber()) {
                return node.decimalValue();
            }

            if (node != null
                    && node.isObject()
                    && node.hasNonNull("value")
                    && node.get("value").isNumber()) {
                return node.get("value").decimalValue();
            }

            throw new SQLException("Platform setting value must be a JSON number.");
        } catch (JsonProcessingException exception) {
            throw new SQLException("Unable to parse platform setting JSON value.", exception);
        }
    }
}
