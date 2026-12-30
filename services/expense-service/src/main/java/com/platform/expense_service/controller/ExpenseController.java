package com.platform.expense_service.controller;

import com.platform.expense_service.dto.CreateExpenseRequest;
import com.platform.expense_service.dto.ExpenseResponse;
import com.platform.expense_service.dto.ReviewExpenseRequest;
import com.platform.expense_service.model.Expense;
import com.platform.expense_service.repository.ExpenseRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/expenses")
public class ExpenseController {

    private final ExpenseRepository repository;
    //private final ExpenseEventPublisher eventPublisher;

    public ExpenseController(ExpenseRepository repository) {
        this.repository = repository;
        //this.eventPublisher = eventPublisher;
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> createExpense(
            @Valid @RequestBody CreateExpenseRequest request) {

        Expense expense = new Expense(
                request.title(),
                request.amount(),
                request.currency(),
                request.category(),
                request.submittedBy()
        );

        Expense saved = repository.save(expense);
        //eventPublisher.publishCreated(saved);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ExpenseResponse.from(saved));
    }

    @GetMapping
    public List<ExpenseResponse> listExpenses() {
        return repository.findAll()
                .stream()
                .map(ExpenseResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public ExpenseResponse getExpense(@PathVariable UUID id) {
        com.platform.expense_service.model.Expense expense = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Expense not found: " + id));

        return ExpenseResponse.from(expense);
    }

    @PatchMapping("/{id}/status")
    public ExpenseResponse reviewExpense(
            @PathVariable UUID id,
            @Valid @RequestBody ReviewExpenseRequest request) {

        com.platform.expense_service.model.Expense expense = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Expense not found: " + id));

        expense.review(request.status(), request.reviewerComment());
        Expense updated = repository.save(expense);

       /* if (updated.getStatus() == ExpenseStatus.APPROVED) {
            eventPublisher.publishApproved(updated);
        }*/

        return ExpenseResponse.from(updated);
    }
}
