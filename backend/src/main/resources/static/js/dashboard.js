import { requireAuth } from './auth.js';
import { renderNavigation } from './nav.js';
import { initModals, openTransactionModal, openExpenseModal } from './modals.js';
import { dashboardApi } from './api.js';
import { formatCurrency, formatRelativeDate } from './formatters.js';
import { applyTranslations, t } from './i18n.js';

let lastStats = null;

if (requireAuth()) {
  document.addEventListener('DOMContentLoaded', () => {
    renderNavigation('dashboard');
    initModals();
    applyTranslations();

    // Wire up quick tile actions
    document.getElementById('tile-give-credit')?.addEventListener('click', () => {
      openTransactionModal(null, 'CREDIT_GIVEN', loadDashboard);
    });

    document.getElementById('tile-receive-payment')?.addEventListener('click', () => {
      openTransactionModal(null, 'PAYMENT_RECEIVED', loadDashboard);
    });

    document.getElementById('tile-add-expense')?.addEventListener('click', () => {
      openExpenseModal(loadDashboard);
    });

    window.addEventListener('transactionRecorded', loadDashboard);

    window.addEventListener('languageChanged', () => {
      applyTranslations();
      if (lastStats) {
        renderDashboardData(lastStats);
      } else {
        loadDashboard();
      }
    });

    loadDashboard();
  });
}

const loadDashboard = async () => {
  const errBox = document.getElementById('dashboard-error');
  errBox.style.display = 'none';

  try {
    const stats = await dashboardApi.getStats();
    lastStats = stats;
    renderDashboardData(stats);
  } catch (err) {
    errBox.textContent = t('dashboardError');
    errBox.style.display = 'block';
  }
};

const renderDashboardData = (stats) => {
  if (!stats) return;

  // Render Stats
  document.getElementById('stat-total-receivable').textContent = formatCurrency(stats.totalReceivable);
  document.getElementById('stat-dues-count').textContent = `${stats.customersWithDuesCount || 0} ${t('duesCountSuffix')}`;
  document.getElementById('stat-total-customers').textContent = `${stats.totalCustomers || 0} ${t('totalCustSuffix')}`;

  document.getElementById('stat-today-credit').textContent = formatCurrency(stats.todayCreditGiven);
  document.getElementById('stat-today-payment').textContent = formatCurrency(stats.todayPaymentReceived);
  document.getElementById('stat-today-expenses').textContent = formatCurrency(stats.todayExpenses);

  // Render Top Debtors
  const debtorsLoading = document.getElementById('debtors-loading');
  const debtorsEmpty = document.getElementById('debtors-empty');
  const debtorList = document.getElementById('debtor-list');

  debtorsLoading.style.display = 'none';

  if (!stats.topDebtors || stats.topDebtors.length === 0) {
    debtorsEmpty.style.display = 'block';
    debtorList.style.display = 'none';
  } else {
    debtorsEmpty.style.display = 'none';
    debtorList.style.display = 'flex';
    debtorList.innerHTML = stats.topDebtors
      .map(
        (c) => `
      <a href="customer-details.html?id=${c.id}" class="debtor-item">
        <div class="debtor-avatar">${(c.name || '?').charAt(0).toUpperCase()}</div>
        <div class="debtor-details">
          <h4 class="debtor-name">${c.name}</h4>
          <span class="debtor-phone">${c.phoneNumber || t('noPhone')}</span>
        </div>
        <div class="debtor-balance-col">
          <span class="badge-due">${formatCurrency(c.outstandingBalance)}</span>
          <span class="balance-hint">${t('due')}</span>
        </div>
      </a>
    `
      )
      .join('');
  }

  // Render Recent Transactions
  const txnsLoading = document.getElementById('txns-loading');
  const txnsEmpty = document.getElementById('txns-empty');
  const timelineList = document.getElementById('timeline-list');

  txnsLoading.style.display = 'none';

  if (!stats.recentTransactions || stats.recentTransactions.length === 0) {
    txnsEmpty.style.display = 'block';
    timelineList.style.display = 'none';
  } else {
    txnsEmpty.style.display = 'none';
    timelineList.style.display = 'flex';
    timelineList.innerHTML = stats.recentTransactions
      .map((tx) => {
        const isCredit = tx.entryType === 'CREDIT_GIVEN';
        return `
        <div class="timeline-item">
          <div class="timeline-badge ${isCredit ? 'credit' : 'payment'}">
            ${isCredit ? '↗️' : '↙️'}
          </div>
          <div class="timeline-content">
            <div class="timeline-top">
              <h4 class="timeline-customer">${tx.customerName}</h4>
              <span class="timeline-amount ${isCredit ? 'credit' : 'payment'}">
                ${isCredit ? '+' : '-'}${formatCurrency(tx.amount)}
              </span>
            </div>
            <div class="timeline-bottom">
              <span class="timeline-notes">${tx.notes || (isCredit ? t('goodsOnCredit') : t('paymentReceived'))}</span>
              <span class="timeline-date">${formatRelativeDate(tx.transactionDate)}</span>
            </div>
          </div>
        </div>
      `;
      })
      .join('');
  }
};
