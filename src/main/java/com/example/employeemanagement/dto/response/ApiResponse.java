package com.example.employeemanagement.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;

@Getter
@AllArgsConstructor
public class ApiResponse<T> {

    private final boolean success;
    private final String message;
    private final T data;
    private final Instant timestamp;

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }

    public boolean success() {
        return success;
    }

    public String message() {
        return message;
    }

    public T data() {
        return data;
    }

    public Instant timestamp() {
        return timestamp;
    }
}