package com.contextflow.common.idempotency;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OperationReceiptService {
    private static final int MAX_KEY_LENGTH = 255;

    private final OperationReceiptRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public String requireValidKey(String idempotencyKey) {
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw ApiProblem.invalid("Idempotency-Key must be between 1 and 255 characters.");
        }
        return idempotencyKey;
    }

    public byte[] canonicalHash(Object payload) {
        JsonNode root = objectMapper.valueToTree(payload);
        JsonNode normalized = canonicalize(root);
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(normalized);
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Unable to compute canonical payload hash.", ex);
        }
    }

    @Transactional(readOnly = true)
    public Optional<OperationReceiptRecord> findReplay(
            UUID userId, String operationScope, String idempotencyKey, byte[] payloadHash) {
        String validKey = requireValidKey(idempotencyKey);
        return repository
                .findActive(userId, operationScope, validKey, clock.instant())
                .map(existing -> {
                    if (!MessageDigest.isEqual(existing.getPayloadHash(), payloadHash)) {
                        throw new ApiProblem(
                                ErrorCode.IDEMPOTENCY_KEY_REUSED,
                                "Idempotency-Key was already used with a different request payload.");
                    }
                    return existing;
                });
    }

    @Transactional
    public OperationReceiptRecord recordReceipt(
            UUID userId,
            UUID projectId,
            String operationScope,
            String idempotencyKey,
            byte[] payloadHash,
            int responseStatus,
            Object resultRef,
            Duration ttl) {
        String validKey = requireValidKey(idempotencyKey);
        if (responseStatus < 200 || responseStatus > 299) {
            throw new IllegalArgumentException("Receipt responseStatus must be 2xx.");
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        repository.deleteExpired(userId, operationScope, validKey, now);

        JsonNode resultNode =
                resultRef instanceof JsonNode node ? node : objectMapper.valueToTree(resultRef);
        if (resultNode == null || !resultNode.isObject()) {
            throw new IllegalArgumentException(
                    "Receipt resultRef must serialize as a JSON object.");
        }
        String resultJson;
        try {
            resultJson = objectMapper.writeValueAsString(resultNode);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize receipt resultRef.", ex);
        }

        OperationReceiptRecord candidate =
                OperationReceiptRecord.builder()
                        .id(UUID.randomUUID())
                        .userId(userId)
                        .projectId(projectId)
                        .operationScope(operationScope)
                        .idempotencyKey(validKey)
                        .payloadHash(payloadHash.clone())
                        .responseStatus(responseStatus)
                        .resultRef(resultNode)
                        .createdAt(now)
                        .expiresAt(now.plus(ttl).truncatedTo(ChronoUnit.MICROS))
                        .build();

        if (repository.insertIfAbsent(candidate, resultJson)) {
            return candidate;
        }
        return findReplay(userId, operationScope, validKey, payloadHash)
                .orElseThrow(() ->
                        new ApiProblem(
                                ErrorCode.IDEMPOTENCY_KEY_REUSED,
                                "Concurrent request with same Idempotency-Key."));
    }

    /** Computes lowercase 64-char SHA-256 hex for LF-normalized text. */
    public static String sha256HexLfNormalized(String text) {
        String normalized = text == null ? "" : text.replace("\r\n", "\n");
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(normalized.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }

    private JsonNode canonicalize(JsonNode node) {
        if (node == null || node.isValueNode() || node.isNull()) {
            return node;
        }
        if (node.isObject()) {
            TreeMap<String, JsonNode> sorted = new TreeMap<>();
            node.properties()
                    .forEach(entry -> sorted.put(entry.getKey(), canonicalize(entry.getValue())));
            ObjectNode out = objectMapper.createObjectNode();
            sorted.forEach(out::set);
            return out;
        }
        if (node.isArray()) {
            ArrayNode out = objectMapper.createArrayNode();
            for (JsonNode item : node) {
                out.add(canonicalize(item));
            }
            return out;
        }
        return node;
    }
}
