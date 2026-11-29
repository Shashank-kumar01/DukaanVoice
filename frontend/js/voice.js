/**
 * Multilingual Voice Assistant Component for DukaanVoice (Phase 2 & Phase 3)
 * Supports Hindi (hi-IN), Indian English (en-IN), and Hinglish commands.
 * Robust browser Web Speech API implementation:
 * - Continuous listening (recognition.continuous = true)
 * - Safe transcript segment accumulation across natural pauses and browser restarts
 * - Real-time interim and final transcript feedback
 * - Manual "Done Speaking, Process" and "Stop Listening" controls
 * - Enforces strict financial safety: never saves automatically, validates amounts,
 *   resolves customer ownership, and clarifies ambiguous intents.
 * - Authoritative Conversational BI answer card rendering with live speech synchronization
 *   and seamless dynamic language toggle without duplicate API calls or stale audio.
 */

import { voiceApi, ledgerApi, expenseApi } from './api.js';
import { formatCurrency } from './formatters.js';
import { getLanguage, setLanguage, t } from './i18n.js';
let isProcessingVoice = false;
let recognition = null;
let isListening = false;
let userRequestedStop = false;
let selectedLanguage = localStorage.getItem('dukaanvoice_voice_lang') || (getLanguage() === 'hi' ? 'hi-IN' : 'en-IN');
let voiceSuccessCallback = null;

// Multi-segment speech accumulation state
let masterTranscript = '';         // Persists final segments across browser onend restarts
let sessionFinalTranscript = '';    // Final segments of current recognition session
let silenceTimerId = null;          // Silence detection debounce
let consecutiveRestarts = 0;        // Guard against infinite restart loops on error
const MAX_CONSECUTIVE_RESTARTS = 6;
const SILENCE_AUTO_PROCESS_MS = 2500; // 2.5 seconds of silence after speech triggers processing

// Preserved state for seamless re-rendering when language toggles with an active result
let currentResult = null;
let currentOriginalTranscript = '';
let currentChosenEntryType = null;

const VOICE_I18N = {
  'hi-IN': {
    modalTitle: 'दुकान वॉयस असिस्टेंट',
    modalBadge: '🎙️ AI Voice',
    langLabel: 'भाषा / Language:',
    micHint: 'माइक दबाएं और बोलें',
    micListening: 'सुन रहा हूँ... अपनी बात पूरी बोलिए',
    micPauseHint: 'बोलने के बाद रुकें या "प्रोसेस करें" दबाएं',
    listeningProcessBtn: 'बोल लिया, प्रोसेस करें',
    listeningStopBtn: 'सुनना बंद करें',
    micPermissionDenied: 'माइक्रोफोन की अनुमति अस्वीकृत है। कृपया ब्राउज़र सेटिंग्स में अनुमति दें या नीचे लिखें।',
    micNoSpeech: 'कोई आवाज़ सुनाई नहीं दी। कृपया पुनः बोलें या नीचे लिखें।',
    micGenericError: 'माइक्रोफोन में समस्या आई: ',
    divider: 'या लिखकर निर्देश दें',
    placeholder: "उदा. 'रमेश को ₹250 उधार दिया' या 'दूध 120 खर्चा'...",
    processBtn: 'प्रोसेस करें',
    trySaying: '💡 बोलकर देखें:',
    unsupportedNote: '⚠️ आपके ब्राउज़र में वॉयस रिकग्निशन उपलब्ध नहीं है। आप नीचे लिखकर निर्देश प्रोसेस कर सकते हैं।',
    loadingMain: 'Gemini AI निर्देश समझ रहा है...',
    creditBadge: '↗️ उधार दिया (Credit Given)',
    paymentBadge: '↙️ जमा मिला (Payment Received)',
    expenseBadge: '🧾 दुकान का खर्चा (Expense)',
    clarifyBadge: '❓ प्रकार चुनें (Credit or Payment?)',
    clarifyTitle: 'क्या यह उधार (Credit) है या जमा (Payment)? कृपया चुनें:',
    confirmTag: '⚠️ पुष्टि आवश्यक',
    transcriptLabel: 'बोला गया निर्देश:',
    confirmNotice: '🔒 नीचे पुष्टि करें बटन दबाने पर ही यह एंट्री खाते में सेव होगी।',
    confirmSave: 'पुष्टि करें और सेव करें',
    cancel: 'रद्द करें',
    back: 'वापस जाएं',
    customerLabel: 'ग्राहक का नाम:',
    amountLabel: 'रकम (₹) *:',
    notesLabel: 'सामान / विवरण (Notes):',
    notesPlaceholder: 'उदा. 5 किलो आटा, तेल, या UPI',
    descLabel: 'खर्चा विवरण (Description) *:',
    amountMissingHint: '⚠️ रकम पहचानी नहीं जा सकी। कृपया सही रकम दर्ज करें।',
    customerMissingErr: 'ग्राहक का नाम नहीं पहचाना जा सका। कृपया ग्राहक चुनें या जोड़ें।',
    amountInvalidErr: 'कृपया ₹0 से अधिक सही रकम दर्ज करें।',
    saving: 'सेव हो रहा है...',
    ambiguousCustTitle: '⚠️ एक से अधिक ग्राहक मिले',
    custNotFoundTitle: '🔍 ग्राहक नहीं मिला',
    unsupportedTitle: '⚠️ निर्देश समझ नहीं आया',
    readOnlyBadge: '📖 खाता विवरण (Read-Only)',
    openLedger: 'पूरा खाता खोलें',
    addNewCustomer: '➕ नया ग्राहक जोड़ें',
    clarifyTypeErr: 'कृपया चुनें कि यह उधार (Credit) है या जमा (Payment)।',
    emptyAlert: 'कृपया पहले निर्देश बोलें या लिखें।',
    fabLabel: 'बोलकर एंट्री',
    fabTitle: 'वॉयस असिस्टेंट (Voice Assistant)',
    candidateSelect: 'चुनें ➡️',
    balanceLabel: 'बकाया:',
    noPhone: 'फोन नंबर नहीं है',
    configTitle: '⚙️ कॉन्फ़िगरेशन सूचना',
    configHelp: 'कृपया अपने बैकएंड पर्यावरण में GEMINI_API_KEY सेट करें।',
    biBadge: '📊 व्यावसायिक रिपोर्ट',
    replayAudio: 'दोबारा सुनें (🔊)',
    stopAudio: 'रोकें (⏹)',
    muteAudio: 'म्यूट (🔇)',
    unmuteAudio: 'आवाज़ चालू (🔊)',
    askAnother: 'अन्य प्रश्न पूछें',
    topDebtorsTitle: 'शीर्ष बकायेदार ग्राहक',
    recentTxTitle: 'हाल के लेन-देन',
    creditLabel: 'उधार',
    paymentLabel: 'जमा',
    viewLedgerLink: 'खाता देखें',
    ttsHindiUnavailable: 'ब्राउज़र में हिन्दी आवाज़ (TTS) उपलब्ध नहीं है। कृपया ऊपर लिखा उत्तर पढ़ें।',
    examples: [
      'आज का पूरा हिसाब बताओ',
      'आज कितना उधार दिया?',
      'आज कितने पैसे मिले?',
      'सुरेश का कितना बाकी है?',
      'सबसे ज्यादा उधारी किसकी है?',
      'आज का खर्चा कितना हुआ?',
      'हाल के लेन-देन दिखाओ',
      'रमेश को ढाई सौ रुपये का उधार दिया'
    ]
  },
  'en-IN': {
    modalTitle: 'Dukaan Voice Assistant',
    modalBadge: '🎙️ AI Voice',
    langLabel: 'Language / भाषा:',
    micHint: 'Click microphone and speak',
    micListening: 'Listening... Speak your full sentence',
    micPauseHint: 'Pause 2s when done or click "Done, Process"',
    listeningProcessBtn: 'Done Speaking, Process',
    listeningStopBtn: 'Stop Listening',
    micPermissionDenied: 'Microphone permission was denied. Please allow microphone in browser or type below.',
    micNoSpeech: 'No speech detected. Please speak again or type below.',
    micGenericError: 'Microphone error: ',
    divider: 'Or type command below',
    placeholder: "e.g. 'Gave 250 credit to Ramesh' or 'Spent 120 on milk'...",
    processBtn: 'Process',
    trySaying: '💡 Try saying:',
    unsupportedNote: '⚠️ Speech recognition is not available in this browser. You can type commands below.',
    loadingMain: 'Gemini AI is analyzing your command...',
    creditBadge: '↗️ Credit Given (Udhaar)',
    paymentBadge: '↙️ Payment Received (Jama)',
    expenseBadge: '🧾 Shop Expense',
    clarifyBadge: '❓ Select Type (Credit or Payment?)',
    clarifyTitle: 'Is this Credit Given (Udhaar) or Payment Received (Jama)?',
    confirmTag: '⚠️ Confirmation Required',
    transcriptLabel: 'Spoken Command:',
    confirmNotice: '🔒 Nothing is recorded until you explicitly click Confirm below.',
    confirmSave: 'Confirm & Save Entry',
    cancel: 'Cancel',
    back: 'Back',
    customerLabel: 'Customer Name:',
    amountLabel: 'Amount (₹) *:',
    notesLabel: 'Items / Reason (Notes):',
    notesPlaceholder: 'e.g. 5kg flour, cooking oil, or UPI',
    descLabel: 'Expense Description *:',
    amountMissingHint: '⚠️ Amount was not detected. Please enter a valid amount.',
    customerMissingErr: 'Customer could not be identified. Please select or add a customer.',
    amountInvalidErr: 'Please enter a valid amount strictly greater than ₹0.',
    saving: 'Saving record...',
    ambiguousCustTitle: '⚠️ Multiple Customers Match',
    custNotFoundTitle: '🔍 Customer Not Found',
    unsupportedTitle: '⚠️ Command Not Understood',
    readOnlyBadge: '📖 Customer Ledger (Read-Only)',
    openLedger: 'Open Full Ledger',
    addNewCustomer: '➕ Add New Customer',
    clarifyTypeErr: 'Please select whether this is Credit Given or Payment Received.',
    emptyAlert: 'Please speak or type a command first.',
    fabLabel: 'Voice Entry',
    fabTitle: 'Voice Assistant',
    candidateSelect: 'Select ➡️',
    balanceLabel: 'Balance:',
    noPhone: 'No phone',
    configTitle: '⚙️ Configuration Notice',
    configHelp: 'Please set GEMINI_API_KEY in your backend environment to enable AI voice features.',
    biBadge: '📊 Business Intelligence',
    replayAudio: 'Replay (🔊)',
    stopAudio: 'Stop (⏹)',
    muteAudio: 'Mute (🔇)',
    unmuteAudio: 'Unmute (🔊)',
    askAnother: 'Ask Another Question',
    topDebtorsTitle: 'Top Outstanding Customers',
    recentTxTitle: 'Recent Transactions',
    creditLabel: 'Credit',
    paymentLabel: 'Payment',
    viewLedgerLink: 'View Ledger',
    ttsHindiUnavailable: 'Hindi speech voice is not available in your browser. Please read the response text above.',
    examples: [
      "Tell me today's full business summary",
      "How much credit given today?",
      "How much payment received today?",
      "What is Suresh's balance?",
      "Who owes the most money?",
      "Today's shop expenses",
      "Show recent transactions",
      "Gave 250 credit to Ramesh"
    ]
  }
};

const BI_METRIC_TRANSLATIONS = {
  'Credit Given': { en: 'Credit Given', hi: 'दिया गया उधार' },
  'दिया गया उधार': { en: 'Credit Given', hi: 'दिया गया उधार' },
  'कुल दिया उधार': { en: 'Total Credit Given', hi: 'कुल दिया गया उधार' },
  'Total Credit Given': { en: 'Total Credit Given', hi: 'कुल दिया गया उधार' },
  'Payments Received': { en: 'Payments Received', hi: 'जमा मिली रकम' },
  'जमा मिली रकम': { en: 'Payments Received', hi: 'जमा मिली रकम' },
  'कुल जमा मिला': { en: 'Total Payments Received', hi: 'कुल जमा मिला' },
  'Total Payments Received': { en: 'Total Payments Received', hi: 'कुल जमा मिला' },
  'Shop Expenses': { en: 'Shop Expenses', hi: 'दुकान का खर्चा' },
  'दुकान का खर्चा': { en: 'Shop Expenses', hi: 'दुकान का खर्चा' },
  'Net Cash Movement': { en: 'Net Cash Movement', hi: 'शुद्ध नकद (Net Cash)' },
  'शुद्ध नकद (Net)': { en: 'Net Cash Movement', hi: 'शुद्ध नकद (Net Cash)' },
  'शुद्ध नकद': { en: 'Net Cash Movement', hi: 'शुद्ध नकद (Net Cash)' },
  'Active Customers': { en: 'Active Customers', hi: 'सक्रिय ग्राहक' },
  'सक्रिय ग्राहक': { en: 'Active Customers', hi: 'सक्रिय ग्राहक' },
  'Outstanding Balance': { en: 'Outstanding Balance', hi: 'कुल बकाया राशि' },
  'कुल बकाया': { en: 'Outstanding Balance', hi: 'कुल बकाया राशि' },
  'Transaction Count': { en: 'Transactions Count', hi: 'कुल लेन-देन' },
  'Transactions Count': { en: 'Transactions Count', hi: 'कुल लेन-देन' },
  'Total Transactions': { en: 'Total Transactions', hi: 'कुल लेन-देन' },
  'लेन-देन संख्या': { en: 'Transactions Count', hi: 'कुल लेन-देन' },
  'Customers Count': { en: 'Customers Count', hi: 'ग्राहकों की संख्या' },
  'ग्राहकों की संख्या': { en: 'Customers Count', hi: 'ग्राहकों की संख्या' },
  'Expense Count': { en: 'Expense Entries Count', hi: 'खर्चों की संख्या' },
  'खर्चों की संख्या': { en: 'Expense Entries Count', hi: 'खर्चों की संख्या' },
  'Total Retrieved': { en: 'Retrieved Entries', hi: 'कुल प्राप्त प्रविष्टियां' },
  'Total Market Dues': { en: 'Total Market Dues', hi: 'कुल मार्केट उधार' },
  'Customers with Dues': { en: 'Customers with Dues', hi: 'बकायेदार ग्राहक' },
};

const translateMetricKey = (key, isHindi) => {
  const entry = BI_METRIC_TRANSLATIONS[key];
  if (entry) {
    return isHindi ? entry.hi : entry.en;
  }
  return key;
};

const getLocalizedSpokenText = (summary, isHindi) => {
  const amt = summary.formattedPrimaryAmount || (summary.primaryAmount ? `₹${summary.primaryAmount}` : '₹0.00');
  const custName = summary.customerName || (isHindi ? 'ग्राहक' : 'Customer');

  switch (summary.intentType) {
    case 'TODAY_CREDIT_SUMMARY': {
      const isZero = !summary.primaryAmount || Number(summary.primaryAmount) === 0;
      if (isZero) {
        return isHindi
          ? 'आज आपने किसी भी ग्राहक को कोई नया उधार नहीं दिया है।'
          : "You haven't given any credit today.";
      }
      return isHindi
        ? `आज आपने कुल ${amt} का उधार दिया है।`
        : `Today you have given ${amt} in credit.`;
    }
    case 'TODAY_PAYMENT_SUMMARY': {
      const isZero = !summary.primaryAmount || Number(summary.primaryAmount) === 0;
      if (isZero) {
        return isHindi
          ? 'आज कोई जमा राशि या पेमेंट प्राप्त नहीं हुई है।'
          : 'No payments received today.';
      }
      return isHindi
        ? `आज आपको कुल ${amt} की जमा राशि मिली है।`
        : `Today you have received ${amt} in payments.`;
    }
    case 'TODAY_EXPENSE_SUMMARY': {
      const isZero = !summary.primaryAmount || Number(summary.primaryAmount) === 0;
      if (isZero) {
        return isHindi
          ? 'आज दुकान का कोई खर्चा दर्ज नहीं किया गया है।'
          : 'No shop expenses recorded today.';
      }
      return isHindi
        ? `आज का कुल दुकान खर्च ${amt} हुआ है।`
        : `Today's total shop expenses are ${amt}.`;
    }
    case 'DAILY_BUSINESS_SUMMARY': {
      return isHindi
        ? `आज का पूरा हिसाब: शुद्ध कैश संचलन ${amt} है।`
        : `Today's business summary: Net cash movement is ${amt}.`;
    }
    case 'CUSTOMER_BALANCE': {
      const bal = Number(summary.primaryAmount || 0);
      if (bal > 0) {
        return isHindi
          ? `${custName} का कुल बकाया ${amt} है।`
          : `${custName} has an outstanding balance of ${amt}.`;
      } else if (bal === 0) {
        return isHindi
          ? `${custName} का हिसाब पूरी तरह बराबर है।`
          : `${custName}'s account is fully settled with zero balance.`;
      } else {
        return isHindi
          ? `${custName} का ${amt} एडवांस जमा है।`
          : `${custName} has an advance deposit of ${amt}.`;
      }
    }
    case 'TOP_OUTSTANDING_CUSTOMERS': {
      return isHindi
        ? `शीर्ष बकायेदार ग्राहक स्क्रीन पर दिखाए गए हैं। कुल मार्केट उधार ${amt} है।`
        : `Showing top customers with highest outstanding dues. Total receivable is ${amt}.`;
    }
    case 'RECENT_TRANSACTIONS': {
      return isHindi
        ? 'आपके हाल के लेन-देन स्क्रीन पर दिखाए गए हैं।'
        : 'Showing your latest recorded transactions on screen.';
    }
    default:
      return summary.spokenText || summary.displayText || '';
  }
};

const getStrings = () => VOICE_I18N[selectedLanguage] || VOICE_I18N['hi-IN'];

const escapeHtml = (str) => {
  if (str === null || str === undefined) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;');
};

/**
 * Browser Web Speech API SpeechSynthesis audio engine.
 * Supports Hindi (hi-IN) and Indian English (en-IN).
 * Handles voice loading asynchronously via onvoiceschanged.
 * Enforces strict fallback: NEVER falls back to English when Hindi voice is missing.
 * Includes replay, stop, and mute controls with localStorage persistence.
 */
class VoiceAudioSynthesizer {
  constructor() {
    this.synth = typeof window !== 'undefined' ? window.speechSynthesis : null;
    this.isMuted = localStorage.getItem('dukaanvoice_tts_muted') === 'true';
    this.voices = [];
    this.hasHindiVoice = false;
    this.currentUtterance = null;
    this.initVoices();
  }

  initVoices() {
    if (!this.synth) return;
    const update = () => {
      this.voices = this.synth.getVoices() || [];
      this.hasHindiVoice = this.voices.some((v) => {
        const l = (v.lang || '').replace('_', '-').toLowerCase();
        const n = (v.name || '').toLowerCase();
        return l.startsWith('hi') || l.includes('-hi') || n.includes('hindi');
      });
    };

    update();
    if (typeof this.synth.onvoiceschanged !== 'undefined') {
      this.synth.onvoiceschanged = update;
    }
  }

  speak(text, lang = 'hi-IN') {
    if (!this.synth || !text) return false;
    this.stop();
    if (this.isMuted) return false;

    try {
      const isHindi = lang.startsWith('hi');
      const allVoices = this.voices.length > 0 ? this.voices : (this.synth.getVoices() || []);

      let matchedVoice = null;
      if (isHindi) {
        matchedVoice = allVoices.find((v) => {
          const l = (v.lang || '').replace('_', '-').toLowerCase();
          const n = (v.name || '').toLowerCase();
          return l.startsWith('hi') || l.includes('-hi') || n.includes('hindi');
        });

        // STRICT REQUIREMENT: If no Hindi voice exists, NEVER speak with English voice!
        if (!matchedVoice) {
          console.warn('Hindi voice (hi-IN) is not installed in browser TTS engine. Audio fallback skipped.');
          return false;
        }
      } else {
        matchedVoice = allVoices.find((v) => {
          const l = (v.lang || '').replace('_', '-').toLowerCase();
          const n = (v.name || '').toLowerCase();
          return l === 'en-in' || n.includes('india') || n.includes('indian');
        });
        if (!matchedVoice) {
          matchedVoice = allVoices.find((v) => (v.lang || '').toLowerCase().startsWith('en'));
        }
        if (!matchedVoice && allVoices.length > 0) {
          matchedVoice = allVoices[0];
        }
      }

      const utterance = new SpeechSynthesisUtterance(text);
      utterance.rate = 0.95;
      utterance.pitch = 1.0;

      if (matchedVoice) {
        utterance.voice = matchedVoice;
        utterance.lang = matchedVoice.lang || (isHindi ? 'hi-IN' : 'en-IN');
      } else {
        utterance.lang = isHindi ? 'hi-IN' : 'en-IN';
      }

      this.currentUtterance = utterance;
      this.synth.speak(utterance);
      return true;
    } catch (e) {
      console.warn('SpeechSynthesis playback failed:', e);
      return false;
    }
  }

  stop() {
    if (this.synth) {
      try {
        this.synth.cancel();
      } catch (e) {
        // ignore
      }
    }
    this.currentUtterance = null;
  }

  toggleMute() {
    this.isMuted = !this.isMuted;
    localStorage.setItem('dukaanvoice_tts_muted', this.isMuted ? 'true' : 'false');
    if (this.isMuted) {
      this.stop();
    }
    return this.isMuted;
  }
}

const voiceSynthesizer = new VoiceAudioSynthesizer();

/**
 * Combines all accumulated segments without duplicates or missing words.
 */
export const buildFullTranscript = (interim = '') => {
  const parts = [];
  if (masterTranscript && masterTranscript.trim()) {
    parts.push(masterTranscript.trim());
  }
  if (sessionFinalTranscript && sessionFinalTranscript.trim()) {
    parts.push(sessionFinalTranscript.trim());
  }
  if (interim && interim.trim()) {
    parts.push(interim.trim());
  }
  return parts.join(' ').replace(/\s+/g, ' ').trim();
};

export const initVoiceAssistant = (onSuccess) => {
  if (typeof onSuccess === 'function') {
    voiceSuccessCallback = onSuccess;
  }

  if (!document.getElementById('voice-modal-overlay')) {
    const modal = document.createElement('div');
    modal.id = 'voice-modal-overlay';
    modal.className = 'modal-overlay';
    modal.setAttribute('role', 'dialog');
    modal.setAttribute('aria-modal', 'true');
    modal.setAttribute('aria-labelledby', 'voice-modal-title');
    modal.innerHTML = `
      <div class="modal-card voice-modal-card">
        <div class="modal-header">
          <div class="voice-modal-title-wrap">
            <span class="voice-modal-badge" id="voice-badge-text">🎙️ AI Voice</span>
            <h2 class="modal-title" id="voice-modal-title">Dukaan Voice Assistant</h2>
          </div>
          <button type="button" class="modal-close-btn" id="btn-close-voice-modal" aria-label="Close Voice Assistant" title="Close">&times;</button>
        </div>

        <div id="voice-alert-banner" class="alert-banner" style="display: none; margin: 0.75rem 1.25rem 0;"></div>

        <div class="voice-modal-body" id="voice-modal-body">
          <!-- Persistent Language Selector: Visible across ALL states (Input, Loading, Confirmation, Error) -->
          <div class="voice-lang-selector" id="voice-lang-selector">
            <span class="voice-lang-label" id="voice-lang-label">Language / भाषा:</span>
            <div class="lang-pill-group">
              <button type="button" class="lang-pill ${selectedLanguage === 'hi-IN' ? 'active' : ''}" data-lang="hi-IN" id="pill-hi">हिन्दी (Hindi)</button>
              <button type="button" class="lang-pill ${selectedLanguage === 'en-IN' ? 'active' : ''}" data-lang="en-IN" id="pill-en">English</button>
            </div>
          </div>

          <!-- Main Listening & Input View -->
          <div id="voice-input-view">
            <!-- Speech Mic Hero Section -->
            <div class="voice-mic-hero">
              <button type="button" class="voice-mic-btn" id="btn-toggle-mic" title="Click to speak" aria-label="Start voice command" aria-pressed="false">
                <span class="mic-icon">🎙️</span>
                <span class="mic-pulse-ring"></span>
              </button>
              <div class="voice-mic-status" id="voice-mic-status"></div>

              <div class="voice-live-transcript" id="voice-live-transcript" aria-live="polite" style="display: none;">
                <span class="transcript-quote">“</span><span id="voice-transcript-text"></span><span class="transcript-quote">”</span>
              </div>

              <!-- Dedicated Manual Controls during active speech recognition -->
              <div class="voice-listening-actions" id="voice-listening-actions" style="display: none;">
                <button type="button" class="btn-listening-process" id="btn-listening-process">
                  <span>✓</span> <span id="btn-listening-process-label">बोल लिया, प्रोसेस करें</span>
                </button>
                <button type="button" class="btn-listening-stop" id="btn-listening-stop">
                  <span>⏹</span> <span id="btn-listening-stop-label">सुनना बंद करें</span>
                </button>
              </div>
            </div>

            <!-- Speech API Fallback / Text Input Option -->
            <div class="voice-divider">
              <span id="voice-divider-text"></span>
            </div>

            <div class="voice-text-fallback">
              <div class="input-with-action">
                <input
                  type="text"
                  id="voice-text-input"
                  class="form-input"
                  placeholder=""
                  aria-label="Type business command"
                />
                <button type="button" class="btn btn-primary btn-process-voice" id="btn-process-text">
                  <span>➡️</span> <span id="btn-process-text-label"></span>
                </button>
              </div>
              <div id="voice-unsupported-note" class="unsupported-note" style="display: none;"></div>
            </div>

            <!-- Fast Example Suggestions -->
            <div class="voice-suggestions">
              <span class="suggestions-label" id="voice-sugg-label"></span>
              <div class="suggestion-chips" id="voice-suggestion-chips"></div>
            </div>
          </div>

          <!-- Processing / Loading State -->
          <div id="voice-loading-view" style="display: none;" class="voice-loading-box">
            <div class="voice-spinner"></div>
            <div class="loading-main-text" id="voice-loading-main-text"></div>
            <div class="loading-sub-text" id="voice-loading-transcript"></div>
          </div>

          <!-- Dynamic Result / Confirmation View -->
          <div id="voice-result-view" style="display: none;"></div>
        </div>
      </div>
    `;
    document.body.appendChild(modal);

    if (!document.getElementById('voice-fab-btn')) {
      const fab = document.createElement('button');
      fab.id = 'voice-fab-btn';
      fab.className = 'voice-fab-btn';
      fab.setAttribute('aria-label', 'Open Voice Assistant');
      fab.innerHTML = `
        <span class="fab-icon">🎙️</span>
        <span class="fab-label desktop-only" id="voice-fab-label"></span>
      `;
      fab.addEventListener('click', openVoiceModal);
      document.body.appendChild(fab);
    }

    setupVoiceEvents();
    applyLanguageUI();
  }
};

/**
 * Updates all visible labels and controls based on current selectedLanguage.
 * Re-renders confirmation card or BI result card immediately if active.
 */
const applyLanguageUI = () => {
  const strings = getStrings();

  const title = document.getElementById('voice-modal-title');
  if (title) title.textContent = strings.modalTitle;

  const badge = document.getElementById('voice-badge-text');
  if (badge) badge.textContent = strings.modalBadge;

  const langLabel = document.getElementById('voice-lang-label');
  if (langLabel) langLabel.textContent = strings.langLabel;

  const micStatus = document.getElementById('voice-mic-status');
  if (micStatus && !isListening) micStatus.textContent = strings.micHint;

  const divider = document.getElementById('voice-divider-text');
  if (divider) divider.textContent = strings.divider;

  const input = document.getElementById('voice-text-input');
  if (input) input.placeholder = strings.placeholder;

  const procBtn = document.getElementById('btn-process-text-label');
  if (procBtn) procBtn.textContent = strings.processBtn;

  const suggLabel = document.getElementById('voice-sugg-label');
  if (suggLabel) suggLabel.textContent = strings.trySaying;

  const unsupp = document.getElementById('voice-unsupported-note');
  if (unsupp) unsupp.textContent = strings.unsupportedNote;

  const loadMain = document.getElementById('voice-loading-main-text');
  if (loadMain) loadMain.textContent = strings.loadingMain;

  const fabLabel = document.getElementById('voice-fab-label');
  if (fabLabel) fabLabel.textContent = strings.fabLabel;

  const fabBtn = document.getElementById('voice-fab-btn');
  if (fabBtn) fabBtn.title = strings.fabTitle;

  const listenProcBtn = document.getElementById('btn-listening-process-label');
  if (listenProcBtn) listenProcBtn.textContent = strings.listeningProcessBtn;

  const listenStopBtn = document.getElementById('btn-listening-stop-label');
  if (listenStopBtn) listenStopBtn.textContent = strings.listeningStopBtn;

  // Render suggestion chips
  const chipsContainer = document.getElementById('voice-suggestion-chips');
  if (chipsContainer) {
    chipsContainer.innerHTML = (strings.examples || [])
      .map((ex) => `<button type="button" class="sugg-chip" data-cmd="${ex}">"${ex}"</button>`)
      .join('');

    chipsContainer.querySelectorAll('.sugg-chip').forEach((chip) => {
      chip.addEventListener('click', () => {
        const cmd = chip.getAttribute('data-cmd');
        const textInput = document.getElementById('voice-text-input');
        if (textInput) {
          textInput.value = cmd;
          handleProcessTranscript(cmd);
        }
      });
    });
  }

  // Update pills active state
  document.getElementById('pill-hi')?.classList.toggle('active', selectedLanguage === 'hi-IN');
  document.getElementById('pill-en')?.classList.toggle('active', selectedLanguage === 'en-IN');

  // If a result view is currently showing, re-render it dynamically in the new language!
  const resultView = document.getElementById('voice-result-view');
  if (resultView && resultView.style.display !== 'none' && currentResult) {
    const enteredAmt = document.getElementById('confirm-amount-input')?.value;
    const enteredNotes = document.getElementById('confirm-notes-input')?.value;
    const enteredDesc = document.getElementById('confirm-desc-input')?.value;

    if (enteredAmt !== undefined && enteredAmt !== '') {
      currentResult.amount = parseFloat(enteredAmt);
    }
    if (enteredNotes !== undefined && enteredNotes !== '') {
      currentResult.description = enteredNotes;
    } else if (enteredDesc !== undefined && enteredDesc !== '') {
      currentResult.description = enteredDesc;
    }

    renderInterpretationResult(currentResult, currentOriginalTranscript);
  }
};

/**
 * Switches the voice assistant language immediately across UI, speech recognition, and session.
 */
export const switchVoiceLanguage = (newLang) => {
  if (newLang !== 'hi-IN' && newLang !== 'en-IN') return;
  selectedLanguage = newLang;
  localStorage.setItem('dukaanvoice_voice_lang', newLang);

  // Stop active audio playback immediately
  voiceSynthesizer.stop();

  // Synchronize dashboard language
  const shortLang = newLang.startsWith('hi') ? 'hi' : 'en';
  if (getLanguage() !== shortLang) {
    setLanguage(shortLang);
  }

  // If currently listening, update recognition language
  if (recognition) {
    recognition.lang = selectedLanguage;
  }

  applyLanguageUI();
};

const setupVoiceEvents = () => {
  const modal = document.getElementById('voice-modal-overlay');
  document.getElementById('btn-close-voice-modal')?.addEventListener('click', closeVoiceModal);
  modal?.addEventListener('click', (e) => {
    if (e.target === modal) closeVoiceModal();
  });

  // Support closing modal with Escape key
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      const vModal = document.getElementById('voice-modal-overlay');
      if (vModal && vModal.classList.contains('active')) {
        closeVoiceModal();
      }
    }
  });

  // Language toggle pills inside modal
  document.getElementById('pill-hi')?.addEventListener('click', () => switchVoiceLanguage('hi-IN'));
  document.getElementById('pill-en')?.addEventListener('click', () => switchVoiceLanguage('en-IN'));

  // Listen for language changes from navbar or other components
  window.addEventListener('languageChanged', (e) => {
    const desiredVoiceLang = (e.detail || getLanguage()) === 'hi' ? 'hi-IN' : 'en-IN';
    if (selectedLanguage !== desiredVoiceLang) {
      selectedLanguage = desiredVoiceLang;
      localStorage.setItem('dukaanvoice_voice_lang', desiredVoiceLang);
      voiceSynthesizer.stop();
      if (recognition) recognition.lang = desiredVoiceLang;
      applyLanguageUI();
    }
  });

  // Process text button
  document.getElementById('btn-process-text')?.addEventListener('click', () => {
    const input = document.getElementById('voice-text-input');
    const text = input ? input.value.trim() : '';
    if (text) {
      handleProcessTranscript(text);
    } else {
      showVoiceAlert(getStrings().emptyAlert, 'warning');
    }
  });

  // Text input enter key
  document.getElementById('voice-text-input')?.addEventListener('keypress', (e) => {
    if (e.key === 'Enter') {
      const text = e.target.value.trim();
      if (text) handleProcessTranscript(text);
    }
  });

  // Main Mic button toggle
  document.getElementById('btn-toggle-mic')?.addEventListener('click', () => {
    if (isListening) {
      // If user toggles off while speaking, process if text exists
      const full = buildFullTranscript();
      if (full && full.length >= 2) {
        stopListeningAndProcess();
      } else {
        stopListeningManual();
      }
    } else {
      startListening();
    }
  });

  // Manual listening action controls
  document.getElementById('btn-listening-process')?.addEventListener('click', stopListeningAndProcess);
  document.getElementById('btn-listening-stop')?.addEventListener('click', stopListeningManual);

  // Check browser speech recognition support
  const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRec) {
    const note = document.getElementById('voice-unsupported-note');
    if (note) note.style.display = 'block';
    const micStatus = document.getElementById('voice-mic-status');
    if (micStatus) micStatus.textContent = getStrings().unsupportedNote;
    const micBtn = document.getElementById('btn-toggle-mic');
    if (micBtn) micBtn.classList.add('disabled');
  }
};

const clearSilenceTimer = () => {
  if (silenceTimerId) {
    clearTimeout(silenceTimerId);
    silenceTimerId = null;
  }
};

const resetSilenceTimer = () => {
  clearSilenceTimer();
  silenceTimerId = setTimeout(() => {
    const full = buildFullTranscript();
    // Only auto-process if we have a sensible transcript (> 2 characters) and user is still listening
    if (isListening && !userRequestedStop && full && full.length >= 3) {
      console.log('Natural pause detected after speech, processing transcript:', full);
      stopListeningAndProcess();
    }
  }, SILENCE_AUTO_PROCESS_MS);
};

const updateTranscriptDisplay = (text = '') => {
  const liveBox = document.getElementById('voice-live-transcript');
  const transcriptText = document.getElementById('voice-transcript-text');
  const full = text || buildFullTranscript();

  if (transcriptText) transcriptText.textContent = full;
  if (liveBox) {
    liveBox.style.display = full ? 'block' : 'none';
  }
};

/**
 * Starts continuous listening session with multi-segment accumulation.
 */
const startListening = () => {
  voiceSynthesizer.stop();
  const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRec) {
    showVoiceAlert(getStrings().unsupportedNote, 'info');
    document.getElementById('voice-text-input')?.focus();
    return;
  }

  // Clear previous session state
  masterTranscript = '';
  sessionFinalTranscript = '';
  userRequestedStop = false;
  consecutiveRestarts = 0;
  clearSilenceTimer();

  createAndStartRecognition();
};

/**
 * Instantiates and starts the Web Speech API recognition engine.
 */
const createAndStartRecognition = () => {
  const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRec) return;

  if (recognition) {
    try {
      recognition.onstart = null;
      recognition.onresult = null;
      recognition.onerror = null;
      recognition.onend = null;
      recognition.abort();
    } catch (e) {
      // Ignore cleanup
    }
    recognition = null;
  }

  try {
    recognition = new SpeechRec();
    recognition.continuous = true;       // Prevents early cutoff on short breathing pauses
    recognition.interimResults = true;   // Real-time interim feedback
    recognition.maxAlternatives = 1;
    recognition.lang = selectedLanguage; // hi-IN or en-IN

    const micBtn = document.getElementById('btn-toggle-mic');
    const micStatus = document.getElementById('voice-mic-status');
    const liveBox = document.getElementById('voice-live-transcript');
    const listeningActions = document.getElementById('voice-listening-actions');

    recognition.onstart = () => {
      isListening = true;
      consecutiveRestarts = 0;
      if (micBtn) {
        micBtn.classList.add('listening');
        micBtn.setAttribute('aria-pressed', 'true');
        micBtn.setAttribute('aria-label', getStrings().listeningStopBtn || 'Stop listening');
      }
      if (micStatus) micStatus.textContent = getStrings().micListening;
      if (liveBox) liveBox.style.display = 'block';
      if (listeningActions) listeningActions.style.display = 'flex';
      hideVoiceAlert();
      updateTranscriptDisplay();
    };

    recognition.onresult = (event) => {
      sessionFinalTranscript = '';
      let interim = '';

      for (let i = 0; i < event.results.length; ++i) {
        const piece = event.results[i][0].transcript;
        if (event.results[i].isFinal) {
          sessionFinalTranscript += piece + ' ';
        } else {
          interim += piece;
        }
      }

      // Combine previous sessions final + current session final + current interim
      const fullDisplay = buildFullTranscript(interim);
      updateTranscriptDisplay(fullDisplay);

      // Mirror to input field in real time so shopkeeper sees complete sentence
      const textInput = document.getElementById('voice-text-input');
      if (textInput && fullDisplay) {
        textInput.value = fullDisplay;
      }

      // If speech is detected, reset silence auto-process timer
      if (fullDisplay.trim().length > 0) {
        resetSilenceTimer();
      }
    };

    recognition.onerror = (event) => {
      console.warn('Speech recognition event error:', event.error);
      if (event.error === 'not-allowed' || event.error === 'service-not-allowed') {
        userRequestedStop = true;
        stopListening(false);
        showVoiceAlert(getStrings().micPermissionDenied, 'error');
      } else if (event.error === 'no-speech') {
        // Normal pause; do not abruptly kill if user is still in listening mode
      } else if (event.error === 'network') {
        console.warn('Speech recognition network event.');
      }
    };

    recognition.onend = () => {
      // Commit session final into master transcript
      if (sessionFinalTranscript) {
        masterTranscript = (masterTranscript + ' ' + sessionFinalTranscript).replace(/\s+/g, ' ').trim();
        sessionFinalTranscript = '';
      }

      // If user did NOT manually stop or process, and modal is open, safely auto-restart
      const modal = document.getElementById('voice-modal-overlay');
      const isModalOpen = modal && modal.classList.contains('active');

      if (!userRequestedStop && isListening && isModalOpen) {
        consecutiveRestarts++;
        if (consecutiveRestarts <= MAX_CONSECUTIVE_RESTARTS) {
          setTimeout(() => {
            if (!userRequestedStop && isListening) {
              try {
                createAndStartRecognition();
              } catch (e) {
                console.warn('Failed to restart recognition:', e);
              }
            }
          }, 150);
          return;
        }
      }

      // Finalize listening state
      finalizeListeningUI();
    };

    recognition.start();
  } catch (err) {
    console.error('Failed to create/start speech recognition:', err);
    stopListening(false);
    showVoiceAlert('Microphone error: ' + err.message, 'error');
  }
};

/**
 * Explicit user action: "✓ Done Speaking, Process Command"
 */
const stopListeningAndProcess = () => {
  clearSilenceTimer();
  userRequestedStop = true;
  const full = buildFullTranscript();
  stopListening(false);

  if (full && full.trim()) {
    const textInput = document.getElementById('voice-text-input');
    if (textInput) textInput.value = full.trim();
    handleProcessTranscript(full.trim());
  } else {
    showVoiceAlert(getStrings().emptyAlert, 'warning');
  }
};

/**
 * Explicit user action: "⏹ Stop Listening" (pauses mic without sending, lets user review/edit)
 */
const stopListeningManual = () => {
  clearSilenceTimer();
  userRequestedStop = true;
  const full = buildFullTranscript();
  stopListening(false);

  const textInput = document.getElementById('voice-text-input');
  if (textInput && full) {
    textInput.value = full.trim();
    textInput.focus();
  }
};

const stopListening = (shouldAbort = true) => {
  clearSilenceTimer();
  isListening = false;
  finalizeListeningUI();

  if (recognition) {
    try {
      if (shouldAbort) {
        recognition.abort();
      } else {
        recognition.stop();
      }
    } catch (e) {
      // Ignore already stopped
    }
  }
};

const finalizeListeningUI = () => {
  isListening = false;
  const micBtn = document.getElementById('btn-toggle-mic');
  const micStatus = document.getElementById('voice-mic-status');
  const listeningActions = document.getElementById('voice-listening-actions');

  if (micBtn) {
    micBtn.classList.remove('listening');
    micBtn.setAttribute('aria-pressed', 'false');
    micBtn.setAttribute('aria-label', getStrings().micHint || 'Click to speak');
  }
  if (micStatus) micStatus.textContent = getStrings().micHint;
  if (listeningActions) listeningActions.style.display = 'none';
};

/**
 * Sends transcript to backend /api/voice/interpret and renders confirmation
 */
const handleProcessTranscript = async (transcript) => {
  if (!transcript || !transcript.trim()) return;

  const inputView = document.getElementById('voice-input-view');
  const loadingView = document.getElementById('voice-loading-view');
  const resultView = document.getElementById('voice-result-view');
  const loadText = document.getElementById('voice-loading-transcript');

  hideVoiceAlert();
  if (inputView) inputView.style.display = 'none';
  if (resultView) resultView.style.display = 'none';
  if (loadingView) loadingView.style.display = 'flex';
  if (loadText) loadText.textContent = `“${transcript}”`;

  try {
    const response = await voiceApi.interpret(transcript, selectedLanguage);
    if (loadingView) loadingView.style.display = 'none';
    currentResult = response;
    currentOriginalTranscript = transcript;
    currentChosenEntryType = null;
    renderInterpretationResult(response, transcript);
  } catch (err) {
    if (loadingView) loadingView.style.display = 'none';
    if (inputView) inputView.style.display = 'block';

    const isTimeout = err.name === 'AbortError' || err.message?.toLowerCase().includes('timeout') || err.message?.toLowerCase().includes('timed out');
    const isHindi = selectedLanguage && selectedLanguage.startsWith('hi');
    let message;
    if (isTimeout) {
      message = isHindi
        ? 'AI सेवा से संपर्क करने में समय अधिक लगा (Timeout)। कृपया दोबारा बोलें या लिखें।'
        : 'AI voice assistant request timed out. Please try speaking or typing again.';
    } else {
      message = err.data?.message || err.message || (isHindi ? 'कमांड समझने में समस्या आई। कृपया दोबारा प्रयास करें।' : 'Failed to interpret command. Please try again.');
    }
    showVoiceAlert(message, 'error');
  }
};

/**
 * Renders an authoritative Conversational Business Intelligence answer card.
 * Displays key metrics, tabular items, and spoken text quote.
 * Synchronizes audio playback strictly to current language.
 */
const renderConversationalAnswerCard = (res, originalTranscript) => {
  const resultView = document.getElementById('voice-result-view');
  if (!resultView) return;

  const strings = getStrings();
  const summary = res.conversationalSummary;
  if (!summary) return;

  const isHindi = selectedLanguage.startsWith('hi');

  // Determine localized title
  const cardTitle = isHindi && summary.titleHindi ? summary.titleHindi : summary.title;

  // Determine localized spoken text
  let spokenTextToUse = '';
  if (isHindi && summary.spokenText && /[\u0900-\u097F]/.test(summary.spokenText)) {
    spokenTextToUse = summary.spokenText;
  } else if (!isHindi && summary.spokenText && !/[\u0900-\u097F]/.test(summary.spokenText)) {
    spokenTextToUse = summary.spokenText;
  } else {
    spokenTextToUse = getLocalizedSpokenText(summary, isHindi);
  }

  // Speak aloud in shopkeeper's selected language
  const spokeSuccessfully = voiceSynthesizer.speak(spokenTextToUse, selectedLanguage);

  // Format Metrics Grid with translated metric labels
  let metricsHtml = '';
  if (summary.metrics && Object.keys(summary.metrics).length > 0) {
    const chipList = Object.entries(summary.metrics)
      .map(([rawLabel, val]) => {
        const localizedLabel = translateMetricKey(rawLabel, isHindi);
        return `
        <div class="bi-metric-chip">
          <span class="bi-metric-chip-label">${escapeHtml(localizedLabel)}</span>
          <span class="bi-metric-chip-val">${escapeHtml(String(val))}</span>
        </div>
      `;
      })
      .join('');
    metricsHtml = `<div class="bi-metrics-grid">${chipList}</div>`;
  }

  // Format List Items (Top Outstanding Customers or Recent Transactions)
  let itemsHtml = '';
  if (summary.items && summary.items.length > 0) {
    if (summary.intentType === 'TOP_OUTSTANDING_CUSTOMERS') {
      const rows = summary.items.map((item, idx) => `
        <div class="bi-item-row">
          <div class="bi-item-left">
            <span class="bi-item-rank">#${idx + 1}</span>
            <div>
              <div class="bi-item-name">${escapeHtml(item.customerName || '')}</div>
              <div class="bi-item-sub">ID: ${item.customerId || ''}</div>
            </div>
          </div>
          <div class="bi-item-right">
            <div class="bi-item-amount">${escapeHtml(item.formattedOutstandingBalance || '')}</div>
            <a href="customer-details.html?id=${item.customerId}" class="bi-item-sub" style="color: var(--primary); text-decoration: underline;">${strings.openLedger}</a>
          </div>
        </div>
      `).join('');
      itemsHtml = `
        <div class="bi-items-container">
          <div class="bi-items-title">${strings.topDebtorsTitle}</div>
          <div class="bi-items-list">${rows}</div>
        </div>
      `;
    } else if (summary.intentType === 'RECENT_TRANSACTIONS') {
      const rows = summary.items.map((item) => `
        <div class="bi-item-row">
          <div class="bi-item-left">
            <span class="bi-item-badge ${item.entryType === 'CREDIT_GIVEN' ? 'credit' : 'payment'}">
              ${item.entryType === 'CREDIT_GIVEN' ? strings.creditLabel : strings.paymentLabel}
            </span>
            <div>
              <div class="bi-item-name">${escapeHtml(item.customerName || '')}</div>
              <div class="bi-item-sub">${escapeHtml(item.transactionDate || '')} ${item.notes ? '• ' + escapeHtml(item.notes) : ''}</div>
            </div>
          </div>
          <div class="bi-item-right">
            <div class="bi-item-amount" style="color: ${item.entryType === 'CREDIT_GIVEN' ? '#b91c1c' : '#15803d'}">
              ${escapeHtml(item.formattedAmount || '')}
            </div>
            <a href="customer-details.html?id=${item.customerId}" class="bi-item-sub" style="color: var(--primary); text-decoration: underline;">${strings.viewLedgerLink}</a>
          </div>
        </div>
      `).join('');
      itemsHtml = `
        <div class="bi-items-container">
          <div class="bi-items-title">${strings.recentTxTitle}</div>
          <div class="bi-items-list">${rows}</div>
        </div>
      `;
    }
  }

  // Graceful fallback note if Hindi TTS voice is unavailable in the browser
  const ttsFallbackNotice = (!spokeSuccessfully && isHindi && !voiceSynthesizer.hasHindiVoice)
    ? `<div class="tts-notice warning-subtle" id="tts-fallback-notice" style="margin: 0.5rem 0 1rem; font-size: 0.85rem; color: #b45309; background: #fef3c7; border: 1px solid #fde68a; padding: 0.5rem 0.75rem; border-radius: 6px;">
        <span>ℹ️</span> <span>${strings.ttsHindiUnavailable}</span>
       </div>`
    : '';

  resultView.innerHTML = `
    <div class="voice-card bi-answer-card">
      <div class="bi-card-header">
        <div class="bi-title-group">
          <span class="bi-badge">📊 ${escapeHtml(cardTitle)}</span>
          ${summary.targetDate ? `<span class="bi-date">${escapeHtml(String(summary.targetDate))}</span>` : ''}
        </div>
        <div class="bi-audio-controls">
          <button type="button" class="btn-bi-icon btn-replay-audio" id="btn-bi-replay" aria-label="${strings.replayAudio}" title="${strings.replayAudio}">🔊</button>
          <button type="button" class="btn-bi-icon btn-stop-audio" id="btn-bi-stop" aria-label="${strings.stopAudio}" title="${strings.stopAudio}">⏹</button>
          <button type="button" class="btn-bi-icon btn-mute-toggle" id="btn-bi-mute" aria-label="${voiceSynthesizer.isMuted ? strings.unmuteAudio : strings.muteAudio}" title="${voiceSynthesizer.isMuted ? strings.unmuteAudio : strings.muteAudio}">
            ${voiceSynthesizer.isMuted ? '🔇' : '🔔'}
          </button>
        </div>
      </div>

      ${ttsFallbackNotice}

      ${summary.formattedPrimaryAmount ? `
        <div class="bi-hero-metric">
          <div class="bi-hero-value ${summary.primaryAmount && summary.primaryAmount < 0 ? 'negative' : ''}">
            ${escapeHtml(summary.formattedPrimaryAmount)}
          </div>
          <div class="bi-hero-label">${escapeHtml(cardTitle)}</div>
        </div>
      ` : ''}

      ${metricsHtml}
      ${itemsHtml}

      <div class="bi-spoken-box">
        <div class="bi-spoken-quote">“${escapeHtml(spokenTextToUse)}”</div>
      </div>

      <div class="result-actions bi-actions">
        <button type="button" class="btn btn-secondary" id="btn-bi-back">${strings.askAnother || strings.back}</button>
        ${summary.customerId ? `
          <a href="customer-details.html?id=${summary.customerId}" class="btn btn-primary" id="btn-bi-open-ledger">
            📂 ${strings.openLedger}
          </a>
        ` : ''}
      </div>
    </div>
  `;

  // Attach Audio Event Listeners
  document.getElementById('btn-bi-replay')?.addEventListener('click', () => {
    voiceSynthesizer.speak(spokenTextToUse, selectedLanguage);
  });

  document.getElementById('btn-bi-stop')?.addEventListener('click', () => {
    voiceSynthesizer.stop();
  });

  document.getElementById('btn-bi-mute')?.addEventListener('click', () => {
    const isMuted = voiceSynthesizer.toggleMute();
    const muteBtn = document.getElementById('btn-bi-mute');
    if (muteBtn) {
      muteBtn.textContent = isMuted ? '🔇' : '🔔';
      muteBtn.title = isMuted ? strings.unmuteAudio : strings.muteAudio;
    }
  });

  document.getElementById('btn-bi-back')?.addEventListener('click', () => {
    voiceSynthesizer.stop();
    backToInputView();
  });
};

/**
 * Renders the interpreted command result, handling confirmation, disambiguation, or read-only view.
 * Never silently turns missing customer or amount into null/zero. Rejects invalid interpretations.
 */
const renderInterpretationResult = (res, originalTranscript) => {
  const resultView = document.getElementById('voice-result-view');
  if (!resultView) return;

  currentResult = res;
  currentOriginalTranscript = originalTranscript;

  const strings = getStrings();
  resultView.style.display = 'block';

  // 0. Conversational Business Intelligence (Phase 3)
  if (res.isConversationalBi || res.conversationalSummary) {
    renderConversationalAnswerCard(res, originalTranscript);
    return;
  }

  // 1. Config error (Gemini API key missing or invalid)
  if (res.status === 'CONFIG_ERROR') {
    resultView.innerHTML = `
      <div class="voice-card error-card">
        <div class="result-header">
          <span class="result-badge error">${strings.configTitle}</span>
        </div>
        <p class="result-desc">${res.message}</p>
        <div class="config-help-box">
          <code>GEMINI_API_KEY=your_key_here</code>
          <p class="config-help-text">${strings.configHelp}</p>
        </div>
        <div class="result-actions">
          <button type="button" class="btn btn-secondary" id="btn-back-to-input">${strings.back}</button>
        </div>
      </div>
    `;
    document.getElementById('btn-back-to-input')?.addEventListener('click', backToInputView);
    return;
  }

  // 2. Ambiguous customer (multiple matches in shopkeeper records)
  if (res.status === 'AMBIGUOUS_CUSTOMER') {
    const candidatesHtml = (res.candidateCustomers || [])
      .map(
        (c) => `
        <div class="candidate-customer-card" data-cust-id="${c.id}" data-cust-name="${c.name}" data-cust-phone="${c.phoneNumber || ''}" data-cust-balance="${c.currentBalance || 0}">
          <div class="candidate-avatar">👤</div>
          <div class="candidate-info">
            <div class="candidate-name">${c.name}</div>
            <div class="candidate-sub">${c.phoneNumber || strings.noPhone}</div>
          </div>
          <div class="candidate-balance">
            <span class="balance-label">${strings.balanceLabel}</span>
            <span class="balance-val">${formatCurrency(c.currentBalance || 0)}</span>
          </div>
          <button type="button" class="btn btn-select-candidate">${strings.candidateSelect}</button>
        </div>
      `
      )
      .join('');

    resultView.innerHTML = `
      <div class="voice-card">
        <div class="result-header">
          <span class="result-badge warning">${strings.ambiguousCustTitle}</span>
          <span class="spoken-query">"${res.extractedCustomerName}"</span>
        </div>
        <p class="result-desc">${res.message}</p>
        <div class="candidates-list">
          ${candidatesHtml}
        </div>
        <div class="result-actions">
          <button type="button" class="btn btn-secondary" id="btn-back-to-input">${strings.cancel}</button>
        </div>
      </div>
    `;

    document.getElementById('btn-back-to-input')?.addEventListener('click', backToInputView);

    resultView.querySelectorAll('.candidate-customer-card').forEach((card) => {
      card.addEventListener('click', () => {
        const chosen = {
          id: Number(card.getAttribute('data-cust-id')),
          name: card.getAttribute('data-cust-name'),
          phoneNumber: card.getAttribute('data-cust-phone'),
          currentBalance: Number(card.getAttribute('data-cust-balance')),
        };
        res.resolvedCustomer = chosen;
        res.requiresDisambiguation = false;
        if (res.intent === 'AMBIGUOUS_INTENT') {
          res.status = 'AMBIGUOUS_INTENT';
          res.requiresIntentClarification = true;
        } else {
          res.status = 'SUCCESS';
        }
        renderInterpretationResult(res, originalTranscript);
      });
    });
    return;
  }

  // 3. Customer not found
  if (res.status === 'CUSTOMER_NOT_FOUND') {
    resultView.innerHTML = `
      <div class="voice-card warning-card">
        <div class="result-header">
          <span class="result-badge warning">${strings.custNotFoundTitle}</span>
        </div>
        <p class="result-desc">${res.message}</p>
        <div class="result-actions">
          <button type="button" class="btn btn-secondary" id="btn-back-to-input">${strings.back}</button>
          <a href="add-customer.html?name=${encodeURIComponent(res.extractedCustomerName || '')}" class="btn btn-primary">
            ${strings.addNewCustomer}
          </a>
        </div>
      </div>
    `;
    document.getElementById('btn-back-to-input')?.addEventListener('click', backToInputView);
    return;
  }

  // 4. Missing customer or unsupported intent or generic error: REJECT, DO NOT RENDER EXPENSE!
  if (res.status === 'MISSING_CUSTOMER' || res.status === 'UNSUPPORTED_INTENT' || res.status === 'ERROR') {
    resultView.innerHTML = `
      <div class="voice-card warning-card">
        <div class="result-header">
          <span class="result-badge warning">${strings.unsupportedTitle}</span>
        </div>
        <p class="result-desc">${res.message || strings.unsupportedTitle}</p>
        <div class="result-actions">
          <button type="button" class="btn btn-secondary" id="btn-back-to-input">${strings.back}</button>
        </div>
      </div>
    `;
    document.getElementById('btn-back-to-input')?.addEventListener('click', backToInputView);
    return;
  }

  // 5. Read-only VIEW_CUSTOMER (Never creates transactions)
  if (res.intent === 'VIEW_CUSTOMER') {
    const cust = res.resolvedCustomer;
    resultView.innerHTML = `
      <div class="voice-card info-card">
        <div class="result-header">
          <span class="result-badge info">${strings.readOnlyBadge}</span>
        </div>
        <div class="customer-view-card">
          <div class="view-cust-name">${cust ? cust.name : res.extractedCustomerName}</div>
          <div class="view-cust-phone">${cust?.phoneNumber ? '📞 ' + cust.phoneNumber : ''}</div>
          <div class="view-cust-balance">
            <span>${strings.balanceLabel}</span>
            <strong>${formatCurrency(cust?.currentBalance || 0)}</strong>
          </div>
        </div>
        <div class="result-actions">
          <button type="button" class="btn btn-secondary" id="btn-back-to-input">${strings.cancel}</button>
          ${
            cust?.id
              ? `<a href="customer-details.html?id=${cust.id}" class="btn btn-primary">
                  <span>📂</span> ${strings.openLedger}
                </a>`
              : ''
          }
        </div>
      </div>
    `;
    document.getElementById('btn-back-to-input')?.addEventListener('click', backToInputView);
    return;
  }

  // 6. Valid Transaction Confirmation Card (Credit / Payment / Ambiguous Intent / Expense)
  // Strict Safeguard: NEVER save automatically. Requires explicit shopkeeper click.
  let activeIntent = res.intent;
  const isAmbiguous = res.status === 'AMBIGUOUS_INTENT' || res.requiresIntentClarification || activeIntent === 'AMBIGUOUS_INTENT';
  const isExpense = activeIntent === 'RECORD_EXPENSE' && !isAmbiguous;

  // Preserve previously chosen entry type if already toggled by user
  if (!currentChosenEntryType) {
    currentChosenEntryType = activeIntent === 'RECORD_PAYMENT' ? 'PAYMENT_RECEIVED' : 'CREDIT_GIVEN';
  }
  let chosenEntryType = currentChosenEntryType;

  let badgeClass = isAmbiguous ? 'warning' : chosenEntryType === 'CREDIT_GIVEN' ? 'credit' : isExpense ? 'expense' : 'payment';
  let badgeText = isAmbiguous ? strings.clarifyBadge : chosenEntryType === 'CREDIT_GIVEN' ? strings.creditBadge : isExpense ? strings.expenseBadge : strings.paymentBadge;

  resultView.innerHTML = `
    <div class="voice-card confirmation-card">
      <div class="result-header">
        <span class="result-badge ${badgeClass}" id="confirm-badge">${badgeText}</span>
        <span class="confirmation-tag">${strings.confirmTag}</span>
      </div>

      <div class="confirmation-transcript">
        <span class="transcript-mini-label">${strings.transcriptLabel}</span> "${res.rawTranscript || originalTranscript}"
      </div>

      <form id="voice-confirmation-form" class="confirmation-form">
        <div id="confirm-card-error" class="alert-banner error" style="display: none; margin-bottom: 1rem;"></div>

        ${
          isAmbiguous
            ? `
          <div class="form-group intent-clarification-group">
            <label class="form-label">${strings.clarifyTitle}</label>
            <div class="type-toggle-container">
              <button type="button" class="type-tab credit ${chosenEntryType === 'CREDIT_GIVEN' ? 'active' : ''}" id="tab-voice-credit">
                <span>↗️</span> ${strings.creditBadge}
              </button>
              <button type="button" class="type-tab payment ${chosenEntryType === 'PAYMENT_RECEIVED' ? 'active' : ''}" id="tab-voice-payment">
                <span>↙️</span> ${strings.paymentBadge}
              </button>
            </div>
          </div>
        `
            : ''
        }

        ${
          !isExpense
            ? `
          <div class="form-group">
            <label class="form-label">${strings.customerLabel}</label>
            <div class="readonly-field customer-confirm-name">
              <span>👤 <strong>${res.resolvedCustomer?.name || res.extractedCustomerName || 'Customer Not Specified'}</strong></span>
              ${res.resolvedCustomer?.phoneNumber ? `<span class="confirm-phone">${res.resolvedCustomer.phoneNumber}</span>` : ''}
            </div>
          </div>
        `
            : `
          <div class="form-group">
            <label for="confirm-desc-input" class="form-label">${strings.descLabel}</label>
            <input type="text" id="confirm-desc-input" class="form-input" value="${res.description || res.categoryName || 'Shop Expense'}" required />
          </div>
        `
        }

        <div class="form-group">
          <label for="confirm-amount-input" class="form-label">${strings.amountLabel}</label>
          <div class="input-with-prefix">
            <span class="input-prefix">₹</span>
            <input
              type="number"
              step="0.01"
              min="0.01"
              id="confirm-amount-input"
              class="form-input amount-highlight"
              value="${res.amount && res.amount > 0 ? res.amount : ''}"
              placeholder="0.00"
              required
            />
          </div>
          ${res.missingAmount || !res.amount || res.amount <= 0 ? `<div class="field-hint warning">${strings.amountMissingHint}</div>` : ''}
        </div>

        ${
          !isExpense
            ? `
          <div class="form-group">
            <label for="confirm-notes-input" class="form-label">${strings.notesLabel}</label>
            <input type="text" id="confirm-notes-input" class="form-input" value="${res.description || ''}" placeholder="${strings.notesPlaceholder}" />
          </div>
        `
            : ''
        }

        <div class="confirmation-notice">
          ${strings.confirmNotice}
        </div>

        <div class="result-actions">
          <button type="button" class="btn btn-secondary" id="btn-cancel-confirmation">${strings.cancel}</button>
          <button type="submit" class="btn btn-primary btn-save-voice-entry" id="btn-confirm-save">
            <span>✔️</span> ${strings.confirmSave}
          </button>
        </div>
      </form>
    </div>
  `;

  document.getElementById('btn-cancel-confirmation')?.addEventListener('click', backToInputView);

  // Ambiguous Intent Toggle Handlers
  if (isAmbiguous) {
    const tabCredit = document.getElementById('tab-voice-credit');
    const tabPayment = document.getElementById('tab-voice-payment');
    const badge = document.getElementById('confirm-badge');

    tabCredit?.addEventListener('click', () => {
      chosenEntryType = 'CREDIT_GIVEN';
      currentChosenEntryType = 'CREDIT_GIVEN';
      tabCredit.classList.add('active');
      tabPayment.classList.remove('active');
      if (badge) {
        badge.className = 'result-badge credit';
        badge.textContent = strings.creditBadge;
      }
    });

    tabPayment?.addEventListener('click', () => {
      chosenEntryType = 'PAYMENT_RECEIVED';
      currentChosenEntryType = 'PAYMENT_RECEIVED';
      tabPayment.classList.add('active');
      tabCredit.classList.remove('active');
      if (badge) {
        badge.className = 'result-badge payment';
        badge.textContent = strings.paymentBadge;
      }
    });
  }

  // Focus amount input if missing
  if (res.missingAmount || !res.amount || res.amount <= 0) {
    setTimeout(() => {
      document.getElementById('confirm-amount-input')?.focus();
    }, 100);
  }

  // Handle explicit form submission
  document.getElementById('voice-confirmation-form')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const errBox = document.getElementById('confirm-card-error');
    errBox.style.display = 'none';

    // Amount Validation
    const amtInput = document.getElementById('confirm-amount-input');
    const amountVal = parseFloat(amtInput?.value);
    if (isNaN(amountVal) || amountVal <= 0) {
      errBox.textContent = strings.amountInvalidErr;
      errBox.style.display = 'block';
      amtInput?.focus();
      return;
    }

    // Customer Validation for Credit / Payment
    if (!isExpense) {
      if (!res.resolvedCustomer?.id) {
        errBox.textContent = strings.customerMissingErr;
        errBox.style.display = 'block';
        return;
      }
      if (!chosenEntryType || (chosenEntryType !== 'CREDIT_GIVEN' && chosenEntryType !== 'PAYMENT_RECEIVED')) {
        errBox.textContent = strings.clarifyTypeErr;
        errBox.style.display = 'block';
        return;
      }
    }

    const saveBtn = document.getElementById('btn-confirm-save');
    saveBtn.disabled = true;
    saveBtn.innerHTML = `<span>⏳</span> ${strings.saving}`;

    try {
      if (!isExpense) {
        const notesVal = document.getElementById('confirm-notes-input')?.value;
        const idempotencyKey = 'VOICE-' + Date.now() + '-' + (crypto.randomUUID ? crypto.randomUUID() : Math.random().toString(36).substring(2, 9));

        await ledgerApi.createEntry({
          customerId: res.resolvedCustomer.id,
          entryType: chosenEntryType,
          amount: amountVal,
          notes: notesVal ? notesVal.trim() : null,
          idempotencyKey,
        });
      } else {
        const descVal = document.getElementById('confirm-desc-input')?.value || 'Shop Expense';
        const expIdempotencyKey = 'EXP-VOICE-' + Date.now() + '-' + (crypto.randomUUID ? crypto.randomUUID() : Math.random().toString(36).substring(2, 9));
        await expenseApi.create({
          amount: amountVal,
          description: descVal.trim(),
          paymentMode: 'CASH',
          idempotencyKey: expIdempotencyKey,
        });
      }

      closeVoiceModal();

      if (typeof voiceSuccessCallback === 'function') {
        voiceSuccessCallback();
      } else {
        window.dispatchEvent(new CustomEvent('transactionRecorded'));
      }
    } catch (err) {
      errBox.textContent = err.data?.message || err.message || 'Transaction submission failed.';
      errBox.style.display = 'block';
      saveBtn.disabled = false;
      saveBtn.innerHTML = `<span>✔️</span> ${strings.confirmSave}`;
    }
  });
};

const backToInputView = () => {
  voiceSynthesizer.stop();
  currentResult = null;
  currentOriginalTranscript = '';
  currentChosenEntryType = null;
  masterTranscript = '';
  sessionFinalTranscript = '';
  const inputView = document.getElementById('voice-input-view');
  const resultView = document.getElementById('voice-result-view');
  const loadingView = document.getElementById('voice-loading-view');
  hideVoiceAlert();
  if (resultView) resultView.style.display = 'none';
  if (loadingView) loadingView.style.display = 'none';
  if (inputView) inputView.style.display = 'block';
  updateTranscriptDisplay('');
};

const showVoiceAlert = (msg, type = 'info') => {
  const banner = document.getElementById('voice-alert-banner');
  if (banner) {
    banner.textContent = msg;
    banner.className = `alert-banner ${type}`;
    banner.style.display = 'block';
  }
};

const hideVoiceAlert = () => {
  const banner = document.getElementById('voice-alert-banner');
  if (banner) banner.style.display = 'none';
};

export const openVoiceModal = () => {
  initVoiceAssistant();
  const modal = document.getElementById('voice-modal-overlay');
  if (modal) {
    const currentAppLang = getLanguage();
    const expectedVoiceLang = currentAppLang === 'hi' ? 'hi-IN' : 'en-IN';
    selectedLanguage = expectedVoiceLang;
    localStorage.setItem('dukaanvoice_voice_lang', expectedVoiceLang);
    modal.classList.add('active');
    document.body.classList.add('modal-open');
    applyLanguageUI();
    backToInputView();
  }
};

export const closeVoiceModal = () => {
  stopListening(true);
  voiceSynthesizer.stop();
  const modal = document.getElementById('voice-modal-overlay');
  if (modal) modal.classList.remove('active');
  if (!document.querySelector('.modal-overlay.active:not(#voice-modal-overlay)')) {
    document.body.classList.remove('modal-open');
  }
};
