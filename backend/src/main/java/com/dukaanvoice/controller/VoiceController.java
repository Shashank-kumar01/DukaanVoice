package com.dukaanvoice.controller;

import com.dukaanvoice.dto.voice.VoiceInterpretRequest;
import com.dukaanvoice.dto.voice.VoiceInterpretResponse;
import com.dukaanvoice.service.VoiceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/voice")
public class VoiceController {

    private final VoiceService voiceService;

    public VoiceController(VoiceService voiceService) {
        this.voiceService = voiceService;
    }

    /**
     * Interprets a spoken natural language command using Gemini API and resolves
     * entities (customer, amount, intent) against the authenticated shopkeeper's account.
     * Never executes transactions directly.
     */
    @PostMapping("/interpret")
    public ResponseEntity<VoiceInterpretResponse> interpretVoiceCommand(
            @Valid @RequestBody VoiceInterpretRequest request) {
        VoiceInterpretResponse response = voiceService.interpretCommand(request);
        return ResponseEntity.ok(response);
    }
}
