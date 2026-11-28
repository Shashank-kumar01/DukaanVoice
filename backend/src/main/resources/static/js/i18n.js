/**
 * Multilingual Translation Module (English & Hindi) for DukaanVoice
 * Single source of truth for UI language and localization.
 */

export const translations = {
  en: {
    // Brand & Nav
    tagline: 'Your business. Your language. Just speak.',
    dashboard: 'Dashboard',
    customers: 'Customers',
    addCustomer: 'Add Customer',
    expenses: 'Expenses',
    addExpense: 'Add Expense',
    reports: 'Daily Summary',
    logout: 'Logout',
    login: 'Login',
    register: 'Create Shopkeeper Account',
    myDukaan: 'My Dukaan',
    languageToggle: 'हिन्दी',
    voiceEntry: 'Voice Entry',
    quickTxn: '+ Udhaar / Jama',
    voiceAssistant: 'Voice Assistant',
    back: 'Back',
    cancel: 'Cancel',
    save: 'Save Record',
    saving: 'Saving...',
    loading: 'Loading...',
    delete: 'Delete',
    due: 'due',
    total: 'Total',
    entries: 'entries',
    transactions: 'transactions',
    today: 'Today',
    yesterday: 'Yesterday',
    openLedger: 'Open Full Ledger',

    // Quick Actions
    giveCredit: 'Give Udhaar (+)',
    giveCreditSub: 'Give goods on credit',
    receivePayment: 'Receive Jama (-)',
    receivePaymentSub: 'Record received payment',
    addCustomerSub: 'Create customer khata',
    addExpenseSub: 'Record shop expense',

    // Dashboard KPIs & Sections
    totalReceivable: 'Total to Receive (Udhaar)',
    totalReceivableSub: 'Money pending from customers',
    duesCountSuffix: 'customers with dues',
    totalCustSuffix: 'total customers',
    todayCredit: "Today's Udhaar Given",
    todayCreditSub: 'Udhaar given today',
    todayPayment: "Today's Cash Collected",
    todayPaymentSub: 'Cash & UPI collected',
    todayExpenses: "Today's Shop Expenses",
    todayExpensesSub: 'Wholesale & operational',
    topDebtors: 'Customers with Highest Dues',
    viewAll: 'View all',
    recentTransactions: 'Recent Transactions',
    fullSummary: 'Full summary',
    noDuesSettled: 'All accounts settled! No pending dues.',
    noTxnsToday: 'No transactions recorded today yet.',
    noPhone: 'No phone',
    noAddress: 'No address',
    goodsOnCredit: 'Goods on credit',
    paymentReceived: 'Payment received',
    dashboardError: 'Unable to load dashboard data. Please check backend connection.',

    // Customer List
    customersSub: 'Manage customer ledger khata & pending payments',
    searchCustomer: 'Search customer by name or phone...',
    filterAll: 'All',
    filterDues: 'Pending Dues',
    filterSettled: 'Settled',
    loadingCustomers: 'Loading customers...',
    noCustomersFound: 'No customers found.',
    addFirstCustomer: 'Add your first customer to start tracking udhaar.',
    outstanding: 'Outstanding Balance',
    owes: 'Pending Dues',
    settled: 'Settled (Barabar)',
    advance: 'Advance Credit',
    lastTxn: 'Last:',
    noTxns: 'No transactions',
    quickCreditBtn: 'Udhaar',
    quickPaymentBtn: 'Jama',

    // Customer Details (Khata)
    backToCustomers: 'Back to Customers',
    deleteCustomer: 'Delete Customer',
    loadingCustomerKhata: 'Loading customer khata...',
    pendingMoneyFromCust: 'Pending money from customer',
    hisaabSettled: 'Hisaab is completely settled',
    custAdvanceBal: 'Customer has advance balance',
    totalUdhaarGiven: 'Total Udhaar Given',
    totalPaymentRecv: 'Total Payment Received',
    totalEntries: 'Total Entries',
    btnGiveUdhaar: '+ Give Udhaar (+)',
    btnReceiveJama: '- Receive Jama (-)',
    ledgerHistory: 'Transaction Ledger (Khata History)',
    noTxnsForCust: 'No transactions yet for this customer.',
    clickUdhaarJamaToStart: 'Click "+ Give Udhaar" or "- Receive Jama" above to add the first entry.',
    creditTag: 'Credit Given (Udhaar)',
    paymentTag: 'Payment Received (Jama)',
    ref: 'Ref:',
    confirmDeleteCust: 'Are you sure you want to delete {name}? All ledger records will be archived.',
    archivedCustomerNotice: 'This customer is archived. New transactions cannot be recorded, but all historical ledger records are preserved.',
    archivedBadge: '📦 Archived',
    customerArchived: 'Customer Archived',

    // Expenses
    expensesSub: 'Track wholesale stock purchases, shop rent, and daily operational costs',
    totalExpensesPeriod: 'Total Expenses in Period',
    itemsRecorded: 'items recorded',
    fromDate: 'From:',
    toDate: 'To:',
    resetFilter: 'Reset Filter',
    loadingExpenses: 'Loading expenses...',
    noExpensesPeriod: 'No expenses recorded for this period.',
    recordShopExpense: 'Record Shop Expense',
    deleteExpenseConfirm: 'Delete this expense record?',
    category: 'Category',
    paymentMode: 'Payment Mode',
    date: 'Date & Time',
    amount: 'Amount (₹)',
    description: 'Description',
    notes: 'Items / Reason (Notes)',
    customerName: 'Customer Name',
    phone: 'Phone Number',
    address: 'Address / Shop location',

    // Daily Reports
    reportsSub: 'Daily business financial summary & cashflow (आज का हिसाब)',
    loadingReports: 'Calculating daily summary...',
    netCashflowTitle: 'Net Daily Cash Balance (Cash in Hand)',
    netCashflowSub: '(Cash/UPI Collected minus Expenses)',
    activeCustomers: 'Active Customers',
    activeCustomersSub: 'Distinct transacting customers',
    accountingFormula: 'Daily Financial Accounting Formula:',
    formulaText: 'Net Cashflow = Payment Received ({payment}) — Expenses ({expense}) = {net}',
    creditEntriesSuffix: 'customer credit entries',
    paymentsCollectedSuffix: 'payments collected',
    expenseEntriesSuffix: 'shop expense entries',
    prevDay: 'Previous Day',
    nextDay: 'Next Day',

    // Modals
    recordTransaction: 'Record Transaction',
    giveCreditTitle: 'Give Udhaar (+)',
    receivePaymentTitle: 'Receive Jama (-)',
    customerNameReq: 'Customer Name *',
    amountReq: 'Amount (₹) *',
    notesOptional: 'Items / Reason (Notes)',
    notesPlaceholder: 'e.g. 5kg Atta, 1L Oil or GPay UPI',
    saveRecord: 'Save Record',
    addShopExpense: 'Add Shop Expense',
    descReq: 'Description *',
    descPlaceholder: 'e.g. Wholesale Rice Bags, Shop Rent, Chai Paani',
    expenseDate: 'Expense Date',
    selectCustomer: 'Select customer',
    loadingCategories: 'Loading categories...',

    // Forms & Auth
    backToDashboard: 'Back to Dashboard',
    createKhataSub: 'Create a new customer khata account',
    saveCustomer: 'Save Customer',
    custNameReq: 'Customer Name *',
    custNamePlaceholder: 'e.g. Ramesh Bhai, Priya Sharma',
    phonePlaceholder: '+91 98765 43210',
    addressPlaceholder: 'House / Shop address, landmark',
    notesAreaPlaceholder: 'e.g. settles bill on 1st of each month',
    emailReq: 'Email Address *',
    passwordReq: 'Password *',
    loginTitle: 'Login',
    loggingIn: 'Logging in...',
    useDemoStore: 'Use Demo Kirana Store (Ramesh Kumar)',
    newToDukaan: 'New to DukaanVoice?',
    alreadyAccount: 'Already have an account?',
    completeReg: 'Complete Registration',
    shopkeeperName: 'Shopkeeper Name *',
    dukaanName: 'Dukaan / Business Name *',
    passwordMin: 'Password * (min 6 chars)',
    prefLanguage: 'Preferred Language',
    switchLangBtn: 'हिन्दी में बदलें',

    // Categories
    cat_stock: 'Wholesale / Stock',
    cat_rent: 'Shop Rent',
    cat_salary: 'Staff Salary',
    cat_tea: 'Tea & Snacks',
    cat_utilities: 'Electricity / Utilities',
    cat_general: 'General Expense',

    // Payment Modes
    mode_cash: 'Cash',
    mode_upi: 'UPI / Online',
    mode_bank: 'Bank Transfer',
    mode_cheque: 'Cheque',
    mode_other: 'Other',

    // Validation & Error Alerts
    validAmountGreaterZero: 'Please enter an amount greater than ₹0.',
    pleaseSelectCustomer: 'Please select a customer.',
    customerNameReqErr: 'Customer name is required.',
    sessionExpired: 'Your session has expired. Please log in again.',
    invalidCreds: 'Invalid email or password.',
    failedLoadCustomers: 'Failed to load customer list.',
    failedLoadDetails: 'Failed to load customer khata details.',
    failedLoadExpenses: 'Failed to load business expenses.',
    failedLoadReport: 'Failed to load daily business report.',
    failedDeleteCust: 'Failed to delete customer.',
    failedDeleteExp: 'Failed to delete expense.',
    ttsHindiUnavailable: 'Hindi speech voice is not available in your browser. Please read the response text above.',

    // Conversational BI Titles & Spoken Text Templates
    bi_today_credit: "Today's Credit Summary",
    bi_today_payment: "Today's Payment Collection",
    bi_today_expense: "Today's Shop Expenses",
    bi_today_summary: "Today's Business Summary",
    bi_cust_balance: 'Customer Khata Balance',
    bi_top_debtors: 'Top Outstanding Customers',
    bi_recent_txns: 'Recent Transactions',
    bi_metric_credit: 'Total Credit Given',
    bi_metric_payment: 'Payments Received',
    bi_metric_expense: 'Shop Expenses',
    bi_metric_net: 'Net Cash Movement',
    bi_metric_active: 'Active Customers',
    bi_metric_balance: 'Outstanding Balance',
    bi_metric_tx_count: 'Transactions Count',
    bi_metric_debtors_count: 'Customers with Dues',
  },

  hi: {
    // Brand & Nav
    tagline: 'आपका व्यापार। आपकी भाषा। बस बोलें।',
    dashboard: 'डैशबोर्ड',
    customers: 'ग्राहक खाता',
    addCustomer: 'नया ग्राहक',
    expenses: 'दुकान खर्च',
    addExpense: 'नया खर्च',
    reports: 'दैनिक हिसाब',
    logout: 'लॉगआउट',
    login: 'लॉगिन',
    register: 'दुकानदार नया खाता बनाएं',
    myDukaan: 'मेरी दुकान',
    languageToggle: 'English',
    voiceEntry: 'बोलकर एंट्री',
    quickTxn: '+ उधार / जमा',
    voiceAssistant: 'वॉयस असिस्टेंट',
    back: 'वापस जाएं',
    cancel: 'रद्द करें',
    save: 'सेव करें',
    saving: 'सेव हो रहा है...',
    loading: 'लोड हो रहा है...',
    delete: 'हटाएं',
    due: 'बाकी',
    total: 'कुल',
    entries: 'एंट्री',
    transactions: 'लेन-देन',
    today: 'आज',
    yesterday: 'कल',
    openLedger: 'पूरा खाता खोलें',

    // Quick Actions
    giveCredit: 'उधार दें (+)',
    giveCreditSub: 'सामान उधार दें',
    receivePayment: 'जमा लें (-)',
    receivePaymentSub: 'पेमेंट जमा करें',
    addCustomerSub: 'नया ग्राहक जोड़ें',
    addExpenseSub: 'दुकान खर्च जोड़ें',

    // Dashboard KPIs & Sections
    totalReceivable: 'कुल लेना है (मार्केट उधार)',
    totalReceivableSub: 'ग्राहकों पर कुल बकाया रकम',
    duesCountSuffix: 'ग्राहकों पर बकाया',
    totalCustSuffix: 'कुल ग्राहक',
    todayCredit: 'आज दिया उधार',
    todayCreditSub: 'आज दिया गया कुल उधार',
    todayPayment: 'आज जमा रकम',
    todayPaymentSub: 'कैश व UPI द्वारा जमा',
    todayExpenses: 'आज का दुकान खर्च',
    todayExpensesSub: 'खरीद व अन्य खर्चे',
    topDebtors: 'सबसे ज्यादा बकाया वाले ग्राहक',
    viewAll: 'सभी देखें',
    recentTransactions: 'हाल के लेन-देन',
    fullSummary: 'पूरी रिपोर्ट',
    noDuesSettled: 'सभी खाते बराबर हैं! कोई बकाया नहीं।',
    noTxnsToday: 'आज अभी तक कोई लेन-देन दर्ज नहीं हुआ।',
    noPhone: 'फोन नंबर नहीं',
    noAddress: 'पता नहीं दिया गया',
    goodsOnCredit: 'उधार सामान दिया',
    paymentReceived: 'पेमेंट जमा मिली',
    dashboardError: 'डैशबोर्ड डेटा लोड नहीं हो सका। कृपया बैकएंड कनेक्शन जांचें।',

    // Customer List
    customersSub: 'ग्राहक खाता (उधार-जमा) और बकाया प्रबंधन',
    searchCustomer: 'ग्राहक का नाम या फोन नंबर खोजें...',
    filterAll: 'सभी',
    filterDues: 'बाकी उधार',
    filterSettled: 'हिसाब बराबर',
    loadingCustomers: 'ग्राहक लोड हो रहे हैं...',
    noCustomersFound: 'कोई ग्राहक नहीं मिला।',
    addFirstCustomer: 'उधार-जमा शुरू करने के लिए अपना पहला ग्राहक जोड़ें।',
    outstanding: 'कुल बकाया हिसाब',
    owes: 'लेना बाकी',
    settled: 'हिसाब बराबर',
    advance: 'एडवांस जमा',
    lastTxn: 'पिछला:',
    noTxns: 'कोई लेन-देन नहीं',
    quickCreditBtn: 'उधार',
    quickPaymentBtn: 'जमा',

    // Customer Details (Khata)
    backToCustomers: 'ग्राहकों पर वापस',
    deleteCustomer: 'ग्राहक हटाएं',
    loadingCustomerKhata: 'ग्राहक खाता लोड हो रहा है...',
    pendingMoneyFromCust: 'ग्राहक से लेना बाकी',
    hisaabSettled: 'हिसाब पूरी तरह बराबर है',
    custAdvanceBal: 'ग्राहक का एडवांस जमा है',
    totalUdhaarGiven: 'कुल दिया उधार',
    totalPaymentRecv: 'कुल जमा मिला',
    totalEntries: 'कुल लेन-देन',
    btnGiveUdhaar: '+ उधार दें (+)',
    btnReceiveJama: '- जमा लें (-)',
    ledgerHistory: 'खाता विवरण (लेन-देन इतिहास)',
    noTxnsForCust: 'इस ग्राहक के लिए अभी कोई लेन-देन नहीं है।',
    clickUdhaarJamaToStart: 'पहला लेन-देन जोड़ने के लिए ऊपर दिए गए "+ उधार दें" या "- जमा लें" बटन दबाएं।',
    creditTag: 'उधार दिया (Credit)',
    paymentTag: 'जमा मिला (Payment)',
    ref: 'रेफरेंस:',
    confirmDeleteCust: 'क्या आप वाकई {name} को हटाना चाहते हैं? ग्राहक आर्काइव हो जाएगा और पुराना हिसाब सुरक्षित रहेगा।',
    archivedCustomerNotice: 'यह ग्राहक आर्काइव है। नया लेन-देन नहीं जोड़ा जा सकता, लेकिन पुराना हिसाब सुरक्षित है।',
    archivedBadge: '📦 आर्काइव',
    customerArchived: 'ग्राहक आर्काइव है',

    // Expenses
    expensesSub: 'थोक खरीद, दुकान का किराया और दैनिक खर्चों का हिसाब रखें',
    totalExpensesPeriod: 'चयनित अवधि में कुल खर्चा',
    itemsRecorded: 'खर्चे दर्ज',
    fromDate: 'शुरू तारीख:',
    toDate: 'अंतिम तारीख:',
    resetFilter: 'फ़िल्टर हटाएं',
    loadingExpenses: 'खर्चे लोड हो रहे हैं...',
    noExpensesPeriod: 'इस अवधि में कोई खर्चा दर्ज नहीं हुआ।',
    recordShopExpense: 'दुकान का खर्चा लिखें',
    deleteExpenseConfirm: 'क्या आप इस खर्चे को हटाना चाहते हैं?',
    category: 'श्रेणी (खर्च का प्रकार)',
    paymentMode: 'भुगतान का माध्यम',
    date: 'तारीख व समय',
    amount: 'रकम (₹)',
    description: 'खर्चे का विवरण',
    notes: 'सामान / विवरण (वैकल्पिक)',
    customerName: 'ग्राहक का नाम',
    phone: 'मोबाइल नंबर',
    address: 'पता / दुकान का पता',

    // Daily Reports
    reportsSub: 'दैनिक व्यापार हिसाब व रोकड़ (Cashflow)',
    loadingReports: 'दैनिक हिसाब तैयार हो रहा है...',
    netCashflowTitle: 'दैनिक शुद्ध नकद बचत (कैश इन हैण्ड)',
    netCashflowSub: '(कुल जमा रकम में से दुकान खर्चे घटाकर)',
    activeCustomers: 'सक्रिय ग्राहक',
    activeCustomersSub: 'आज लेन-देन करने वाले ग्राहक',
    accountingFormula: 'दैनिक हिसाब का सूत्र:',
    formulaText: 'शुद्ध नकद (Net) = कुल जमा ({payment}) — कुल खर्चे ({expense}) = {net}',
    creditEntriesSuffix: 'उधार की एंट्रियां',
    paymentsCollectedSuffix: 'जमा भुगतान',
    expenseEntriesSuffix: 'दुकान के खर्चे',
    prevDay: 'पिछला दिन',
    nextDay: 'अगला दिन',

    // Modals
    recordTransaction: 'लेन-देन दर्ज करें',
    giveCreditTitle: 'उधार दें (+)',
    receivePaymentTitle: 'जमा लें (-)',
    customerNameReq: 'ग्राहक का नाम *',
    amountReq: 'रकम (₹) *',
    notesOptional: 'सामान / विवरण (वैकल्पिक)',
    notesPlaceholder: 'उदा. 5 किलो आटा, तेल या UPI',
    saveRecord: 'दर्ज करें (सेव)',
    addShopExpense: 'दुकान खर्च जोड़ें',
    descReq: 'खर्चे का विवरण *',
    descPlaceholder: 'उदा. चावल की बोरी, दुकान किराया, चाय-पानी',
    expenseDate: 'खर्चे की तारीख',
    selectCustomer: 'ग्राहक चुनें',
    loadingCategories: 'श्रेणियां लोड हो रही हैं...',

    // Forms & Auth
    backToDashboard: 'डैशबोर्ड पर वापस',
    createKhataSub: 'नया ग्राहक खाता बनाएं',
    saveCustomer: 'ग्राहक सेव करें',
    custNameReq: 'ग्राहक का नाम *',
    custNamePlaceholder: 'उदा. रमेश भाई, प्रिया शर्मा',
    phonePlaceholder: '+91 98765 43210',
    addressPlaceholder: 'दुकान / मकान का पता, लैंडमार्क',
    notesAreaPlaceholder: 'उदा. हर महीने की 1 तारीख को हिसाब करते हैं',
    emailReq: 'ईमेल पता *',
    passwordReq: 'पासवर्ड *',
    loginTitle: 'लॉगिन',
    loggingIn: 'लॉगिन हो रहा है...',
    useDemoStore: 'डेमो किराना स्टोर का उपयोग करें (रमेश कुमार)',
    newToDukaan: 'DukaanVoice पर नए हैं?',
    alreadyAccount: 'पहले से खाता है?',
    completeReg: 'रजिस्ट्रेशन पूरा करें',
    shopkeeperName: 'दुकानदार का नाम *',
    dukaanName: 'दुकान / व्यापार का नाम *',
    passwordMin: 'पासवर्ड * (न्यूनतम 6 अक्षर)',
    prefLanguage: 'पसंदीदा भाषा',
    switchLangBtn: 'Switch to English',

    // Categories
    cat_stock: 'थोक सामान / स्टॉक',
    cat_rent: 'दुकान किराया',
    cat_salary: 'मजदूरी / वेतन',
    cat_tea: 'चाय-पानी व नाश्ता',
    cat_utilities: 'बिजली व अन्य बिल',
    cat_general: 'सामान्य खर्च',

    // Payment Modes
    mode_cash: 'नकद (Cash)',
    mode_upi: 'यूपीआई (UPI / Online)',
    mode_bank: 'बैंक ट्रांसफर',
    mode_cheque: 'चेक (Cheque)',
    mode_other: 'अन्य',

    // Validation & Error Alerts
    validAmountGreaterZero: 'कृपया ₹0 से अधिक रकम दर्ज करें।',
    pleaseSelectCustomer: 'कृपया एक ग्राहक चुनें।',
    customerNameReqErr: 'ग्राहक का नाम आवश्यक है।',
    sessionExpired: 'आपका सत्र समाप्त हो गया है। कृपया फिर से लॉगिन करें।',
    invalidCreds: 'अमान्य ईमेल या पासवर्ड।',
    failedLoadCustomers: 'ग्राहक सूची लोड नहीं हो सकी।',
    failedLoadDetails: 'ग्राहक खाता विवरण लोड नहीं हो सका।',
    failedLoadExpenses: 'दुकान खर्चे लोड नहीं हो सके।',
    failedLoadReport: 'दैनिक व्यापार रिपोर्ट लोड नहीं हो सकी।',
    failedDeleteCust: 'ग्राहक को हटाया नहीं जा सका।',
    failedDeleteExp: 'खर्चे को हटाया नहीं जा सका।',
    ttsHindiUnavailable: 'ब्राउज़र में हिन्दी आवाज़ (TTS) उपलब्ध नहीं है। कृपया ऊपर लिखा उत्तर पढ़ें।',

    // Conversational BI Titles & Spoken Text Templates
    bi_today_credit: 'आज का दिया उधार',
    bi_today_payment: 'आज की जमा रकम',
    bi_today_expense: 'आज का दुकान खर्च',
    bi_today_summary: 'आज का पूरा हिसाब-किताब',
    bi_cust_balance: 'ग्राहक का खाता बकाया',
    bi_top_debtors: 'शीर्ष बकायेदार ग्राहक',
    bi_recent_txns: 'हाल के लेन-देन',
    bi_metric_credit: 'कुल दिया गया उधार',
    bi_metric_payment: 'कुल जमा मिली रकम',
    bi_metric_expense: 'दुकान का खर्चा',
    bi_metric_net: 'शुद्ध नकद (Net Cash)',
    bi_metric_active: 'सक्रिय ग्राहक',
    bi_metric_balance: 'कुल बकाया राशि',
    bi_metric_tx_count: 'कुल लेन-देन संख्या',
    bi_metric_debtors_count: 'बकायेदार ग्राहक',
  },
};

export const getLanguage = () => {
  return localStorage.getItem('dukaanvoice_lang') || 'en';
};

export const setLanguage = (lang) => {
  if (lang !== 'en' && lang !== 'hi') lang = 'en';
  localStorage.setItem('dukaanvoice_lang', lang);
  localStorage.setItem('dukaanvoice_voice_lang', lang === 'hi' ? 'hi-IN' : 'en-IN');
  applyTranslations();
  window.dispatchEvent(new CustomEvent('languageChanged', { detail: lang }));
};

export const toggleLanguage = () => {
  const current = getLanguage();
  const next = current === 'en' ? 'hi' : 'en';
  setLanguage(next);
  return next;
};

export const t = (key, params = {}) => {
  const lang = getLanguage();
  const dict = translations[lang] || translations.en;
  let str = dict[key] || translations.en[key] || key;

  if (params && typeof params === 'object') {
    Object.entries(params).forEach(([k, v]) => {
      str = str.replace(new RegExp(`\\{${k}\\}`, 'g'), v);
    });
  }
  return str;
};

export const translateCategory = (catName) => {
  if (!catName) return t('cat_general');
  const lower = String(catName).toLowerCase();
  if (lower.includes('stock') || lower.includes('wholesale')) return t('cat_stock');
  if (lower.includes('rent')) return t('cat_rent');
  if (lower.includes('salary') || lower.includes('wage')) return t('cat_salary');
  if (lower.includes('tea') || lower.includes('chai') || lower.includes('snack')) return t('cat_tea');
  if (lower.includes('util') || lower.includes('electric') || lower.includes('bill')) return t('cat_utilities');
  return t('cat_general');
};

export const translatePaymentMode = (mode) => {
  if (!mode) return t('mode_cash');
  const upper = String(mode).toUpperCase();
  if (upper === 'UPI' || upper.includes('ONLINE')) return t('mode_upi');
  if (upper.includes('BANK')) return t('mode_bank');
  if (upper.includes('CHEQUE')) return t('mode_cheque');
  if (upper.includes('OTHER')) return t('mode_other');
  return t('mode_cash');
};

export const applyTranslations = (root = document) => {
  // Elements with data-i18n
  root.querySelectorAll('[data-i18n]').forEach((el) => {
    const key = el.getAttribute('data-i18n');
    el.textContent = t(key);
  });

  // Input placeholders with data-i18n-placeholder
  root.querySelectorAll('[data-i18n-placeholder]').forEach((el) => {
    const key = el.getAttribute('data-i18n-placeholder');
    el.setAttribute('placeholder', t(key));
  });

  // Tooltips / titles with data-i18n-title
  root.querySelectorAll('[data-i18n-title]').forEach((el) => {
    const key = el.getAttribute('data-i18n-title');
    el.setAttribute('title', t(key));
  });
};
