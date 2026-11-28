package com.dukaanvoice.controller;

import com.dukaanvoice.dto.voice.VoiceCustomerCandidateDto;
import com.dukaanvoice.dto.voice.VoiceIntent;
import com.dukaanvoice.dto.voice.VoiceInterpretRequest;
import com.dukaanvoice.dto.voice.VoiceInterpretResponse;
import com.dukaanvoice.dto.voice.VoiceStatus;
import com.dukaanvoice.service.VoiceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class VoiceControllerTest {

    private MockMvc mockMvc;

    @Mock
    private VoiceService voiceService;

    @InjectMocks
    private VoiceController voiceController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(voiceController).build();
    }

    @Test
    @DisplayName("POST /api/voice/interpret - Should return 200 OK with interpreted credit response")
    void testInterpretCreditCommand() throws Exception {
        VoiceInterpretResponse mockResponse = new VoiceInterpretResponse();
        mockResponse.setStatus(VoiceStatus.SUCCESS);
        mockResponse.setIntent(VoiceIntent.RECORD_CREDIT);
        mockResponse.setExtractedCustomerName("Amit");
        mockResponse.setAmount(new BigDecimal("250.00"));
        mockResponse.setResolvedCustomer(new VoiceCustomerCandidateDto(10L, "Amit Patel", "9834567890", new BigDecimal("150.00")));
        mockResponse.setRequiresConfirmation(true);

        when(voiceService.interpretCommand(any(VoiceInterpretRequest.class))).thenReturn(mockResponse);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Amit ko 250 ka udhaar diya", "hi-IN");

        mockMvc.perform(post("/api/voice/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.intent").value("RECORD_CREDIT"))
                .andExpect(jsonPath("$.amount").value(250.00))
                .andExpect(jsonPath("$.resolvedCustomer.name").value("Amit Patel"))
                .andExpect(jsonPath("$.requiresConfirmation").value(true));
    }

    @Test
    @DisplayName("POST /api/voice/interpret - Should return candidates when customer name is ambiguous")
    void testInterpretAmbiguousCommand() throws Exception {
        VoiceInterpretResponse mockResponse = new VoiceInterpretResponse();
        mockResponse.setStatus(VoiceStatus.AMBIGUOUS_CUSTOMER);
        mockResponse.setIntent(VoiceIntent.RECORD_PAYMENT);
        mockResponse.setExtractedCustomerName("Ramesh");
        mockResponse.setAmount(new BigDecimal("500.00"));
        mockResponse.setRequiresDisambiguation(true);
        mockResponse.setCandidateCustomers(List.of(
                new VoiceCustomerCandidateDto(20L, "Ramesh Kumar", "9812345678", BigDecimal.ZERO),
                new VoiceCustomerCandidateDto(30L, "Ramesh Yadav", "9898765432", new BigDecimal("500.00"))
        ));

        when(voiceService.interpretCommand(any(VoiceInterpretRequest.class))).thenReturn(mockResponse);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh se 500 mile");

        mockMvc.perform(post("/api/voice/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AMBIGUOUS_CUSTOMER"))
                .andExpect(jsonPath("$.requiresDisambiguation").value(true))
                .andExpect(jsonPath("$.candidateCustomers.length()").value(2));
    }

    @Test
    @DisplayName("POST /api/voice/interpret - Should return 400 Bad Request when transcript is blank")
    void testRejectBlankTranscript() throws Exception {
        VoiceInterpretRequest req = new VoiceInterpretRequest("");

        mockMvc.perform(post("/api/voice/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }
}
