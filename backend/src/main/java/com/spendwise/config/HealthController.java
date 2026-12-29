package com.spendwise.config;

import java.sql.Connection;
import java.time.Instant;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Minimal public health endpoint matching {@code docs/API_CONTRACT.md}.
 * Exposes aggregate status only — never credentials, URLs, stack traces,
 * filesystem paths, or internal environment metadata.
 */
@RestController
@RequestMapping("/api/v1")
public class HealthController {

    private final ObjectProvider<DataSource> dataSourceProvider;

    public HealthController(ObjectProvider<DataSource> dataSourceProvider) {
        this.dataSourceProvider = dataSourceProvider;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        DataSource dataSource = dataSourceProvider.getIfAvailable();
        boolean dbUp = dataSource != null && checkDatabase(dataSource);
        HttpStatus status = dbUp ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(Map.of(
            "status", dbUp ? "UP" : "DOWN",
            "service", "spendwise-api",
            "database", dbUp ? "UP" : "DOWN",
            "timestamp", Instant.now().toString()
        ));
    }

    private boolean checkDatabase(DataSource dataSource) {
        try (Connection conn = dataSource.getConnection()) {
            return conn.isValid(2);
        } catch (Exception ex) {
            return false;
        }
    }
}
