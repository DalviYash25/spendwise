package com.spendwise.user;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.security.AuthSessionHelper;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;
import com.spendwise.user.dto.ChangePasswordRequest;
import com.spendwise.user.dto.ProfileResponse;
import com.spendwise.user.dto.UpdateProfileRequest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * Authenticated user profile and preference management endpoints.
 * User identity is always resolved strictly from the Spring Security context,
 * never from any client-supplied user ID parameter.
 */
@RestController
@RequestMapping("/api/v1/profile")
@ConditionalOnPersistence
public class ProfileController {

    private final ProfileService profileService;
    private final AuthSessionHelper authSessionHelper;

    public ProfileController(ProfileService profileService, AuthSessionHelper authSessionHelper) {
        this.profileService = profileService;
        this.authSessionHelper = authSessionHelper;
    }

    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal CustomUserDetails principal) {
        requirePrincipal(principal);
        return ResponseEntity.ok(ProfileResponse.from(profileService.getProfile(principal.getId())));
    }

    @PutMapping
    public ResponseEntity<ProfileResponse> updateProfile(
        @AuthenticationPrincipal CustomUserDetails principal,
        @Valid @RequestBody UpdateProfileRequest request
    ) {
        requirePrincipal(principal);
        User updated = profileService.updateProfile(principal.getId(), request);
        return ResponseEntity.ok(ProfileResponse.from(updated));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
        @AuthenticationPrincipal CustomUserDetails principal,
        Authentication authentication,
        @Valid @RequestBody ChangePasswordRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        requirePrincipal(principal);
        profileService.changePassword(principal.getId(), request);
        // Revoke all active sessions for this user and clear current session cookie.
        authSessionHelper.revokeAllSessionsAndLogout(principal, httpRequest, httpResponse, authentication);
        return ResponseEntity.noContent().build();
    }

    private void requirePrincipal(CustomUserDetails principal) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
    }
}
