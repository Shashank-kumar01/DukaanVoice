package com.dukaanvoice.dto.voice;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Structured interpretation response returned by the backend to the frontend.
 * Never executes financial transactions automatically; provides structured data
 * for explicit shopkeeper confirmation.
 */
public class VoiceInterpretResponse {

    private VoiceStatus status;
    private VoiceIntent intent;
    private String extractedCustomerName;
    private VoiceCustomerCandidateDto resolvedCustomer;
    private List<VoiceCustomerCandidateDto> candidateCustomers = new ArrayList<>();
    private BigDecimal amount;
    private String categoryName;
    private String description;
    private String notes;
    private String rawTranscript;
    private String message;
    private boolean requiresConfirmation;
    private boolean requiresDisambiguation;
    private boolean requiresIntentClarification;
    private boolean missingAmount;
    private boolean isConversationalBi;
    private ConversationalSummaryDto conversationalSummary;

    public VoiceInterpretResponse() {
    }

    public static VoiceInterpretResponse error(VoiceStatus status, String message, String rawTranscript) {
        VoiceInterpretResponse response = new VoiceInterpretResponse();
        response.setStatus(status);
        response.setIntent(VoiceIntent.UNKNOWN);
        response.setMessage(message);
        response.setRawTranscript(rawTranscript);
        response.setRequiresConfirmation(false);
        return response;
    }

    public VoiceStatus getStatus() {
        return status;
    }

    public void setStatus(VoiceStatus status) {
        this.status = status;
    }

    public VoiceIntent getIntent() {
        return intent;
    }

    public void setIntent(VoiceIntent intent) {
        this.intent = intent;
    }

    public String getExtractedCustomerName() {
        return extractedCustomerName;
    }

    public void setExtractedCustomerName(String extractedCustomerName) {
        this.extractedCustomerName = extractedCustomerName;
    }

    public VoiceCustomerCandidateDto getResolvedCustomer() {
        return resolvedCustomer;
    }

    public void setResolvedCustomer(VoiceCustomerCandidateDto resolvedCustomer) {
        this.resolvedCustomer = resolvedCustomer;
    }

    public List<VoiceCustomerCandidateDto> getCandidateCustomers() {
        return candidateCustomers;
    }

    public void setCandidateCustomers(List<VoiceCustomerCandidateDto> candidateCustomers) {
        this.candidateCustomers = candidateCustomers != null ? candidateCustomers : new ArrayList<>();
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getRawTranscript() {
        return rawTranscript;
    }

    public void setRawTranscript(String rawTranscript) {
        this.rawTranscript = rawTranscript;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isRequiresConfirmation() {
        return requiresConfirmation;
    }

    public void setRequiresConfirmation(boolean requiresConfirmation) {
        this.requiresConfirmation = requiresConfirmation;
    }

    public boolean isRequiresDisambiguation() {
        return requiresDisambiguation;
    }

    public void setRequiresDisambiguation(boolean requiresDisambiguation) {
        this.requiresDisambiguation = requiresDisambiguation;
    }

    public boolean isRequiresIntentClarification() {
        return requiresIntentClarification;
    }

    public void setRequiresIntentClarification(boolean requiresIntentClarification) {
        this.requiresIntentClarification = requiresIntentClarification;
    }

    public boolean isMissingAmount() {
        return missingAmount;
    }

    public void setMissingAmount(boolean missingAmount) {
        this.missingAmount = missingAmount;
    }

    public boolean isConversationalBi() {
        return isConversationalBi;
    }

    public void setConversationalBi(boolean conversationalBi) {
        isConversationalBi = conversationalBi;
    }

    public ConversationalSummaryDto getConversationalSummary() {
        return conversationalSummary;
    }

    public void setConversationalSummary(ConversationalSummaryDto conversationalSummary) {
        this.conversationalSummary = conversationalSummary;
    }
}
