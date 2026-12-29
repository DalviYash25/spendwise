package com.spendwise.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties(prefix = "spendwise.security")
public class SecurityProperties {

    @Min(10)
    @Max(15)
    private int bcryptStrength = 10;

    private boolean cookieSecure = false;

    @Valid
    @NotNull
    private Cors cors = new Cors();

    @Valid
    @NotNull
    private RateLimit loginRateLimit = new RateLimit(true, 5, 60, 60);

    @Valid
    @NotNull
    private RateLimit registerRateLimit = new RateLimit(true, 10, 60, 60);

    public int getBcryptStrength() {
        return bcryptStrength;
    }

    public void setBcryptStrength(int bcryptStrength) {
        this.bcryptStrength = bcryptStrength;
    }

    public boolean isCookieSecure() {
        return cookieSecure;
    }

    public void setCookieSecure(boolean cookieSecure) {
        this.cookieSecure = cookieSecure;
    }

    public Cors getCors() {
        return cors;
    }

    public void setCors(Cors cors) {
        this.cors = cors;
    }

    public RateLimit getLoginRateLimit() {
        return loginRateLimit;
    }

    public void setLoginRateLimit(RateLimit loginRateLimit) {
        this.loginRateLimit = loginRateLimit;
    }

    public RateLimit getRegisterRateLimit() {
        return registerRateLimit;
    }

    public void setRegisterRateLimit(RateLimit registerRateLimit) {
        this.registerRateLimit = registerRateLimit;
    }

    public static class Cors {
        private List<String> allowedOrigins = List.of();

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins == null ? List.of() : allowedOrigins;
        }
    }

    public static class RateLimit {
        private boolean enabled = true;

        @Min(1)
        @Max(1000)
        private int maxAttempts = 5;

        @Min(1)
        @Max(3600)
        private int windowSeconds = 60;

        @Min(1)
        @Max(86400)
        private int lockoutSeconds = 60;

        public RateLimit() {
        }

        public RateLimit(boolean enabled, int maxAttempts, int windowSeconds, int lockoutSeconds) {
            this.enabled = enabled;
            this.maxAttempts = maxAttempts;
            this.windowSeconds = windowSeconds;
            this.lockoutSeconds = lockoutSeconds;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public int getWindowSeconds() {
            return windowSeconds;
        }

        public void setWindowSeconds(int windowSeconds) {
            this.windowSeconds = windowSeconds;
        }

        public int getLockoutSeconds() {
            return lockoutSeconds;
        }

        public void setLockoutSeconds(int lockoutSeconds) {
            this.lockoutSeconds = lockoutSeconds;
        }
    }
}
