package com.dukaanvoice.dto.voice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data Transfer Object representing an authoritative conversational business intelligence summary.
 * Contains both natural speech output for Text-To-Speech (TTS) and structured data for visual answer cards.
 */
public class ConversationalSummaryDto {

    private String intentType;
    private String title;
    private String titleHindi;
    private String spokenText;
    private String displayText;
    private BigDecimal primaryAmount;
    private String formattedPrimaryAmount;
    private LocalDate targetDate;
    private Long customerId;
    private String customerName;
    private Map<String, Object> metrics = new LinkedHashMap<>();
    private List<Map<String, Object>> items = new ArrayList<>();

    public ConversationalSummaryDto() {
    }

    public ConversationalSummaryDto(String intentType, String title, String titleHindi, String spokenText, String displayText) {
        this.intentType = intentType;
        this.title = title;
        this.titleHindi = titleHindi;
        this.spokenText = spokenText;
        this.displayText = displayText;
    }

    public String getIntentType() {
        return intentType;
    }

    public void setIntentType(String intentType) {
        this.intentType = intentType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTitleHindi() {
        return titleHindi;
    }

    public void setTitleHindi(String titleHindi) {
        this.titleHindi = titleHindi;
    }

    public String getSpokenText() {
        return spokenText;
    }

    public void setSpokenText(String spokenText) {
        this.spokenText = spokenText;
    }

    public String getDisplayText() {
        return displayText;
    }

    public void setDisplayText(String displayText) {
        this.displayText = displayText;
    }

    public BigDecimal getPrimaryAmount() {
        return primaryAmount;
    }

    public void setPrimaryAmount(BigDecimal primaryAmount) {
        this.primaryAmount = primaryAmount;
    }

    public String getFormattedPrimaryAmount() {
        return formattedPrimaryAmount;
    }

    public void setFormattedPrimaryAmount(String formattedPrimaryAmount) {
        this.formattedPrimaryAmount = formattedPrimaryAmount;
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public void setTargetDate(LocalDate targetDate) {
        this.targetDate = targetDate;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public Map<String, Object> getMetrics() {
        return metrics;
    }

    public void setMetrics(Map<String, Object> metrics) {
        this.metrics = metrics != null ? metrics : new LinkedHashMap<>();
    }

    public List<Map<String, Object>> getItems() {
        return items;
    }

    public void setItems(List<Map<String, Object>> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}
