package com.spendwise.report;

import java.time.LocalDate;
import java.time.YearMonth;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.report.dto.ReportDtos.MonthlyReportResponse;
import com.spendwise.report.dto.ReportDtos.TransactionReportSummaryResponse;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;
import com.spendwise.transaction.PaymentMethod;

@RestController
@RequestMapping("/api/v1/reports")
@ConditionalOnPersistence
public class ReportController {

    private static final MediaType CSV_MEDIA_TYPE = new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8);

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/transactions/export")
    public ResponseEntity<byte[]> exportTransactionsCsv(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) TransactionType type,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) PaymentMethod paymentMethod,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        @RequestParam(required = false) String minAmount,
        @RequestParam(required = false) String maxAmount
    ) {
        requirePrincipal(principal);
        byte[] csvBytes = reportService.exportTransactionsCsv(
            principal.getId(), search, type, categoryId, paymentMethod, startDate, endDate, minAmount, maxAmount
        );
        String filename = "spendwise-transactions-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
            .contentType(CSV_MEDIA_TYPE)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .body(csvBytes);
    }

    @GetMapping("/transactions/summary")
    public ResponseEntity<TransactionReportSummaryResponse> transactionSummary(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) TransactionType type,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) PaymentMethod paymentMethod,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        @RequestParam(required = false) String minAmount,
        @RequestParam(required = false) String maxAmount
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(reportService.getFilteredTransactionSummary(
            principal.getId(), search, type, categoryId, paymentMethod, startDate, endDate, minAmount, maxAmount
        ));
    }

    @GetMapping("/monthly")
    public ResponseEntity<MonthlyReportResponse> monthlyReport(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(required = false) Integer year,
        @RequestParam(required = false) Integer month
    ) {
        requirePrincipal(principal);
        YearMonth now = YearMonth.now();
        int targetYear = year != null ? year : now.getYear();
        int targetMonth = month != null ? month : now.getMonthValue();
        return ResponseEntity.ok(reportService.getMonthlyReport(principal.getId(), targetYear, targetMonth));
    }

    private void requirePrincipal(CustomUserDetails principal) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
    }
}
