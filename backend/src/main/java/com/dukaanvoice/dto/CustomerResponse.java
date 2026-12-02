package com.dukaanvoice.dto;

import java.time.Instant;

public class CustomerResponse {

    private Long id;
    private String name;
    private String phoneNumber;
    private String address;
    private String notes;
    private boolean archived;
    private Instant createdAt;
    private Instant updatedAt;

    public CustomerResponse() {
    }

    public CustomerResponse(Long id, String name, String phoneNumber, String address, String notes, Instant createdAt, Instant updatedAt) {
        this(id, name, phoneNumber, address, notes, false, createdAt, updatedAt);
    }

    public CustomerResponse(Long id, String name, String phoneNumber, String address, String notes, boolean archived, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.name = name;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.notes = notes;
        this.archived = archived;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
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

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
