package com.dukaanvoice.service;

import com.dukaanvoice.service.util.HindiNumberParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class HindiNumberParserTest {

    @Test
    @DisplayName("Should accurately parse compound Hindi number words")
    void testCompoundHindiWords() {
        assertEquals(new BigDecimal("250.00"), HindiNumberParser.parseAmount("ढाई सौ"));
        assertEquals(new BigDecimal("150.00"), HindiNumberParser.parseAmount("डेढ़ सौ"));
        assertEquals(new BigDecimal("125.00"), HindiNumberParser.parseAmount("सवा सौ"));
        assertEquals(new BigDecimal("175.00"), HindiNumberParser.parseAmount("पौने दो सौ"));
        assertEquals(new BigDecimal("350.00"), HindiNumberParser.parseAmount("साढ़े तीन सौ"));
        assertEquals(new BigDecimal("2500.00"), HindiNumberParser.parseAmount("ढाई हज़ार"));
        assertEquals(new BigDecimal("1500.00"), HindiNumberParser.parseAmount("डेढ़ हज़ार"));
    }

    @Test
    @DisplayName("Should parse standard Hindi numbers and words")
    void testStandardHindiWords() {
        assertEquals(new BigDecimal("250.00"), HindiNumberParser.parseAmount("दो सौ पचास"));
        assertEquals(new BigDecimal("500.00"), HindiNumberParser.parseAmount("पांच सौ"));
        assertEquals(new BigDecimal("1000.00"), HindiNumberParser.parseAmount("एक हज़ार"));
        assertEquals(new BigDecimal("100.00"), HindiNumberParser.parseAmount("सौ"));
        assertEquals(new BigDecimal("50.00"), HindiNumberParser.parseAmount("पचास"));
    }

    @Test
    @DisplayName("Should parse Hinglish and English number terms")
    void testHinglishAndEnglish() {
        assertEquals(new BigDecimal("250.00"), HindiNumberParser.parseAmount("dhai sau"));
        assertEquals(new BigDecimal("150.00"), HindiNumberParser.parseAmount("dedh sau"));
        assertEquals(new BigDecimal("500.00"), HindiNumberParser.parseAmount("paanch sau"));
        assertEquals(new BigDecimal("250.00"), HindiNumberParser.parseAmount("250"));
        assertEquals(new BigDecimal("1250.50"), HindiNumberParser.parseAmount("₹1250.50"));
    }

    @Test
    @DisplayName("Should extract number from full spoken phrase")
    void testExtractFromSpokenPhrase() {
        assertEquals(new BigDecimal("250.00"), HindiNumberParser.parseAmount("रमेश को ढाई सौ रुपये दिया"));
        assertEquals(new BigDecimal("250.00"), HindiNumberParser.parseAmount("रमेश को ढाई सौ रुपये का उधार दिया"));
        assertEquals(new BigDecimal("500.00"), HindiNumberParser.parseAmount("प्रिया से पांच सौ रुपये जमा मिले"));
        assertEquals(new BigDecimal("120.00"), HindiNumberParser.parseAmount("दुकान के लिए 120 का दूध लिया"));
    }
}
