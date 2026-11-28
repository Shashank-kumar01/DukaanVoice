package com.dukaanvoice.service;

import com.dukaanvoice.dto.voice.VoiceIntent;
import com.dukaanvoice.dto.voice.VoiceInterpretResponse;

public interface ConversationalBiService {

    /**
     * Executes authoritative SQL queries for conversational business intelligence questions
     * and constructs the rich visual and audio response.
     *
     * @param userId Authenticated shopkeeper ID
     * @param intent The identified BI intent
     * @param customerName Optional customer name (e.g. for CUSTOMER_BALANCE)
     * @param language Spoken/preferred language ('hi' or 'en')
     * @param rawTranscript Original speech transcript
     * @return Fully populated VoiceInterpretResponse with ConversationalSummaryDto
     */
    VoiceInterpretResponse processBiQuery(Long userId, VoiceIntent intent, String customerName, String language, String rawTranscript);
}
