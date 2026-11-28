import { requireAuth } from './auth.js';
import { renderNavigation } from './nav.js';
import { initModals } from './modals.js';
import { customerApi } from './api.js';
import { applyTranslations, t } from './i18n.js';

if (requireAuth()) {
  document.addEventListener('DOMContentLoaded', () => {
    renderNavigation('customers');
    initModals();
    applyTranslations();

    window.addEventListener('languageChanged', () => {
      applyTranslations();
    });

    const form = document.getElementById('add-customer-form');
    const errBox = document.getElementById('form-error');
    const btnSubmit = document.getElementById('btn-submit');
    const btnSubmitText = document.getElementById('btn-submit-text');

    form?.addEventListener('submit', async (e) => {
      e.preventDefault();
      errBox.style.display = 'none';

      const name = document.getElementById('cust-name').value.trim();
      const phoneNumber = document.getElementById('cust-phone').value.trim();
      const address = document.getElementById('cust-address').value.trim();
      const notes = document.getElementById('cust-notes').value.trim();

      if (!name) {
        errBox.textContent = t('customerNameReqErr');
        errBox.style.display = 'block';
        return;
      }

      btnSubmit.disabled = true;
      btnSubmitText.textContent = t('saving');

      try {
        const created = await customerApi.create({
          name,
          phoneNumber: phoneNumber || null,
          address: address || null,
          notes: notes || null,
        });

        window.location.href = `customer-details.html?id=${created.id}`;
      } catch (err) {
        errBox.textContent = err.data?.message || err.message || 'Failed to add customer.';
        errBox.style.display = 'block';
        btnSubmit.disabled = false;
        btnSubmitText.textContent = t('saveCustomer');
      }
    });
  });
}
