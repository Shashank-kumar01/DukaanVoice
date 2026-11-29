package com.dukaanvoice.integration;

import com.dukaanvoice.dto.ApiErrorResponse;
import com.dukaanvoice.dto.AuthResponse;
import com.dukaanvoice.dto.LoginRequest;
import com.dukaanvoice.dto.RegisterRequest;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Complete Auth Flow: Register -> Successful Login -> Wrong Password (401) -> Unknown Email (404)")
    public void testAuthenticationFlowAndSpecificErrorMessages() throws Exception {
        String testEmail = "shopkeeper.test@example.com";
        String testPassword = "Password@123";

        // 1. Register new user
        RegisterRequest registerReq = new RegisterRequest(
                testEmail,
                testPassword,
                "Test Shopkeeper",
                "Test Kirana Store",
                "9876543299",
                "hi"
        );

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andReturn();

        AuthResponse regAuth = objectMapper.readValue(regResult.getResponse().getContentAsString(), AuthResponse.class);
        assertNotNull(regAuth);
        assertNotNull(regAuth.getToken());
        assertEquals(testEmail, regAuth.getUser().getEmail());

        // 2. Successful login with valid credentials
        LoginRequest validLogin = new LoginRequest(testEmail, testPassword);
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isOk())
                .andReturn();

        AuthResponse loginAuth = objectMapper.readValue(loginResult.getResponse().getContentAsString(), AuthResponse.class);
        assertNotNull(loginAuth);
        assertNotNull(loginAuth.getToken());
        assertEquals(testEmail, loginAuth.getUser().getEmail());

        // 3. Login with registered email but INCORRECT password -> must return 401 with "Incorrect password"
        LoginRequest wrongPasswordLogin = new LoginRequest(testEmail, "WrongPassword@999");
        MvcResult wrongPassResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongPasswordLogin)))
                .andExpect(status().isUnauthorized())
                .andReturn();

        ApiErrorResponse wrongPassError = objectMapper.readValue(wrongPassResult.getResponse().getContentAsString(), ApiErrorResponse.class);
        assertNotNull(wrongPassError);
        assertEquals(401, wrongPassError.getStatus());
        assertTrue(wrongPassError.getMessage().contains("Incorrect password"));

        // 4. Login with UNKNOWN email -> must return 404 with "No account found with this email"
        LoginRequest unknownEmailLogin = new LoginRequest("nonexistent.user@example.com", "Password@123");
        MvcResult unknownEmailResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unknownEmailLogin)))
                .andExpect(status().isNotFound())
                .andReturn();

        ApiErrorResponse unknownEmailError = objectMapper.readValue(unknownEmailResult.getResponse().getContentAsString(), ApiErrorResponse.class);
        assertNotNull(unknownEmailError);
        assertEquals(404, unknownEmailError.getStatus());
        assertTrue(unknownEmailError.getMessage().contains("No account found with this email"));

        // 5. Duplicate registration -> must return 409 Conflict
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isConflict());
    }
}
