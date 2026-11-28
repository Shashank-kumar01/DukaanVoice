import { requireAuth } from './auth.js';
import { renderNavigation } from './nav.js';
import { initModals } from './modals.js';
import { customerApi, ledgerApi } from './api.js';
import { formatCurrency } from './formatters.js';
import { applyTranslations, t } from './i18n.js';

let currentEntryType = 'CREDIT_GIVEN';

if (requireAuth()) {
  document.addEventListener('DOMContentLoaded', async () => {
    renderNavigation('dashboard');
    initModals();
    applyTranslations();

    window.addEventListener('languageChanged', () => {
      applyTranslations();
      loadCustomers();
    });

    const tabCredit = document.getElementById('tab-credit');
    const tabPayment = document.getElementById('tab-payment');
    const btnSubmit = document.getElementById('btn-submit');
    const select = document.getElementById('cust-select');

    tabCredit?.addEventListener('click', () => {
      currentEntryType = 'CREDIT_GIVEN';
      tabCredit.classList.add('active');
      tabPayment.classList.remove('active');
      btnSubmit.className = 'btn btn-primary btn-credit-submit';
    });

    tabPayment?.addEventListener('click', () => {
      currentEntryType = 'PAYMENT_RECEIVED';
      tabPayment.classList.add('active');
      tabCredit.classList.remove('active');
      btnSubmit.className = 'btn btn-primary btn-payment-submit';
    });

    const loadCustomers = async () => {
      try {
        const customers = await customerApi.getAll();
        select.innerHTML = `<option value="">-- ${t('selectCustomer')} --</option>` + customers
          .filter((c) => !c.archived)
          .map(
            (c) =>
              `<option value="${c.id}">${c.name} (${c.phoneNumber || t('noPhone')}) — ${t('due')}: ${formatCurrency(c.outstandingBalance)}</option>`
          )
          .join('');
      } catch {
        select.innerHTML = `<option value="">${t('failedLoadCustomers')}</option>`;
      }
    };

    await loadCustomers();

    // Handle submit
    const form = document.getElementById('add-txn-form');
    const errBox = document.getElementById('form-error');
    const btnSubmitText = document.getElementById('btn-submit-text');

    form?.addEventListener('submit', async (e) => {
      e.preventDefault();
      errBox.style.display = 'none';

      const customerId = select.value;
      const amount = parseFloat(document.getElementById('txn-amount').value);
      const notes = document.getElementById('txn-notes').value.trim();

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

      btnSubmit.disabled = true;
      btnSubmitText.textContent = t('saving');

      try {
        const idempotencyKey = 'PAGE-' + Date.now() + '-' + Math.random().toString(36).substring(2, 8);
        await ledgerApi.createEntry({
          customerId: Number(customerId),
          entryType: currentEntryType,
          amount,
          notes: notes || null,
          idempotencyKey,
        });

        window.location.href = `customer-details.html?id=${customerId}`;
      } catch (err) {
        errBox.textContent = err.data?.message || err.message || 'Transaction failed.';
        errBox.style.display = 'block';
        btnSubmit.disabled = false;
        btnSubmitText.textContent = t('saveRecord');
      }
    });
  });
}
