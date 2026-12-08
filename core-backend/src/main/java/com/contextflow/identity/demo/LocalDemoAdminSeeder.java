package com.contextflow.identity.demo;

import java.util.Arrays;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local-demo-admin")
@RequiredArgsConstructor
public class LocalDemoAdminSeeder implements ApplicationRunner {
    private final JdbcTemplate jdbcTemplate;
    private final Environment environment;

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        boolean forbiddenCombination =
                Arrays.stream(environment.getActiveProfiles())
                        .anyMatch(profile ->
                                "prod".equalsIgnoreCase(profile)
                                        || "production".equalsIgnoreCase(profile)
                                        || "local-demo".equalsIgnoreCase(profile));
        if (forbiddenCombination) {
            throw new IllegalStateException(
                    "local-demo-admin profile cannot be combined with production or local-demo.");
        }
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.users (id, email, display_name, role, status)
                VALUES (?, ?, ?, 'ADMIN', 'ACTIVE')
                ON CONFLICT (id) DO NOTHING
                """,
                LocalDemoAdminIdentity.USER_ID,
                LocalDemoAdminIdentity.EMAIL,
                LocalDemoAdminIdentity.DISPLAY_NAME);
        Boolean valid =
                jdbcTemplate.queryForObject(
                        """
                        SELECT email = ?
                            AND role = 'ADMIN'
                            AND status = 'ACTIVE'
                            AND password_hash IS NULL
                        FROM contextflow.users
                        WHERE id = ?
                        """,
                        Boolean.class,
                        LocalDemoAdminIdentity.EMAIL,
                        LocalDemoAdminIdentity.USER_ID);
        if (!Boolean.TRUE.equals(valid)) {
            throw new IllegalStateException(
                    "Reserved local-demo-admin user conflicts with DB data.");
        }
    }
}
