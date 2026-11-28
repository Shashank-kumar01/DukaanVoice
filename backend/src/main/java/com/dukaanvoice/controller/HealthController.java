package com.dukaanvoice.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> checkHealth() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("app", "DukaanVoice Backend");
        body.put("version", "1.0.0");
        body.put("tagline", "Your business. Your language. Just speak.");

        boolean dbHealthy = false;
        try (Connection conn = dataSource.getConnection()) {
            if (conn.isValid(3)) {
                dbHealthy = true;
            }
        } catch (Exception e) {
            log.error("Database health check failed: unable to obtain valid connection");
        }

        if (dbHealthy) {
            body.put("status", "UP");
            body.put("database", "UP");
            return ResponseEntity.ok(body);
        } else {
            body.put("status", "DOWN");
            body.put("database", "DOWN");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
        }
    }
}
