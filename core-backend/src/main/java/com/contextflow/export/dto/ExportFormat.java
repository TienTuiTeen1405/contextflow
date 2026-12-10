package com.contextflow.export.dto;

import java.nio.charset.StandardCharsets;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;

/** Output format of an export with its download media type and file extension. */
@Getter
@RequiredArgsConstructor
public enum ExportFormat {
    MARKDOWN("md", new MediaType("text", "markdown", StandardCharsets.UTF_8)),
    JSON("json", MediaType.APPLICATION_JSON);

    private final String extension;
    private final MediaType mediaType;
}
