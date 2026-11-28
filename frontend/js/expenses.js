import { requireAuth } from './auth.js';
import { renderNavigation } from './nav.js';
import { initModals, openExpenseModal } from './modals.js';
import { expenseApi } from './api.js';
import { formatCurrency, formatShortDate } from './formatters.js';
import { applyTranslations, t, translateCategory, translatePaymentMode } from './i18n.js';

let lastExpenses = [];

if (requireAuth()) {
  document.addEventListener('DOMContentLoaded', () => {
    renderNavigation('expenses');
    initModals();
    applyTranslations();

    document.getElementById('btn-open-expense')?.addEventListener('click', () => {
      openExpenseModal(loadExpenses);
    });

    document.getElementById('btn-empty-add-exp')?.addEventListener('click', () => {
      openExpenseModal(loadExpenses);
    });

    const startInput = document.getElementById('filter-start-date');
    const endInput = document.getElementById('filter-end-date');
    const resetBtn = document.getElementById('btn-reset-filter');

    const handleFilterChange = () => {
      const start = startInput.value;
      const end = endInput.value;
      if (start || end) {
        resetBtn.style.display = 'inline-block';
      } else {
        resetBtn.style.display = 'none';
      }
      loadExpenses(start, end);
    };

    startInput?.addEventListener('change', handleFilterChange);
    endInput?.addEventListener('change', handleFilterChange);

    resetBtn?.addEventListener('click', () => {
      startInput.value = '';
      endInput.value = '';
      resetBtn.style.display = 'none';
      loadExpenses();
    });

    window.addEventListener('transactionRecorded', () => loadExpenses());

    window.addEventListener('languageChanged', () => {
      applyTranslations();
      renderExpenseList(lastExpenses);
    });

    loadExpenses();
  });
}

const loadExpenses = async (startDate = '', endDate = '') => {
  const loading = document.getElementById('expenses-loading');
  const empty = document.getElementById('expenses-empty');
  const list = document.getElementById('expenses-list');
  const errBox = document.getElementById('expenses-error');

  loading.style.display = 'flex';
  empty.style.display = 'none';
  list.style.display = 'none';
  errBox.style.display = 'none';

  try {
    const expenses = await expenseApi.getAll(startDate, endDate);
    lastExpenses = expenses || [];
    renderExpenseList(lastExpenses);
  } catch (err) {
    loading.style.display = 'none';
    errBox.textContent = t('failedLoadExpenses');
    errBox.style.display = 'block';
  } finally {
    loading.style.display = 'none';
  }
};

const renderExpenseList = (expenses) => {
  const empty = document.getElementById('expenses-empty');
  const list = document.getElementById('expenses-list');
  const totalValEl = document.getElementById('total-expense-val');
  const totalCountEl = document.getElementById('total-expense-count');

  if (!expenses) expenses = [];

  const total = expenses.reduce((sum, item) => sum + Number(item.amount || 0), 0);
  if (totalValEl) totalValEl.textContent = formatCurrency(total);
  if (totalCountEl) totalCountEl.textContent = `${expenses.length} ${t('itemsRecorded')}`;

  if (expenses.length === 0) {
    if (empty) empty.style.display = 'block';
    if (list) list.style.display = 'none';
    return;
  }

  if (empty) empty.style.display = 'none';
  if (list) {
    list.style.display = 'flex';
    list.innerHTML = expenses
      .map(
        (item) => `
      <div class="expense-item-row">
        <div class="expense-icon-badge">🧾</div>
        <div class="expense-main-info">
          <div class="expense-title-line">
            <h4 class="expense-desc">${item.description}</h4>
            <span class="expense-amount">-${formatCurrency(item.amount)}</span>
          </div>
          <div class="expense-meta-tags">
            <span class="tag-category">${translateCategory(item.categoryName)}</span>
            <span class="tag-payment-mode">${translatePaymentMode(item.paymentMode)}</span>
            <span class="expense-date">📅 <span>${formatShortDate(item.expenseDate)}</span></span>
          </div>
        </div>
        <button type="button" class="btn-icon-delete" data-id="${item.id}" title="${t('delete')}">🗑️</button>
      </div>
    `
      )
      .join('');

    // Attach delete handlers
    list.querySelectorAll('.btn-icon-delete').forEach((btn) => {
      btn.addEventListener('click', async () => {
        const id = btn.getAttribute('data-id');
        if (!window.confirm(t('deleteExpenseConfirm'))) return;
        try {
          await expenseApi.delete(id);
          const start = document.getElementById('filter-start-date')?.value;
          const end = document.getElementById('filter-end-date')?.value;
          loadExpenses(start, end);
        } catch {
          const errBox = document.getElementById('expenses-error');
          if (errBox) {
            errBox.textContent = t('failedDeleteExp');
            errBox.style.display = 'block';
          }
        }
      });
    });
  }
};
