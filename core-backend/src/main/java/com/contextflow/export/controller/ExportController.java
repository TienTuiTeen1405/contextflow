package com.contextflow.export.controller;

import com.contextflow.export.dto.ExportCreateRequest;
import com.contextflow.export.dto.ExportDownload;
import com.contextflow.export.dto.ExportJobResponse;
import com.contextflow.export.service.ExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/exports")
@RequiredArgsConstructor
@Tag(name = "Exports", description = "Markdown and JSON exports of the current user's data")
public class ExportController {
    private final ExportService exportService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an export file")
    public ExportJobResponse create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody ExportCreateRequest request) {
        return exportService.create(idempotencyKey, request);
    }

    @GetMapping("/{exportId}")
    @Operation(summary = "Get the status and file metadata of an export")
    public ExportJobResponse get(@PathVariable UUID exportId) {
        return exportService.get(exportId);
    }

    @GetMapping("/{exportId}/download")
    @Operation(summary = "Download a completed export file")
    public ResponseEntity<Resource> download(@PathVariable UUID exportId) {
        ExportDownload download = exportService.download(exportId);
        return ResponseEntity.ok()
                .contentType(download.getFormat().getMediaType())
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(download.getFileName())
                                .build()
                                .toString())
                .body(download.getFile());
    }
}
