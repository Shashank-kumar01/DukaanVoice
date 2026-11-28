import { requireAuth } from './auth.js';
import { renderNavigation } from './nav.js';
import { initModals, openTransactionModal } from './modals.js';
import { customerApi } from './api.js';
import { formatCurrency, formatRelativeDate } from './formatters.js';
import { applyTranslations, t } from './i18n.js';

let allCustomers = [];
let currentFilter = 'ALL';

if (requireAuth()) {
  document.addEventListener('DOMContentLoaded', () => {
    renderNavigation('customers');
    initModals();
    applyTranslations();

    // Search filter
    let debounceTimer;
    document.getElementById('search-input')?.addEventListener('input', (e) => {
      clearTimeout(debounceTimer);
      debounceTimer = setTimeout(() => {
        loadCustomers(e.target.value.trim());
      }, 250);
    });

    // Tab buttons
    const tabs = document.querySelectorAll('.filter-tab');
    tabs.forEach((tab) => {
      tab.addEventListener('click', () => {
        tabs.forEach((t) => t.classList.remove('active'));
        tab.classList.add('active');
        currentFilter = tab.getAttribute('data-tab');
        renderCustomerCards();
      });
    });

    window.addEventListener('transactionRecorded', () => loadCustomers());

    window.addEventListener('languageChanged', () => {
      applyTranslations();
      renderCustomerCards();
    });

    loadCustomers();
  });
}

const loadCustomers = async (search = '') => {
  const loading = document.getElementById('customers-loading');
  const empty = document.getElementById('customers-empty');
  const grid = document.getElementById('customer-grid');
  const errBox = document.getElementById('customers-error');

  loading.style.display = 'flex';
  empty.style.display = 'none';
  grid.style.display = 'none';
  errBox.style.display = 'none';

  try {
    allCustomers = await customerApi.getAll(search);
    renderCustomerCards();
  } catch (err) {
    errBox.textContent = t('failedLoadCustomers');
    errBox.style.display = 'block';
  } finally {
    loading.style.display = 'none';
  }
};

const renderCustomerCards = () => {
  const empty = document.getElementById('customers-empty');
  const grid = document.getElementById('customer-grid');

  const filtered = allCustomers.filter((c) => {
    const bal = Number(c.outstandingBalance || 0);
    if (currentFilter === 'DUES') return bal > 0;
    if (currentFilter === 'SETTLED') return bal === 0;
    return true;
  });

  // Update tab counts with localized labels
  const tabAll = document.getElementById('tab-all');
  const tabDues = document.getElementById('tab-dues');
  const tabSettled = document.getElementById('tab-settled');

  if (tabAll) tabAll.textContent = `${t('filterAll')} (${allCustomers.length})`;
  if (tabDues) tabDues.textContent = `${t('filterDues')} (${allCustomers.filter((c) => Number(c.outstandingBalance) > 0).length})`;
  if (tabSettled) tabSettled.textContent = `${t('filterSettled')} (${allCustomers.filter((c) => Number(c.outstandingBalance) === 0).length})`;

  if (filtered.length === 0) {
    empty.style.display = 'block';
    grid.style.display = 'none';
    return;
  }

  empty.style.display = 'none';
  grid.style.display = 'grid';

  grid.innerHTML = filtered
    .map((cust) => {
      const balance = Number(cust.outstandingBalance || 0);
      const hasDues = balance > 0;
      const isSettled = balance === 0;

      return `
      <div class="customer-card" onclick="window.location.href='customer-details.html?id=${cust.id}'">
        <div class="customer-card-header">
          <div class="customer-avatar">${(cust.name || '?').charAt(0).toUpperCase()}</div>
          <div class="customer-main-info">
            <h3 class="customer-name">${cust.name}</h3>
            ${
              cust.phoneNumber
                ? `<span class="customer-meta">📞 <span>${cust.phoneNumber}</span></span>`
                : `<span class="customer-meta muted">${t('noPhone')}</span>`
            }
          </div>

          <div class="customer-balance-block">
            <span class="balance-badge ${hasDues ? 'due' : isSettled ? 'settled' : 'advance'}">
              ${hasDues ? formatCurrency(balance) : isSettled ? t('settled') : `${formatCurrency(Math.abs(balance))} ${t('advance')}`}
            </span>
            <span class="balance-status-label">
              ${hasDues ? t('owes') : isSettled ? t('settled') : t('advance')}
            </span>
          </div>
        </div>

        ${cust.address ? `<div class="customer-address-line">📍 <span>${cust.address}</span></div>` : ''}

        <div class="customer-card-footer">
          <span class="customer-last-activity">
            🕒 <span>${cust.lastTransactionDate ? `${t('lastTxn')} ${formatRelativeDate(cust.lastTransactionDate)}` : t('noTxns')}</span>
          </span>

          <div class="card-quick-actions" onclick="event.stopPropagation()">
            ${cust.archived ? `<span class="archived-badge">${t('archivedBadge')}</span>` : `
            <button type="button" class="btn-quick-credit" data-id="${cust.id}">
              ↗️ <span>${t('quickCreditBtn')}</span>
            </button>
            <button type="button" class="btn-quick-payment" data-id="${cust.id}">
              ↙️ <span>${t('quickPaymentBtn')}</span>
            </button>`}
            <span class="chevron-nav">➔</span>
          </div>
        </div>
      </div>
    `;
    })
    .join('');

  // Attach quick credit and payment listeners
  grid.querySelectorAll('.btn-quick-credit').forEach((btn) => {
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      const id = btn.getAttribute('data-id');
      openTransactionModal(id, 'CREDIT_GIVEN', () => loadCustomers(document.getElementById('search-input')?.value || ''));
    });
  });

  grid.querySelectorAll('.btn-quick-payment').forEach((btn) => {
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      const id = btn.getAttribute('data-id');
      openTransactionModal(id, 'PAYMENT_RECEIVED', () => loadCustomers(document.getElementById('search-input')?.value || ''));
    });
  });
};
