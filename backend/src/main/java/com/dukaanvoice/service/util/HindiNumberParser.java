package com.dukaanvoice.service.util;

import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility to parse Indian Hindi, Hinglish, and English spoken numeric amounts.
 * Accurately translates terms like 'ढाई सौ' (250), 'डेढ़ सौ' (150), 'पांच सौ' (500),
 * 'ढाई हज़ार' (2500), 'dhai sau', 'dedh hazar', etc.
 */
public final class HindiNumberParser {

    private static final Pattern DIGITS_PATTERN = Pattern.compile("(?i)(?:₹|rs\\.?|rupees?|रुपये|रुपए)?\\s*(\\d+(?:\\.\\d{1,2})?)");

    private static final Map<String, Double> MULTIPLIER_WORDS = new HashMap<>();
    private static final Map<String, Double> UNIT_WORDS = new HashMap<>();

    static {
        // Special fractional multipliers
        MULTIPLIER_WORDS.put("ढाई सौ", 250.0);
        MULTIPLIER_WORDS.put("dhai sau", 250.0);
        MULTIPLIER_WORDS.put("dhai so", 250.0);

        MULTIPLIER_WORDS.put("डेढ़ सौ", 150.0);
        MULTIPLIER_WORDS.put("dedh sau", 150.0);
        MULTIPLIER_WORDS.put("dedh so", 150.0);

        MULTIPLIER_WORDS.put("सवा सौ", 125.0);
        MULTIPLIER_WORDS.put("sawa sau", 125.0);

        MULTIPLIER_WORDS.put("पौने दो सौ", 175.0);
        MULTIPLIER_WORDS.put("paune do sau", 175.0);

        MULTIPLIER_WORDS.put("ढाई हज़ार", 2500.0);
        MULTIPLIER_WORDS.put("dhai hazar", 2500.0);
        MULTIPLIER_WORDS.put("dhai hazaar", 2500.0);

        MULTIPLIER_WORDS.put("डेढ़ हज़ार", 1500.0);
        MULTIPLIER_WORDS.put("dedh hazar", 1500.0);
        MULTIPLIER_WORDS.put("dedh hazaar", 1500.0);

        // Standard units
        UNIT_WORDS.put("शून्य", 0.0);
        UNIT_WORDS.put("एक", 1.0);
        UNIT_WORDS.put("दो", 2.0);
        UNIT_WORDS.put("तीन", 3.0);
        UNIT_WORDS.put("चार", 4.0);
        UNIT_WORDS.put("पांच", 5.0);
        UNIT_WORDS.put("पाँच", 5.0);
        UNIT_WORDS.put("छह", 6.0);
        UNIT_WORDS.put("छः", 6.0);
        UNIT_WORDS.put("सात", 7.0);
        UNIT_WORDS.put("आठ", 8.0);
        UNIT_WORDS.put("नौ", 9.0);
        UNIT_WORDS.put("दस", 10.0);
        UNIT_WORDS.put("ग्यारह", 11.0);
        UNIT_WORDS.put("बारह", 12.0);
        UNIT_WORDS.put("तेरह", 13.0);
        UNIT_WORDS.put("चौदह", 14.0);
        UNIT_WORDS.put("पंद्रह", 15.0);
        UNIT_WORDS.put("सोलह", 16.0);
        UNIT_WORDS.put("सत्रह", 17.0);
        UNIT_WORDS.put("अठारह", 18.0);
        UNIT_WORDS.put("उन्नीस", 19.0);
        UNIT_WORDS.put("बीस", 20.0);
        UNIT_WORDS.put("पच्चीस", 25.0);
        UNIT_WORDS.put("तीस", 30.0);
        UNIT_WORDS.put("पैंतीस", 35.0);
        UNIT_WORDS.put("चालीस", 40.0);
        UNIT_WORDS.put("पैंतालीस", 45.0);
        UNIT_WORDS.put("पचास", 50.0);
        UNIT_WORDS.put("पचपन", 55.0);
        UNIT_WORDS.put("साठ", 60.0);
        UNIT_WORDS.put("पैंसठ", 65.0);
        UNIT_WORDS.put("सत्तर", 70.0);
        UNIT_WORDS.put("पचहत्तर", 75.0);
        UNIT_WORDS.put("अस्सी", 80.0);
        UNIT_WORDS.put("पचासी", 85.0);
        UNIT_WORDS.put("नब्बे", 90.0);
        UNIT_WORDS.put("पिचानवे", 95.0);
        UNIT_WORDS.put("सौ", 100.0);

        // English & Hinglish words
        UNIT_WORDS.put("one", 1.0);
        UNIT_WORDS.put("two", 2.0);
        UNIT_WORDS.put("three", 3.0);
        UNIT_WORDS.put("four", 4.0);
        UNIT_WORDS.put("five", 5.0);
        UNIT_WORDS.put("six", 6.0);
        UNIT_WORDS.put("seven", 7.0);
        UNIT_WORDS.put("eight", 8.0);
        UNIT_WORDS.put("nine", 9.0);
        UNIT_WORDS.put("ten", 10.0);
        UNIT_WORDS.put("twenty", 20.0);
        UNIT_WORDS.put("thirty", 30.0);
        UNIT_WORDS.put("forty", 40.0);
        UNIT_WORDS.put("fifty", 50.0);
        UNIT_WORDS.put("sixty", 60.0);
        UNIT_WORDS.put("seventy", 70.0);
        UNIT_WORDS.put("eighty", 80.0);
        UNIT_WORDS.put("ninety", 90.0);
        UNIT_WORDS.put("hundred", 100.0);
        UNIT_WORDS.put("thousand", 1000.0);
        UNIT_WORDS.put("lakh", 100000.0);

        UNIT_WORDS.put("ek", 1.0);
        UNIT_WORDS.put("do", 2.0);
        UNIT_WORDS.put("teen", 3.0);
        UNIT_WORDS.put("chaar", 4.0);
        UNIT_WORDS.put("char", 4.0);
        UNIT_WORDS.put("paanch", 5.0);
        UNIT_WORDS.put("panch", 5.0);
        UNIT_WORDS.put("che", 6.0);
        UNIT_WORDS.put("saat", 7.0);
        UNIT_WORDS.put("aath", 8.0);
        UNIT_WORDS.put("nau", 9.0);
        UNIT_WORDS.put("das", 10.0);
        UNIT_WORDS.put("sau", 100.0);
        UNIT_WORDS.put("so", 100.0);
        UNIT_WORDS.put("hazar", 1000.0);
        UNIT_WORDS.put("hazaar", 1000.0);
        UNIT_WORDS.put("pachaas", 50.0);
        UNIT_WORDS.put("pachas", 50.0);
    }

    private HindiNumberParser() {
    }

    /**
     * Attempts to parse numeric amount from text. First checks for literal digits,
     * then matches known Hindi/Hinglish compound terms (like 'ढाई सौ'),
     * and finally parses unit and scale words.
     */
    public static BigDecimal parseAmount(String input) {
        if (!StringUtils.hasText(input)) {
            return null;
        }

        String normalized = input.trim().toLowerCase();

        // 1. Check for literal digits (e.g. 250, ₹250, 250.00)
        Matcher matcher = DIGITS_PATTERN.matcher(normalized);
        if (matcher.find()) {
            try {
                double val = Double.parseDouble(matcher.group(1));
                if (val > 0) {
                    return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP);
                }
            } catch (NumberFormatException ignored) {
            }
        }

        // 2. Check for exact compound phrases (e.g. "ढाई सौ", "dhai sau", "डेढ़ हज़ार")
        for (Map.Entry<String, Double> entry : MULTIPLIER_WORDS.entrySet()) {
            if (normalized.contains(entry.getKey())) {
                return BigDecimal.valueOf(entry.getValue()).setScale(2, RoundingMode.HALF_UP);
            }
        }

        // 3. Handle patterns like "साढ़े तीन सौ" (3.5 * 100 = 350) or "साढ़े चार सौ" (450)
        if (normalized.contains("साढ़े") || normalized.contains("sadhe")) {
            for (Map.Entry<String, Double> unit : UNIT_WORDS.entrySet()) {
                if (unit.getValue() >= 1.0 && unit.getValue() <= 99.0) {
                    if (normalized.contains("साढ़े " + unit.getKey() + " सौ") ||
                        normalized.contains("sadhe " + unit.getKey() + " sau") ||
                        normalized.contains("sadhe " + unit.getKey() + " so")) {
                        double total = (unit.getValue() + 0.5) * 100.0;
                        return BigDecimal.valueOf(total).setScale(2, RoundingMode.HALF_UP);
                    }
                    if (normalized.contains("साढ़े " + unit.getKey() + " हज़ार") ||
                        normalized.contains("sadhe " + unit.getKey() + " hazar")) {
                        double total = (unit.getValue() + 0.5) * 1000.0;
                        return BigDecimal.valueOf(total).setScale(2, RoundingMode.HALF_UP);
                    }
                }
            }
        }

        // 4. Handle "दो सौ पचास" (200 + 50 = 250), "पांच सौ" (5 * 100 = 500), "दस हज़ार" (10 * 1000 = 10000)
        double currentMultiplier = 0.0;
        double currentTotal = 0.0;
        boolean matchedAny = false;

        String[] tokens = normalized.split("[\\s,]+");
        for (String tok : tokens) {
            String clean = tok.replaceAll("[^a-zA-Z0-9\u0900-\u097F]", "");
            if (clean.isBlank()) continue;

            if (clean.equals("सौ") || clean.equals("sau") || clean.equals("so") || clean.equals("hundred")) {
                double mult = currentMultiplier > 0 ? currentMultiplier : 1.0;
                currentTotal += mult * 100.0;
                currentMultiplier = 0.0;
                matchedAny = true;
            } else if (clean.equals("हज़ार") || clean.equals("हजार") || clean.equals("hazar") || clean.equals("hazaar") || clean.equals("thousand")) {
                double mult = currentMultiplier > 0 ? currentMultiplier : 1.0;
                currentTotal += mult * 1000.0;
                currentMultiplier = 0.0;
                matchedAny = true;
            } else if (clean.equals("लाख") || clean.equals("lakh")) {
                double mult = currentMultiplier > 0 ? currentMultiplier : 1.0;
                currentTotal += mult * 100000.0;
                currentMultiplier = 0.0;
                matchedAny = true;
            } else if (UNIT_WORDS.containsKey(clean)) {
                currentMultiplier += UNIT_WORDS.get(clean);
                matchedAny = true;
            }
        }

        currentTotal += currentMultiplier;

        if (matchedAny && currentTotal > 0) {
            return BigDecimal.valueOf(currentTotal).setScale(2, RoundingMode.HALF_UP);
        }

        return null;
    }
}
