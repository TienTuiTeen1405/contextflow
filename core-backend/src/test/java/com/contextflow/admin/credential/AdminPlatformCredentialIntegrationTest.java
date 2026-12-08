package com.contextflow.admin.credential;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.credential.client.AiCredentialVerifyClient;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.credential.dto.CredentialVerifyResponse;
import com.contextflow.credential.dto.VerifyErrorCode;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.repository.AiCredentialRepository;
import com.contextflow.identity.UserIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.ai.worker.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@Testcontainers
class AdminPlatformCredentialIntegrationTest {

    private static final String ENDPOINT = "/api/v1/admin/platform-credential";
    private static final String FIRST_KEY = "mock-platform-key-first";
    private static final String SECOND_KEY = "mock-platform-key-second";
    private static final String BAD_KEY = "synthetic-invalid-platform-key";
    private static final String BASE64_KEK = Base64.getEncoder().encodeToString(new byte[32]);
    private static final Instant CHECKED_AT = Instant.parse("2026-11-26T00:00:00Z");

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
        properties.add("CF_CREDENTIAL_KEK_V1", () -> BASE64_KEK);
    }

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AiCredentialRepository credentials;
    @Autowired private EnvelopeCryptoService crypto;

    @MockitoBean private AiCredentialVerifyClient verifyClient;

    private UUID userId;
    private UUID adminId;

    @BeforeEach
    void prepareDatabaseAndVerifier() {
        jdbc.update("DELETE FROM contextflow.ai_credentials WHERE owner_scope = 'PLATFORM'");

        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();

        insertUser(userId, "platform-test-user@example.com", "USER");
        insertUser(adminId, "platform-test-admin@example.com", "ADMIN");

        when(verifyClient.verify(anyString(), any(UUID.class)))
                .thenAnswer(invocation -> {
                    String apiKey = invocation.getArgument(0);
                    boolean valid = !BAD_KEY.equals(apiKey);

                    return new CredentialVerifyResponse(
                            valid,
                            CHECKED_AT,
                            valid ? null : VerifyErrorCode.INVALID_API_KEY,
                            "NOT_TESTED");
                });
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM contextflow.ai_credentials WHERE owner_scope = 'PLATFORM'");
        jdbc.update("DELETE FROM contextflow.users WHERE id IN (?, ?)", userId, adminId);
    }

    @Test
    void unauthenticatedAndNonAdminUsersCannotAccessPlatformCredential() throws Exception {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        performAs(userId, "ROLE_USER", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(userId, "ROLE_ADMIN", get(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(adminId, "ROLE_USER", get(ENDPOINT)).andExpect(status().isOk());
    }

    @Test
    void verifyDoesNotPersistCredentialAndNeverReturnsApiKey() throws Exception {
        var result =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                post(ENDPOINT + "/verify")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.createObjectNode()
                                                        .put("apiKey", FIRST_KEY)
                                                        .toString()))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.valid").value(true))
                        .andExpect(jsonPath("$.capabilityStatus").value("NOT_TESTED"))
                        .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain(FIRST_KEY);
        assertThat(platformCredentialCount()).isZero();

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        post(ENDPOINT + "/verify")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.createObjectNode().put("apiKey", BAD_KEY).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.errorCode").value("INVALID_API_KEY"));

        assertThat(platformCredentialCount()).isZero();
    }

    @Test
    void configuresEncryptedPlatformCredentialAndReturnsOnlyMaskedMetadata() throws Exception {
        var response = configure(FIRST_KEY);

        assertThat(response.get("credentialVersion").asLong()).isEqualTo(1);
        assertThat(response.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(response.get("maskedLabel").asText()).isEqualTo("****irst");
        assertThat(response.get("declaredTier").asText()).isEqualTo("FREE");
        assertThat(response.get("googleCloudProjectRef").asText()).isEqualTo("contextflow-sandbox");

        assertThat(response.toString())
                .doesNotContain(FIRST_KEY, "encryptedSecret", "wrappedDek", "kekVersion");

        AiCredential saved = credentials.findActivePlatformCredential().orElseThrow();

        assertThat(saved.getOwnerScope()).isEqualTo("PLATFORM");
        assertThat(saved.getOwnerUserId()).isNull();
        assertThat(saved.getEncryptedSecret()).isNotEqualTo(FIRST_KEY.getBytes(UTF_8));

        assertThat(
                        crypto.decrypt(
                                null,
                                saved.getId(),
                                saved.getKekVersion(),
                                saved.getEncryptedSecret(),
                                saved.getWrappedDek()))
                .isEqualTo(FIRST_KEY.getBytes(UTF_8));

        var statusResponse =
                performAs(adminId, "ROLE_ADMIN", get(ENDPOINT))
                        .andExpect(status().isOk())
                        .andReturn();

        assertThat(statusResponse.getResponse().getContentAsString()).doesNotContain(FIRST_KEY);
        assertThat(readBody(statusResponse.getResponse().getContentAsString())).isEqualTo(response);
    }

    @Test
    void invalidKeyDoesNotReplaceExistingPlatformCredential() throws Exception {
        var active = configure(FIRST_KEY);

        performAs(
                        adminId,
                        "ROLE_ADMIN",
                        put(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(upsertBody(BAD_KEY)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("PLATFORM_CREDENTIAL_UNAVAILABLE"));

        assertThat(platformCredentialCount()).isEqualTo(1);

        var current =
                performAs(adminId, "ROLE_ADMIN", get(ENDPOINT))
                        .andExpect(status().isOk())
                        .andReturn();

        assertThat(readBody(current.getResponse().getContentAsString())).isEqualTo(active);

        assertThat(credentials.findActivePlatformCredential().orElseThrow().getCredentialVersion())
                .isEqualTo(1);
    }

    @Test
    void rotatingCredentialIncrementsVersionAndMarksPreviousVersionRotated() throws Exception {
        var first = configure(FIRST_KEY);
        var second = configure(SECOND_KEY);

        assertThat(first.get("credentialVersion").asLong()).isEqualTo(1);
        assertThat(second.get("credentialVersion").asLong()).isEqualTo(2);
        assertThat(second.get("maskedLabel").asText()).isEqualTo("****cond");

        assertThat(
                        jdbc.queryForList(
                                """
                                SELECT status
                                FROM contextflow.ai_credentials
                                WHERE owner_scope = 'PLATFORM'
                                ORDER BY credential_version
                                """,
                                String.class))
                .containsExactly("ROTATED", "ACTIVE");

        AiCredential active = credentials.findActivePlatformCredential().orElseThrow();

        assertThat(
                        crypto.decrypt(
                                null,
                                active.getId(),
                                active.getKekVersion(),
                                active.getEncryptedSecret(),
                                active.getWrappedDek()))
                .isEqualTo(SECOND_KEY.getBytes(UTF_8));
    }

    @Test
    void deleteMarksPlatformCredentialRemovedAndClearsEncryptedBlobs() throws Exception {
        var installed = configure(FIRST_KEY);
        UUID credentialId = UUID.fromString(installed.get("credentialId").asText());

        performAs(adminId, "ROLE_ADMIN", delete(ENDPOINT)).andExpect(status().isNoContent());

        performAs(adminId, "ROLE_ADMIN", delete(ENDPOINT)).andExpect(status().isNoContent());

        assertThat(credentials.findActivePlatformCredential()).isEmpty();

        assertThat(
                        jdbc.queryForObject(
                                """
                                SELECT status = 'REMOVED'
                                    AND octet_length(encrypted_secret) = 0
                                    AND octet_length(wrapped_dek) = 0
                                FROM contextflow.ai_credentials
                                WHERE id = ?
                                """,
                                Boolean.class,
                                credentialId))
                .isTrue();

        var statusResponse =
                performAs(adminId, "ROLE_ADMIN", get(ENDPOINT))
                        .andExpect(status().isOk())
                        .andReturn();

        assertThat(readBody(statusResponse.getResponse().getContentAsString()).isEmpty()).isTrue();
    }

    private JsonNode configure(String apiKey) throws Exception {
        var result =
                performAs(
                                adminId,
                                "ROLE_ADMIN",
                                put(ENDPOINT)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(upsertBody(apiKey)))
                        .andExpect(status().isOk())
                        .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody)
                .doesNotContain(apiKey, "encryptedSecret", "wrappedDek", "kekVersion");

        return readBody(responseBody);
    }

    private String upsertBody(String apiKey) {
        return json.createObjectNode()
                .put("apiKey", apiKey)
                .put("declaredTier", "FREE")
                .put("googleCloudProjectRef", "contextflow-sandbox")
                .toString();
    }

    private org.springframework.test.web.servlet.ResultActions performAs(
            UUID id,
            String authority,
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        var auth =
                UsernamePasswordAuthenticationToken.authenticated(
                        new TestUserIdentity(id),
                        null,
                        List.of(new SimpleGrantedAuthority(authority)));

        return mvc.perform(request.with(authentication(auth)));
    }

    private void insertUser(UUID id, String email, String role) {
        jdbc.update(
                """
                INSERT INTO contextflow.users (id, email, display_name, role, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """,
                id,
                email,
                "Platform Credential Test",
                role);
    }

    private long platformCredentialCount() {
        return jdbc.queryForObject(
                """
                SELECT count(*)
                FROM contextflow.ai_credentials
                WHERE owner_scope = 'PLATFORM'
                """,
                Long.class);
    }

    private JsonNode readBody(String body) throws Exception {
        return json.readTree(body);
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
