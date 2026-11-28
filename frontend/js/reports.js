import { requireAuth } from './auth.js';
import { renderNavigation } from './nav.js';
import { initModals } from './modals.js';
import { reportApi } from './api.js';
import { formatCurrency, formatShortDate } from './formatters.js';
import { applyTranslations, t } from './i18n.js';

let currentDate = new Date().toISOString().split('T')[0];
let lastSummary = null;

if (requireAuth()) {
  document.addEventListener('DOMContentLoaded', () => {
    renderNavigation('reports');
    initModals();
    applyTranslations();

    const dateInput = document.getElementById('report-date-input');
    dateInput.value = currentDate;

    dateInput.addEventListener('change', (e) => {
      currentDate = e.target.value;
      loadDailyReport(currentDate);
    });

    document.getElementById('btn-prev-day')?.addEventListener('click', () => {
      const d = new Date(currentDate);
      d.setDate(d.getDate() - 1);
      currentDate = d.toISOString().split('T')[0];
      dateInput.value = currentDate;
      loadDailyReport(currentDate);
    });

    document.getElementById('btn-next-day')?.addEventListener('click', () => {
      const d = new Date(currentDate);
      d.setDate(d.getDate() + 1);
      currentDate = d.toISOString().split('T')[0];
      dateInput.value = currentDate;
      loadDailyReport(currentDate);
    });

    window.addEventListener('languageChanged', () => {
      applyTranslations();
      if (lastSummary) {
        renderReportData(lastSummary, currentDate);
      } else {
        loadDailyReport(currentDate);
      }
    });

    loadDailyReport(currentDate);
  });
}

const loadDailyReport = async (date) => {
  const loading = document.getElementById('reports-loading');
  const card = document.getElementById('report-card');
  const errBox = document.getElementById('reports-error');

  loading.style.display = 'flex';
  card.style.display = 'none';
  errBox.style.display = 'none';

  try {
    const summary = await reportApi.getDailySummary(date);
    lastSummary = summary;

    loading.style.display = 'none';
    card.style.display = 'block';

    renderReportData(summary, date);
  } catch (err) {
    loading.style.display = 'none';
    errBox.textContent = t('failedLoadReport');
    errBox.style.display = 'block';
  }
};

const renderReportData = (summary, date) => {
  if (!summary) return;

  const isToday = date === new Date().toISOString().split('T')[0];
  document.getElementById('report-banner-date').textContent = `${isToday ? t('today') + ', ' : ''}${formatShortDate(date)}`;

  const netCashflow = Number(summary.netCashflow || 0);
  const isPositive = netCashflow >= 0;

  const callout = document.getElementById('cashflow-callout');
  callout.className = `cashflow-callout ${isPositive ? 'positive' : 'negative'}`;

  document.getElementById('callout-icon').textContent = isPositive ? '📈' : '📉';
  document.getElementById('callout-amount').textContent = `${isPositive ? '+' : ''}${formatCurrency(netCashflow)}`;
  document.getElementById('callout-sub').textContent = `(${t('todayPayment')}: ${formatCurrency(
    summary.paymentReceived || 0
  )} - ${t('todayExpenses')}: ${formatCurrency(summary.expenses || 0)})`;

  document.getElementById('rep-credit-val').textContent = `+${formatCurrency(summary.creditGiven || 0)}`;
  document.getElementById('rep-credit-sub').textContent = `${summary.creditGivenCount || 0} ${t('creditEntriesSuffix')}`;

  document.getElementById('rep-payment-val').textContent = `+${formatCurrency(summary.paymentReceived || 0)}`;
  document.getElementById('rep-payment-sub').textContent = `${summary.paymentReceivedCount || 0} ${t('paymentsCollectedSuffix')}`;

  document.getElementById('rep-expense-val').textContent = `-${formatCurrency(summary.expenses || 0)}`;
  document.getElementById('rep-expense-sub').textContent = `${summary.expensesCount || 0} ${t('expenseEntriesSuffix')}`;

  document.getElementById('rep-active-val').textContent = summary.activeCustomersCount || 0;

  document.getElementById('rep-formula-text').textContent = t('formulaText', {
    payment: formatCurrency(summary.paymentReceived || 0),
    expense: formatCurrency(summary.expenses || 0),
    net: formatCurrency(netCashflow),
  });
};
