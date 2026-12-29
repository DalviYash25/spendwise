package com.spendwise.security;

import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.spendwise.user.User;
import com.spendwise.user.UserRole;

/**
 * Authenticated principal stored in the HTTP session {@code SecurityContext}.
 * Implements {@link CredentialsContainer} so Spring Security clears the password
 * hash immediately after credential verification, preventing hash retention in memory.
 */
public final class CustomUserDetails implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String email;
    private transient String passwordHash;
    private final UserRole role;
    private final boolean active;
    private final boolean demo;

    public CustomUserDetails(
        Long id,
        String email,
        String passwordHash,
        UserRole role,
        boolean active,
        boolean demo
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.email = Objects.requireNonNull(email, "email must not be null");
        this.passwordHash = passwordHash;
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.active = active;
        this.demo = demo;
    }

    public static CustomUserDetails from(User user) {
        return new CustomUserDetails(
            user.getId(),
            user.getEmail(),
            user.getPasswordHash(),
            user.getRole(),
            user.isActive(),
            user.isDemo()
        );
    }

    public static CustomUserDetails sanitizedFrom(User user) {
        return new CustomUserDetails(
            user.getId(),
            user.getEmail(),
            null,
            user.getRole(),
            user.isActive(),
            user.isDemo()
        );
    }

    public Long getId() {
        return id;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isDemo() {
        return demo;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    @Override
    public void eraseCredentials() {
        this.passwordHash = null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CustomUserDetails other)) {
            return false;
        }
        return Objects.equals(this.id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id);
    }

    @Override
    public String toString() {
        return "CustomUserDetails{id=" + id + ", role=" + role + ", active=" + active + ", demo=" + demo + '}';
    }
}
