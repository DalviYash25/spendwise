package com.spendwise.auth;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.auth.dto.LoginRequest;
import com.spendwise.auth.dto.RegisterRequest;
import com.spendwise.category.DefaultCategoryInitializer;
import com.spendwise.common.exception.ConflictException;
import com.spendwise.common.exception.ResourceNotFoundException;
import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;
import com.spendwise.security.InMemoryRateLimiter;
import com.spendwise.security.SecurityProperties;
import com.spendwise.user.CurrencyCode;
import com.spendwise.user.ThemePreference;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;
import com.spendwise.user.UserRole;

@Service
@ConditionalOnPersistence
public class AuthService {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password.";

    private final UserRepository userRepository;
    private final DefaultCategoryInitializer defaultCategoryInitializer;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final InMemoryRateLimiter rateLimiter;
    private final SecurityProperties securityProperties;

    public AuthService(
        UserRepository userRepository,
        DefaultCategoryInitializer defaultCategoryInitializer,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        InMemoryRateLimiter rateLimiter,
        SecurityProperties securityProperties
    ) {
        this.userRepository = userRepository;
        this.defaultCategoryInitializer = defaultCategoryInitializer;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.rateLimiter = rateLimiter;
        this.securityProperties = securityProperties;
    }

    /**
     * Atomically registers a new standard user and clones all active default
     * category templates into user-owned categories.
     * Any failure (including category cloning failure) rolls back the entire transaction.
     */
    @Transactional
    public User registerUser(RegisterRequest request, String clientIp) {
        String rateKey = "register:" + normalizeIp(clientIp);
        rateLimiter.checkAndConsume(
            rateKey,
            securityProperties.getRegisterRateLimit(),
            "Too many registration attempts. Please try again later."
        );

        String normalizedEmail = User.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        // Server-side enforcement: clients can never assign role, demo, or active flags.
        user.setRole(UserRole.USER);
        user.setPreferredCurrency(CurrencyCode.INR);
        user.setThemePreference(ThemePreference.SYSTEM);
        user.setBudgetAlertThresholdPct((short) 80);
        user.setDemo(false);
        user.setActive(true);

        User saved;
        try {
            saved = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("An account with this email already exists.");
        }

        defaultCategoryInitializer.initializeDefaultCategoriesForUser(saved);
        return saved;
    }

    public Authentication authenticate(LoginRequest request, String clientIp) {
        String normalizedEmail = User.normalizeEmail(request.email());
        String rateKey = "login:" + normalizeIp(clientIp) + "|" + normalizedEmail;

        rateLimiter.checkAllowed(
            rateKey,
            securityProperties.getLoginRateLimit(),
            "Too many failed login attempts. Please try again later."
        );

        try {
            Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(normalizedEmail, request.password())
            );
            rateLimiter.reset(rateKey);
            return authentication;
        } catch (AuthenticationException ex) {
            rateLimiter.recordFailure(rateKey, securityProperties.getLoginRateLimit());
            throw new UnauthorizedException("INVALID_CREDENTIALS", INVALID_CREDENTIALS_MESSAGE);
        }
    }

    @Transactional(readOnly = true)
    public User getAuthenticatedUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));
    }

    public Authentication createPostRegistrationAuthentication(User user) {
        CustomUserDetails principal = CustomUserDetails.sanitizedFrom(user);
        return UsernamePasswordAuthenticationToken.authenticated(
            principal,
            null,
            principal.getAuthorities()
        );
    }

    private String normalizeIp(String clientIp) {
        return clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim();
    }
}
