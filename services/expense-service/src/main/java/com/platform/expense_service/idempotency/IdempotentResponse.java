package com.platform.expense_service.idempotency;


import java.io.Serializable;

public record IdempotentResponse(
        int status,
        String contentType,
        String body
) implements Serializable {
    public static final String IN_PROGRESS_MARKER = "IN_PROGRESS";
}