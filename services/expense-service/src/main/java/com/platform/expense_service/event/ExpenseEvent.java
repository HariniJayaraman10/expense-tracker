package com.platform.expense_service.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ExpenseEvent(
        String eventType,      // "EXPENSE_CREATED" or "EXPENSE_APPROVED"
        UUID expenseId,
        String title,
        BigDecimal amount,
        String currency,
        String status,
        String submittedBy,
        Instant occurredAt
) {
}
