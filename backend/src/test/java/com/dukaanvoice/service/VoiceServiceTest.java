package com.dukaanvoice.service;

import com.dukaanvoice.config.GeminiProperties;
import com.dukaanvoice.dto.voice.VoiceIntent;
import com.dukaanvoice.dto.voice.VoiceInterpretRequest;
import com.dukaanvoice.dto.voice.VoiceInterpretResponse;
import com.dukaanvoice.dto.voice.VoiceStatus;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.entity.User;
import com.dukaanvoice.repository.CustomerRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.repository.SingleCustomerBalanceProjection;
import com.dukaanvoice.security.SecurityUtils;
import com.dukaanvoice.service.impl.GeminiVoiceServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoiceServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private SecurityUtils securityUtils;

    @Mock
    private ConversationalBiService conversationalBiService;

    @Mock
    private RestClient restClient;

    @Mock
    private RestClient.RequestBodyUriSpec uriSpec;

    @Mock
    private RestClient.RequestBodySpec bodySpec;

    @Mock
    private RestClient.ResponseSpec responseSpec;

    private GeminiProperties geminiProperties;
    private ObjectMapper objectMapper;
    private GeminiVoiceServiceImpl voiceService;

    private User sampleUser;
    private Customer customer1;
    private Customer customer2;
    private Customer customer3;

    @BeforeEach
    void setUp() {
        geminiProperties = new GeminiProperties();
        geminiProperties.setApiKey("test-gemini-key");
        geminiProperties.setModel("gemini-3.5-flash-lite");

        objectMapper = new ObjectMapper();

        voiceService = new GeminiVoiceServiceImpl(
                geminiProperties,
                restClient,
                customerRepository,
                ledgerEntryRepository,
                securityUtils,
                objectMapper,
                conversationalBiService
        );

        sampleUser = new User("shopkeeper@example.com", "pass", "Ramesh Kumar", "Ramesh Kirana", "9876543210", "hi");
        sampleUser.setId(1L);

        customer1 = new Customer(sampleUser, "Amit Patel", "9834567890", "Delhi", "Regular milk buyer");
        customer1.setId(10L);

        customer2 = new Customer(sampleUser, "Ramesh Kumar", "9812345678", "Delhi", "Kirana buyer");
        customer2.setId(20L);

        customer3 = new Customer(sampleUser, "Ramesh Yadav", "9898765432", "Delhi", "Wholesale buyer");
        customer3.setId(30L);

        lenient().when(restClient.post()).thenReturn(uriSpec);
        lenient().when(uriSpec.uri(anyString(), anyString())).thenReturn(bodySpec);
        lenient().when(bodySpec.header(any(), any())).thenReturn(bodySpec);
        lenient().when(bodySpec.contentType(any())).thenReturn(bodySpec);
        lenient().when(bodySpec.body(any(Object.class))).thenReturn(bodySpec);
        lenient().when(bodySpec.retrieve()).thenReturn(responseSpec);
    }

    private void mockGeminiResponse(String innerJson) {
        String fullGeminiJson = String.format("""
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "%s"
                          }
                        ],
                        "role": "model"
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
                """, innerJson.replace("\"", "\\\"").replace("\n", ""));

        when(responseSpec.body(String.class)).thenReturn(fullGeminiJson);
    }

    @Test
    @DisplayName("Should return CONFIG_ERROR when GEMINI_API_KEY is missing or empty")
    void testConfigErrorWhenApiKeyMissing() {
        geminiProperties.setApiKey("");
        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 200 udhaar diya");

        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.CONFIG_ERROR, res.getStatus());
        assertTrue(res.getMessage().contains("Gemini API key is not configured"));
        assertFalse(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("Should return UNSUPPORTED_INTENT when transcript is blank")
    void testEmptyTranscript() {
        VoiceInterpretRequest req = new VoiceInterpretRequest("   ");

        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.UNSUPPORTED_INTENT, res.getStatus());
        assertFalse(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("Should successfully interpret CREDIT_GIVEN and resolve single customer")
    void testSuccessfulCreditInterpretation() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer1, customer2));

        mockGeminiResponse("""
                {"intent":"RECORD_CREDIT","customerName":"Amit","amount":250.0,"categoryName":null,"description":"5kg atta"}
                """);

        SingleCustomerBalanceProjection proj = mock(SingleCustomerBalanceProjection.class);
        when(proj.getTotalCredit()).thenReturn(new BigDecimal("400.00"));
        when(proj.getTotalPayment()).thenReturn(new BigDecimal("250.00"));
        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(1L, 10L)).thenReturn(proj);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Amit ko 250 ka udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals(VoiceIntent.RECORD_CREDIT, res.getIntent());
        assertNotNull(res.getResolvedCustomer());
        assertEquals(10L, res.getResolvedCustomer().getId());
        assertEquals("Amit Patel", res.getResolvedCustomer().getName());
        assertEquals(new BigDecimal("250.00"), res.getAmount());
        assertEquals("5kg atta", res.getDescription());
        assertTrue(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("Should return AMBIGUOUS_CUSTOMER when spoken name matches multiple customers")
    void testAmbiguousCustomerMatch() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer1, customer2, customer3));

        mockGeminiResponse("""
                {"intent":"RECORD_PAYMENT","customerName":"Ramesh","amount":500.0,"categoryName":null,"description":null}
                """);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh se 500 rupaye jama mile");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.AMBIGUOUS_CUSTOMER, res.getStatus());
        assertTrue(res.isRequiresDisambiguation());
        assertEquals(2, res.getCandidateCustomers().size());
        assertNull(res.getResolvedCustomer());
        assertEquals(new BigDecimal("500.00"), res.getAmount());
    }

    @Test
    @DisplayName("Should return CUSTOMER_NOT_FOUND when customer does not exist in shopkeeper records")
    void testCustomerNotFound() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer1, customer2));

        mockGeminiResponse("""
                {"intent":"RECORD_CREDIT","customerName":"Kavita","amount":300.0,"categoryName":null,"description":null}
                """);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Kavita ko 300 rupaye udhaar diya");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.CUSTOMER_NOT_FOUND, res.getStatus());
        assertEquals("Kavita", res.getExtractedCustomerName());
        assertFalse(res.isRequiresConfirmation());
        assertNull(res.getResolvedCustomer());
    }

    @Test
    @DisplayName("Should return MISSING_AMOUNT when transaction amount is null or zero")
    void testMissingAmount() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer1));

        mockGeminiResponse("""
                {"intent":"RECORD_CREDIT","customerName":"Amit","amount":null,"categoryName":null,"description":null}
                """);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Amit ko udhaar diya");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.MISSING_AMOUNT, res.getStatus());
        assertTrue(res.isMissingAmount());
        assertNotNull(res.getResolvedCustomer());
        assertEquals("Amit Patel", res.getResolvedCustomer().getName());
        assertTrue(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("Should successfully interpret RECORD_EXPENSE without requiring a customer")
    void testRecordExpenseInterpretation() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);

        mockGeminiResponse("""
                {"intent":"RECORD_EXPENSE","customerName":null,"amount":120.0,"categoryName":"Tea & Refreshments","description":"Chai and samosa"}
                """);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Dukaan ke liye 120 ki chai li");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals(VoiceIntent.RECORD_EXPENSE, res.getIntent());
        assertEquals(new BigDecimal("120.00"), res.getAmount());
        assertEquals("Tea & Refreshments", res.getCategoryName());
        assertNull(res.getResolvedCustomer());
        assertTrue(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("Should interpret VIEW_CUSTOMER as read-only action without creating transactions")
    void testReadOnlyViewCustomer() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer1));

        mockGeminiResponse("""
                {"intent":"VIEW_CUSTOMER","customerName":"Amit","amount":null,"categoryName":null,"description":null}
                """);

        SingleCustomerBalanceProjection proj = mock(SingleCustomerBalanceProjection.class);
        when(proj.getTotalCredit()).thenReturn(new BigDecimal("720.00"));
        when(proj.getTotalPayment()).thenReturn(new BigDecimal("300.00"));
        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(1L, 10L)).thenReturn(proj);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Amit ka hisab dikhao");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals(VoiceIntent.VIEW_CUSTOMER, res.getIntent());
        assertNotNull(res.getResolvedCustomer());
        assertEquals(10L, res.getResolvedCustomer().getId());
        // Crucial requirement: VIEW_CUSTOMER is read-only, must not prompt transaction confirmation
        assertFalse(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("TASK 5.1: 'रमेश को ढाई सौ रुपये का उधार दिया' -> RECORD_CREDIT, Ramesh, 250")
    void testDhaiSauCreditGiven() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer2)); // Ramesh Kumar

        mockGeminiResponse("""
                {"intent":"RECORD_CREDIT","customerName":"रमेश","amount":250.0,"categoryName":null,"description":null}
                """);

        SingleCustomerBalanceProjection proj = mock(SingleCustomerBalanceProjection.class);
        when(proj.getTotalCredit()).thenReturn(new BigDecimal("500.00"));
        when(proj.getTotalPayment()).thenReturn(new BigDecimal("100.00"));
        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(1L, 20L)).thenReturn(proj);

        VoiceInterpretRequest req = new VoiceInterpretRequest("रमेश को ढाई सौ रुपये का उधार दिया", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals(VoiceIntent.RECORD_CREDIT, res.getIntent());
        assertNotNull(res.getResolvedCustomer());
        assertEquals(20L, res.getResolvedCustomer().getId());
        assertEquals("Ramesh Kumar", res.getResolvedCustomer().getName());
        assertEquals(new BigDecimal("250.00"), res.getAmount());
        assertTrue(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("TASK 5.2: 'रमेश से ढाई सौ रुपये जमा मिले' -> RECORD_PAYMENT, Ramesh, 250")
    void testDhaiSauPaymentReceived() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer2));

        mockGeminiResponse("""
                {"intent":"RECORD_PAYMENT","customerName":"रमेश","amount":250.0,"categoryName":null,"description":null}
                """);

        SingleCustomerBalanceProjection proj = mock(SingleCustomerBalanceProjection.class);
        when(proj.getTotalCredit()).thenReturn(new BigDecimal("500.00"));
        when(proj.getTotalPayment()).thenReturn(new BigDecimal("100.00"));
        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(1L, 20L)).thenReturn(proj);

        VoiceInterpretRequest req = new VoiceInterpretRequest("रमेश से ढाई सौ रुपये जमा मिले", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals(VoiceIntent.RECORD_PAYMENT, res.getIntent());
        assertNotNull(res.getResolvedCustomer());
        assertEquals(20L, res.getResolvedCustomer().getId());
        assertEquals(new BigDecimal("250.00"), res.getAmount());
        assertTrue(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("TASK 5.3: 'दुकान के लिए ढाई सौ रुपये का दूध लिया' -> RECORD_EXPENSE, 250")
    void testDhaiSauExpense() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);

        mockGeminiResponse("""
                {"intent":"RECORD_EXPENSE","customerName":null,"amount":250.0,"categoryName":"Stock","description":"दूध"}
                """);

        VoiceInterpretRequest req = new VoiceInterpretRequest("दुकान के लिए ढाई सौ रुपये का दूध लिया", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals(VoiceIntent.RECORD_EXPENSE, res.getIntent());
        assertEquals(new BigDecimal("250.00"), res.getAmount());
        assertNull(res.getResolvedCustomer());
        assertTrue(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("TASK 5.6: Ambiguous intent 'रमेश को ढाई सौ रुपये दिया' -> AMBIGUOUS_INTENT, Ramesh, 250")
    void testAmbiguousTransactionIntent() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer2));

        mockGeminiResponse("""
                {"intent":"AMBIGUOUS_INTENT","customerName":"रमेश","amount":null,"categoryName":null,"description":null}
                """);

        SingleCustomerBalanceProjection proj = mock(SingleCustomerBalanceProjection.class);
        when(proj.getTotalCredit()).thenReturn(new BigDecimal("500.00"));
        when(proj.getTotalPayment()).thenReturn(new BigDecimal("100.00"));
        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(1L, 20L)).thenReturn(proj);

        VoiceInterpretRequest req = new VoiceInterpretRequest("रमेश को ढाई सौ रुपये दिया", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.AMBIGUOUS_INTENT, res.getStatus());
        assertEquals(VoiceIntent.AMBIGUOUS_INTENT, res.getIntent());
        assertNotNull(res.getResolvedCustomer());
        assertEquals("Ramesh Kumar", res.getResolvedCustomer().getName());
        // Verify Hindi number parser extracted 250 from transcript even if Gemini returned null amount
        assertEquals(new BigDecimal("250.00"), res.getAmount());
        assertTrue(res.isRequiresIntentClarification());
        assertTrue(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("TASK 5.4: Missing customer -> MISSING_CUSTOMER")
    void testMissingCustomer() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer1, customer2));

        mockGeminiResponse("""
                {"intent":"RECORD_CREDIT","customerName":null,"amount":250.0,"categoryName":null,"description":null}
                """);

        VoiceInterpretRequest req = new VoiceInterpretRequest("ढाई सौ रुपये का उधार दिया", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.MISSING_CUSTOMER, res.getStatus());
        assertFalse(res.isRequiresConfirmation());
    }

    @Test
    @DisplayName("TASK 5.7: English language command 'Gave 250 credit to Ramesh'")
    void testEnglishLanguageCommand() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer2));

        mockGeminiResponse("""
                {"intent":"RECORD_CREDIT","customerName":"Ramesh","amount":250.0,"categoryName":null,"description":null}
                """);

        SingleCustomerBalanceProjection proj = mock(SingleCustomerBalanceProjection.class);
        when(proj.getTotalCredit()).thenReturn(new BigDecimal("500.00"));
        when(proj.getTotalPayment()).thenReturn(new BigDecimal("100.00"));
        when(ledgerEntryRepository.findBalanceByUserIdAndCustomerId(1L, 20L)).thenReturn(proj);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Gave 250 credit to Ramesh", "en-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals(VoiceIntent.RECORD_CREDIT, res.getIntent());
        assertEquals("Ramesh Kumar", res.getResolvedCustomer().getName());
        assertEquals(new BigDecimal("250.00"), res.getAmount());
    }

    @Test
    @DisplayName("Should strip honorifics like 'ji' or 'bhai' to match customer name")
    void testHonorificStripping() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer1));

        mockGeminiResponse("""
                {"intent":"RECORD_PAYMENT","customerName":"Amit bhai","amount":200.0,"categoryName":null,"description":null}
                """);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Amit bhai se 200 mile");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals("Amit", res.getExtractedCustomerName());
        assertNotNull(res.getResolvedCustomer());
        assertEquals("Amit Patel", res.getResolvedCustomer().getName());
    }

    @Test
    @DisplayName("Should handle Gemini timeout gracefully with localized error message (Hindi)")
    void testGeminiTimeoutHandlingHindi() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(responseSpec.body(String.class)).thenThrow(new ResourceAccessException("I/O error: request timed out"));

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 200 udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.ERROR, res.getStatus());
        assertTrue(res.getMessage().contains("Timeout") || res.getMessage().contains("समय अधिक लगा"));
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    @DisplayName("Should handle Gemini timeout gracefully with localized error message (English)")
    void testGeminiTimeoutHandlingEnglish() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(responseSpec.body(String.class)).thenThrow(new ResourceAccessException("I/O error: request timed out"));

        VoiceInterpretRequest req = new VoiceInterpretRequest("Gave 200 credit to Ramesh", "en-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.ERROR, res.getStatus());
        assertTrue(res.getMessage().contains("timed out"));
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    @DisplayName("Should handle invalid API key without infinite retry")
    void testInvalidApiKeyHandling() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(responseSpec.body(String.class)).thenThrow(new RestClientResponseException("Forbidden", 403, "Forbidden", null, "API_KEY_INVALID".getBytes(), null));

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 200 udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.CONFIG_ERROR, res.getStatus());
        assertTrue(res.getMessage().contains("GEMINI_API_KEY") || res.getMessage().contains("कुंजी"));
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    @DisplayName("Should handle quota exhaustion immediately without retry loop")
    void testQuotaExhaustedHandling() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(responseSpec.body(String.class)).thenThrow(new RestClientResponseException("Too Many Requests", 429, "Too Many Requests", null, "RESOURCE_EXHAUSTED: quota exceeded".getBytes(), null));

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 200 udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.ERROR, res.getStatus());
        assertTrue(res.getMessage().contains("कोटा") || res.getMessage().contains("quota"));
        verify(responseSpec, times(1)).body(String.class);
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    @DisplayName("Should try fallback model on 503 and succeed when fallback succeeds")
    void testTemporaryFailureAndRetry() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer2));

        String successJson = String.format("""
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"intent\\":\\"RECORD_CREDIT\\",\\"customerName\\":\\"Ramesh\\",\\"amount\\":250.0,\\"categoryName\\":null,\\"description\\":null}"
                          }
                        ],
                        "role": "model"
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
                """);

        when(responseSpec.body(String.class))
                .thenThrow(new RestClientResponseException("Service Unavailable", 503, "Service Unavailable", null, "High demand".getBytes(), null))
                .thenReturn(successJson);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 250 udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals("Ramesh", res.getExtractedCustomerName());
        assertEquals(new BigDecimal("250.00"), res.getAmount());
        verify(responseSpec, times(2)).body(String.class);
    }

    @Test
    @DisplayName("Should fail over to fallback on 503 and return friendly busy message if all models fail")
    void testAllModelsFailWith503() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(responseSpec.body(String.class))
                .thenThrow(new RestClientResponseException("Service Unavailable", 503, "Service Unavailable", null, "High demand".getBytes(), null));

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 200 udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.ERROR, res.getStatus());
        assertTrue(res.getMessage().contains("व्यस्त") || res.getMessage().contains("traffic") || res.getMessage().contains("503"));
        verify(responseSpec, times(2)).body(String.class);
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    @DisplayName("Should safely handle JSON error payload returned by Gemini")
    void testGeminiJsonErrorPayloadHandling() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(responseSpec.body(String.class)).thenReturn("""
                {
                  "error": {
                    "code": 500,
                    "message": "Internal error encountered.",
                    "status": "INTERNAL"
                  }
                }
                """);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 200 udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.ERROR, res.getStatus());
        assertNotNull(res.getMessage());
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    @DisplayName("Should safely handle non-JSON or unexpected octet-stream response")
    void testUnexpectedOctetStreamResponseHandling() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(responseSpec.body(String.class)).thenReturn("OCTET_STREAM_BINARY_DATA_NOT_JSON");

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 200 udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.ERROR, res.getStatus());
        assertNotNull(res.getMessage());
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    @DisplayName("Should confirm no transaction is created in database when interpretation fails")
    void testNoTransactionCreatedWhenInterpretationFails() {
        geminiProperties.setApiKey("");
        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 500 udhaar diya");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.CONFIG_ERROR, res.getStatus());
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    @DisplayName("Gemini API call should send API key in x-goog-api-key header and not in URI query parameters")
    void testGeminiApiKeySentInHeaderNotQueryParam() {
        when(securityUtils.getCurrentUserId()).thenReturn(1L);
        when(customerRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(customer2));

        String successJson = String.format("""
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          {
                            "text": "{\\"intent\\":\\"RECORD_CREDIT\\",\\"customerName\\":\\"Ramesh\\",\\"amount\\":100.0,\\"categoryName\\":null,\\"description\\":null}"
                          }
                        ],
                        "role": "model"
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
                """);

        when(responseSpec.body(String.class)).thenReturn(successJson);

        VoiceInterpretRequest req = new VoiceInterpretRequest("Ramesh ko 100 udhaar diya", "hi-IN");
        VoiceInterpretResponse res = voiceService.interpretCommand(req);

        assertEquals(VoiceStatus.SUCCESS, res.getStatus());
        assertEquals("Ramesh", res.getExtractedCustomerName());
        assertEquals(new BigDecimal("100.00"), res.getAmount());
        verify(bodySpec, atLeastOnce()).header(eq("x-goog-api-key"), eq("test-gemini-key"));
    }
}
