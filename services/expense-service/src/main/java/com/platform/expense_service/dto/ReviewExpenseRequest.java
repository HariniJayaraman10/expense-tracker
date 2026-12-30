package com.platform.expense_service.dto;


import com.platform.expense_service.model.ExpenseStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewExpenseRequest(
        @NotNull(message = "Status is required")
        ExpenseStatus status,

        @Size(max = 500, message = "Reviewer comment must be at most 500 characters")
        String reviewerComment
) {
}
