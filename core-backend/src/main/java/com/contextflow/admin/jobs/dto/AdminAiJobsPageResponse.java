package com.contextflow.admin.jobs.dto;

import java.util.List;
import lombok.Getter;

@Getter
public class AdminAiJobsPageResponse {
    private final List<AdminAiJobResponse> items;
    private final int page;
    private final int size;
    private final long totalElements;
    private final int totalPages;
    private final boolean hasNext;

    public AdminAiJobsPageResponse(
            List<AdminAiJobResponse> items, int page, int size, long totalElements) {
        this.items = items;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = size > 0 ? (int) Math.ceil((double) totalElements / size) : 0;
        this.hasNext = (long) (page + 1) * size < totalElements;
    }
}
