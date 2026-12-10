package com.contextflow.admin.credential.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminPlatformCredentialRepository {

    private final JdbcTemplate jdbcTemplate;

    public long findLatestPlatformVersion() {
        Long version =
                jdbcTemplate.queryForObject(
                        """
                        SELECT COALESCE(MAX(credential_version), 0)
                        FROM contextflow.ai_credentials
                        WHERE owner_scope = 'PLATFORM'
                        """,
                        Long.class);

        return version == null ? 0L : version;
    }
}
