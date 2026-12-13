package com.lostgifts.server.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Standard JSON envelope matching the original Node.js backend response structure.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        String status,
        Integer responseCode,
        String message,
        T data,
        Object error
) {

    public static <T> ApiResponse<T> ok(String message) {
        return new ApiResponse<>("ok", null, message, null, null);
    }

    public static <T> ApiResponse<T> ok(int responseCode, String message) {
        return new ApiResponse<>("ok", responseCode, message, null, null);
    }

    public static <T> ApiResponse<T> ok(int responseCode, String message, T data) {
        return new ApiResponse<>("ok", responseCode, message, data, null);
    }

    public static <T> ApiResponse<T> notOk(String message) {
        return new ApiResponse<>("not ok", null, message, null, null);
    }

    public static <T> ApiResponse<T> notOk(int responseCode, String message) {
        return new ApiResponse<>("not ok", responseCode, message, null, null);
    }

    public static <T> ApiResponse<T> invalidPayload(Object error) {
        return new ApiResponse<>("not ok", null, "Invalid Payload", null, error);
    }
}
