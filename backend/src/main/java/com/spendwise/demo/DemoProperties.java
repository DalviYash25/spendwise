package com.spendwise.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import com.spendwise.security.SecurityProperties;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties(prefix = "spendwise.demo")
public class DemoProperties {

    private boolean enabled = true;

    @Min(1)
    @Max(1440)
    private int ttlMinutes = 60;

    @Min(1)
    @Max(1000)
    private int maxActiveAccounts = 25;

    @Min(1000)
    private long cleanupIntervalMs = 300_000L;

    @Valid
    @NotNull
    private SecurityProperties.RateLimit rateLimit = new SecurityProperties.RateLimit(true, 5, 60, 60);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getTtlMinutes() {
        return ttlMinutes;
    }

    public void setTtlMinutes(int ttlMinutes) {
        this.ttlMinutes = ttlMinutes;
    }

    public int getMaxActiveAccounts() {
        return maxActiveAccounts;
    }

    public void setMaxActiveAccounts(int maxActiveAccounts) {
        this.maxActiveAccounts = maxActiveAccounts;
    }

    public long getCleanupIntervalMs() {
        return cleanupIntervalMs;
    }

    public void setCleanupIntervalMs(long cleanupIntervalMs) {
        this.cleanupIntervalMs = cleanupIntervalMs;
    }

    public SecurityProperties.RateLimit getRateLimit() {
        return rateLimit;
    }

    public void setRateLimit(SecurityProperties.RateLimit rateLimit) {
        this.rateLimit = rateLimit;
    }
}
