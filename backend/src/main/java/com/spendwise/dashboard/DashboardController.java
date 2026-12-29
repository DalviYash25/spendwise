package com.spendwise.dashboard;

import java.time.YearMonth;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.dashboard.dto.DashboardSummaryResponse;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v1/dashboard")
@ConditionalOnPersistence
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryResponse> getSummary(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(required = false) Integer year,
        @RequestParam(required = false) Integer month,
        @RequestParam(defaultValue = "5") int recentLimit
    ) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
        YearMonth now = YearMonth.now();
        int targetYear = year != null ? year : now.getYear();
        int targetMonth = month != null ? month : now.getMonthValue();
        return ResponseEntity.ok(dashboardService.getSummary(principal.getId(), targetYear, targetMonth, recentLimit));
    }
}
