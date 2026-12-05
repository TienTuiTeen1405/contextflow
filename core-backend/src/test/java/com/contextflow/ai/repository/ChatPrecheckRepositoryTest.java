package com.contextflow.ai.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.contextflow.support.Pg16TestFixtures;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
class ChatPrecheckRepositoryTest {
    @Container
    static final PostgreSQLContainer<?> db =
            new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
                            .asCompatibleSubstituteFor("postgres"));

    private static JdbcTemplate jdbc;
    private static ChatPrecheckRepository repository;

    @BeforeAll
    static void migrateDatabase() {
        var dataSource =
                new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword());
        Flyway.configure().dataSource(dataSource).defaultSchema("contextflow").load().migrate();
        jdbc = new JdbcTemplate(dataSource);
        repository = new ChatPrecheckRepository(jdbc, new ObjectMapper());
    }

    @Test
    void stageReferenceIncludesOrderedUserBlocksQuoteSnapshotsAndRepliesFromMainOnly() {
        var user = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, user, "stage-ref@example.test", "Stage reader");
        var project = Pg16TestFixtures.insertProject(jdbc, user, "References", "ACTIVE");
        var conv = Pg16TestFixtures.insertConversation(jdbc, project, "Review");
        var stage = Pg16TestFixtures.insertMainStage(jdbc, project, conv, 1, "Design");
        assertThat(
                        repository
                                .findMainStageRef(project, conv, stage)
                                .orElseThrow()
                                .getSnapshotText())
                .isEqualTo("Design");

        var later =
                Pg16TestFixtures.insertTurn(
                        jdbc, user, project, conv, stage, null, 9, "Follow up", "Second answer");
        var first =
                Pg16TestFixtures.insertTurn(
                        jdbc, user, project, conv, stage, null, 2, "Question", "First answer");
        var branch =
                Pg16TestFixtures.insertSubBranch(jdbc, project, conv, stage, first, "Side topic");
        Pg16TestFixtures.insertTurn(
                jdbc, user, project, conv, stage, branch, 1, "Private question", "Private answer");

        var deletedSource = UUID.randomUUID();
        var tombstone =
                Pg16TestFixtures.insertTombstone(
                        jdbc, project, "TURN", deletedSource, "Deleted source");
        var saved =
                Pg16TestFixtures.insertTurnQuoteReference(
                        jdbc,
                        project,
                        conv,
                        later,
                        "MAIN_TURN",
                        deletedSource,
                        "Saved quote",
                        false,
                        "UNAVAILABLE",
                        tombstone);
        var another =
                Pg16TestFixtures.insertTurnQuoteReference(
                        jdbc,
                        project,
                        conv,
                        later,
                        "MAIN_TURN",
                        first,
                        "First answer",
                        false,
                        "AVAILABLE",
                        null);
        jdbc.update(
                """
                UPDATE contextflow.turns SET user_content_blocks = ?::jsonb WHERE id = ?
                """,
                """
                [{"type":"TEXT","text":"Compare"},{"type":"QUOTE_REF","quote_ref_id":"%s"},
                 {"type":"TEXT","text":"with"},{"type":"QUOTE_REF","quoteRefId":"%s"}]
                """
                        .formatted(another, saved),
                later);
        jdbc.update(
                "UPDATE contextflow.main_stages SET status='LOCKED_READONLY' WHERE id=?", stage);

        var ref = repository.findMainStageRef(project, conv, stage).orElseThrow();
        assertThat(ref.getDisplayLabel()).isEqualTo("Design");
        assertThat(ref.getSnapshotText())
                .isEqualTo(
                        "Question\nFirst answer\nCompare\nFirst answer\nwith\nSaved quote\nSecond answer");
        assertThat(repository.findMainStageRef(project, UUID.randomUUID(), stage)).isEmpty();
    }
}
