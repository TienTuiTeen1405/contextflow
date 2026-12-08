package com.contextflow.admin.encryption;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.credential.dto.CredentialStatus;
import com.contextflow.credential.dto.DeclaredTier;
import com.contextflow.credential.entity.AiCredential;
import com.contextflow.credential.repository.AiCredentialRepository;
import com.contextflow.identity.UserIdentity;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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
class KekRotationIntegrationTest {

    private static final String ENDPOINT = "/api/v1/admin/encryption/rotate-kek";

    private static final String KEK_V1 = Base64.getEncoder().encodeToString(new byte[32]);

    private static final String KEK_V2 =
            Base64.getEncoder()
                    .encodeToString(
                            new byte[] {
                                1, 1, 1, 1, 1, 1, 1, 1,
                                1, 1, 1, 1, 1, 1, 1, 1,
                                1, 1, 1, 1, 1, 1, 1, 1,
                                1, 1, 1, 1, 1, 1, 1, 1
                            });
    private static final AtomicReference<String> CURRENT_KEK_VERSION = new AtomicReference<>("v1");

    private static final UUID FIRST_CREDENTIAL_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final UUID SECOND_CREDENTIAL_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);

        properties.add("CF_CREDENTIAL_KEK_V1", () -> KEK_V1);
        properties.add("CF_CREDENTIAL_KEK_V2", () -> KEK_V2);
        properties.add("CF_CREDENTIAL_KEK_CURRENT_VERSION", CURRENT_KEK_VERSION::get);
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AiCredentialRepository credentials;
    @Autowired private EnvelopeCryptoService crypto;

    private UUID userId;
    private UUID adminId;

    @BeforeEach
    void prepareDatabase() {
        CURRENT_KEK_VERSION.set("v1");

        userId = UUID.randomUUID();
        adminId = UUID.randomUUID();

        insertUser(userId, "kek-test-user@example.com", "USER");
        insertUser(adminId, "kek-test-admin@example.com", "ADMIN");
    }

    @AfterEach
    void cleanDatabase() {
        jdbc.update(
                """
                DELETE FROM contextflow.ai_credentials
                WHERE owner_scope = 'PLATFORM'
                   OR owner_user_id IN (?, ?)
                """,
                userId,
                adminId);

        jdbc.update("DELETE FROM contextflow.users WHERE id IN (?, ?)", userId, adminId);

        CURRENT_KEK_VERSION.set("v1");
    }

    @Test
    void onlyDatabaseAdminCanRotateKek() throws Exception {
        performAs(userId, "ROLE_USER", post(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(userId, "ROLE_ADMIN", post(ENDPOINT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        performAs(adminId, "ROLE_USER", post(ENDPOINT)).andExpect(status().isOk());
    }

    @Test
    void rotatesUserAndPlatformCredentialsWithoutChangingEncryptedSecrets() throws Exception {

        AiCredential userCredential =
                createCredential(
                        "USER", userId, FIRST_CREDENTIAL_ID, "user-secret-for-kek-rotation");

        AiCredential platformCredential =
                createCredential(
                        "PLATFORM", null, SECOND_CREDENTIAL_ID, "platform-secret-for-kek-rotation");

        byte[] userEncryptedSecret = userCredential.getEncryptedSecret().clone();

        byte[] platformEncryptedSecret = platformCredential.getEncryptedSecret().clone();

        CURRENT_KEK_VERSION.set("v2");

        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetKekVersion").value("v2"))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.rewrapped").value(2))
                .andExpect(jsonPath("$.blocked").value(0))
                .andExpect(jsonPath("$.skipped").value(0));

        AiCredential rotatedUser = credentials.findById(FIRST_CREDENTIAL_ID).orElseThrow();

        AiCredential rotatedPlatform = credentials.findById(SECOND_CREDENTIAL_ID).orElseThrow();

        assertThat(rotatedUser.getKekVersion()).isEqualTo("v2");
        assertThat(rotatedPlatform.getKekVersion()).isEqualTo("v2");

        assertThat(rotatedUser.getEncryptedSecret()).containsExactly(userEncryptedSecret);

        assertThat(rotatedPlatform.getEncryptedSecret()).containsExactly(platformEncryptedSecret);

        assertThat(
                        crypto.decrypt(
                                userId,
                                rotatedUser.getId(),
                                rotatedUser.getKekVersion(),
                                rotatedUser.getEncryptedSecret(),
                                rotatedUser.getWrappedDek()))
                .isEqualTo(
                        "user-secret-for-kek-rotation"
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertThat(
                        crypto.decrypt(
                                null,
                                rotatedPlatform.getId(),
                                rotatedPlatform.getKekVersion(),
                                rotatedPlatform.getEncryptedSecret(),
                                rotatedPlatform.getWrappedDek()))
                .isEqualTo(
                        "platform-secret-for-kek-rotation"
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    void failedRotationRollsBackPreviouslyRewrappedCredentials() throws Exception {

        AiCredential validCredential =
                createCredential("USER", userId, FIRST_CREDENTIAL_ID, "valid-secret-for-rollback");

        AiCredential corruptedCredential =
                createCredential(
                        "PLATFORM", null, SECOND_CREDENTIAL_ID, "corrupted-secret-for-rollback");

        byte[] originalValidWrappedDek = validCredential.getWrappedDek().clone();

        byte[] originalCorruptedWrappedDek = corruptedCredential.getWrappedDek().clone();

        byte[] originalValidSecret = validCredential.getEncryptedSecret().clone();

        byte[] corruptedDek = corruptedCredential.getWrappedDek().clone();

        corruptedDek[corruptedDek.length - 1] ^= 0x01;

        corruptedCredential.setWrappedDek(corruptedDek);
        credentials.saveAndFlush(corruptedCredential);

        CURRENT_KEK_VERSION.set("v2");

        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT)).andExpect(status().isServiceUnavailable());

        AiCredential unchangedValid = credentials.findById(FIRST_CREDENTIAL_ID).orElseThrow();

        AiCredential unchangedCorrupted = credentials.findById(SECOND_CREDENTIAL_ID).orElseThrow();

        assertThat(unchangedValid.getKekVersion()).isEqualTo("v1");

        assertThat(unchangedValid.getWrappedDek()).containsExactly(originalValidWrappedDek);

        assertThat(unchangedValid.getEncryptedSecret()).containsExactly(originalValidSecret);

        assertThat(unchangedCorrupted.getKekVersion()).isEqualTo("v1");

        assertThat(unchangedCorrupted.getWrappedDek()).containsExactly(corruptedDek);

        assertThat(unchangedCorrupted.getStatus()).isEqualTo(CredentialStatus.ACTIVE);
    }

    @Test
    void secondRotationSkipsCredentialsAlreadyUsingCurrentKek() throws Exception {

        createCredential("USER", userId, FIRST_CREDENTIAL_ID, "idempotent-secret");

        CURRENT_KEK_VERSION.set("v2");

        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rewrapped").value(1))
                .andExpect(jsonPath("$.skipped").value(0));

        AiCredential rotated = credentials.findById(FIRST_CREDENTIAL_ID).orElseThrow();

        byte[] wrappedDekAfterFirstRotation = rotated.getWrappedDek().clone();

        performAs(adminId, "ROLE_ADMIN", post(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rewrapped").value(0))
                .andExpect(jsonPath("$.skipped").value(1));

        AiCredential afterSecondRotation = credentials.findById(FIRST_CREDENTIAL_ID).orElseThrow();

        assertThat(afterSecondRotation.getKekVersion()).isEqualTo("v2");

        assertThat(afterSecondRotation.getWrappedDek())
                .containsExactly(wrappedDekAfterFirstRotation);
    }

    private AiCredential createCredential(
            String ownerScope, UUID ownerUserId, UUID credentialId, String apiKey)
            throws Exception {

        EnvelopeCryptoService.EncryptedSecret encrypted =
                crypto.encrypt(ownerUserId, credentialId, apiKey);

        Instant now = Instant.now();

        AiCredential credential =
                AiCredential.builder()
                        .id(credentialId)
                        .ownerScope(ownerScope)
                        .ownerUserId(ownerUserId)
                        .credentialVersion(1)
                        .status(CredentialStatus.ACTIVE)
                        .maskedLabel("****test")
                        .encryptedSecret(encrypted.getEncryptedSecret())
                        .wrappedDek(encrypted.getWrappedDek())
                        .kekVersion(encrypted.getKekVersion())
                        .declaredTier(DeclaredTier.FREE)
                        .googleCloudProjectRef("contextflow-kek-test")
                        .verifiedAt(now)
                        .createdAt(now)
                        .updatedAt(now)
                        .build();

        return credentials.saveAndFlush(credential);
    }

    private void insertUser(UUID id, String email, String role) {
        jdbc.update(
                """
                INSERT INTO contextflow.users
                    (id, email, display_name, role, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """,
                id,
                email,
                "KEK Rotation Test",
                role);
    }

    private ResultActions performAs(
            UUID id, String authority, MockHttpServletRequestBuilder request) throws Exception {

        var authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        new TestUserIdentity(id),
                        null,
                        List.of(new SimpleGrantedAuthority(authority)));

        return mvc.perform(request.with(authentication(authentication)));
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
