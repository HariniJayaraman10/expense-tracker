package com.platform.expense_service.model;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "expenses")
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(name = "submitted_by", nullable = false, length = 255)
    private String submittedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExpenseStatus status;

    @Column(name = "reviewer_comment", length = 500)
    private String reviewerComment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Expense() {
        // Required by JPA
    }

    public Expense(String title,
                   BigDecimal amount,
                   String currency,
                   String category,
                   String submittedBy) {
        this.title = title;
        this.amount = amount;
        this.currency = currency.toUpperCase();
        this.category = category;
        this.submittedBy = submittedBy;
        this.status = ExpenseStatus.PENDING;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = ExpenseStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void review(ExpenseStatus newStatus, String comment) {
        if (newStatus == ExpenseStatus.PENDING) {
            throw new IllegalArgumentException("Cannot review an expense back to PENDING");
        }
        if (this.status != ExpenseStatus.PENDING) {
            throw new IllegalStateException("Expense has already been reviewed: " + this.status);
        }
        this.status = newStatus;
        this.reviewerComment = comment;
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getCategory() { return category; }
    public String getSubmittedBy() { return submittedBy; }
    public ExpenseStatus getStatus() { return status; }
    public String getReviewerComment() { return reviewerComment; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}