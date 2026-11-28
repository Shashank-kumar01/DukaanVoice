import { requireAuth } from './auth.js';
import { renderNavigation } from './nav.js';
import { initModals, openTransactionModal } from './modals.js';
import { customerApi, ledgerApi } from './api.js';
import { formatCurrency, formatDate } from './formatters.js';
import { applyTranslations, t } from './i18n.js';

let customerId = null;
let lastCust = null;
let lastEntries = null;

if (requireAuth()) {
  document.addEventListener('DOMContentLoaded', () => {
    const urlParams = new URLSearchParams(window.location.search);
    customerId = urlParams.get('id');

    if (!customerId) {
      window.location.href = 'customers.html';
      return;
    }

    renderNavigation('customers');
    initModals();
    applyTranslations();

    // Wire up dual action buttons
    document.getElementById('btn-give-udhaar')?.addEventListener('click', () => {
      if (lastCust && lastCust.archived) {
        alert(t('archivedCustomerNotice'));
        return;
      }
      openTransactionModal(customerId, 'CREDIT_GIVEN', loadCustomerDetails);
    });

    document.getElementById('btn-receive-jama')?.addEventListener('click', () => {
      if (lastCust && lastCust.archived) {
        alert(t('archivedCustomerNotice'));
        return;
      }
      openTransactionModal(customerId, 'PAYMENT_RECEIVED', loadCustomerDetails);
    });

    document.getElementById('btn-delete-cust')?.addEventListener('click', handleDeleteCustomer);

    window.addEventListener('transactionRecorded', loadCustomerDetails);

    window.addEventListener('languageChanged', () => {
      applyTranslations();
      if (lastCust && lastEntries) {
        renderDetailsData(lastCust, lastEntries);
      } else {
        loadCustomerDetails();
      }
    });

    loadCustomerDetails();
  });
}

const loadCustomerDetails = async () => {
  const loading = document.getElementById('details-loading');
  const content = document.getElementById('details-content');
  const errBox = document.getElementById('details-error');

  errBox.style.display = 'none';

  try {
    const [cust, entries] = await Promise.all([
      customerApi.getById(customerId),
      ledgerApi.getCustomerHistory(customerId),
    ]);

    lastCust = cust;
    lastEntries = entries;

    loading.style.display = 'none';
    content.style.display = 'block';

    renderDetailsData(cust, entries);
  } catch (err) {
    errBox.textContent = t('failedLoadDetails');
    errBox.style.display = 'block';
    loading.style.display = 'none';
  }
};

const renderDetailsData = (cust, entries) => {
  if (!cust) return;

  // Handle Archived State
  const archivedBanner = document.getElementById('cust-archived-banner');
  const archivedBadge = document.getElementById('prof-archived-badge');
  const btnGive = document.getElementById('btn-give-udhaar');
  const btnReceive = document.getElementById('btn-receive-jama');
  const btnDelete = document.getElementById('btn-delete-cust');

  if (cust.archived) {
    if (archivedBanner) archivedBanner.style.display = 'flex';
    if (archivedBadge) archivedBadge.style.display = 'inline-flex';
    if (btnGive) {
      btnGive.disabled = true;
      btnGive.classList.add('btn-disabled-action');
      btnGive.setAttribute('title', t('archivedCustomerNotice'));
      btnGive.setAttribute('aria-disabled', 'true');
    }
    if (btnReceive) {
      btnReceive.disabled = true;
      btnReceive.classList.add('btn-disabled-action');
      btnReceive.setAttribute('title', t('archivedCustomerNotice'));
      btnReceive.setAttribute('aria-disabled', 'true');
    }
    if (btnDelete) {
      btnDelete.disabled = true;
      btnDelete.classList.add('btn-disabled-action');
      btnDelete.setAttribute('aria-disabled', 'true');
      btnDelete.innerHTML = `<span>📦</span> <span>${t('customerArchived')}</span>`;
    }
  } else {
    if (archivedBanner) archivedBanner.style.display = 'none';
    if (archivedBadge) archivedBadge.style.display = 'none';
    if (btnGive) {
      btnGive.disabled = false;
      btnGive.classList.remove('btn-disabled-action');
      btnGive.removeAttribute('title');
      btnGive.removeAttribute('aria-disabled');
    }
    if (btnReceive) {
      btnReceive.disabled = false;
      btnReceive.classList.remove('btn-disabled-action');
      btnReceive.removeAttribute('title');
      btnReceive.removeAttribute('aria-disabled');
    }
    if (btnDelete) {
      btnDelete.disabled = false;
      btnDelete.classList.remove('btn-disabled-action');
      btnDelete.removeAttribute('aria-disabled');
      btnDelete.innerHTML = `<span>🗑️</span> <span data-i18n="deleteCustomer">${t('deleteCustomer')}</span>`;
    }
  }

  // Populate profile
  document.getElementById('prof-avatar').textContent = (cust.name || '?').charAt(0).toUpperCase();
  document.getElementById('prof-name').textContent = cust.name;

  const phoneEl = document.getElementById('prof-phone');
  if (cust.phoneNumber) {
    phoneEl.href = `tel:${cust.phoneNumber}`;
    phoneEl.querySelector('span').textContent = cust.phoneNumber;
    phoneEl.style.display = 'inline-flex';
  } else {
    phoneEl.style.display = 'none';
  }

  const addrEl = document.getElementById('prof-address');
  if (cust.address) {
    addrEl.querySelector('span').textContent = cust.address;
    addrEl.style.display = 'inline-flex';
  } else {
    addrEl.style.display = 'none';
  }

  const notesEl = document.getElementById('prof-notes');
  if (cust.notes) {
    document.getElementById('prof-notes-text').textContent = cust.notes;
    notesEl.style.display = 'flex';
  } else {
    notesEl.style.display = 'none';
  }

  // Populate Balance Box
  const balance = Number(cust.outstandingBalance || 0);
  const hasDues = balance > 0;
  const isSettled = balance === 0;

  const balanceBox = document.getElementById('prof-balance-box');
  balanceBox.className = `balance-box ${hasDues ? 'due' : isSettled ? 'settled' : 'advance'}`;

  document.getElementById('prof-balance-label').textContent = hasDues
    ? t('owes')
    : isSettled
    ? t('settled')
    : t('advance');

  document.getElementById('prof-balance-amount').textContent = hasDues
    ? formatCurrency(balance)
    : isSettled
    ? '₹0.00'
    : formatCurrency(Math.abs(balance));

  document.getElementById('prof-balance-sub').textContent = hasDues
    ? t('pendingMoneyFromCust')
    : isSettled
    ? t('hisaabSettled')
    : t('custAdvanceBal');

  // Breakdown Row
  document.getElementById('prof-total-credit').textContent = `+${formatCurrency(cust.totalCreditGiven)}`;
  document.getElementById('prof-total-payment').textContent = `-${formatCurrency(cust.totalPaymentReceived)}`;
  document.getElementById('prof-entry-count').textContent = `${cust.transactionCount || 0} ${t('transactions')}`;

  // Populate Ledger
  document.getElementById('ledger-count-badge').textContent = `${entries ? entries.length : 0} ${t('entries')}`;

  const empty = document.getElementById('ledger-empty');
  const timeline = document.getElementById('ledger-timeline');

  if (!entries || entries.length === 0) {
    empty.style.display = 'block';
    timeline.style.display = 'none';
  } else {
    empty.style.display = 'none';
    timeline.style.display = 'flex';
    timeline.innerHTML = entries
      .map((entry) => {
        const isCredit = entry.entryType === 'CREDIT_GIVEN';
        return `
        <div class="ledger-row">
          <div class="ledger-type-indicator ${isCredit ? 'credit' : 'payment'}">
            ${isCredit ? '↗️' : '↙️'}
          </div>
          <div class="ledger-main">
            <div class="ledger-title-line">
              <span class="ledger-tag-badge">
                ${isCredit ? t('creditTag') : t('paymentTag')}
              </span>
              <span class="ledger-amount ${isCredit ? 'credit' : 'payment'}">
                ${isCredit ? '+' : '-'}${formatCurrency(entry.amount)}
              </span>
            </div>
            <p class="ledger-desc">
              ${entry.notes || (isCredit ? t('goodsOnCredit') : t('paymentReceived'))}
            </p>
            <div class="ledger-footer-meta">
              <span class="ledger-time">${formatDate(entry.transactionDate)}</span>
              ${entry.idempotencyKey ? `<span class="ledger-ref">${t('ref')} ${entry.idempotencyKey}</span>` : ''}
            </div>
          </div>
        </div>
      `;
      })
      .join('');
  }
};

const handleDeleteCustomer = async () => {
  const profName = document.getElementById('prof-name')?.textContent || '';
  if (!window.confirm(t('confirmDeleteCust', { name: profName }))) {
    return;
  }

  const errBox = document.getElementById('details-error');
  errBox.style.display = 'none';

  try {
    await customerApi.delete(customerId);
    window.location.href = 'customers.html';
  } catch (err) {
    errBox.textContent = err.data?.message || err.message || t('failedDeleteCust');
    errBox.style.display = 'block';
  }
};
