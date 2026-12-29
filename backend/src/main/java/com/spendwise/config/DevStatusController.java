package com.spendwise.config;

import java.time.Instant;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * TEMPORARY DEVELOPMENT-ONLY smoke endpoint used during Phase 2 initialization
 * to verify Spring Boot web startup without a database connection.
 *
 * <p>Requires BOTH:
 * <ul>
 *   <li>Explicit {@code dev} Spring profile without {@code prod} ({@code @Profile("dev & !prod")})</li>
 *   <li>Explicit property opt-in ({@code spendwise.dev.status-endpoint.enabled=true}, disabled by default)</li>
 * </ul>
 *
 * <p>Intentionally mounted under {@code /api/dev/status} so it does NOT conflict
 * with the approved versioned API contract under {@code /api/v1/*}.
 * Must be removed before production release.
 */
@RestController
@Profile("dev & !prod")
@ConditionalOnProperty(
    name = "spendwise.dev.status-endpoint.enabled",
    havingValue = "true",
    matchIfMissing = false
)
@RequestMapping("/api/dev")
public class DevStatusController {

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "spendwise-backend",
            "phase", "Phase 2 - Project Initialization",
            "databaseConfigured", false,
            "devOnly", true,
            "timestamp", Instant.now().toString()
        ));
    }
}
