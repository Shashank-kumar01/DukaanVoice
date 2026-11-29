package com.dukaanvoice.service.impl;

import com.dukaanvoice.config.GeminiProperties;
import com.dukaanvoice.dto.voice.VoiceCustomerCandidateDto;
import com.dukaanvoice.dto.voice.VoiceIntent;
import com.dukaanvoice.dto.voice.VoiceInterpretRequest;
import com.dukaanvoice.dto.voice.VoiceInterpretResponse;
import com.dukaanvoice.dto.voice.VoiceStatus;
import com.dukaanvoice.entity.Customer;
import com.dukaanvoice.repository.CustomerRepository;
import com.dukaanvoice.repository.LedgerEntryRepository;
import com.dukaanvoice.repository.SingleCustomerBalanceProjection;
import com.dukaanvoice.security.SecurityUtils;
import com.dukaanvoice.service.ConversationalBiService;
import com.dukaanvoice.service.VoiceService;
import com.dukaanvoice.service.util.DevanagariTransliterator;
import com.dukaanvoice.service.util.HindiNumberParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import com.dukaanvoice.exception.GeminiAuthException;
import com.dukaanvoice.exception.GeminiQuotaExhaustedException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class GeminiVoiceServiceImpl implements VoiceService {

    private static final Logger log = LoggerFactory.getLogger(GeminiVoiceServiceImpl.class);

    private static final Set<String> HONORIFICS = Set.of(
            "ji", "jee", "bhai", "bhaiya", "bhaya", "uncle", "sahab", "sahib",
            "saheb", "behan", "didi", "seth", "sethji", "babu", "babuji",
            "shree", "shri", "mr", "mrs", "dr",
            "जी", "भाई", "भैया", "भाया", "दीदी", "अंकल", "साहब", "सेठ", "सेठजी", "बाबू", "बाबूजी", "श्री"
    );

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-zA-Z0-9\\s]");
    private static final Pattern PUNCTUATION = Pattern.compile("[^a-zA-Z0-9\\s\u0900-\u097F]");

    private final GeminiProperties geminiProperties;
    private final RestClient geminiRestClient;
    private final CustomerRepository customerRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final SecurityUtils securityUtils;
    private final ObjectMapper objectMapper;
    private final ConversationalBiService conversationalBiService;

    public GeminiVoiceServiceImpl(GeminiProperties geminiProperties,
                                  RestClient geminiRestClient,
                                  CustomerRepository customerRepository,
                                  LedgerEntryRepository ledgerEntryRepository,
                                  SecurityUtils securityUtils,
                                  ObjectMapper objectMapper,
                                  ConversationalBiService conversationalBiService) {
        this.geminiProperties = geminiProperties;
        this.geminiRestClient = geminiRestClient;
        this.customerRepository = customerRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.securityUtils = securityUtils;
        this.objectMapper = objectMapper;
        this.conversationalBiService = conversationalBiService;
    }

    @Override
    @Transactional(readOnly = true)
    public VoiceInterpretResponse interpretCommand(VoiceInterpretRequest request) {
        String transcript = request != null && request.getTranscript() != null
                ? request.getTranscript().trim()
                : "";

        if (!StringUtils.hasText(transcript)) {
            return VoiceInterpretResponse.error(
                    VoiceStatus.UNSUPPORTED_INTENT,
                    "Transcript is empty. Please speak or type your business command.",
                    ""
            );
        }

        Long userId = securityUtils.getCurrentUserId();

        // 1. Direct fast-path for non-customer BI queries (ensures instant sub-100ms response & offline resilience)
        VoiceIntent directBi = detectBiIntentFromKeywords(transcript);
        if (directBi != null && directBi != VoiceIntent.CUSTOMER_BALANCE) {
            log.info("Directly serving conversational BI query: {}", directBi);
            return conversationalBiService.processBiQuery(userId, directBi, null, request.getLanguage(), transcript);
        }

        if (!StringUtils.hasText(geminiProperties.getApiKey())) {
            if (directBi != null) {
                List<Customer> shopCustomers = customerRepository.findByUserIdOrderByNameAsc(userId);
                String custName = findCustomerInTranscript(shopCustomers, transcript);
                return conversationalBiService.processBiQuery(userId, directBi, custName, request.getLanguage(), transcript);
            }
            log.warn("Gemini API key is not configured in application properties or GEMINI_API_KEY environment variable.");
            return VoiceInterpretResponse.error(
                    VoiceStatus.CONFIG_ERROR,
                    "Gemini API key is not configured. Please set GEMINI_API_KEY in your environment or application properties to enable voice assistant features.",
                    transcript
            );
        }

        // 2. Call Gemini LLM to parse intent, extracted customer name, and amount from natural speech
        ExtractedVoiceData extracted;
        try {
            extracted = callGeminiForExtraction(transcript, request.getLanguage());
        } catch (GeminiAuthException ex) {
            if (directBi != null) {
                List<Customer> shopCustomers = customerRepository.findByUserIdOrderByNameAsc(userId);
                String custName = findCustomerInTranscript(shopCustomers, transcript);
                return conversationalBiService.processBiQuery(userId, directBi, custName, request.getLanguage(), transcript);
            }
            log.error("Gemini API authentication error: {}", ex.getMessage());
            String msg = isHindi(request.getLanguage())
                    ? "Gemini API कुंजी अमान्य या अनधिकृत है। कृपया अपनी GEMINI_API_KEY जांचें।"
                    : "Gemini API key is invalid or unauthorized. Please verify your GEMINI_API_KEY.";
            return VoiceInterpretResponse.error(VoiceStatus.CONFIG_ERROR, msg, transcript);
        } catch (GeminiQuotaExhaustedException ex) {
            if (directBi != null) {
                List<Customer> shopCustomers = customerRepository.findByUserIdOrderByNameAsc(userId);
                String custName = findCustomerInTranscript(shopCustomers, transcript);
                return conversationalBiService.processBiQuery(userId, directBi, custName, request.getLanguage(), transcript);
            }
            log.error("Gemini API quota exhausted: {}", ex.getMessage());
            String msg = isHindi(request.getLanguage())
                    ? "Gemini AI API का उपयोग कोटा समाप्त हो गया है। कृपया बाद में प्रयास करें या नया API key सेट करें।"
                    : "Gemini AI API quota has been exhausted. Please retry later or update your API key.";
            return VoiceInterpretResponse.error(VoiceStatus.ERROR, msg, transcript);
        } catch (ResourceAccessException ex) {
            if (directBi != null) {
                List<Customer> shopCustomers = customerRepository.findByUserIdOrderByNameAsc(userId);
                String custName = findCustomerInTranscript(shopCustomers, transcript);
                return conversationalBiService.processBiQuery(userId, directBi, custName, request.getLanguage(), transcript);
            }
            log.error("Gemini API request timed out: {}", ex.getMessage());
            String msg = isHindi(request.getLanguage())
                    ? "Google AI से संपर्क करने में समय अधिक लगा (Timeout)। कृपया पुनः बोलें या लिखें।"
                    : "Google AI request timed out. Please speak or submit your command again.";
            return VoiceInterpretResponse.error(VoiceStatus.ERROR, msg, transcript);
        } catch (Exception ex) {
            if (directBi != null) {
                List<Customer> shopCustomers = customerRepository.findByUserIdOrderByNameAsc(userId);
                String custName = findCustomerInTranscript(shopCustomers, transcript);
                return conversationalBiService.processBiQuery(userId, directBi, custName, request.getLanguage(), transcript);
            }
            log.error("Failed to extract intent from speech transcript using Gemini: {}", ex.getMessage(), ex);
            String rawMsg = ex.getMessage() != null ? ex.getMessage() : "";
            String msg;
            if (rawMsg.contains("timed out") || rawMsg.contains("Timeout") || rawMsg.contains("timed-out")) {
                msg = isHindi(request.getLanguage())
                        ? "Google AI से संपर्क करने में समय अधिक लगा (Timeout)। कृपया पुनः बोलें या लिखें।"
                        : "Google AI request timed out. Please speak or submit your command again.";
            } else if (rawMsg.contains("503") || rawMsg.contains("Unavailable") || rawMsg.contains("demand") || rawMsg.contains("429")) {
                msg = isHindi(request.getLanguage())
                        ? "Google AI सेवा अभी अत्यधिक व्यस्त है। कृपया 2-3 सेकंड बाद दोबारा बोलें।"
                        : "Google AI service is temporarily experiencing high traffic. Please retry in a moment.";
            } else if (rawMsg.contains("401") || rawMsg.contains("403") || rawMsg.contains("API_KEY") || rawMsg.contains("unauthorized")) {
                msg = isHindi(request.getLanguage())
                        ? "Gemini API कुंजी अमान्य या अनधिकृत है। कृपया अपनी GEMINI_API_KEY जांचें।"
                        : "Gemini API key is invalid or unauthorized. Please verify your GEMINI_API_KEY.";
            } else {
                msg = isHindi(request.getLanguage())
                        ? "वॉयस निर्देश प्रोसेस करने में असमर्थ। कृपया पुनः प्रयास करें।"
                        : "Unable to interpret voice command right now. Please try again.";
            }
            return VoiceInterpretResponse.error(
                    VoiceStatus.ERROR,
                    msg,
                    transcript
            );
        }

        // 3. Resolve entities and customer ownership in Java backend (Never trust LLM to assign IDs)
        return resolveEntitiesAndBuildResponse(userId, transcript, request.getLanguage(), extracted);
    }

    /**
     * Calls Google Gemini Developer API to extract structured fields from natural language speech.
     */
    private ExtractedVoiceData callGeminiForExtraction(String transcript, String language) throws Exception {
        String systemInstructionText = """
                You are a highly accurate financial voice assistant for Indian Kirana shopkeepers and small traders.
                The shopkeeper speaks commands or questions in Hindi, English, or Hinglish.
                
                Analyze the spoken text and extract:
                1. intent: Exactly one of:
                   FINANCIAL TRANSACTIONS (Mutations):
                   - RECORD_CREDIT: Shopkeeper gave goods or money on credit / udhaar / khata to a customer.
                     Phrases: 'ko udhaar diya', 'ke khate me likho', 'ko maal diya', 'ko credit diya', 'gave credit to X'.
                   - RECORD_PAYMENT: Shopkeeper received money / jama / payment from a customer.
                     Phrases: 'se jama mile', 'ne paise diye', 'se payment mili', 'se vasooli hui', 'received payment from X'.
                   - AMBIGUOUS_INTENT: Customer name is present with action 'diya' (gave) or 'liya' (took) without clearly specifying 'udhaar' or 'jama'.
                     Examples: 'Ramesh ko 250 diya', 'Ramesh ko dhai sau rupaye diya', 'Amit se 500 liya'.
                     In Indian Kirana context, 'diya' can mean credit given or repayment. DO NOT GUESS. Label as AMBIGUOUS_INTENT.
                   - RECORD_EXPENSE: Business operational expenses for running the shop (e.g. 'dukaan ke liye doodh liya', 'shop rent 5000', 'chai nashta 60 rs', '1500 electricity bill').
                     CRITICAL RULE: A transaction involving a personal customer name is NEVER an expense.

                   CONVERSATIONAL BUSINESS INTELLIGENCE (Read-Only Queries):
                   - TODAY_CREDIT_SUMMARY: Questions about today's credit / udhaar given (e.g. 'आज कितना उधार दिया?', 'today credit given', 'aaj ka udhaar batao').
                   - TODAY_PAYMENT_SUMMARY: Questions about today's payments / jama received (e.g. 'आज कितने पैसे मिले?', 'today payment received', 'aaj kitni jama hui').
                   - TODAY_EXPENSE_SUMMARY: Questions about today's shop expenses (e.g. 'आज का खर्चा कितना हुआ?', 'today shop expenses', 'aaj dukaan ka kharcha').
                   - DAILY_BUSINESS_SUMMARY: Questions asking for overall day summary, daily accounts or full hisab (e.g. 'आज का पूरा हिसाब बताओ', 'today business summary', 'aaj ka hisab').
                   - CUSTOMER_BALANCE: Questions asking about a specific customer's balance or due amount (e.g. 'सुरेश का कितना बाकी है?', 'what is Ramesh balance?', 'Priya ka khata dikhao').
                   - TOP_OUTSTANDING_CUSTOMERS: Questions asking who owes the most, top debtors, highest udhaar (e.g. 'सबसे ज्यादा उधारी किसकी है?', 'top debtors', 'highest udhaar kiska hai', 'who owes most money').
                   - RECENT_TRANSACTIONS: Questions asking to view recent transactions or entries (e.g. 'हाल के लेन-देन दिखाओ', 'show recent transactions', 'recent entries', 'aakhri 5 transactions').

                   - UNKNOWN: Unrelated or uninterpretable speech.
                
                2. customerName: The spoken customer name (e.g. 'Ramesh', 'Priya Sharma', 'Amit').
                   CRITICAL RULES:
                   - Do NOT invent or hallucinate customer IDs or customer numbers.
                   - Strip honorific titles from the name like 'ji', 'bhai', 'bhaiya', 'uncle', 'sahab', 'sahib', 'behan' (e.g. 'Ramesh ji' becomes 'Ramesh', 'Amit bhai' becomes 'Amit').
                   - For pure RECORD_EXPENSE, TODAY_CREDIT_SUMMARY, TODAY_PAYMENT_SUMMARY, TODAY_EXPENSE_SUMMARY, DAILY_BUSINESS_SUMMARY, TOP_OUTSTANDING_CUSTOMERS, RECENT_TRANSACTIONS, or UNKNOWN, customerName must be null.
                   - For CUSTOMER_BALANCE, extract the person's name as customerName.
                
                3. amount: The numeric monetary value in Indian Rupees (positive number, NOT words).
                   CRITICAL RULE: For read-only BI queries, NEVER guess or invent amounts. Amount must be null.
                   CRITICAL HINDI NUMBER WORDS CONVERSIONS (For transactions):
                   - 'ढाई सौ' or 'dhai sau' -> 250
                   - 'डेढ़ सौ' or 'dedh sau' -> 150
                   - 'सवा सौ' -> 125
                   - 'पौने दो सौ' -> 175
                   - 'दो सौ पचास' -> 250
                   - 'साढ़े तीन सौ' -> 350
                   - 'पांच सौ' or 'paanch sau' -> 500
                   - 'हज़ार' or 'ek hazaar' -> 1000
                   - 'डेढ़ हज़ार' -> 1500
                   - 'ढाई हज़ार' -> 2500
                   - 'पांच हज़ार' -> 5000
                   - 'दस हज़ार' -> 10000
                   - If no amount is mentioned, set to null.
                
                4. categoryName: For RECORD_EXPENSE, infer an appropriate category if mentioned (e.g. 'Stock', 'Rent', 'Tea & Refreshments', 'Utilities', 'General'). Null for ledger entries and BI queries.
                
                5. description: Brief note or items bought/sold (e.g. '5kg atta', 'milk and bread', 'GooglePay UPI'). Null if none.
                
                Respond ONLY with valid JSON conforming strictly to:
                {
                  "intent": "RECORD_CREDIT | RECORD_PAYMENT | AMBIGUOUS_INTENT | RECORD_EXPENSE | TODAY_CREDIT_SUMMARY | TODAY_PAYMENT_SUMMARY | TODAY_EXPENSE_SUMMARY | DAILY_BUSINESS_SUMMARY | CUSTOMER_BALANCE | TOP_OUTSTANDING_CUSTOMERS | RECENT_TRANSACTIONS | UNKNOWN",
                  "customerName": "string or null",
                  "amount": number or null,
                  "categoryName": "string or null",
                  "description": "string or null"
                }
                """;

        Map<String, Object> requestPayload = Map.of(
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(
                                        Map.of("text", "Language hint: " + (StringUtils.hasText(language) ? language : "hi-IN") + "\nSpoken text: " + transcript)
                                )
                        )
                ),
                "systemInstruction", Map.of(
                        "parts", List.of(
                                Map.of("text", systemInstructionText)
                        )
                ),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "temperature", 0.1
                )
        );

        String primaryModel = geminiProperties.getModel();
        String apiKey = geminiProperties.getApiKey();

        List<String> modelsToTry = new ArrayList<>();
        String primary = StringUtils.hasText(primaryModel) ? primaryModel.trim() : "gemini-3.5-flash-lite";
        modelsToTry.add(primary);
        if (!modelsToTry.contains("gemini-flash-latest")) {
            modelsToTry.add("gemini-flash-latest");
        }

        String rawResponse = null;
        Exception lastException = null;

        for (String modelToUse : modelsToTry) {
            try {
                rawResponse = geminiRestClient.post()
                        .uri("/models/{model}:generateContent", modelToUse)
                        .header("x-goog-api-key", apiKey)
                        .header("Accept", MediaType.APPLICATION_JSON_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestPayload)
                        .retrieve()
                        .body(String.class);

                if (StringUtils.hasText(rawResponse)) {
                    log.info("Gemini Developer API call succeeded with model '{}'", modelToUse);
                    if (log.isDebugEnabled()) {
                        log.debug("Gemini response for [transcript-len={}]: {}", transcript.length(), sanitizeLog(rawResponse));
                    }
                    return parseGeminiResponse(rawResponse, transcript);
                }
            } catch (RestClientResponseException ex) {
                lastException = ex;
                int status = ex.getStatusCode().value();
                String responseBody = ex.getResponseBodyAsString();
                log.warn("Gemini API HTTP {} error for model '{}': {}", status, modelToUse, sanitizeLog(responseBody));

                // 1. Non-retryable: Authentication / Authorization (401, 403)
                if (status == 401 || status == 403) {
                    throw new GeminiAuthException("Gemini API authentication failed with HTTP " + status);
                }

                // 2. Non-retryable: Bad Request (400)
                if (status == 400) {
                    if (responseBody != null && responseBody.contains("API_KEY_INVALID")) {
                        throw new GeminiAuthException("Gemini API key is invalid.");
                    }
                    throw new RuntimeException("Invalid request to Gemini API (HTTP 400): " + extractErrorMessage(responseBody));
                }

                // 3. Quota Exhaustion / Rate limit (429) - avoid retrying the same model repeatedly
                if (status == 429) {
                    throw new GeminiQuotaExhaustedException("Gemini API quota or rate limit reached (HTTP 429).");
                }

                // 4. Overloaded / Temporary Server Errors (503, 500)
                // Avoid retrying the same model repeatedly when 503; break immediately to next candidate model
                if (status == 503 || status == 500) {
                    log.warn("Gemini model '{}' is unavailable or overloaded (HTTP {}). Moving to next candidate...", modelToUse, status);
                }
            } catch (ResourceAccessException ex) {
                lastException = ex;
                log.warn("Network timeout error calling Gemini model '{}': {}", modelToUse, sanitizeLog(ex.getMessage()));
                // Do not retry the same model repeatedly on timeout; break to next candidate model
            } catch (Exception ex) {
                lastException = ex;
                log.warn("Unexpected error calling Gemini model '{}': {}", modelToUse, sanitizeLog(ex.getMessage()));
            }
        }

        if (lastException != null) {
            throw lastException;
        }
        throw new RuntimeException("Empty response received from Gemini API");
    }

    private boolean isHindi(String language) {
        if (language == null) return true;
        String l = language.trim().toLowerCase();
        return l.startsWith("hi");
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private String sanitizeLog(String msg) {
        if (msg == null) {
            return "";
        }
        return msg.replaceAll("(?i)(key|token|secret|api[-_]?key)=[^&\\s\"]+", "$1=***")
                  .replaceAll("(?i)x-goog-api-key:[^\\r\\n]+", "x-goog-api-key: ***");
    }

    private String extractErrorMessage(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return "Bad Request";
        }
        try {
            JsonNode tree = objectMapper.readTree(responseBody);
            if (tree.has("error") && tree.get("error").has("message")) {
                return sanitizeLog(tree.get("error").get("message").asText());
            }
        } catch (Exception ignored) {
        }
        return sanitizeLog(responseBody);
    }

    /**
     * Parses the Gemini Developer API response body into ExtractedVoiceData.
     */
    private ExtractedVoiceData parseGeminiResponse(String responseJson, String transcript) throws Exception {
        if (!StringUtils.hasText(responseJson)) {
            throw new RuntimeException("Empty response received from Gemini API");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(responseJson);
        } catch (Exception e) {
            log.warn("Gemini response is not valid JSON [len={}]: {}", responseJson.length(), sanitizeLog(responseJson));
            throw new RuntimeException("Invalid JSON response from Gemini API: " + sanitizeLog(responseJson));
        }

        if (root.has("error")) {
            String errorMsg = root.path("error").path("message").asText("Gemini API error");
            int errorCode = root.path("error").path("code").asInt(0);
            throw new RuntimeException("Gemini API error (HTTP " + errorCode + "): " + sanitizeLog(errorMsg));
        }

        JsonNode candidates = root.path("candidates");
        if (candidates.isMissingNode() || !candidates.isArray() || candidates.isEmpty()) {
            throw new RuntimeException("No candidates returned by Gemini");
        }

        JsonNode firstCandidate = candidates.get(0);
        JsonNode parts = firstCandidate.path("content").path("parts");
        if (parts.isMissingNode() || !parts.isArray() || parts.isEmpty()) {
            throw new RuntimeException("No content parts returned by Gemini");
        }

        String jsonText = parts.get(0).path("text").asText("");
        jsonText = stripMarkdownCodeBlocks(jsonText);

        JsonNode parsed = objectMapper.readTree(jsonText);

        String intentStr = parsed.path("intent").asText("UNKNOWN").toUpperCase().trim();
        VoiceIntent intent;
        try {
            intent = VoiceIntent.valueOf(intentStr);
        } catch (IllegalArgumentException e) {
            intent = VoiceIntent.UNKNOWN;
        }

        String rawCustomer = parsed.path("customerName").isNull() ? null : parsed.path("customerName").asText(null);
        if (rawCustomer != null && (rawCustomer.isBlank() || rawCustomer.equalsIgnoreCase("null"))) {
            rawCustomer = null;
        }

        BigDecimal amount = null;
        JsonNode amountNode = parsed.path("amount");
        if (!amountNode.isNull() && !amountNode.isMissingNode()) {
            if (amountNode.isNumber()) {
                double amtVal = amountNode.asDouble();
                if (amtVal > 0) {
                    amount = BigDecimal.valueOf(amtVal).setScale(2, RoundingMode.HALF_UP);
                }
            } else if (amountNode.isTextual()) {
                amount = HindiNumberParser.parseAmount(amountNode.asText());
            }
        }

        // Fallback: If Gemini omitted or could not parse amount, extract directly from transcript
        if (amount == null) {
            amount = HindiNumberParser.parseAmount(transcript);
        }

        String categoryName = parsed.path("categoryName").isNull() ? null : parsed.path("categoryName").asText(null);
        if (categoryName != null && (categoryName.isBlank() || categoryName.equalsIgnoreCase("null"))) {
            categoryName = null;
        }

        String description = parsed.path("description").isNull() ? null : parsed.path("description").asText(null);
        if (description != null && (description.isBlank() || description.equalsIgnoreCase("null"))) {
            description = null;
        }

        return new ExtractedVoiceData(intent, rawCustomer, amount, categoryName, description);
    }

    /**
     * Resolves the extracted customer name strictly against the authenticated shopkeeper's database records.
     * Enforces tenant isolation and never allows Gemini to generate customer IDs.
     */
    private VoiceInterpretResponse resolveEntitiesAndBuildResponse(Long userId, String transcript, String language, ExtractedVoiceData extracted) {
        // Fetch authenticated shopkeeper's customers ONLY (Strict Tenant Isolation)
        List<Customer> shopCustomers = customerRepository.findByUserIdOrderByNameAsc(userId);

        // Safeguard 1: If Gemini did not extract customer name, check if any registered customer is mentioned in transcript
        String customerName = extracted.customerName();
        if (!StringUtils.hasText(customerName)) {
            String foundName = findCustomerInTranscript(shopCustomers, transcript);
            if (foundName != null) {
                customerName = foundName;
            }
        }

        // Safeguard 2: Check for Conversational Business Intelligence (Phase 3)
        VoiceIntent resolvedIntent = extracted.intent();
        VoiceIntent biIntent = detectBiIntentFromKeywords(transcript);
        if (biIntent == null && isConversationalBiIntent(resolvedIntent)) {
            biIntent = resolvedIntent == VoiceIntent.VIEW_CUSTOMER ? VoiceIntent.CUSTOMER_BALANCE : resolvedIntent;
        }

        if (biIntent != null) {
            log.info("Processing conversational BI query with intent: {}", biIntent);
            return conversationalBiService.processBiQuery(userId, biIntent, customerName, language, transcript);
        }

        // Safeguard 3: A command with a customer name is NEVER an expense!
        if (StringUtils.hasText(customerName)) {
            if (resolvedIntent == VoiceIntent.RECORD_EXPENSE || resolvedIntent == VoiceIntent.UNKNOWN) {
                log.info("Command with customer was misclassified as {}. Correcting intent.", resolvedIntent);
                resolvedIntent = isTranscriptAmbiguous(transcript) ? VoiceIntent.AMBIGUOUS_INTENT : inferIntentFromKeywords(transcript);
            } else if (resolvedIntent == VoiceIntent.RECORD_CREDIT || resolvedIntent == VoiceIntent.RECORD_PAYMENT) {
                if (isTranscriptAmbiguous(transcript)) {
                    log.info("Transcript lacks explicit udhaar/jama keywords. Marking as AMBIGUOUS_INTENT for user clarification.");
                    resolvedIntent = VoiceIntent.AMBIGUOUS_INTENT;
                }
            }
        }

        VoiceInterpretResponse response = new VoiceInterpretResponse();
        response.setRawTranscript(transcript);
        response.setIntent(resolvedIntent);
        response.setExtractedCustomerName(customerName);
        response.setAmount(extracted.amount());
        response.setCategoryName(extracted.categoryName());
        response.setDescription(extracted.description());
        response.setNotes(extracted.description());

        // Handle UNKNOWN intent (no customer and no recognizable command)
        if (resolvedIntent == VoiceIntent.UNKNOWN) {
            response.setStatus(VoiceStatus.UNSUPPORTED_INTENT);
            response.setMessage("Could not understand command. Example commands: 'Ramesh ko 200 udhaar diya', 'Priya se 500 jama mile', 'Chai 50 kharcha'.");
            response.setRequiresConfirmation(false);
            return response;
        }

        // Handle RECORD_EXPENSE intent (No customer involved)
        if (resolvedIntent == VoiceIntent.RECORD_EXPENSE) {
            boolean hasValidAmount = extracted.amount() != null && extracted.amount().compareTo(BigDecimal.ZERO) > 0;
            if (!hasValidAmount) {
                response.setStatus(VoiceStatus.MISSING_AMOUNT);
                response.setMissingAmount(true);
                response.setRequiresConfirmation(true);
                response.setMessage("Expense recognized, but amount is missing or invalid. Please enter the amount to confirm.");
            } else {
                response.setStatus(VoiceStatus.SUCCESS);
                response.setRequiresConfirmation(true);
                String catText = StringUtils.hasText(extracted.categoryName()) ? " (" + extracted.categoryName() + ")" : "";
                response.setMessage(String.format("Review and confirm expense of ₹%s%s", extracted.amount(), catText));
            }
            return response;
        }

        // Handle Customer-dependent intents: RECORD_CREDIT, RECORD_PAYMENT, AMBIGUOUS_INTENT, VIEW_CUSTOMER
        if (!StringUtils.hasText(customerName)) {
            response.setStatus(VoiceStatus.MISSING_CUSTOMER);
            response.setMessage("Please specify a customer name (e.g. 'Ramesh ko 200 udhaar').");
            response.setRequiresConfirmation(false);
            return response;
        }

        // Clean honorifics from spoken name (e.g. 'Ramesh ji' -> 'Ramesh')
        String cleanedSpokenName = cleanHonorifics(customerName);
        response.setExtractedCustomerName(cleanedSpokenName);

        List<Customer> matchedCustomers = findMatchingCustomers(shopCustomers, cleanedSpokenName);

        if (matchedCustomers.isEmpty()) {
            response.setStatus(VoiceStatus.CUSTOMER_NOT_FOUND);
            response.setMessage(String.format("Customer '%s' was not found in your customers list. You can add them as a new customer.", cleanedSpokenName));
            response.setRequiresConfirmation(false);
            return response;
        }

        if (matchedCustomers.size() > 1) {
            response.setStatus(VoiceStatus.AMBIGUOUS_CUSTOMER);
            response.setRequiresDisambiguation(true);
            response.setRequiresConfirmation(true);
            response.setCandidateCustomers(mapToCandidates(userId, matchedCustomers));
            response.setMessage(String.format("Multiple customers match '%s'. Please select the intended customer.", cleanedSpokenName));
            if (extracted.amount() == null || extracted.amount().compareTo(BigDecimal.ZERO) <= 0) {
                response.setMissingAmount(true);
            }
            if (resolvedIntent == VoiceIntent.AMBIGUOUS_INTENT) {
                response.setRequiresIntentClarification(true);
            }
            return response;
        }

        // Exactly one customer matched
        Customer singleCustomer = matchedCustomers.get(0);
        VoiceCustomerCandidateDto resolved = mapSingleCandidate(userId, singleCustomer);
        response.setResolvedCustomer(resolved);

        // Read-only VIEW_CUSTOMER command (Requirement 6: Must not create transactions)
        if (resolvedIntent == VoiceIntent.VIEW_CUSTOMER) {
            response.setStatus(VoiceStatus.SUCCESS);
            response.setRequiresConfirmation(false); // Navigation / read-only action, no transaction creation
            response.setMessage(String.format("Customer identified: %s (Current Balance: ₹%s). Open ledger?",
                    singleCustomer.getName(), resolved.getCurrentBalance()));
            return response;
        }

        // Ambiguous Intent: Customer and amount identified, but user must choose Credit or Payment
        if (resolvedIntent == VoiceIntent.AMBIGUOUS_INTENT) {
            boolean hasValidAmount = extracted.amount() != null && extracted.amount().compareTo(BigDecimal.ZERO) > 0;
            response.setStatus(VoiceStatus.AMBIGUOUS_INTENT);
            response.setRequiresIntentClarification(true);
            response.setRequiresConfirmation(true);
            if (!hasValidAmount) {
                response.setMissingAmount(true);
                response.setMessage(String.format("Customer %s identified, but transaction type (Credit/Payment) and amount need clarification.", singleCustomer.getName()));
            } else {
                response.setMessage(String.format("Transaction of ₹%s identified for %s. Is this Credit Given (Udhaar) or Payment Received (Jama)?", extracted.amount(), singleCustomer.getName()));
            }
            return response;
        }

        // Definite RECORD_CREDIT or RECORD_PAYMENT
        boolean hasValidAmount = extracted.amount() != null && extracted.amount().compareTo(BigDecimal.ZERO) > 0;
        if (!hasValidAmount) {
            response.setStatus(VoiceStatus.MISSING_AMOUNT);
            response.setMissingAmount(true);
            response.setRequiresConfirmation(true);
            response.setMessage(String.format("Customer %s identified, but transaction amount is missing. Please enter the amount.", singleCustomer.getName()));
        } else {
            response.setStatus(VoiceStatus.SUCCESS);
            response.setRequiresConfirmation(true);
            String txLabel = resolvedIntent == VoiceIntent.RECORD_CREDIT ? "Credit given (Udhaar)" : "Payment received (Jama)";
            response.setMessage(String.format("Review and confirm %s of ₹%s for %s", txLabel, extracted.amount(), singleCustomer.getName()));
        }

        return response;
    }

    private boolean isTranscriptAmbiguous(String transcript) {
        if (!StringUtils.hasText(transcript)) {
            return false;
        }
        String lower = transcript.toLowerCase();
        boolean hasCreditKeywords = lower.contains("उधार") || lower.contains("udhaar") || lower.contains("udhar") ||
                lower.contains("credit") || lower.contains("खाता") || lower.contains("khata") || lower.contains("माल") || lower.contains("maal");
        boolean hasPaymentKeywords = lower.contains("जमा") || lower.contains("jama") || lower.contains("payment") ||
                lower.contains("paid") || lower.contains("वसूल") || lower.contains("vasool") || lower.contains("चुकता") || lower.contains("chukta") ||
                lower.contains("मिले") || lower.contains("mile") || lower.contains("मिला") || lower.contains("mila") || lower.contains("प्राप्त") || lower.contains("received");

        if (hasCreditKeywords && !hasPaymentKeywords) return false;
        if (hasPaymentKeywords && !hasCreditKeywords) return false;

        return true;
    }

    private VoiceIntent inferIntentFromKeywords(String transcript) {
        if (!StringUtils.hasText(transcript)) {
            return VoiceIntent.AMBIGUOUS_INTENT;
        }
        String lower = transcript.toLowerCase();
        boolean hasCredit = lower.contains("उधार") || lower.contains("udhaar") || lower.contains("udhar") || lower.contains("credit");
        boolean hasPayment = lower.contains("जमा") || lower.contains("jama") || lower.contains("payment") || lower.contains("paid") ||
                lower.contains("मिले") || lower.contains("mile") || lower.contains("मिला") || lower.contains("mila") || lower.contains("received");

        if (hasCredit && !hasPayment) return VoiceIntent.RECORD_CREDIT;
        if (hasPayment && !hasCredit) return VoiceIntent.RECORD_PAYMENT;
        return VoiceIntent.AMBIGUOUS_INTENT;
    }

    private String findCustomerInTranscript(List<Customer> shopCustomers, String transcript) {
        if (!StringUtils.hasText(transcript) || shopCustomers == null) {
            return null;
        }
        String normTranscript = normalizeForMatching(transcript);
        for (Customer c : shopCustomers) {
            String normName = normalizeForMatching(c.getName());
            if (StringUtils.hasText(normName) && normTranscript.contains(normName)) {
                return c.getName();
            }
            String[] parts = normName.split("\\s+");
            if (parts.length > 0 && StringUtils.hasText(parts[0]) && parts[0].length() >= 3 && normTranscript.contains(parts[0])) {
                return parts[0];
            }
        }
        return null;
    }

    /**
     * Resolves matching customers using exact, prefix, or token matching.
     */
    private List<Customer> findMatchingCustomers(List<Customer> customers, String spokenName) {
        String normalizedQuery = normalizeForMatching(spokenName);
        if (normalizedQuery.isBlank()) {
            return Collections.emptyList();
        }

        // 1. Exact match (case-insensitive)
        List<Customer> exactMatches = customers.stream()
                .filter(c -> normalizeForMatching(c.getName()).equals(normalizedQuery))
                .collect(Collectors.toList());
        if (!exactMatches.isEmpty()) {
            return exactMatches;
        }

        // 2. Starts with query (e.g. 'Ramesh' matching 'Ramesh Kumar')
        List<Customer> startsWithMatches = customers.stream()
                .filter(c -> {
                    String normName = normalizeForMatching(c.getName());
                    return normName.startsWith(normalizedQuery + " ") || normName.equals(normalizedQuery);
                })
                .collect(Collectors.toList());
        if (!startsWithMatches.isEmpty()) {
            return startsWithMatches;
        }

        // 3. Word token boundary matching (every word in spokenName appears as a word or prefix in customer name)
        String[] queryTokens = normalizedQuery.split("\\s+");
        List<Customer> tokenMatches = customers.stream()
                .filter(c -> {
                    String normName = normalizeForMatching(c.getName());
                    String[] nameTokens = normName.split("\\s+");
                    return Arrays.stream(queryTokens).allMatch(qTok ->
                            Arrays.stream(nameTokens).anyMatch(nTok -> nTok.startsWith(qTok) || nTok.equals(qTok))
                    );
                })
                .collect(Collectors.toList());
        if (!tokenMatches.isEmpty()) {
            return tokenMatches;
        }

        // 4. Fallback substring match
        return customers.stream()
                .filter(c -> normalizeForMatching(c.getName()).contains(normalizedQuery))
                .collect(Collectors.toList());
    }

    private List<VoiceCustomerCandidateDto> mapToCandidates(Long userId, List<Customer> customers) {
        return customers.stream()
                .map(c -> mapSingleCandidate(userId, c))
                .collect(Collectors.toList());
    }

    private VoiceCustomerCandidateDto mapSingleCandidate(Long userId, Customer customer) {
        BigDecimal balance = BigDecimal.ZERO;
        try {
            SingleCustomerBalanceProjection proj = ledgerEntryRepository.findBalanceByUserIdAndCustomerId(userId, customer.getId());
            if (proj != null) {
                BigDecimal credit = proj.getTotalCredit() != null ? proj.getTotalCredit() : BigDecimal.ZERO;
                BigDecimal payment = proj.getTotalPayment() != null ? proj.getTotalPayment() : BigDecimal.ZERO;
                balance = credit.subtract(payment);
            }
        } catch (Exception e) {
            log.warn("Could not calculate balance for customer {}: {}", customer.getId(), e.getMessage());
        }
        return new VoiceCustomerCandidateDto(customer.getId(), customer.getName(), customer.getPhoneNumber(), balance);
    }

    private String cleanHonorifics(String name) {
        if (!StringUtils.hasText(name)) {
            return "";
        }
        String[] words = name.trim().split("\\s+");
        List<String> kept = new ArrayList<>();
        for (String w : words) {
            String clean = PUNCTUATION.matcher(w.toLowerCase()).replaceAll("");
            if (!HONORIFICS.contains(clean) && !clean.isBlank()) {
                kept.add(w);
            }
        }
        return kept.isEmpty() ? name.trim() : String.join(" ", kept);
    }

    private String normalizeForMatching(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String cleaned = cleanHonorifics(text);
        if (DevanagariTransliterator.containsDevanagari(cleaned)) {
            cleaned = DevanagariTransliterator.toLatin(cleaned);
        }
        return NON_ALPHANUMERIC.matcher(cleaned.toLowerCase())
                .replaceAll(" ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private boolean isConversationalBiIntent(VoiceIntent intent) {
        if (intent == null) return false;
        return intent == VoiceIntent.TODAY_CREDIT_SUMMARY
                || intent == VoiceIntent.TODAY_PAYMENT_SUMMARY
                || intent == VoiceIntent.TODAY_EXPENSE_SUMMARY
                || intent == VoiceIntent.DAILY_BUSINESS_SUMMARY
                || intent == VoiceIntent.CUSTOMER_BALANCE
                || intent == VoiceIntent.TOP_OUTSTANDING_CUSTOMERS
                || intent == VoiceIntent.RECENT_TRANSACTIONS;
    }

    private VoiceIntent detectBiIntentFromKeywords(String transcript) {
        if (!StringUtils.hasText(transcript)) return null;
        String lower = transcript.toLowerCase().trim();

        // 1. TOP_OUTSTANDING_CUSTOMERS
        if ((lower.contains("सबसे ज्यादा") || lower.contains("sabse zyada") || lower.contains("sabse jyada")
                || lower.contains("top debtor") || lower.contains("highest udhaar") || lower.contains("who owes"))
                && (lower.contains("उधार") || lower.contains("udhaar") || lower.contains("udhar") || lower.contains("बाकी")
                || lower.contains("baki") || lower.contains("money") || lower.contains("debt"))) {
            return VoiceIntent.TOP_OUTSTANDING_CUSTOMERS;
        }

        // 2. RECENT_TRANSACTIONS
        if (lower.contains("हाल के") || lower.contains("recent transaction") || lower.contains("recent entries")
                || lower.contains("aakhri transaction") || lower.contains("last transaction") || lower.contains("लेन-देन दिखाओ")
                || lower.contains("aakhri 5") || lower.contains("last 5") || lower.contains("recent activity")) {
            return VoiceIntent.RECENT_TRANSACTIONS;
        }

        // 3. DAILY_BUSINESS_SUMMARY
        if ((lower.contains("पूरा हिसाब") || lower.contains("pura hisab") || lower.contains("business summary")
                || lower.contains("daily summary") || lower.contains("aaj ka report") || lower.contains("today report")
                || lower.contains("aaj ka hisab") || lower.contains("aaj ka hisaab"))
                && !lower.contains("उधार दिया") && !lower.contains("jama mila")) {
            return VoiceIntent.DAILY_BUSINESS_SUMMARY;
        }

        // 4. TODAY_CREDIT_SUMMARY
        if ((lower.contains("आज") || lower.contains("today") || lower.contains("aaj"))
                && (lower.contains("कितना उधार") || lower.contains("kitna udhaar") || lower.contains("kitna udhar")
                || lower.contains("credit given") || lower.contains("total udhaar") || lower.contains("total credit"))) {
            return VoiceIntent.TODAY_CREDIT_SUMMARY;
        }

        // 5. TODAY_PAYMENT_SUMMARY
        if ((lower.contains("आज") || lower.contains("today") || lower.contains("aaj"))
                && (lower.contains("कितने पैसे") || lower.contains("kitna paisa") || lower.contains("kitne paise")
                || lower.contains("kitna jama") || lower.contains("kitni jama") || lower.contains("payment received")
                || lower.contains("jama mila") || lower.contains("jama mile") || lower.contains("cash collection"))) {
            return VoiceIntent.TODAY_PAYMENT_SUMMARY;
        }

        // 6. TODAY_EXPENSE_SUMMARY
        if ((lower.contains("आज") || lower.contains("today") || lower.contains("aaj"))
                && (lower.contains("खर्चा") || lower.contains("kharcha") || lower.contains("expense") || lower.contains("expenses"))
                && (lower.contains("कितना") || lower.contains("kitna") || lower.contains("total") || lower.contains("how much")
                || lower.contains("batao") || lower.contains("dikhao"))) {
            return VoiceIntent.TODAY_EXPENSE_SUMMARY;
        }

        // 7. CUSTOMER_BALANCE
        if (lower.contains("कितना बाकी") || lower.contains("kitna baki") || lower.contains("kitna baaki")
                || lower.contains("balance kitna") || lower.contains("kitna balance") || lower.contains("what is balance")
                || lower.contains("how much balance") || lower.contains("remaining balance")) {
            return VoiceIntent.CUSTOMER_BALANCE;
        }

        return null;
    }

    private String stripMarkdownCodeBlocks(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }

    record ExtractedVoiceData(
            VoiceIntent intent,
            String customerName,
            BigDecimal amount,
            String categoryName,
            String description
    ) {}
}
