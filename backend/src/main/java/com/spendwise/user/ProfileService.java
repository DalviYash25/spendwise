package com.spendwise.user;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.common.exception.BusinessRuleViolationException;
import com.spendwise.common.exception.ForbiddenException;
import com.spendwise.common.exception.ResourceNotFoundException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.user.dto.ChangePasswordRequest;
import com.spendwise.user.dto.UpdateProfileRequest;

@Service
@ConditionalOnPersistence
public class ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public ProfileService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public User getProfile(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));
    }

    @Transactional
    public User updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));

        // Only explicitly permitted profile & preference fields are mutable.
        user.setFullName(request.fullName().trim());
        user.setPreferredCurrency(request.preferredCurrency());
        user.setThemePreference(request.themePreference());
        user.setBudgetAlertThresholdPct(request.budgetAlertThresholdPct());

        return userRepository.saveAndFlush(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessRuleViolationException("New password and confirmation password do not match.");
        }

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));

        if (user.isDemo()) {
            throw new ForbiddenException("Password changes are not permitted for demo accounts.");
        }

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessRuleViolationException("Current password is incorrect.");
        }

        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessRuleViolationException("New password must be different from the current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);
    }
}
