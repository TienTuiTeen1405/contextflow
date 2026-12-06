package com.contextflow.export.storage;

import com.contextflow.export.config.ExportProperties;
import com.contextflow.export.dto.ExportFormat;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/** Keeps generated export files on the local disk of this Core instance. */
@Component
@RequiredArgsConstructor
public class ExportFileStorage {
    /** Matches {@link #keyFor} names only, so cleanup never touches unrelated files. */
    private static final String KEY_GLOB = "????????-????-????-????-????????????.{md,json}";

    private final ExportProperties properties;

    public static String keyFor(UUID exportId, ExportFormat format) {
        return exportId + "." + format.getExtension();
    }

    public void write(String key, byte[] content) {
        try {
            createDirectory();
            Files.write(resolve(key), content);
        } catch (IOException ex) {
            throw new UncheckedIOException("Unable to store the export file.", ex);
        }
    }

    public Optional<Resource> find(String key) {
        Path file = resolve(key);
        return Files.isRegularFile(file)
                ? Optional.of(new FileSystemResource(file))
                : Optional.empty();
    }

    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException ex) {
            throw new UncheckedIOException("Unable to delete the export file.", ex);
        }
    }

    /** Removes files that outlived their database row, e.g. after a Project was deleted. */
    public void deleteOlderThan(Instant cutoff) {
        if (Files.notExists(properties.getStorageDirectory())) {
            return;
        }
        try (DirectoryStream<Path> files =
                Files.newDirectoryStream(properties.getStorageDirectory(), KEY_GLOB)) {
            for (Path file : files) {
                if (Files.getLastModifiedTime(file).toInstant().isBefore(cutoff)) {
                    Files.deleteIfExists(file);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Unable to clean the export folder.", ex);
        }
    }

    private Path resolve(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Export storage key must not be blank.");
        }
        Path base = properties.getStorageDirectory().toAbsolutePath().normalize();
        Path resolved = base.resolve(key).normalize();
        if (!resolved.startsWith(base) || !base.equals(resolved.getParent())) {
            throw new IllegalArgumentException("Export storage key escapes storage directory.");
        }
        return resolved;
    }

    /** The default folder sits under the shared temp directory, so only Core may read it. */
    private void createDirectory() throws IOException {
        Path directory = properties.getStorageDirectory();
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.createDirectories(
                    directory,
                    PosixFilePermissions.asFileAttribute(
                            PosixFilePermissions.fromString("rwx------")));
        } else {
            Files.createDirectories(directory);
        }
    }
}
