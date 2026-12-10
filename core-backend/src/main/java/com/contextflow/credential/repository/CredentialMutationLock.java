package com.contextflow.credential.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CredentialMutationLock {
    private final JdbcTemplate jdbcTemplate;

    /** Serializes credential mutations and KEK rotation within the current transaction. */
    public void lockCredentialMutations() {
        jdbcTemplate.execute("SELECT pg_advisory_xact_lock(1128352844, 1)");
    }
}
