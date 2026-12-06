package com.contextflow.export.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextflow.export.config.ExportProperties;
import com.contextflow.export.dto.ExportFormat;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExportFileStorageTest {
    private static final Instant NOW = Instant.parse("2026-12-04T00:00:00Z");

    @TempDir private Path temp;

    private Path folder;
    private ExportFileStorage storage;

    @BeforeEach
    void setUp() {
        folder = temp.resolve("exports");
        ExportProperties properties = new ExportProperties();
        properties.setStorageDirectory(folder);
        storage = new ExportFileStorage(properties);
    }

    @Test
    void writesFindsAndDeletesOneFile() throws Exception {
        String key = ExportFileStorage.keyFor(UUID.randomUUID(), ExportFormat.JSON);
        assertTrue(storage.find(key).isEmpty());

        storage.write(key, new byte[] {1, 2, 3});
        assertArrayEquals(
                new byte[] {1, 2, 3}, storage.find(key).orElseThrow().getContentAsByteArray());

        storage.delete(key);
        storage.delete(key);
        assertTrue(storage.find(key).isEmpty());
    }

    @Test
    void cleanupRemovesOnlyOldExportFiles() throws Exception {
        storage.deleteOlderThan(NOW);

        String oldExport = ExportFileStorage.keyFor(UUID.randomUUID(), ExportFormat.MARKDOWN);
        String newExport = ExportFileStorage.keyFor(UUID.randomUUID(), ExportFormat.JSON);
        for (String name : new String[] {oldExport, newExport, "notes.md"}) {
            storage.write(name, new byte[] {1});
            Files.setLastModifiedTime(
                    folder.resolve(name),
                    FileTime.from(name.equals(newExport) ? NOW : NOW.minusSeconds(1)));
        }

        storage.deleteOlderThan(NOW);

        assertTrue(storage.find(oldExport).isEmpty());
        assertTrue(storage.find(newExport).isPresent());
        try (var files = Files.list(folder)) {
            assertEquals(2, files.count());
        }
    }

    @Test
    void rejectsKeysOutsideStorageDirectory() {
        String absoluteOutside = temp.resolve("outside.json").toAbsolutePath().toString();
        for (String badKey :
                new String[] {
                    null, "", "   ", "../escape.json", "sub/file.json", absoluteOutside
                }) {
            assertThrows(IllegalArgumentException.class, () -> storage.find(badKey));
            assertThrows(
                    IllegalArgumentException.class, () -> storage.write(badKey, new byte[] {1}));
            assertThrows(IllegalArgumentException.class, () -> storage.delete(badKey));
        }
    }
}
