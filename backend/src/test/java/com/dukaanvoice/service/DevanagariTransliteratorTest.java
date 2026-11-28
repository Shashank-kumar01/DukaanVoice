package com.dukaanvoice.service;

import com.dukaanvoice.service.util.DevanagariTransliterator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DevanagariTransliteratorTest {

    @Test
    @DisplayName("Should detect Devanagari characters")
    void testContainsDevanagari() {
        assertTrue(DevanagariTransliterator.containsDevanagari("रमेश"));
        assertTrue(DevanagariTransliterator.containsDevanagari("अमित"));
        assertTrue(DevanagariTransliterator.containsDevanagari("प्रिया"));
    }

    @Test
    @DisplayName("Should accurately transliterate common Indian shop names")
    void testTransliteration() {
        assertEquals("ramesh", DevanagariTransliterator.toLatin("रमेश"));
        assertEquals("amit", DevanagariTransliterator.toLatin("अमित"));
        assertEquals("priya", DevanagariTransliterator.toLatin("प्रिया"));
        assertEquals("sunita", DevanagariTransliterator.toLatin("सुनीता"));
        assertEquals("suresh", DevanagariTransliterator.toLatin("सुरेश"));
        assertEquals("rajesh", DevanagariTransliterator.toLatin("राजेश"));
        assertEquals("vikram", DevanagariTransliterator.toLatin("विक्रम"));
    }
}
