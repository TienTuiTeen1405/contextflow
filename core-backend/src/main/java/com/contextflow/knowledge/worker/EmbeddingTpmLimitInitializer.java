package com.contextflow.knowledge.worker;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmbeddingTpmLimitInitializer {

    private static final String SETTING_KEY = "embedding_worker_tpm_limit";
    private static final int MIN_TPM = 20_000;
    private static final int MAX_TPM = 24_000;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final TokenBucketTpmLimiter tpmLimiter;

    @EventListener(ApplicationReadyEvent.class)
    public void loadPersistedTpmLimit() {
        List<String> rows =
                jdbcTemplate.query(
                        """
                        SELECT setting_value::text
                        FROM contextflow.platform_settings
                        WHERE setting_key = ?
                        """,
                        (rs, rowNum) -> rs.getString(1),
                        SETTING_KEY);

        if (rows.isEmpty() || rows.getFirst() == null) {
            log.info("No persisted embedding TPM limit found; keeping configured default.");
            return;
        }

        try {
            int configuredTpm = parseTpmValue(rows.getFirst());

            if (configuredTpm < MIN_TPM || configuredTpm > MAX_TPM) {
                throw new IllegalArgumentException(
                        "Persisted embedding TPM limit is outside the allowed range.");
            }

            tpmLimiter.updateTokensPerMinute(configuredTpm);

            log.info("Loaded embedding worker TPM limit from platform settings: {}", configuredTpm);
        } catch (JsonProcessingException | ArithmeticException | IllegalArgumentException ex) {
            log.warn(
                    "Persisted embedding TPM limit is invalid; keeping configured default. reason={}",
                    ex.getMessage());
        }
    }

    private int parseTpmValue(String jsonValue) throws JsonProcessingException {
        JsonNode node = objectMapper.readTree(jsonValue);

        if (node != null && node.isNumber()) {
            return node.decimalValue().intValueExact();
        }

        if (node != null
                && node.isObject()
                && node.hasNonNull("value")
                && node.get("value").isNumber()) {
            return node.get("value").decimalValue().intValueExact();
        }

        throw new IllegalArgumentException("Embedding TPM setting must contain a JSON integer.");
    }
}
