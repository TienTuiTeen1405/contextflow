package com.contextflow.admin.user.dto;

import java.util.List;
import lombok.Getter;
import org.springframework.data.domain.Page;

@Getter
public class AdminUsersPageResponse {
    private final List<AdminUserResponse> items;
    private final int page;
    private final int size;
    private final long totalElements;
    private final int totalPages;
    private final boolean hasNext;

    public AdminUsersPageResponse(Page<AdminUserResponse> result) {
        items = result.getContent();
        page = result.getNumber();
        size = result.getSize();
        totalElements = result.getTotalElements();
        totalPages = result.getTotalPages();
        hasNext = result.hasNext();
    }
}
