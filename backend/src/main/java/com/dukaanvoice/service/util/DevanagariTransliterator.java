package com.dukaanvoice.service.util;

import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * Phonetic transliterator converting Devanagari Hindi text to Roman Latin text.
 * Accurately transliterates Indian Kirana names (e.g. 'रमेश' -> 'ramesh', 'अमित' -> 'amit', 'प्रिया' -> 'priya').
 */
public final class DevanagariTransliterator {

    private static final Map<Character, String> CONSONANTS = new HashMap<>();
    private static final Map<Character, String> VOWELS = new HashMap<>();
    private static final Map<Character, String> MATRAS = new HashMap<>();

    static {
        // Consonants
        CONSONANTS.put('क', "k");
        CONSONANTS.put('ख', "kh");
        CONSONANTS.put('ग', "g");
        CONSONANTS.put('घ', "gh");
        CONSONANTS.put('ङ', "ng");
        CONSONANTS.put('च', "ch");
        CONSONANTS.put('छ', "chh");
        CONSONANTS.put('ज', "j");
        CONSONANTS.put('झ', "jh");
        CONSONANTS.put('ञ', "ny");
        CONSONANTS.put('ट', "t");
        CONSONANTS.put('ठ', "th");
        CONSONANTS.put('ड', "d");
        CONSONANTS.put('ढ', "dh");
        CONSONANTS.put('ण', "n");
        CONSONANTS.put('त', "t");
        CONSONANTS.put('थ', "th");
        CONSONANTS.put('द', "d");
        CONSONANTS.put('ध', "dh");
        CONSONANTS.put('न', "n");
        CONSONANTS.put('प', "p");
        CONSONANTS.put('फ', "ph");
        CONSONANTS.put('ब', "b");
        CONSONANTS.put('भ', "bh");
        CONSONANTS.put('म', "m");
        CONSONANTS.put('य', "y");
        CONSONANTS.put('र', "r");
        CONSONANTS.put('ल', "l");
        CONSONANTS.put('व', "v");
        CONSONANTS.put('श', "sh");
        CONSONANTS.put('ष', "sh");
        CONSONANTS.put('स', "s");
        CONSONANTS.put('ह', "h");

        // Independent Vowels
        VOWELS.put('अ', "a");
        VOWELS.put('आ', "a");
        VOWELS.put('इ', "i");
        VOWELS.put('ई', "i");
        VOWELS.put('उ', "u");
        VOWELS.put('ऊ', "u");
        VOWELS.put('ऋ', "ri");
        VOWELS.put('ए', "e");
        VOWELS.put('ऐ', "ai");
        VOWELS.put('ओ', "o");
        VOWELS.put('औ', "au");

        // Dependent Vowel Signs (Matras)
        MATRAS.put('ा', "a");
        MATRAS.put('ि', "i");
        MATRAS.put('ी', "i");
        MATRAS.put('ु', "u");
        MATRAS.put('ू', "u");
        MATRAS.put('ृ', "ri");
        MATRAS.put('े', "e");
        MATRAS.put('ै', "ai");
        MATRAS.put('ो', "o");
        MATRAS.put('ौ', "au");
        MATRAS.put('ं', "n");
        MATRAS.put('ँ', "n");
        MATRAS.put('ः', "h");
    }

    private DevanagariTransliterator() {
    }

    public static boolean containsDevanagari(String text) {
        if (!StringUtils.hasText(text)) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u0900' && c <= '\u097F') {
                return true;
            }
        }
        return false;
    }

    public static String toLatin(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        int n = text.length();

        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);

            if (VOWELS.containsKey(c)) {
                sb.append(VOWELS.get(c));
            } else if (CONSONANTS.containsKey(c)) {
                String cons = CONSONANTS.get(c);
                sb.append(cons);

                // Look ahead for halant or matra
                if (i + 1 < n) {
                    char next = text.charAt(i + 1);
                    if (next == '्') {
                        // Halant / virama suppresses inherent 'a'
                        i++; // consume halant
                    } else if (MATRAS.containsKey(next)) {
                        // Matra supplies the vowel
                        sb.append(MATRAS.get(next));
                        i++; // consume matra
                    } else if (CONSONANTS.containsKey(next)) {
                        // Followed by another consonant -> add inherent 'a'
                        sb.append("a");
                    }
                }
            } else if (MATRAS.containsKey(c)) {
                sb.append(MATRAS.get(c));
            } else if (c != '्') {
                sb.append(c);
            }
        }

        return sb.toString().trim();
    }
}
