package com.contextflow.common.api;

import com.fasterxml.jackson.databind.JsonNode;

public final class ApiProblem extends RuntimeException {
    private final ErrorCode code;
    private final JsonNode details;

    public ApiProblem(ErrorCode code, String message) {
        this(code, message, null);
    }

    public ApiProblem(ErrorCode code, String message, JsonNode details) {
        super(message);
        if (code.httpStatus() == null) {
            throw new IllegalArgumentException("REST error code required");
        }
        this.code = code;
        this.details = details;
    }

    public ErrorCode code() {
        return code;
    }

    public JsonNode details() {
        return details;
    }

    public static ApiProblem invalid(String message) {
        return new ApiProblem(ErrorCode.VALIDATION_ERROR, message);
    }

    public static ApiProblem missing() {
        return new ApiProblem(ErrorCode.RESOURCE_NOT_FOUND, "Resource not found.");
    }
}
