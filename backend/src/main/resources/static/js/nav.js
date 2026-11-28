/**
 * Reusable Navigation & Layout Component for DukaanVoice (Vanilla JS)
 */

import { getUser, logout } from './auth.js';
import { t, getLanguage, toggleLanguage, applyTranslations } from './i18n.js';
import { initVoiceAssistant, openVoiceModal } from './voice.js';

export const renderNavigation = (activePage = 'dashboard') => {
  const user = getUser();
  const headerContainer = document.getElementById('app-header');
  const bottomNavContainer = document.getElementById('bottom-nav');

  // Initialize voice assistant modal and FAB
  if (user) {
    initVoiceAssistant();
  }

  if (headerContainer) {
    headerContainer.className = 'app-header';
    headerContainer.innerHTML = `
      <div class="header-inner container">
        <a href="index.html" class="brand-logo">
          <div class="logo-icon-wrap">🎙️</div>
          <div class="brand-text">
            <span class="brand-title">Dukaan<span class="brand-voice">Voice</span></span>
            <span class="brand-tagline" data-i18n="tagline">${t('tagline')}</span>
          </div>
        </a>

        ${
          user
            ? `
          <div class="business-badge desktop-only">
            <span>🏪</span>
            <span class="business-name">${user.businessName || t('myDukaan')}</span>
          </div>
        `
            : ''
        }

        <nav class="desktop-nav desktop-only">
          <a href="index.html" class="nav-link ${activePage === 'dashboard' ? 'active' : ''}">
            <span>📊</span>
            <span data-i18n="dashboard">${t('dashboard')}</span>
          </a>
          <a href="customers.html" class="nav-link ${activePage === 'customers' ? 'active' : ''}">
            <span>👥</span>
            <span data-i18n="customers">${t('customers')}</span>
          </a>
          <a href="expenses.html" class="nav-link ${activePage === 'expenses' ? 'active' : ''}">
            <span>🧾</span>
            <span data-i18n="expenses">${t('expenses')}</span>
          </a>
          <a href="reports.html" class="nav-link ${activePage === 'reports' ? 'active' : ''}">
            <span>📈</span>
            <span data-i18n="reports">${t('reports')}</span>
          </a>
        </nav>

        <div class="header-actions">
          <button type="button" class="btn btn-voice-assistant" id="btn-voice-nav" aria-label="${t('voiceEntry')}" title="Voice Assistant">
            <span>🎙️</span>
            <span class="btn-text" data-i18n="voiceEntry">${t('voiceEntry')}</span>
          </button>

          <button type="button" class="btn btn-quick-txn" id="btn-quick-txn" aria-label="${t('quickTxn')}" title="Record Udhaar or Jama">
            <span>➕</span>
            <span class="btn-text" data-i18n="quickTxn">${t('quickTxn')}</span>
          </button>

          <button type="button" class="btn btn-lang" id="btn-lang-toggle" aria-label="Switch Language" title="Switch Language">
            <span>🌐</span>
            <span class="lang-text" id="lang-label">${getLanguage() === 'en' ? 'हिन्दी' : 'English'}</span>
          </button>

          <button type="button" class="btn btn-logout" id="btn-logout" aria-label="${t('logout')}" title="Logout">
            <span>🚪</span>
            <span class="desktop-only" data-i18n="logout">${t('logout')}</span>
          </button>
        </div>
      </div>
    `;

    // Event listeners
    document.getElementById('btn-voice-nav')?.addEventListener('click', () => {
      openVoiceModal();
    });
    document.getElementById('btn-logout')?.addEventListener('click', () => {
      logout();
    });

    document.getElementById('btn-lang-toggle')?.addEventListener('click', () => {
      toggleLanguage();
    });

    document.getElementById('btn-quick-txn')?.addEventListener('click', () => {
      if (typeof window.openTransactionModal === 'function') {
        window.openTransactionModal();
      } else {
        window.location.href = 'add-transaction.html';
      }
    });

    window.addEventListener('languageChanged', (e) => {
      const curLang = e.detail || getLanguage();
      const label = document.getElementById('lang-label');
      if (label) label.textContent = curLang === 'en' ? 'हिन्दी' : 'English';
      applyTranslations(headerContainer);
    });
  }

  if (bottomNavContainer) {
    bottomNavContainer.className = 'bottom-nav mobile-only';
    bottomNavContainer.innerHTML = `
      <a href="index.html" class="bottom-nav-item ${activePage === 'dashboard' ? 'active' : ''}">
        <span>📊</span>
        <span data-i18n="dashboard">${t('dashboard')}</span>
      </a>
      <a href="customers.html" class="bottom-nav-item ${activePage === 'customers' ? 'active' : ''}">
        <span>👥</span>
        <span data-i18n="customers">${t('customers')}</span>
      </a>
      <button type="button" class="bottom-nav-action-btn" id="btn-bottom-add" aria-label="Add Transaction">
        ➕
      </button>
      <a href="expenses.html" class="bottom-nav-item ${activePage === 'expenses' ? 'active' : ''}">
        <span>🧾</span>
        <span data-i18n="expenses">${t('expenses')}</span>
      </a>
      <a href="reports.html" class="bottom-nav-item ${activePage === 'reports' ? 'active' : ''}">
        <span>📈</span>
        <span data-i18n="reports">${t('reports')}</span>
      </a>
    `;

    document.getElementById('btn-bottom-add')?.addEventListener('click', () => {
      if (typeof window.openTransactionModal === 'function') {
        window.openTransactionModal();
      } else {
        window.location.href = 'add-transaction.html';
      }
    });

    window.addEventListener('languageChanged', () => {
      applyTranslations(bottomNavContainer);
    });
  }
};
