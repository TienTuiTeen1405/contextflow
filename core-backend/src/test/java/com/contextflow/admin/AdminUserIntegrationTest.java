package com.contextflow.admin;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.identity.UserIdentity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.ai.worker.scheduling-enabled=false",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class AdminUserIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);
    }

    private final MockMvc mvc;
    private final JdbcTemplate jdbcTemplate;

    private final List<UUID> createdUsers = new ArrayList<>();
    private UUID userId;
    private UUID adminId;

    @BeforeEach
    void createUsers() {
        createdUsers.clear();
        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();

        insertUser(userId, "admin-test-user@example.com", "USER", "Test User");
        insertUser(adminId, "admin-test-admin@example.com", "ADMIN", "Test Admin");
    }

    @AfterEach
    void cleanUsers() {
        for (UUID id : createdUsers) {
            jdbcTemplate.update("DELETE FROM contextflow.users WHERE id = ?", id);
        }
        createdUsers.clear();
    }

    @Test
    void adminCanSearchUsersByEmail() throws Exception {
        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("email", "admin-test-admin@example.com")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].email").value("admin-test-admin@example.com"));
    }

    @Test
    void emailSearchEscapesLikeWildcards() throws Exception {
        UUID literalUser = UUID.randomUUID();
        insertUser(literalUser, "admin_literal@example.com", "USER", "Literal User");

        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("email", "%")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("email", "_literal")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(literalUser.toString()));
    }

    @Test
    void adminCanFilterUsersByRoleAndStatus() throws Exception {
        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("role", "ADMIN")
                                .param("status", "ACTIVE")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].role").value("ADMIN"))
                .andExpect(jsonPath("$.items[0].status").value("ACTIVE"));
    }

    @Test
    void invalidRoleOrStatusFilterIsRejected() throws Exception {
        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("role", "OWNER")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("status", "DELETED")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void adminCanPaginateUsers() throws Exception {
        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("page", "0")
                                .param("size", "1")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    void loginMethodsReflectPasswordAndGoogleOAuth() throws Exception {
        UUID googleOnlyUser = UUID.randomUUID();
        UUID bothMethodsUser = UUID.randomUUID();
        insertUser(googleOnlyUser, "google-only@example.com", "USER", "Google User");
        insertUser(bothMethodsUser, "both-methods@example.com", "USER", "Both User");

        jdbcTemplate.update(
                "UPDATE contextflow.users SET password_hash = 'hashed' WHERE id IN (?, ?)",
                userId,
                bothMethodsUser);
        insertGoogleOAuth(googleOnlyUser, "google-sub-1", "google-only@example.com");
        insertGoogleOAuth(bothMethodsUser, "google-sub-2", "both-methods@example.com");

        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("email", "admin-test-user@example.com")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].loginMethods", contains("PASSWORD")));

        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("email", "google-only@example.com")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].loginMethods", contains("GOOGLE")));

        mvc.perform(
                        get("/api/v1/admin/users")
                                .param("email", "both-methods@example.com")
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].loginMethods", contains("PASSWORD", "GOOGLE")));
    }

    @Test
    void adminCanChangeUserRole() throws Exception {
        mvc.perform(
                        patch("/api/v1/admin/users/{userId}", userId)
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void adminCanDemoteAnotherAdminWhenAnotherActiveAdminRemains() throws Exception {
        UUID secondAdminId = UUID.randomUUID();
        insertUser(secondAdminId, "second-admin@example.com", "ADMIN", "Second Admin");

        mvc.perform(
                        patch("/api/v1/admin/users/{userId}", secondAdminId)
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"USER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void adminCanDisableUserAccount() throws Exception {
        mvc.perform(
                        patch("/api/v1/admin/users/{userId}", userId)
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));
    }

    @Test
    void adminCannotDisableOrDemoteOwnAccount() throws Exception {
        mvc.perform(
                        patch("/api/v1/admin/users/{userId}", adminId)
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mvc.perform(
                        patch("/api/v1/admin/users/{userId}", adminId)
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"USER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void emptyPatchRequestIsRejected() throws Exception {
        mvc.perform(
                        patch("/api/v1/admin/users/{userId}", userId)
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void invalidRoleIsRejected() throws Exception {
        mvc.perform(
                        patch("/api/v1/admin/users/{userId}", userId)
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"SUPER_ADMIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void patchingUnknownUserReturns404() throws Exception {
        mvc.perform(
                        patch("/api/v1/admin/users/{userId}", UUID.randomUUID())
                                .with(authentication(authenticationFor(adminId, "ROLE_ADMIN")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    private UsernamePasswordAuthenticationToken authenticationFor(UUID userId, String authority) {
        return UsernamePasswordAuthenticationToken.authenticated(
                new TestUserIdentity(userId), null, List.of(new SimpleGrantedAuthority(authority)));
    }

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    void disabledAdminIsRejectedWithAccountDisabled() throws Exception {
        jdbcTemplate.update(
                "UPDATE contextflow.users SET status = 'DISABLED' WHERE id = ?", adminId);

        performAs(adminId, "ROLE_ADMIN")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ACCOUNT_DISABLED"));
    }

    @Test
    void ordinaryUserWithUserAuthorityIsForbidden() throws Exception {
        performAs(userId, "ROLE_USER")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void adminWithUserAuthorityCanAccessAdminEndpoint() throws Exception {
        performAs(adminId, "ROLE_USER").andExpect(status().isOk());
    }

    @Test
    void ordinaryUserWithAdminAuthorityIsStillForbidden() throws Exception {
        performAs(userId, "ROLE_ADMIN")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void adminWithAdminAuthorityCanAccessAdminEndpoint() throws Exception {
        performAs(adminId, "ROLE_ADMIN").andExpect(status().isOk());
    }

    private ResultActions performAs(UUID userId, String authority) throws Exception {
        UsernamePasswordAuthenticationToken auth =
                UsernamePasswordAuthenticationToken.authenticated(
                        new TestUserIdentity(userId),
                        null,
                        List.of(new SimpleGrantedAuthority(authority)));

        return mvc.perform(get("/api/v1/admin/users").with(authentication(auth)));
    }

    private void insertUser(UUID id, String email, String role, String displayName) {
        createdUsers.add(id);
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.users (id, email, display_name, role, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """,
                id,
                email,
                displayName,
                role);
    }

    private void insertGoogleOAuth(UUID userId, String subject, String email) {
        jdbcTemplate.update(
                """
                INSERT INTO contextflow.user_oauth_accounts (id, user_id, provider, provider_subject, email)
                VALUES (?, ?, 'GOOGLE', ?, ?)
                """,
                UUID.randomUUID(),
                userId,
                subject,
                email);
    }

    private static final class TestUserIdentity implements UserIdentity {

        private final UUID userId;

        private TestUserIdentity(UUID userId) {
            this.userId = userId;
        }

        @Override
        public UUID getUserId() {
            return userId;
        }
    }
}
