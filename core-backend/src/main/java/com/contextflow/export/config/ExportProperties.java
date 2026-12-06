package com.contextflow.export.config;

import java.nio.file.Path;
import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties("contextflow.export")
public class ExportProperties {
    /** Server-side folder holding generated files until they expire. */
    private Path storageDirectory =
            Path.of(System.getProperty("java.io.tmpdir"), "contextflow-exports");

    /** How long a finished file can be downloaded. */
    private Duration fileTtl = Duration.ofHours(24);

    /** A job still processing after this long is treated as abandoned. */
    private Duration processingTimeout = Duration.ofHours(1);
}
