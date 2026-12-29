package com.spendwise.report;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.analytics.AnalyticsService;
import com.spendwise.analytics.dto.AnalyticsDtos.CategoryBreakdownResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.MonthlySummaryResponse;
import com.spendwise.budget.BudgetService;
import com.spendwise.budget.dto.BudgetListResponse;
import com.spendwise.common.MoneyUtils;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.BusinessRuleViolationException;
import com.spendwise.report.dto.ReportDtos.AppliedTransactionFilters;
import com.spendwise.report.dto.ReportDtos.MonthlyReportResponse;
import com.spendwise.report.dto.ReportDtos.PaymentMethodBreakdownItem;
import com.spendwise.report.dto.ReportDtos.TransactionReportSummaryResponse;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.transaction.PaymentMethod;
import com.spendwise.transaction.Transaction;
import com.spendwise.transaction.TransactionRepository;
import com.spendwise.transaction.TransactionRepository.PaymentMethodTotalProjection;
import com.spendwise.transaction.TransactionService;
import com.spendwise.transaction.TransactionSpecification;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

@Service
@ConditionalOnPersistence
public class ReportService {

    public static final String CSV_HEADER = "Date,Type,Category,Title,Payment Method,Amount (INR),Description";

    private final TransactionRepository transactionRepository;
    private final AnalyticsService analyticsService;
    private final BudgetService budgetService;
    private final EntityManager entityManager;
    private final int maxExportRows;

    public ReportService(
        TransactionRepository transactionRepository,
        AnalyticsService analyticsService,
        BudgetService budgetService,
        EntityManager entityManager,
        @Value("${spendwise.reports.max-export-rows:10000}") int maxExportRows
    ) {
        this.transactionRepository = transactionRepository;
        this.analyticsService = analyticsService;
        this.budgetService = budgetService;
        this.entityManager = entityManager;
        this.maxExportRows = Math.max(1, maxExportRows);
    }

    @Transactional(readOnly = true)
    public byte[] exportTransactionsCsv(
        Long userId,
        String search,
        TransactionType type,
        Long categoryId,
        PaymentMethod paymentMethod,
        LocalDate startDate,
        LocalDate endDate,
        String minAmountRaw,
        String maxAmountRaw
    ) {
        Specification<Transaction> spec = buildValidatedSpec(
            userId, search, type, categoryId, paymentMethod, startDate, endDate, minAmountRaw, maxAmountRaw
        );

        long totalCount = transactionRepository.count(spec);
        if (totalCount > maxExportRows) {
            throw new BusinessRuleViolationException(
                "Export exceeds the maximum allowed limit of " + maxExportRows
                    + " rows. Please apply narrower filters."
            );
        }

        Sort sort = Sort.by(Sort.Order.desc("transactionDate"), Sort.Order.desc("id"));
        StringBuilder csv = new StringBuilder(CSV_HEADER).append("\r\n");

        int chunkSize = Math.min(500, maxExportRows);
        int pageIndex = 0;
        while (true) {
            Page<Transaction> page = transactionRepository.findAll(spec, PageRequest.of(pageIndex, chunkSize, sort));
            for (Transaction t : page.getContent()) {
                csv.append(CsvSanitizer.escapeCell(t.getTransactionDate().toString(), false)).append(',')
                    .append(CsvSanitizer.escapeCell(t.getType().name(), false)).append(',')
                    .append(CsvSanitizer.escapeCell(t.getCategory().getName(), true)).append(',')
                    .append(CsvSanitizer.escapeCell(t.getTitle(), true)).append(',')
                    .append(CsvSanitizer.escapeCell(t.getPaymentMethod().name(), false)).append(',')
                    .append(CsvSanitizer.escapeCell(MoneyUtils.format(t.getAmount()), false)).append(',')
                    .append(CsvSanitizer.escapeCell(t.getDescription(), true))
                    .append("\r\n");
            }
            if (!page.hasNext()) {
                break;
            }
            pageIndex++;
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public TransactionReportSummaryResponse getFilteredTransactionSummary(
        Long userId,
        String search,
        TransactionType type,
        Long categoryId,
        PaymentMethod paymentMethod,
        LocalDate startDate,
        LocalDate endDate,
        String minAmountRaw,
        String maxAmountRaw
    ) {
        Specification<Transaction> spec = buildValidatedSpec(
            userId, search, type, categoryId, paymentMethod, startDate, endDate, minAmountRaw, maxAmountRaw
        );

        // Database-side grouped aggregation honoring the exact same Specification filters.
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
        Root<Transaction> root = cq.from(Transaction.class);
        Predicate predicate = spec.toPredicate(root, cq, cb);
        cq.multiselect(
            root.get("type"),
            cb.coalesce(cb.sum(root.get("amount")), BigDecimal.ZERO),
            cb.count(root)
        );
        if (predicate != null) {
            cq.where(predicate);
        }
        cq.groupBy(root.get("type"));

        List<Object[]> rows = entityManager.createQuery(cq).getResultList();
        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalExpense = BigDecimal.ZERO;
        long recordCount = 0L;

        for (Object[] row : rows) {
            TransactionType rowType = (TransactionType) row[0];
            BigDecimal sum = row[1] instanceof BigDecimal bd ? bd : new BigDecimal(row[1].toString());
            long count = ((Number) row[2]).longValue();
            if (rowType == TransactionType.INCOME) {
                totalIncome = totalIncome.add(sum);
            } else if (rowType == TransactionType.EXPENSE) {
                totalExpense = totalExpense.add(sum);
            }
            recordCount += count;
        }

        return new TransactionReportSummaryResponse(
            new AppliedTransactionFilters(
                search, type, categoryId, paymentMethod, startDate, endDate, minAmountRaw, maxAmountRaw
            ),
            recordCount,
            MoneyUtils.format(totalIncome),
            MoneyUtils.format(totalExpense),
            MoneyUtils.format(totalIncome.subtract(totalExpense))
        );
    }

    @Transactional(readOnly = true)
    public MonthlyReportResponse getMonthlyReport(Long userId, int year, int month) {
        BudgetService.validatePeriod(year, month);
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate endInclusive = ym.atEndOfMonth();
        LocalDate endExclusive = ym.plusMonths(1).atDay(1);

        MonthlySummaryResponse summary = analyticsService.getMonthlySummary(userId, year, month);
        CategoryBreakdownResponse expenseBreakdown = analyticsService.getCategoryBreakdown(
            userId, TransactionType.EXPENSE, start, endInclusive
        );
        CategoryBreakdownResponse incomeBreakdown = analyticsService.getCategoryBreakdown(
            userId, TransactionType.INCOME, start, endInclusive
        );

        List<PaymentMethodTotalProjection> pmRows = transactionRepository.sumByPaymentMethodForUserInRange(
            userId, start, endExclusive
        );
        List<PaymentMethodBreakdownItem> pmItems = pmRows.stream()
            .map(row -> new PaymentMethodBreakdownItem(
                row.getPaymentMethod(),
                row.getType(),
                MoneyUtils.format(row.getTotal()),
                row.getCount()
            ))
            .toList();

        BudgetListResponse budgets = budgetService.listBudgets(userId, year, month);

        return new MonthlyReportResponse(
            year,
            month,
            summary,
            expenseBreakdown.categories(),
            incomeBreakdown.categories(),
            pmItems,
            budgets.items()
        );
    }

    private Specification<Transaction> buildValidatedSpec(
        Long userId,
        String search,
        TransactionType type,
        Long categoryId,
        PaymentMethod paymentMethod,
        LocalDate startDate,
        LocalDate endDate,
        String minAmountRaw,
        String maxAmountRaw
    ) {
        if (search != null && search.length() > TransactionService.MAX_SEARCH_LENGTH) {
            throw new BusinessRuleViolationException(
                "Search keyword must not exceed " + TransactionService.MAX_SEARCH_LENGTH + " characters."
            );
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessRuleViolationException("startDate must be less than or equal to endDate.");
        }
        BigDecimal minAmount = minAmountRaw != null && !minAmountRaw.isBlank()
            ? MoneyUtils.parseStrictNonNegativeAmount(minAmountRaw.trim(), "minAmount")
            : null;
        BigDecimal maxAmount = maxAmountRaw != null && !maxAmountRaw.isBlank()
            ? MoneyUtils.parseStrictNonNegativeAmount(maxAmountRaw.trim(), "maxAmount")
            : null;
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new BusinessRuleViolationException("minAmount must be less than or equal to maxAmount.");
        }

        return TransactionSpecification.matchingFilters(
            userId, search, type, categoryId, paymentMethod, startDate, endDate, minAmount, maxAmount
        );
    }
}
