/**
 * Reusable Modals Component for DukaanVoice (Vanilla JS)
 * - Transaction Modal (Udhaar / Jama with quick chips & idempotency)
 * - Expense Modal (Shop expenses with category and payment mode)
 */

import { customerApi, ledgerApi, expenseApi } from './api.js';
import { formatCurrency, getBusinessCalendarDate } from './formatters.js';
import { t, applyTranslations, translateCategory } from './i18n.js';

let txnSuccessCallback = null;
let expSuccessCallback = null;
let currentEntryType = 'CREDIT_GIVEN';

export const initModals = () => {
  if (!document.getElementById('txn-modal-overlay')) {
    const txnModal = document.createElement('div');
    txnModal.id = 'txn-modal-overlay';
    txnModal.className = 'modal-overlay';
    txnModal.setAttribute('role', 'dialog');
    txnModal.setAttribute('aria-modal', 'true');
    txnModal.setAttribute('aria-labelledby', 'txn-modal-title');
    txnModal.innerHTML = `
      <div class="modal-card">
        <div class="modal-header">
          <h2 class="modal-title" id="txn-modal-title" data-i18n="giveCreditTitle">${t('giveCreditTitle')}</h2>
          <button type="button" class="modal-close-btn" id="btn-close-txn-modal" aria-label="Close" title="Close">&times;</button>
        </div>
        <div id="txn-modal-error" class="alert-banner error" style="display: none; margin: 1rem 1.25rem 0;"></div>
        <form id="txn-modal-form" class="modal-form">
          <div class="type-toggle-container">
            <button type="button" class="type-tab credit active" id="tab-credit">
              <span>↗️</span>
              <span data-i18n="giveCredit">${t('giveCredit')}</span>
            </button>
            <button type="button" class="type-tab payment" id="tab-payment">
              <span>↙️</span>
              <span data-i18n="receivePayment">${t('receivePayment')}</span>
            </button>
          </div>

          <div class="form-group">
            <label for="txn-customer-select" class="form-label" data-i18n="customerNameReq">Customer Name *</label>
            <select class="form-select" id="txn-customer-select" required></select>
          </div>

          <div class="form-group">
            <label for="txn-amount-input" class="form-label" data-i18n="amountReq">Amount (₹) *</label>
            <div class="input-with-prefix">
              <span class="input-prefix">₹</span>
              <input type="number" step="0.01" min="0.01" placeholder="0.00" class="form-input" id="txn-amount-input" required />
            </div>
            <div class="quick-amount-chips">
              <button type="button" class="chip-btn" data-val="100">+100</button>
              <button type="button" class="chip-btn" data-val="200">+200</button>
              <button type="button" class="chip-btn" data-val="500">+500</button>
              <button type="button" class="chip-btn" data-val="1000">+1000</button>
              <button type="button" class="chip-btn" data-val="2000">+2000</button>
              <button type="button" class="chip-btn" data-val="5000">+5000</button>
            </div>
          </div>

          <div class="form-group">
            <label for="txn-notes-input" class="form-label" data-i18n="notesOptional">Items / Reason (Notes)</label>
            <input type="text" class="form-input" id="txn-notes-input" placeholder="${t('notesPlaceholder')}" data-i18n-placeholder="notesPlaceholder" />
          </div>

          <div class="modal-actions">
            <button type="button" class="btn btn-secondary" id="btn-cancel-txn" data-i18n="cancel">${t('cancel')}</button>
            <button type="submit" class="btn btn-primary btn-credit-submit" id="btn-submit-txn">
              <span>✔️</span>
              <span id="btn-submit-txn-text" data-i18n="saveRecord">${t('saveRecord')}</span>
            </button>
          </div>
        </form>
      </div>
    `;
    document.body.appendChild(txnModal);

    // Event listeners
    document.getElementById('btn-close-txn-modal')?.addEventListener('click', closeTransactionModal);
    document.getElementById('btn-cancel-txn')?.addEventListener('click', closeTransactionModal);
    txnModal.addEventListener('click', (e) => {
      if (e.target === txnModal) closeTransactionModal();
    });

    const tabCredit = document.getElementById('tab-credit');
    const tabPayment = document.getElementById('tab-payment');
    const submitBtn = document.getElementById('btn-submit-txn');

    tabCredit.addEventListener('click', () => {
      currentEntryType = 'CREDIT_GIVEN';
      tabCredit.classList.add('active');
      tabPayment.classList.remove('active');
      submitBtn.className = 'btn btn-primary btn-credit-submit';
      document.getElementById('txn-modal-title').textContent = t('giveCreditTitle');
    });

    tabPayment.addEventListener('click', () => {
      currentEntryType = 'PAYMENT_RECEIVED';
      tabPayment.classList.add('active');
      tabCredit.classList.remove('active');
      submitBtn.className = 'btn btn-primary btn-payment-submit';
      document.getElementById('txn-modal-title').textContent = t('receivePaymentTitle');
    });

    // Quick chips
    txnModal.querySelectorAll('.chip-btn').forEach((btn) => {
      btn.addEventListener('click', () => {
        document.getElementById('txn-amount-input').value = btn.getAttribute('data-val');
      });
    });

    // Form submit
    document.getElementById('txn-modal-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const errBox = document.getElementById('txn-modal-error');
      errBox.style.display = 'none';

      const customerId = document.getElementById('txn-customer-select').value;
      const amount = parseFloat(document.getElementById('txn-amount-input').value);
      const notes = document.getElementById('txn-notes-input').value;

      if (!customerId) {
        errBox.textContent = t('pleaseSelectCustomer');
        errBox.style.display = 'block';
        return;
      }

      if (isNaN(amount) || amount <= 0) {
        errBox.textContent = t('validAmountGreaterZero');
        errBox.style.display = 'block';
        return;
      }

      const submitText = document.getElementById('btn-submit-txn-text');
      submitText.textContent = t('saving');
      submitBtn.disabled = true;

      try {
        const idempotencyKey = 'MODAL-' + Date.now() + '-' + Math.random().toString(36).substring(2, 8);
        await ledgerApi.createEntry({
          customerId: Number(customerId),
          entryType: currentEntryType,
          amount,
          notes: notes ? notes.trim() : null,
          idempotencyKey,
        });

        closeTransactionModal();
        if (typeof txnSuccessCallback === 'function') {
          txnSuccessCallback();
        } else {
          window.dispatchEvent(new CustomEvent('transactionRecorded'));
        }
      } catch (err) {
        errBox.textContent = err.data?.message || err.message || 'Transaction failed.';
        errBox.style.display = 'block';
      } finally {
        submitText.textContent = t('saveRecord');
        submitBtn.disabled = false;
      }
    });
  }

  // Expense Modal
  if (!document.getElementById('exp-modal-overlay')) {
    const expModal = document.createElement('div');
    expModal.id = 'exp-modal-overlay';
    expModal.className = 'modal-overlay';
    expModal.setAttribute('role', 'dialog');
    expModal.setAttribute('aria-modal', 'true');
    expModal.setAttribute('aria-labelledby', 'exp-modal-title');
    expModal.innerHTML = `
      <div class="modal-card">
        <div class="modal-header">
          <h2 class="modal-title" id="exp-modal-title" data-i18n="addShopExpense">${t('addShopExpense')}</h2>
          <button type="button" class="modal-close-btn" id="btn-close-exp-modal" aria-label="Close" title="Close">&times;</button>
        </div>
        <div id="exp-modal-error" class="alert-banner error" style="display: none; margin: 1rem 1.25rem 0;"></div>
        <form id="exp-modal-form" class="modal-form">
          <div class="form-group">
            <label for="exp-amount-input" class="form-label" data-i18n="amountReq">Amount (₹) *</label>
            <div class="input-with-prefix">
              <span class="input-prefix">₹</span>
              <input type="number" step="0.01" min="0.01" placeholder="0.00" class="form-input" id="exp-amount-input" required />
            </div>
          </div>

          <div class="form-group">
            <label for="exp-desc-input" class="form-label" data-i18n="descReq">Description *</label>
            <input type="text" class="form-input" id="exp-desc-input" placeholder="${t('descPlaceholder')}" data-i18n-placeholder="descPlaceholder" required />
          </div>

          <div class="form-group">
            <label for="exp-category-select" class="form-label" data-i18n="category">Category</label>
            <select class="form-select" id="exp-category-select"></select>
          </div>

          <div class="form-group">
            <label for="exp-mode-select" class="form-label" data-i18n="paymentMode">Payment Mode</label>
            <select class="form-select" id="exp-mode-select">
              <option value="CASH" data-i18n="mode_cash">${t('mode_cash')}</option>
              <option value="UPI" data-i18n="mode_upi">${t('mode_upi')}</option>
              <option value="BANK_TRANSFER" data-i18n="mode_bank">${t('mode_bank')}</option>
              <option value="CHEQUE" data-i18n="mode_cheque">${t('mode_cheque')}</option>
              <option value="OTHER" data-i18n="mode_other">${t('mode_other')}</option>
            </select>
          </div>

          <div class="form-group">
            <label for="exp-date-input" class="form-label" data-i18n="expenseDate">Expense Date</label>
            <input type="date" class="form-input" id="exp-date-input" required />
          </div>

          <div class="modal-actions">
            <button type="button" class="btn btn-secondary" id="btn-cancel-exp" data-i18n="cancel">${t('cancel')}</button>
            <button type="submit" class="btn btn-primary" id="btn-submit-exp">
              <span>✔️</span>
              <span id="btn-submit-exp-text" data-i18n="saveRecord">${t('saveRecord')}</span>
            </button>
          </div>
        </form>
      </div>
    `;
    document.body.appendChild(expModal);

    document.getElementById('btn-close-exp-modal')?.addEventListener('click', closeExpenseModal);
    document.getElementById('btn-cancel-exp')?.addEventListener('click', closeExpenseModal);
    expModal.addEventListener('click', (e) => {
      if (e.target === expModal) closeExpenseModal();
    });

    document.getElementById('exp-modal-form')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const errBox = document.getElementById('exp-modal-error');
      errBox.style.display = 'none';

      const amount = parseFloat(document.getElementById('exp-amount-input').value);
      const description = document.getElementById('exp-desc-input').value;
      const categoryId = document.getElementById('exp-category-select').value;
      const paymentMode = document.getElementById('exp-mode-select').value;
      const expenseDate = document.getElementById('exp-date-input').value;

      if (isNaN(amount) || amount <= 0) {
        errBox.textContent = t('validAmountGreaterZero');
        errBox.style.display = 'block';
        return;
      }

      const submitText = document.getElementById('btn-submit-exp-text');
      submitText.textContent = t('saving');
      const submitBtn = document.getElementById('btn-submit-exp');
      submitBtn.disabled = true;

      try {
        const idempotencyKey = 'EXP-MODAL-' + Date.now() + '-' + Math.random().toString(36).substring(2, 9);
        await expenseApi.create({
          categoryId: categoryId ? Number(categoryId) : null,
          amount,
          description: description.trim(),
          paymentMode,
          expenseDate,
          idempotencyKey,
        });

        closeExpenseModal();
        if (typeof expSuccessCallback === 'function') {
          expSuccessCallback();
        } else {
          window.dispatchEvent(new CustomEvent('transactionRecorded'));
        }
      } catch (err) {
        errBox.textContent = err.data?.message || err.message || 'Failed to record expense.';
        errBox.style.display = 'block';
      } finally {
        submitText.textContent = t('saveRecord');
        submitBtn.disabled = false;
      }
    });
  }

  // Handle languageChanged event to update modal static texts
  window.addEventListener('languageChanged', () => {
    const txnModal = document.getElementById('txn-modal-overlay');
    const expModal = document.getElementById('exp-modal-overlay');
    if (txnModal) {
      applyTranslations(txnModal);
      const title = document.getElementById('txn-modal-title');
      if (title) {
        title.textContent = currentEntryType === 'CREDIT_GIVEN' ? t('giveCreditTitle') : t('receivePaymentTitle');
      }
    }
    if (expModal) {
      applyTranslations(expModal);
    }
  });

  // Support closing modal with Escape key
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      const txnModal = document.getElementById('txn-modal-overlay');
      if (txnModal && txnModal.classList.contains('active')) {
        closeTransactionModal();
      }
      const expModal = document.getElementById('exp-modal-overlay');
      if (expModal && expModal.classList.contains('active')) {
        closeExpenseModal();
      }
    }
  });
};

export const openTransactionModal = async (customerId = null, entryType = 'CREDIT_GIVEN', onSuccess = null) => {
  initModals();
  txnSuccessCallback = onSuccess;

  const overlay = document.getElementById('txn-modal-overlay');
  const errBox = document.getElementById('txn-modal-error');
  errBox.style.display = 'none';

  document.getElementById('txn-amount-input').value = '';
  document.getElementById('txn-notes-input').value = '';

  const tabCredit = document.getElementById('tab-credit');
  const tabPayment = document.getElementById('tab-payment');

  if (entryType === 'CREDIT_GIVEN') {
    tabCredit.click();
  } else {
    tabPayment.click();
  }

  // Load customers
  const select = document.getElementById('txn-customer-select');
  select.innerHTML = `<option value="">${t('loadingCustomers')}</option>`;

  try {
    const customers = await customerApi.getAll();
    const requestedCustomer = customerId ? customers.find((c) => Number(customerId) === c.id) : null;
    if (requestedCustomer && requestedCustomer.archived) {
      alert(t('archivedCustomerNotice'));
      return;
    }

    select.innerHTML = `<option value="">-- ${t('selectCustomer')} --</option>`;
    customers.forEach((c) => {
      if (c.archived) {
        return; // Exclude archived customers from new transactions
      }
      const opt = document.createElement('option');
      opt.value = c.id;
      opt.textContent = `${c.name} (${c.phoneNumber || t('noPhone')}) — ${t('due')}: ${formatCurrency(c.outstandingBalance)}`;
      if (customerId && Number(customerId) === c.id) {
        opt.selected = true;
      }
      select.appendChild(opt);
    });

    if (customerId) {
      select.value = customerId;
    }
  } catch {
    select.innerHTML = `<option value="">${t('failedLoadCustomers')}</option>`;
  }

  overlay.classList.add('active');
  document.body.classList.add('modal-open');
  applyTranslations(overlay);
  document.getElementById('txn-amount-input').focus();
};

export const closeTransactionModal = () => {
  const overlay = document.getElementById('txn-modal-overlay');
  if (overlay) overlay.classList.remove('active');
  if (!document.querySelector('.modal-overlay.active:not(#txn-modal-overlay)')) {
    document.body.classList.remove('modal-open');
  }
};

export const openExpenseModal = async (onSuccess = null) => {
  initModals();
  expSuccessCallback = onSuccess;

  const overlay = document.getElementById('exp-modal-overlay');
  const errBox = document.getElementById('exp-modal-error');
  errBox.style.display = 'none';

  document.getElementById('exp-amount-input').value = '';
  document.getElementById('exp-desc-input').value = '';
  document.getElementById('exp-date-input').value = getBusinessCalendarDate();
  document.getElementById('exp-mode-select').value = 'CASH';

  const select = document.getElementById('exp-category-select');
  select.innerHTML = `<option value="">${t('loadingCategories')}</option>`;

  try {
    const categories = await expenseApi.getCategories();
    select.innerHTML = '';
    categories.forEach((cat) => {
      const opt = document.createElement('option');
      opt.value = cat.id;
      opt.textContent = translateCategory(cat.name);
      select.appendChild(opt);
    });
  } catch {
    select.innerHTML = `<option value="">${t('cat_general')}</option>`;
  }

  overlay.classList.add('active');
  document.body.classList.add('modal-open');
  applyTranslations(overlay);
  document.getElementById('exp-amount-input').focus();
};

export const closeExpenseModal = () => {
  const overlay = document.getElementById('exp-modal-overlay');
  if (overlay) overlay.classList.remove('active');
  if (!document.querySelector('.modal-overlay.active:not(#exp-modal-overlay)')) {
    document.body.classList.remove('modal-open');
  }
};

// Expose globally for inline buttons and nav
window.openTransactionModal = openTransactionModal;
window.closeTransactionModal = closeTransactionModal;
window.openExpenseModal = openExpenseModal;
window.closeExpenseModal = closeExpenseModal;
