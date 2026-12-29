package com.spendwise.budget;

import java.math.BigDecimal;
import java.util.Objects;

import com.spendwise.category.Category;
import com.spendwise.common.BaseAuditableEntity;
import com.spendwise.common.TransactionType;
import com.spendwise.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "budgets")
public class Budget extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "category_type", nullable = false, length = 16)
    private TransactionType categoryType = TransactionType.EXPENSE;

    @Min(2000)
    @Max(2100)
    @Column(name = "budget_year", nullable = false, columnDefinition = "SMALLINT UNSIGNED")
    private int budgetYear;

    @Min(1)
    @Max(12)
    @Column(name = "budget_month", nullable = false, columnDefinition = "TINYINT UNSIGNED")
    private short budgetMonth;

    @NotNull
    @DecimalMin(value = "0.01")
    @Digits(integer = 13, fraction = 2)
    @Column(name = "amount_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountLimit;

    public Budget() {
    }

    public Budget(User user, Category category, int budgetYear, short budgetMonth, BigDecimal amountLimit) {
        this.user = user;
        this.category = category;
        this.categoryType = TransactionType.EXPENSE;
        this.budgetYear = budgetYear;
        this.budgetMonth = budgetMonth;
        this.amountLimit = amountLimit;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public TransactionType getCategoryType() {
        return categoryType;
    }

    public void setCategoryType(TransactionType categoryType) {
        this.categoryType = categoryType;
    }

    public int getBudgetYear() {
        return budgetYear;
    }

    public void setBudgetYear(int budgetYear) {
        this.budgetYear = budgetYear;
    }

    public short getBudgetMonth() {
        return budgetMonth;
    }

    public void setBudgetMonth(short budgetMonth) {
        this.budgetMonth = budgetMonth;
    }

    public BigDecimal getAmountLimit() {
        return amountLimit;
    }

    public void setAmountLimit(BigDecimal amountLimit) {
        this.amountLimit = amountLimit;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Budget other = (Budget) o;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Budget{id=" + id
            + ", categoryType=" + categoryType
            + ", budgetYear=" + budgetYear
            + ", budgetMonth=" + budgetMonth
            + ", amountLimit=" + amountLimit
            + '}';
    }
}
