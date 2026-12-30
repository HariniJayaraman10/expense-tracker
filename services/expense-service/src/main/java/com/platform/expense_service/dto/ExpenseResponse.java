package com.platform.expense_service.dto;

import com.platform.expense_service.model.Expense;
import com.platform.expense_service.model.ExpenseStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ExpenseResponse(
        UUID id,
        String title,
        BigDecimal amount,
        String currency,
        String category,
        String submittedBy,
        ExpenseStatus status,
        String reviewerComment,
        Instant createdAt,
        Instant updatedAt
) {
    public static ExpenseResponse from(Expense expense) {
        return new ExpenseResponse(
                expense.getId(),
                expense.getTitle(),
                expense.getAmount(),
                expense.getCurrency(),
                expense.getCategory(),
                expense.getSubmittedBy(),
                expense.getStatus(),
                expense.getReviewerComment(),
                expense.getCreatedAt(),
                expense.getUpdatedAt()
        );
    }
}
