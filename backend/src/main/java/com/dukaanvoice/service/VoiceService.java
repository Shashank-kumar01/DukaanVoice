package com.dukaanvoice.service;

import com.dukaanvoice.dto.voice.VoiceInterpretRequest;
import com.dukaanvoice.dto.voice.VoiceInterpretResponse;

public interface VoiceService {

    /**
     * Interprets a spoken natural language command using Gemini API and resolves
     * business entities (customer, amount, intent) against the authenticated shopkeeper's records.
     *
     * @param request The voice transcript payload
     * @return Structured interpretation response ready for shopkeeper confirmation
     */
    VoiceInterpretResponse interpretCommand(VoiceInterpretRequest request);
}
