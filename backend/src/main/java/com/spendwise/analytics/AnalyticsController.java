package com.spendwise.analytics;

import java.time.LocalDate;
import java.time.YearMonth;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.spendwise.analytics.dto.AnalyticsDtos.CategoryBreakdownResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.IncomeVsExpenseResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.MonthlySummaryResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.PeriodCompareResponse;
import com.spendwise.analytics.dto.AnalyticsDtos.SpendingTrendsResponse;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v1/analytics")
@ConditionalOnPersistence
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/income-vs-expense")
    public ResponseEntity<IncomeVsExpenseResponse> incomeVsExpense(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(required = false) Integer months,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(analyticsService.getIncomeVsExpense(principal.getId(), months, startDate, endDate));
    }

    @GetMapping("/category-breakdown")
    public ResponseEntity<CategoryBreakdownResponse> categoryBreakdown(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(defaultValue = "EXPENSE") TransactionType type,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(analyticsService.getCategoryBreakdown(principal.getId(), type, startDate, endDate));
    }

    @GetMapping("/spending-trends")
    public ResponseEntity<SpendingTrendsResponse> spendingTrends(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(defaultValue = "DAILY") TrendGranularity granularity,
        @RequestParam(defaultValue = "EXPENSE") TransactionType type,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(
            analyticsService.getSpendingTrends(principal.getId(), granularity, type, startDate, endDate)
        );
    }

    @GetMapping("/monthly-summary")
    public ResponseEntity<MonthlySummaryResponse> monthlySummary(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(required = false) Integer year,
        @RequestParam(required = false) Integer month
    ) {
        requirePrincipal(principal);
        YearMonth now = YearMonth.now();
        int targetYear = year != null ? year : now.getYear();
        int targetMonth = month != null ? month : now.getMonthValue();
        return ResponseEntity.ok(analyticsService.getMonthlySummary(principal.getId(), targetYear, targetMonth));
    }

    @GetMapping("/compare")
    public ResponseEntity<PeriodCompareResponse> compare(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate currentStart,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate currentEnd,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate previousStart,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate previousEnd
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(
            analyticsService.comparePeriods(principal.getId(), currentStart, currentEnd, previousStart, previousEnd)
        );
    }

    private void requirePrincipal(CustomUserDetails principal) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
    }
}
