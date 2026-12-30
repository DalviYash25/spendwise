package com.spendwise.demo;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.spendwise.common.ApiErrorWriter;
import com.spendwise.security.AuthSessionHelper;
import com.spendwise.security.CustomUserDetails;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Rejects requests made with an expired (or already cleaned-up) temporary demo
 * session while adding zero DB overhead for regular authenticated users.
 */
public class DemoExpirationFilter extends OncePerRequestFilter {

    private final DemoService demoService;
    private final AuthSessionHelper authSessionHelper;
    private final ApiErrorWriter apiErrorWriter;

    public DemoExpirationFilter(
        DemoService demoService,
        AuthSessionHelper authSessionHelper,
        ApiErrorWriter apiErrorWriter
    ) {
        this.demoService = demoService;
        this.authSessionHelper = authSessionHelper;
        this.apiErrorWriter = apiErrorWriter;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String uri = request.getRequestURI();
        if ("/api/v1/auth/logout".equals(uri)
            || "/api/v1/auth/csrf".equals(uri)
            || "/api/v1/auth/demo".equals(uri)) {
            filterChain.doFilter(request, response);
            return;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails principal && principal.isDemo()) {
            if (!demoService.isDemoAccountActive(principal.getId())) {
                authSessionHelper.invalidateSession(request, response, auth);
                apiErrorWriter.write(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHENTICATED",
                    "Your demo session has expired. Please start a new demo session."
                );
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
