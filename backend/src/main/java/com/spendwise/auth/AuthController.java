package com.spendwise.auth;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.spendwise.auth.dto.AuthUserResponse;
import com.spendwise.auth.dto.CsrfTokenResponse;
import com.spendwise.auth.dto.LoginRequest;
import com.spendwise.auth.dto.RegisterRequest;
import com.spendwise.common.exception.ConflictException;
import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.config.SecurityConfig;
import com.spendwise.security.AuthSessionHelper;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;
import com.spendwise.user.User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
@ConditionalOnPersistence
public class AuthController {

    private final AuthService authService;
    private final AuthSessionHelper authSessionHelper;

    public AuthController(AuthService authService, AuthSessionHelper authSessionHelper) {
        this.authService = authService;
        this.authSessionHelper = authSessionHelper;
    }

    @GetMapping("/csrf")
    public ResponseEntity<CsrfTokenResponse> csrf(CsrfToken csrfToken) {
        // Accessing getToken() forces deferred CookieCsrfTokenRepository emission.
        String tokenValue = csrfToken != null ? csrfToken.getToken() : "";
        String headerName = csrfToken != null ? csrfToken.getHeaderName() : SecurityConfig.CSRF_HEADER_NAME;
        return ResponseEntity.ok(new CsrfTokenResponse(tokenValue, headerName));
    }

    @PostMapping("/register")
    public ResponseEntity<AuthUserResponse> register(
        @Valid @RequestBody RegisterRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        User created;
        try {
            created = authService.registerUser(request, httpRequest.getRemoteAddr());
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("An account with this email already exists.");
        }

        Authentication auth = authService.createPostRegistrationAuthentication(created);
        authSessionHelper.establishAuthenticatedSession(auth, httpRequest, httpResponse);
        return ResponseEntity.status(HttpStatus.CREATED).body(AuthUserResponse.from(created));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthUserResponse> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        Authentication authentication = authService.authenticate(request, httpRequest.getRemoteAddr());
        authSessionHelper.establishAuthenticatedSession(authentication, httpRequest, httpResponse);

        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        User user = authService.getAuthenticatedUser(principal.getId());
        return ResponseEntity.ok(AuthUserResponse.from(user));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
        Authentication authentication,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        authSessionHelper.invalidateSession(httpRequest, httpResponse, authentication);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthUserResponse> me(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
        User user = authService.getAuthenticatedUser(principal.getId());
        return ResponseEntity.ok(AuthUserResponse.from(user));
    }
}
