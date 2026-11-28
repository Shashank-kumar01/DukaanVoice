import { login, redirectIfAuthenticated } from './auth.js';
import { applyTranslations, toggleLanguage, getLanguage, t } from './i18n.js';

// Redirect if already logged in
redirectIfAuthenticated();

document.addEventListener('DOMContentLoaded', () => {
  applyTranslations();

  const urlParams = new URLSearchParams(window.location.search);
  const errorAlert = document.getElementById('error-alert');
  if (urlParams.get('expired') === 'true') {
    errorAlert.textContent = t('sessionExpired');
    errorAlert.style.display = 'block';
  }

  // Demo fill
  document.getElementById('btn-fill-demo')?.addEventListener('click', () => {
    document.getElementById('email').value = 'ramesh.kirana@example.com';
    document.getElementById('password').value = 'Password@123';
    errorAlert.style.display = 'none';
  });

  // Language toggle button in footer
  const btnLang = document.getElementById('btn-toggle-lang');
  if (btnLang) {
    btnLang.textContent = getLanguage() === 'en' ? 'हिन्दी में बदलें' : 'Switch to English';
    btnLang.addEventListener('click', () => {
      const next = toggleLanguage();
      btnLang.textContent = next === 'en' ? 'हिन्दी में बदलें' : 'Switch to English';
      applyTranslations();
    });
  }

  window.addEventListener('languageChanged', (e) => {
    const lang = e.detail || getLanguage();
    if (btnLang) {
      btnLang.textContent = lang === 'en' ? 'हिन्दी में बदलें' : 'Switch to English';
    }
    applyTranslations();
  });

  // Form submit
  const form = document.getElementById('login-form');
  const btnSubmit = document.getElementById('btn-submit');
  const btnSubmitText = document.getElementById('btn-submit-text');

  form?.addEventListener('submit', async (e) => {
    e.preventDefault();
    errorAlert.style.display = 'none';

    const email = document.getElementById('email').value.trim();
    const password = document.getElementById('password').value;

    btnSubmit.disabled = true;
    btnSubmitText.textContent = t('loggingIn');

    try {
      await login(email, password);
      const from = urlParams.get('from');
      window.location.href = from ? decodeURIComponent(from) : 'index.html';
    } catch (err) {
      errorAlert.textContent = err.data?.message || err.message || t('invalidCreds');
      errorAlert.style.display = 'block';
      btnSubmit.disabled = false;
      btnSubmitText.textContent = t('loginTitle');
    }
  });
});
