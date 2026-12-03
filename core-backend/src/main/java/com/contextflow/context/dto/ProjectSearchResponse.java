package com.contextflow.context.dto;

import java.util.List;

public record ProjectSearchResponse(String query, List<ProjectSearchHitResponse> items) {}
