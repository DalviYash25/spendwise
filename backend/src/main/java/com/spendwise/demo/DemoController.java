package com.spendwise.demo;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.spendwise.auth.AuthService;
import com.spendwise.auth.dto.AuthUserResponse;
import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.security.AuthSessionHelper;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;
import com.spendwise.user.User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@ConditionalOnPersistence
public class DemoController {

    private final DemoService demoService;
    private final AuthService authService;
    private final AuthSessionHelper authSessionHelper;

    public DemoController(
        DemoService demoService,
        AuthService authService,
        AuthSessionHelper authSessionHelper
    ) {
        this.demoService = demoService;
        this.authService = authService;
        this.authSessionHelper = authSessionHelper;
    }

    @PostMapping("/api/v1/auth/demo")
    public ResponseEntity<AuthUserResponse> startDemo(
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        User demoUser = demoService.createIsolatedDemoAccount(httpRequest.getRemoteAddr());
        Authentication auth = authService.createPostRegistrationAuthentication(demoUser);
        authSessionHelper.establishAuthenticatedSession(auth, httpRequest, httpResponse);
        return ResponseEntity.status(HttpStatus.CREATED).body(AuthUserResponse.from(demoUser));
    }

    @PostMapping("/api/v1/demo/reset")
    public ResponseEntity<DemoResetResponse> resetDemo(
        @AuthenticationPrincipal CustomUserDetails principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
        return ResponseEntity.ok(demoService.resetDemoData(principal.getId()));
    }
}
