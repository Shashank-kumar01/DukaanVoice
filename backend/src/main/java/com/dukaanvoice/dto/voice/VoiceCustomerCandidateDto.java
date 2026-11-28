package com.dukaanvoice.dto.voice;

import java.math.BigDecimal;

/**
 * Customer candidate representation for disambiguation and confirmation.
 */
public class VoiceCustomerCandidateDto {

    private Long id;
    private String name;
    private String phoneNumber;
    private BigDecimal currentBalance;

    public VoiceCustomerCandidateDto() {
    }

    public VoiceCustomerCandidateDto(Long id, String name, String phoneNumber, BigDecimal currentBalance) {
        this.id = id;
        this.name = name;
        this.phoneNumber = phoneNumber;
        this.currentBalance = currentBalance;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public BigDecimal getCurrentBalance() {
        return currentBalance;
    }

    public void setCurrentBalance(BigDecimal currentBalance) {
        this.currentBalance = currentBalance;
    }
}
