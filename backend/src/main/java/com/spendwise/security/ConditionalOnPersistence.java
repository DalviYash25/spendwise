package com.spendwise.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * Gates persistence-backed auth/profile beans so Phase 2 database-less
 * smoke tests ({@code spring.data.jpa.repositories.enabled=false}) continue
 * to boot with the full deny-by-default {@code SecurityFilterChain} active.
 */
@Target({ ElementType.TYPE, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
@ConditionalOnProperty(
    name = "spring.data.jpa.repositories.enabled",
    havingValue = "true",
    matchIfMissing = true
)
public @interface ConditionalOnPersistence {
}
