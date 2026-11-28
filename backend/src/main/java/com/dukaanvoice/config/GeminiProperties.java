package com.dukaanvoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "gemini")
public class GeminiProperties {

    /**
     * Gemini API Key from Google AI Studio. Kept strictly on the backend.
     */
    private String apiKey = "";

    /**
     * Base URL for Gemini Developer API.
     */
    private String apiUrl = "https://generativelanguage.googleapis.com/v1beta";

    /**
     * Gemini model name (default: gemini-3.8-flash). Configurable via GEMINI_MODEL.
     */
    private String model = "gemini-3.8-flash";

    /**
     * HTTP connect timeout in milliseconds (default: 10 seconds).
     */
    private int connectTimeoutMs = 10000;

    /**
     * HTTP read timeout in milliseconds (default: 60 seconds).
     */
    private int readTimeoutMs = 60000;

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
    }

    public String getApiUrl() {
        return apiUrl;
    }

    public void setApiUrl(String apiUrl) {
        this.apiUrl = apiUrl;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model != null && !model.isBlank() ? model.trim() : "gemini-3.8-flash";
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public void setConnectTimeoutMs(int connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }
}
