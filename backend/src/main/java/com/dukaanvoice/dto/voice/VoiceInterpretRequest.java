package com.dukaanvoice.dto.voice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload containing the transcribed voice command from the shopkeeper.
 */
public class VoiceInterpretRequest {

    @NotBlank(message = "Transcript cannot be blank")
    @Size(max = 1000, message = "Transcript cannot exceed 1000 characters")
    private String transcript;

    private String language = "hi-IN";

    public VoiceInterpretRequest() {
    }

    public VoiceInterpretRequest(String transcript) {
        this.transcript = transcript;
    }

    public VoiceInterpretRequest(String transcript, String language) {
        this.transcript = transcript;
        this.language = language;
    }

    public String getTranscript() {
        return transcript;
    }

    public void setTranscript(String transcript) {
        this.transcript = transcript;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }
}
