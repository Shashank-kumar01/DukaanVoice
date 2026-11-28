package com.dukaanvoice.integration;

import com.dukaanvoice.dto.*;
import com.dukaanvoice.entity.LedgerEntryType;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class TenantIsolationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Verify strict tenant isolation: Shopkeeper B cannot see or touch Shopkeeper A's records")
    public void testCrossTenantDataIsolation() throws Exception {
        // 1. Register Shopkeeper A (Ramesh)
        RegisterRequest registerReqA = new RegisterRequest(
                "ramesh.tenant@example.com",
                "Password@123",
                "Ramesh Kumar",
                "Ramesh Grocery",
                "9876500001",
                "hi"
        );
        MvcResult authResA = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReqA)))
                .andExpect(status().isCreated())
                .andReturn();

        AuthResponse authA = objectMapper.readValue(authResA.getResponse().getContentAsString(), AuthResponse.class);
        assertNotNull(authA);
        String tokenA = authA.getToken();

        // 2. Register Shopkeeper B (Suresh)
        RegisterRequest registerReqB = new RegisterRequest(
                "suresh.tenant@example.com",
                "Password@123",
                "Suresh Verma",
                "Verma Daily Provisions",
                "9876500002",
                "en"
        );
        MvcResult authResB = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReqB)))
                .andExpect(status().isCreated())
                .andReturn();

        AuthResponse authB = objectMapper.readValue(authResB.getResponse().getContentAsString(), AuthResponse.class);
        assertNotNull(authB);
        String tokenB = authB.getToken();

        // 3. Shopkeeper A adds Customer "Priya"
        CustomerCreateRequest custReq = new CustomerCreateRequest(
                "Priya Sharma",
                "9911223344",
                "Market Road Gali 2",
                "Loyal kirana buyer"
        );
        MvcResult custResA = mockMvc.perform(post("/api/customers")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(custReq)))
                .andExpect(status().isCreated())
                .andReturn();

        CustomerResponse custA = objectMapper.readValue(custResA.getResponse().getContentAsString(), CustomerResponse.class);
        assertNotNull(custA);
        Long customerIdA = custA.getId();

        // 4. Shopkeeper A creates a credit entry for Priya (₹750.00 Udhaar)
        LedgerEntryCreateRequest ledgerReq = new LedgerEntryCreateRequest(
                customerIdA,
                LedgerEntryType.CREDIT_GIVEN,
                new BigDecimal("750.00"),
                "10kg Rice bag and 2kg sugar",
                null,
                "IDEM-TEST-TENANT-01"
        );
        mockMvc.perform(post("/api/ledger/entries")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ledgerReq)))
                .andExpect(status().isCreated());

        // 5. Verification 1: Shopkeeper B queries customers list -> Should NOT contain Shopkeeper A's customer
        MvcResult listResB = mockMvc.perform(get("/api/customers")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andReturn();

        List<CustomerSummaryResponse> listB = objectMapper.readValue(
                listResB.getResponse().getContentAsString(),
                new TypeReference<List<CustomerSummaryResponse>>() {}
        );
        assertNotNull(listB);
        assertTrue(listB.stream().noneMatch(c -> c.getId().equals(customerIdA)));

        // 6. Verification 2: Shopkeeper B attempts to directly query Shopkeeper A's customer -> Must return 404 NOT FOUND
        mockMvc.perform(get("/api/customers/" + customerIdA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // 7. Verification 3: Shopkeeper B attempts to record an unauthorized transaction against Shopkeeper A's customer
        LedgerEntryCreateRequest unauthorizedLedgerReq = new LedgerEntryCreateRequest(
                customerIdA,
                LedgerEntryType.PAYMENT_RECEIVED,
                new BigDecimal("500.00"),
                "Unauthorized payment attempt",
                null,
                "IDEM-UNAUTH-01"
        );
        mockMvc.perform(post("/api/ledger/entries")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unauthorizedLedgerReq)))
                .andExpect(status().isNotFound());
    }
}
