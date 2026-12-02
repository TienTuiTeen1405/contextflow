package com.contextflow.ai.service;

import com.contextflow.ai.client.InternalStreamOutcome;
import com.contextflow.common.api.ErrorCode;
import com.contextflow.knowledge.dto.ProviderErrorCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Normalizes upstream FastAPI / provider error categories into safe public SSE {@link ErrorCode}
 * payloads according to {@code CF-DEC-042}, never forwarding raw upstream details or secrets.
 */
public final class ChatErrorMapper {
    private ChatErrorMapper() {}

    public static MappedChatError mapStreamFailure(InternalStreamOutcome outcome) {
        if (outcome == null || outcome.isDispatchUncertain()) {
            return MappedChatError.builder()
                    .errorCode(ErrorCode.PROVIDER_UNAVAILABLE)
                    .userMessage(
                            "Kết nối tới nhà cung cấp AI bị gián đoạn trước khi xác nhận kết quả. Vui lòng thử lại.")
                    .retryable(false)
                    .retryAfterSeconds(null)
                    .build();
        }
        ProviderErrorCategory category = outcome.getErrorCategory();
        if (category == null) {
            return MappedChatError.builder()
                    .errorCode(ErrorCode.PROVIDER_UNAVAILABLE)
                    .userMessage("Không thể nhận phản hồi từ mô hình AI. Vui lòng thử lại.")
                    .retryable(outcome.isRetryable())
                    .retryAfterSeconds(outcome.getRetryAfterSeconds())
                    .build();
        }
        return switch (category) {
            case RATE_LIMIT_RETRYABLE ->
                    MappedChatError.builder()
                            .errorCode(ErrorCode.PROVIDER_RATE_LIMITED)
                            .userMessage(
                                    "Nhà cung cấp AI đang giới hạn tần suất tạm thời. Vui lòng đợi giây lát rồi thử lại.")
                            .retryable(true)
                            .retryAfterSeconds(outcome.getRetryAfterSeconds())
                            .build();
            case HARD_QUOTA_BLOCKED ->
                    MappedChatError.builder()
                            .errorCode(ErrorCode.PROVIDER_QUOTA_EXHAUSTED)
                            .userMessage(
                                    "Khóa API hoặc tài khoản nhà cung cấp đã hết hạn mức sử dụng.")
                            .retryable(false)
                            .retryAfterSeconds(null)
                            .build();
            case CONFIGURATION_BLOCKED -> {
                boolean isPlatform =
                        "PLATFORM_CREDENTIAL_UNAVAILABLE".equals(outcome.getErrorCode());
                yield MappedChatError.builder()
                        .errorCode(
                                isPlatform
                                        ? ErrorCode.PLATFORM_CREDENTIAL_UNAVAILABLE
                                        : ErrorCode.USER_CREDENTIAL_UNAVAILABLE)
                        .userMessage(
                                isPlatform
                                        ? "Khóa nền tảng tạm thời không khả dụng."
                                        : "Khóa API của bạn không hợp lệ hoặc không còn quyền truy cập.")
                        .retryable(false)
                        .retryAfterSeconds(null)
                        .build();
            }
            case PERMANENT_INPUT_ERROR -> {
                ErrorCode inputCode = mapPermanentInputCode(outcome.getErrorCode());
                yield MappedChatError.builder()
                        .errorCode(inputCode)
                        .userMessage(
                                "Nội dung yêu cầu không thể xử lý ở phiên bản mô hình hiện tại.")
                        .retryable(false)
                        .retryAfterSeconds(null)
                        .build();
            }
            case SOURCE_INVALIDATED ->
                    MappedChatError.builder()
                            .errorCode(ErrorCode.SOURCE_DELETED)
                            .userMessage("Nguồn dữ liệu tham chiếu không còn khả dụng.")
                            .retryable(false)
                            .retryAfterSeconds(null)
                            .build();
            case TRANSIENT_RETRYABLE ->
                    MappedChatError.builder()
                            .errorCode(ErrorCode.PROVIDER_UNAVAILABLE)
                            .userMessage("Dịch vụ AI tạm thời gián đoạn. Vui lòng thử lại.")
                            .retryable(true)
                            .retryAfterSeconds(outcome.getRetryAfterSeconds())
                            .build();
            case UNKNOWN_REQUIRES_REVIEW ->
                    MappedChatError.builder()
                            .errorCode(ErrorCode.PROVIDER_UNAVAILABLE)
                            .userMessage("Đã xảy ra lỗi không xác định từ nhà cung cấp AI.")
                            .retryable(false)
                            .retryAfterSeconds(null)
                            .build();
        };
    }

    private static ErrorCode mapPermanentInputCode(String rawCode) {
        if ("STAGE_CONTEXT_LIMIT".equals(rawCode)) {
            return ErrorCode.STAGE_CONTEXT_LIMIT;
        }
        if ("BRANCH_CONTEXT_LIMIT".equals(rawCode)) {
            return ErrorCode.BRANCH_CONTEXT_LIMIT;
        }
        return ErrorCode.VALIDATION_ERROR;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MappedChatError {
        private ErrorCode errorCode;
        private String userMessage;
        private boolean retryable;
        private Integer retryAfterSeconds;
    }
}
