package com.contextflow.credential;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contextflow.common.api.ApiProblem;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.credential.client.AiCredentialVerifyClient;
import com.contextflow.credential.crypto.EnvelopeCryptoService;
import com.contextflow.credential.crypto.EnvelopeCryptoService.EncryptedSecret;
import com.contextflow.credential.dto.CredentialVerifyResponse;
import com.contextflow.credential.dto.DeclaredTier;
import com.contextflow.credential.service.CredentialDispatchService;
import com.contextflow.credential.service.DecryptedCredentialSnapshot;
import com.contextflow.credential.service.PlannedChatPrivacy;
import com.contextflow.identity.demo.LocalDemoIdentity;
import com.contextflow.knowledge.port.EmbeddingCredentialProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(
        properties = {
            "CF_LOCAL_ENV_IMPORT=optional:classpath:/test-no-local-env.properties",
            "contextflow.knowledge.outbox.scheduling-enabled=false"
        })
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@RequiredArgsConstructor
class CredentialDispatchIntegrationTest {
    private static final UUID USER_ID = LocalDemoIdentity.USER_ID;
    private static final String BASE64_KEK = Base64.getEncoder().encodeToString(new byte[32]);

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
        properties.add("CF_CREDENTIAL_KEK_V1", () -> BASE64_KEK);
    }

    private final MockMvc mvc;
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;
    private final CredentialDispatchService dispatchService;
    private final EnvelopeCryptoService crypto;
    private final EmbeddingCredentialProvider embeddingCredentialProvider;

    @MockitoBean private AiCredentialVerifyClient verifyClient;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM contextflow.ai_credentials");
        when(verifyClient.verify(anyString(), any(UUID.class)))
                .thenReturn(
                        new CredentialVerifyResponse(
                                true, Instant.parse("2026-12-01T00:00:00Z"), null, "NOT_TESTED"));
    }

    @Test
    void enforcesUserCredentialAndMixedTierDisclosureCfDec044() throws Exception {
        ApiProblem missing =
                assertThrows(
                        ApiProblem.class,
                        () -> dispatchService.planAndValidateChatPrivacy(USER_ID));
        assertEquals(ErrorCode.USER_CREDENTIAL_UNAVAILABLE, missing.code());

        // User PAID + Platform UNKNOWN => mixed-tier warning & disclosure required
        insertPlatformCredential("UNKNOWN", "plat-key-1");
        JsonNode userPaid = putUserKey("user-secret-v1", "PAID", null);
        assertTrue(userPaid.get("disclosureRequired").asBoolean());

        ApiProblem needMixedAck =
                assertThrows(
                        ApiProblem.class,
                        () -> dispatchService.planAndValidateChatPrivacy(USER_ID));
        assertEquals(ErrorCode.DISCLOSURE_REQUIRED, needMixedAck.code());

        mvc.perform(
                        post("/api/v1/me/privacy-acknowledgements")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.createObjectNode()
                                                .put(
                                                        "credentialId",
                                                        userPaid.get("credentialId").asText())
                                                .put(
                                                        "credentialVersion",
                                                        userPaid.get("credentialVersion").asLong())
                                                .put("disclosureVersion", "v1")
                                                .put("scope", "WORKSPACE_OPERATION")
                                                .toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.effectiveTier").value("UNKNOWN"));

        mvc.perform(get("/api/v1/me/credential"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disclosureRequired").value(false));

        PlannedChatPrivacy plannedUnknown = dispatchService.planAndValidateChatPrivacy(USER_ID);
        assertEquals(DeclaredTier.UNKNOWN, plannedUnknown.getEffectivePrivacyTierPlanned());
        assertTrue(plannedUnknown.isMixedTierWarning());
        assertThat(plannedUnknown.getPlatformTasksInUnpaidTier())
                .containsExactly("QUERY_EMBEDDING", "KB_CHUNK_EMBEDDING");

        // Downgrading platform tier UNKNOWN -> FREE invalidates effective_tier and requires re-ack
        jdbc.update(
                "UPDATE contextflow.ai_credentials SET status = 'ROTATED' WHERE owner_scope = 'PLATFORM'");
        insertPlatformCredential("FREE", "plat-key-2");

        ApiProblem downgraded =
                assertThrows(
                        ApiProblem.class,
                        () -> dispatchService.planAndValidateChatPrivacy(USER_ID));
        assertEquals(ErrorCode.DISCLOSURE_REQUIRED, downgraded.code());

        mvc.perform(
                        post("/api/v1/me/privacy-acknowledgements")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json.createObjectNode()
                                                .put(
                                                        "credentialId",
                                                        userPaid.get("credentialId").asText())
                                                .put(
                                                        "credentialVersion",
                                                        userPaid.get("credentialVersion").asLong())
                                                .put("disclosureVersion", "v1")
                                                .put("scope", "WORKSPACE_OPERATION")
                                                .toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.effectiveTier").value("FREE"));

        PlannedChatPrivacy plannedFree = dispatchService.planAndValidateChatPrivacy(USER_ID);
        assertEquals(DeclaredTier.FREE, plannedFree.getEffectivePrivacyTierPlanned());
        assertTrue(plannedFree.isMixedTierWarning());
    }

    @Test
    void decryptsForDispatchAndAllowsRotatedButBlocksRemovedForCommit() throws Exception {
        insertPlatformCredential("PAID", "plat-secret-xyz");
        Optional<String> resolvedPlat =
                embeddingCredentialProvider.resolvePlatformCredential(UUID.randomUUID());
        assertThat(resolvedPlat).contains("plat-secret-xyz");

        JsonNode v1 = putUserKey("user-secret-v1", "PAID", null);
        UUID v1Id = UUID.fromString(v1.get("credentialId").asText());

        // Rotate v1 -> v2
        JsonNode v2 = putUserKey("user-secret-v2", "PAID", null);
        UUID v2Id = UUID.fromString(v2.get("credentialId").asText());

        DecryptedCredentialSnapshot v1Decrypted =
                dispatchService.decryptUserCredentialForDispatch(USER_ID, v1Id, 1L);
        assertEquals("user-secret-v1", v1Decrypted.getApiKey());
        assertTrue(dispatchService.isUserCredentialCommittable(USER_ID, v1Id, 1L));
        assertTrue(dispatchService.isUserCredentialCommittable(USER_ID, v2Id, 2L));

        // Explicit DELETE removes active key -> both active and prior rotated cannot commit
        jdbc.update(
                "UPDATE contextflow.ai_credentials SET status = 'REMOVED', encrypted_secret = ''::bytea, wrapped_dek = ''::bytea WHERE id = ?",
                v2Id);
        assertFalse(dispatchService.isUserCredentialCommittable(USER_ID, v2Id, 2L));
        assertFalse(dispatchService.isUserCredentialCommittable(USER_ID, v1Id, 1L));
    }

    private JsonNode putUserKey(String apiKey, String tier, String disclosureVersion)
            throws Exception {
        var req =
                json.createObjectNode()
                        .put("apiKey", apiKey)
                        .put("declaredTier", tier)
                        .put("googleCloudProjectRef", "cf-proj");
        if (disclosureVersion != null) {
            req.put("disclosureVersionAcknowledged", disclosureVersion);
        }
        String res =
                mvc.perform(
                                put("/api/v1/me/credential")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(req.toString()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return json.readTree(res);
    }

    private void insertPlatformCredential(String tier, String apiKey) throws Exception {
        UUID id = UUID.randomUUID();
        EncryptedSecret enc = crypto.encrypt(null, id, apiKey);
        Long nextVer =
                jdbc.queryForObject(
                        "SELECT COALESCE(MAX(credential_version), 0) + 1 FROM contextflow.ai_credentials WHERE owner_scope = 'PLATFORM'",
                        Long.class);
        jdbc.update(
                """
                INSERT INTO contextflow.ai_credentials (
                    id, owner_scope, owner_user_id, credential_version, status, masked_label,
                    encrypted_secret, wrapped_dek, kek_version, declared_tier, google_cloud_project_ref, verified_at
                )
                VALUES (?, 'PLATFORM', NULL, ?, 'ACTIVE', '****plat', ?, ?, ?, ?, 'plat-gcp', now())
                """,
                id,
                nextVer,
                enc.getEncryptedSecret(),
                enc.getWrappedDek(),
                enc.getKekVersion(),
                tier);
    }
}
