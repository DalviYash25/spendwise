package com.spendwise.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.analytics.dto.AnalyticsDtos.CategoryBreakdownItem;
import com.spendwise.analytics.dto.AnalyticsDtos.CategoryBreakdownResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.IncomeVsExpenseResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.MonthlyCashFlowPoint;
import com.spendwise.analytics.dto.AnalyticsDtos.MonthlySummaryResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.PeriodCompareResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.PeriodDelta;
import com.spendwise.analytics.dto.AnalyticsDtos.PeriodTotals;
import com.spendwise.analytics.dto.AnalyticsDtos.SpendingTrendsResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.TrendPoint;
import com.spendwise.budget.BudgetService;
import com.spendwise.common.MoneyUtils;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.BusinessRuleViolationException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.transaction.TransactionRepository;
import com.spendwise.transaction.TransactionRepository.CategoryTotalProjection;
import com.spendwise.transaction.TransactionRepository.DailyTotalProjection;
import com.spendwise.transaction.TransactionRepository.MonthlyTypeTotalProjection;
import com.spendwise.transaction.TransactionRepository.TypeTotalProjection;

@Service
@ConditionalOnPersistence
public class AnalyticsService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
    private static final int MAX_MONTHS_WINDOW = 24;
    private static final int MAX_DAILY_DAYS = 93;

    private final TransactionRepository transactionRepository;

    public AnalyticsService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public IncomeVsExpenseResponse getIncomeVsExpense(
        Long userId,
        Integer months,
        LocalDate startDate,
        LocalDate endDate
    ) {
        YearMonth startYm;
        YearMonth endYm;

        if (startDate != null || endDate != null) {
            if (startDate == null || endDate == null) {
                throw new BusinessRuleViolationException("Both startDate and endDate must be provided together.");
            }
            validateDateRange(startDate, endDate);
            startYm = YearMonth.from(startDate);
            endYm = YearMonth.from(endDate);
        } else {
            int window = months != null ? months : 6;
            if (window < 1 || window > MAX_MONTHS_WINDOW) {
                throw new BusinessRuleViolationException("months must be between 1 and " + MAX_MONTHS_WINDOW + ".");
            }
            endYm = YearMonth.now();
            startYm = endYm.minusMonths(window - 1L);
        }

        long monthSpan = ChronoUnit.MONTHS.between(startYm, endYm) + 1;
        if (monthSpan > MAX_MONTHS_WINDOW) {
            throw new BusinessRuleViolationException("Date range must not exceed " + MAX_MONTHS_WINDOW + " months.");
        }

        LocalDate queryStart = startYm.atDay(1);
        LocalDate queryEndExclusive = endYm.plusMonths(1).atDay(1);

        Map<YearMonth, BigDecimal> incomeByMonth = new HashMap<>();
        Map<YearMonth, BigDecimal> expenseByMonth = new HashMap<>();
        for (MonthlyTypeTotalProjection row : transactionRepository.sumByMonthAndTypeForUserInRange(
            userId, queryStart, queryEndExclusive
        )) {
            YearMonth ym = YearMonth.of(row.getYear(), row.getMonth());
            if (row.getType() == TransactionType.INCOME) {
                incomeByMonth.merge(ym, row.getTotal(), BigDecimal::add);
            } else if (row.getType() == TransactionType.EXPENSE) {
                expenseByMonth.merge(ym, row.getTotal(), BigDecimal::add);
            }
        }

        List<MonthlyCashFlowPoint> series = new ArrayList<>((int) monthSpan);
        for (YearMonth cursor = startYm; !cursor.isAfter(endYm); cursor = cursor.plusMonths(1)) {
            BigDecimal income = incomeByMonth.getOrDefault(cursor, BigDecimal.ZERO);
            BigDecimal expense = expenseByMonth.getOrDefault(cursor, BigDecimal.ZERO);
            BigDecimal net = income.subtract(expense);
            series.add(new MonthlyCashFlowPoint(
                cursor.getYear(),
                cursor.getMonthValue(),
                cursor.format(MONTH_LABEL),
                MoneyUtils.format(income),
                MoneyUtils.format(expense),
                MoneyUtils.format(net)
            ));
        }

        return new IncomeVsExpenseResponse(series);
    }

    @Transactional(readOnly = true)
    public CategoryBreakdownResponse getCategoryBreakdown(
        Long userId,
        TransactionType type,
        LocalDate startDate,
        LocalDate endDate
    ) {
        YearMonth currentMonth = YearMonth.now();
        LocalDate effectiveStart = startDate != null ? startDate : currentMonth.atDay(1);
        LocalDate effectiveEnd = endDate != null ? endDate : currentMonth.atEndOfMonth();
        validateDateRange(effectiveStart, effectiveEnd);

        TransactionType effectiveType = type != null ? type : TransactionType.EXPENSE;
        List<CategoryTotalProjection> rows = transactionRepository.sumByCategoryForUserInRange(
            userId, effectiveType, effectiveStart, effectiveEnd.plusDays(1)
        );

        BigDecimal total = BigDecimal.ZERO;
        for (CategoryTotalProjection row : rows) {
            total = total.add(row.getTotal());
        }

        List<CategoryBreakdownItem> items = new ArrayList<>(rows.size());
        for (CategoryTotalProjection row : rows) {
            String share = total.compareTo(BigDecimal.ZERO) > 0
                ? row.getTotal().multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP).toPlainString()
                : "0.00";
            items.add(new CategoryBreakdownItem(
                row.getCategoryId(),
                row.getCategoryName(),
                row.getCategoryIcon(),
                row.getCategoryColorHex(),
                row.isCategoryArchived(),
                MoneyUtils.format(row.getTotal()),
                share,
                row.getCount()
            ));
        }

        return new CategoryBreakdownResponse(
            effectiveType,
            effectiveStart,
            effectiveEnd,
            MoneyUtils.format(total),
            items
        );
    }

    @Transactional(readOnly = true)
    public SpendingTrendsResponse getSpendingTrends(
        Long userId,
        TrendGranularity granularity,
        TransactionType type,
        LocalDate startDate,
        LocalDate endDate
    ) {
        TrendGranularity effectiveGranularity = granularity != null ? granularity : TrendGranularity.DAILY;
        TransactionType effectiveType = type != null ? type : TransactionType.EXPENSE;

        LocalDate effectiveEnd = endDate != null ? endDate : LocalDate.now();
        LocalDate effectiveStart = startDate != null
            ? startDate
            : (effectiveGranularity == TrendGranularity.DAILY
                ? effectiveEnd.minusDays(29)
                : YearMonth.from(effectiveEnd).minusMonths(5).atDay(1));

        validateDateRange(effectiveStart, effectiveEnd);

        List<TrendPoint> points = new ArrayList<>();
        if (effectiveGranularity == TrendGranularity.DAILY) {
            long days = ChronoUnit.DAYS.between(effectiveStart, effectiveEnd) + 1;
            if (days > MAX_DAILY_DAYS) {
                throw new BusinessRuleViolationException(
                    "DAILY spending trends range must not exceed " + MAX_DAILY_DAYS + " days."
                );
            }
            Map<LocalDate, DailyTotalProjection> map = new HashMap<>();
            for (DailyTotalProjection row : transactionRepository.sumDailyForUserInRange(
                userId, effectiveType, effectiveStart, effectiveEnd.plusDays(1)
            )) {
                map.put(row.getPeriodDate(), row);
            }
            for (LocalDate cursor = effectiveStart; !cursor.isAfter(effectiveEnd); cursor = cursor.plusDays(1)) {
                DailyTotalProjection row = map.get(cursor);
                BigDecimal amount = row != null ? row.getTotal() : BigDecimal.ZERO;
                long count = row != null ? row.getCount() : 0L;
                points.add(new TrendPoint(cursor.toString(), MoneyUtils.format(amount), count));
            }
        } else {
            YearMonth startYm = YearMonth.from(effectiveStart);
            YearMonth endYm = YearMonth.from(effectiveEnd);
            long months = ChronoUnit.MONTHS.between(startYm, endYm) + 1;
            if (months > MAX_MONTHS_WINDOW) {
                throw new BusinessRuleViolationException(
                    "MONTHLY spending trends range must not exceed " + MAX_MONTHS_WINDOW + " months."
                );
            }
            Map<YearMonth, BigDecimal> totals = new HashMap<>();
            Map<YearMonth, Long> counts = new HashMap<>();
            for (MonthlyTypeTotalProjection row : transactionRepository.sumByMonthAndTypeForUserInRange(
                userId, startYm.atDay(1), endYm.plusMonths(1).atDay(1)
            )) {
                if (row.getType() == effectiveType) {
                    YearMonth ym = YearMonth.of(row.getYear(), row.getMonth());
                    totals.merge(ym, row.getTotal(), BigDecimal::add);
                    counts.merge(ym, row.getCount(), Long::sum);
                }
            }
            for (YearMonth cursor = startYm; !cursor.isAfter(endYm); cursor = cursor.plusMonths(1)) {
                points.add(new TrendPoint(
                    cursor.toString(),
                    MoneyUtils.format(totals.getOrDefault(cursor, BigDecimal.ZERO)),
                    counts.getOrDefault(cursor, 0L)
                ));
            }
        }

        return new SpendingTrendsResponse(
            effectiveGranularity.name(),
            effectiveType,
            effectiveStart,
            effectiveEnd,
            points
        );
    }

    @Transactional(readOnly = true)
    public MonthlySummaryResponse getMonthlySummary(Long userId, int year, int month) {
        BudgetService.validatePeriod(year, month);
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate endExclusive = ym.plusMonths(1).atDay(1);

        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        long count = 0L;
        for (TypeTotalProjection row : transactionRepository.sumByTypeForUserInRange(userId, start, endExclusive)) {
            if (row.getType() == TransactionType.INCOME) {
                income = income.add(row.getTotal());
            } else if (row.getType() == TransactionType.EXPENSE) {
                expense = expense.add(row.getTotal());
            }
            count += row.getCount();
        }

        BigDecimal netSavings = income.subtract(expense);
        String savingsRate = income.compareTo(BigDecimal.ZERO) > 0
            ? netSavings.multiply(HUNDRED).divide(income, 2, RoundingMode.HALF_UP).toPlainString()
            : null;
        BigDecimal avgDailyExpense = expense.divide(
            BigDecimal.valueOf(ym.lengthOfMonth()), 2, RoundingMode.HALF_UP
        );

        CategoryBreakdownResponse expenseBreakdown = getCategoryBreakdown(
            userId, TransactionType.EXPENSE, ym.atDay(1), ym.atEndOfMonth()
        );
        CategoryBreakdownItem topCategory = expenseBreakdown.categories().isEmpty()
            ? null
            : expenseBreakdown.categories().get(0);

        return new MonthlySummaryResponse(
            year,
            month,
            MoneyUtils.format(income),
            MoneyUtils.format(expense),
            MoneyUtils.format(netSavings),
            savingsRate,
            MoneyUtils.format(avgDailyExpense),
            count,
            topCategory
        );
    }

    @Transactional(readOnly = true)
    public PeriodCompareResponse comparePeriods(
        Long userId,
        LocalDate currentStart,
        LocalDate currentEnd,
        LocalDate previousStart,
        LocalDate previousEnd
    ) {
        validateDateRange(currentStart, currentEnd);
        validateDateRange(previousStart, previousEnd);

        BigDecimal[] cur = computePeriodTotals(userId, currentStart, currentEnd);
        BigDecimal[] prev = computePeriodTotals(userId, previousStart, previousEnd);

        BigDecimal curIncome = cur[0];
        BigDecimal curExpense = cur[1];
        BigDecimal curNet = curIncome.subtract(curExpense);

        BigDecimal prevIncome = prev[0];
        BigDecimal prevExpense = prev[1];
        BigDecimal prevNet = prevIncome.subtract(prevExpense);

        BigDecimal incomeDelta = curIncome.subtract(prevIncome);
        BigDecimal expenseDelta = curExpense.subtract(prevExpense);
        BigDecimal netDelta = curNet.subtract(prevNet);

        return new PeriodCompareResponse(
            new PeriodTotals(
                currentStart, currentEnd,
                MoneyUtils.format(curIncome), MoneyUtils.format(curExpense), MoneyUtils.format(curNet)
            ),
            new PeriodTotals(
                previousStart, previousEnd,
                MoneyUtils.format(prevIncome), MoneyUtils.format(prevExpense), MoneyUtils.format(prevNet)
            ),
            new PeriodDelta(
                MoneyUtils.format(incomeDelta),
                percentChangeOrNull(incomeDelta, prevIncome),
                MoneyUtils.format(expenseDelta),
                percentChangeOrNull(expenseDelta, prevExpense),
                MoneyUtils.format(netDelta),
                percentChangeOrNull(netDelta, prevNet)
            )
        );
    }

    private BigDecimal[] computePeriodTotals(Long userId, LocalDate start, LocalDate endInclusive) {
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        for (TypeTotalProjection row : transactionRepository.sumByTypeForUserInRange(
            userId, start, endInclusive.plusDays(1)
        )) {
            if (row.getType() == TransactionType.INCOME) {
                income = income.add(row.getTotal());
            } else if (row.getType() == TransactionType.EXPENSE) {
                expense = expense.add(row.getTotal());
            }
        }
        return new BigDecimal[] { income, expense };
    }

    /**
     * Computes percentage change using {@code delta * 100 / |previous|}.
     * Returns {@code null} when previous is {@code 0.00} (avoiding division by zero
     * and fabricated percentages).
     */
    public static String percentChangeOrNull(BigDecimal delta, BigDecimal previous) {
        if (previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return delta.multiply(HUNDRED)
            .divide(previous.abs(), 2, RoundingMode.HALF_UP)
            .toPlainString();
    }

    public static void validateDateRange(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            throw new BusinessRuleViolationException("Both startDate and endDate are required.");
        }
        if (start.isAfter(end)) {
            throw new BusinessRuleViolationException("startDate must be less than or equal to endDate.");
        }
    }
}
