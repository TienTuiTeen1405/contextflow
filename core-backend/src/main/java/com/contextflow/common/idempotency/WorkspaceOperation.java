package com.contextflow.common.idempotency;

import com.contextflow.identity.service.CurrentUserProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Caller verifies ownership before replay. The receipt and all DB effects share its transaction.
 */
@Service
@RequiredArgsConstructor
public class WorkspaceOperation {
    private final OperationReceiptService receipts;
    private final CurrentUserProvider identity;
    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;

    @Transactional(propagation = Propagation.MANDATORY)
    public <T> T execute(
            UUID projectId,
            String scope,
            String key,
            Object input,
            int status,
            Class<T> type,
            Supplier<T> work) {
        UUID user = identity.getCurrentUserId();
        receipts.requireValidKey(key);
        byte[] hash = receipts.canonicalHash(input);
        jdbc.queryForList(
                "SELECT pg_advisory_xact_lock(hashtextextended(?,0))",
                user + "/" + scope + "/" + key);
        var previous = receipts.findReplay(user, scope, key, hash);
        if (previous.isPresent()) return mapper.convertValue(previous.get().getResultRef(), type);
        T result = work.get();
        receipts.recordReceipt(
                user, projectId, scope, key, hash, status, result, Duration.ofHours(24));
        return result;
    }
}
