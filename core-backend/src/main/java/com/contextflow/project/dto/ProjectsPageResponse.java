package com.contextflow.project.dto;

import java.util.List;
import lombok.Getter;
import org.springframework.data.domain.Page;

@Getter
public class ProjectsPageResponse {
    private final List<ProjectResponse> items;
    private final int page;
    private final int size;
    private final long totalElements;
    private final int totalPages;
    private final boolean hasNext;

    public ProjectsPageResponse(Page<ProjectResponse> result) {
        items = result.getContent();
        page = result.getNumber();
        size = result.getSize();
        totalElements = result.getTotalElements();
        totalPages = result.getTotalPages();
        hasNext = result.hasNext();
    }
}
