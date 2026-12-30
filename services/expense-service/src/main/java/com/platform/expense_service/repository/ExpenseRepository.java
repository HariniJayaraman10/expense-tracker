package com.platform.expense_service.repository;

import com.platform.expense_service.model.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {
}