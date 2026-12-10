package com.contextflow.ai.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.contextflow.conversation.dto.QuoteSourceKind;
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
                        "User: Question\nAssistant: First answer\nUser: Compare\nFirst answer\nwith\nSaved quote\nAssistant: Second answer");
        assertThat(repository.findMainStageRef(project, UUID.randomUUID(), stage)).isEmpty();
    }

    @Test
    void chapterReferenceReadsOrderedBlocksAndRepliesOnlyFromItsMainTurns() {
        var user = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, user, "chapter-ref@example.test", "Chapter reader");
        var project = Pg16TestFixtures.insertProject(jdbc, user, "References", "ACTIVE");
        var conv = Pg16TestFixtures.insertConversation(jdbc, project, "Review");
        var stage = Pg16TestFixtures.insertMainStage(jdbc, project, conv, 1, "Design");
        var chapter =
                Pg16TestFixtures.insertChapter(jdbc, project, conv, stage, 1, "Storage", 2L, 3L);
        var sibling =
                Pg16TestFixtures.insertChapter(jdbc, project, conv, stage, 2, "Search", 4L, 4L);
        assertThat(
                        repository
                                .findChapterRef(project, conv, stage, chapter)
                                .orElseThrow()
                                .getSnapshotText())
                .isEqualTo("Storage");

        var later =
                Pg16TestFixtures.insertTurn(
                        jdbc, user, project, conv, stage, null, 3, "Follow up", "Second reply");
        var first =
                Pg16TestFixtures.insertTurn(
                        jdbc, user, project, conv, stage, null, 2, "Question", "First reply");
        var outside =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        user,
                        project,
                        conv,
                        stage,
                        null,
                        4,
                        "Sibling question",
                        "Sibling reply");
        var branch =
                Pg16TestFixtures.insertSubBranch(jdbc, project, conv, stage, first, "Side topic");
        var side =
                Pg16TestFixtures.insertTurn(
                        jdbc, user, project, conv, stage, branch, 1, "Side question", "Side reply");
        jdbc.update(
                "UPDATE contextflow.turns SET chapter_id=? WHERE id IN (?,?,?)",
                chapter,
                first,
                later,
                side);
        jdbc.update("UPDATE contextflow.turns SET chapter_id=? WHERE id=?", sibling, outside);
        var source = UUID.randomUUID();
        var tombstone =
                Pg16TestFixtures.insertTombstone(jdbc, project, "TURN", source, "Deleted source");
        var quote =
                Pg16TestFixtures.insertTurnQuoteReference(
                        jdbc,
                        project,
                        conv,
                        later,
                        "MAIN_TURN",
                        source,
                        "Saved excerpt",
                        false,
                        "UNAVAILABLE",
                        tombstone);
        jdbc.update(
                "UPDATE contextflow.turns SET user_content_blocks=?::jsonb WHERE id=?",
                """
                [{"type":"TEXT","text":"Compare"},{"type":"QUOTE_REF","quoteRefId":"%s"},
                 {"type":"TEXT","text":"with the first reply"}]
                """
                        .formatted(quote),
                later);
        jdbc.update("UPDATE contextflow.chapters SET source_revision=3 WHERE id=?", chapter);
        jdbc.update(
                "UPDATE contextflow.main_stages SET status='LOCKED_READONLY' WHERE id=?", stage);

        var ref = repository.findChapterRef(project, conv, stage, chapter).orElseThrow();
        assertThat(ref.getDisplayLabel()).isEqualTo("Storage");
        assertThat(ref.getSourceRevision()).isEqualTo("3");
        assertThat(ref.getSnapshotText())
                .isEqualTo(
                        "User: Question\nAssistant: First reply\nUser: Compare\nSaved excerpt\nwith the first reply\nAssistant: Second reply");
    }

    @Test
    void mainTurnReferenceIncludesOrderedUserBlocksAndQuoteSnapshot() {
        var user = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, user, "turn-ref@example.test", "Turn reader");
        var project = Pg16TestFixtures.insertProject(jdbc, user, "References", "ACTIVE");
        var conv = Pg16TestFixtures.insertConversation(jdbc, project, "Review");
        var stage = Pg16TestFixtures.insertMainStage(jdbc, project, conv, 1, "Design");
        var turn =
                Pg16TestFixtures.insertTurn(
                        jdbc,
                        user,
                        project,
                        conv,
                        stage,
                        null,
                        1,
                        "Original question",
                        "Original answer");
        var tombstone =
                Pg16TestFixtures.insertTombstone(
                        jdbc, project, "TURN", UUID.randomUUID(), "Deleted");
        var quote =
                Pg16TestFixtures.insertTurnQuoteReference(
                        jdbc,
                        project,
                        conv,
                        turn,
                        "MAIN_TURN",
                        UUID.randomUUID(),
                        "Saved excerpt",
                        false,
                        "UNAVAILABLE",
                        tombstone);
        jdbc.update(
                "UPDATE contextflow.turns SET user_content_blocks=?::jsonb WHERE id=?",
                "[{\"type\":\"TEXT\",\"text\":\"Revised prompt\"},{\"type\":\"QUOTE_REF\",\"quoteRefId\":\"%s\"}]"
                        .formatted(quote),
                turn);

        var ref = repository.findMainTurnRef(project, conv, stage, turn).orElseThrow();
        assertThat(ref.getSnapshotText())
                .isEqualTo("User: Revised prompt\nSaved excerpt\nAssistant: Original answer");
    }

    @Test
    void findTurnQuoteSourceMatchesDualPaneCanonicalTurnText() {
        var user = UUID.randomUUID();
        Pg16TestFixtures.ensureUser(jdbc, user, "quote-src@example.test", "Quote reader");
        var project = Pg16TestFixtures.insertProject(jdbc, user, "Quotes", "ACTIVE");
        var conv = Pg16TestFixtures.insertConversation(jdbc, project, "Review");
        var stage = Pg16TestFixtures.insertMainStage(jdbc, project, conv, 1, "Design");
        var mainTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc, user, project, conv, stage, null, 1, "Main Q", "Main A");
        var branch = Pg16TestFixtures.insertSubBranch(jdbc, project, conv, stage, mainTurn, "Side");
        var subTurn =
                Pg16TestFixtures.insertTurn(
                        jdbc, user, project, conv, stage, branch, 1, "Sub Q", "Sub A");

        var mainSource =
                repository
                        .findQuoteSource(project, QuoteSourceKind.MAIN_TURN, mainTurn)
                        .orElseThrow();
        assertThat(mainSource.getText()).isEqualTo("User: Main Q\nAssistant: Main A");
        assertThat(mainSource.isExcludeFromAutoKb()).isFalse();

        var subSource =
                repository
                        .findQuoteSource(project, QuoteSourceKind.SUB_BRANCH_TURN, subTurn)
                        .orElseThrow();
        assertThat(subSource.getText()).isEqualTo("User: Sub Q\nAssistant: Sub A");
        assertThat(subSource.isExcludeFromAutoKb()).isTrue();
    }
}
