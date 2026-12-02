package com.dukaanvoice.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Central timezone and Clock configuration for DukaanVoice.
 * Ensures all business-calendar dates and day boundaries use the configured business timezone
 * (defaulting to Asia/Kolkata), while timestamps are stored and serialized as UTC Instants.
 */
@Configuration
public class BusinessTimeConfig {

    private static final Logger log = LoggerFactory.getLogger(BusinessTimeConfig.class);
    public static final String DEFAULT_BUSINESS_TIMEZONE = "Asia/Kolkata";

    @Bean
    public Clock businessClock(
            @Value("${dukaanvoice.timezone:" + DEFAULT_BUSINESS_TIMEZONE + "}") String configuredTimezone) {
        return Clock.system(resolveZoneId(configuredTimezone));
    }

    public static ZoneId resolveZoneId(String configuredTimezone) {
        if (StringUtils.hasText(configuredTimezone)) {
            try {
                return ZoneId.of(configuredTimezone.trim());
            } catch (Exception ex) {
                log.warn("Invalid dukaanvoice.timezone '{}', defaulting to {}", configuredTimezone, DEFAULT_BUSINESS_TIMEZONE);
            }
        }
        return ZoneId.of(DEFAULT_BUSINESS_TIMEZONE);
    }

    public static Instant startOfBusinessDay(LocalDate businessDate, ZoneId zoneId) {
        return businessDate.atStartOfDay(zoneId).toInstant();
    }

    public static Instant endOfBusinessDayExclusive(LocalDate businessDate, ZoneId zoneId) {
        return businessDate.plusDays(1).atStartOfDay(zoneId).toInstant();
    }
}
