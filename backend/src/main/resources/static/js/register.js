import { register, redirectIfAuthenticated } from './auth.js';
import { applyTranslations, t } from './i18n.js';

redirectIfAuthenticated();

document.addEventListener('DOMContentLoaded', () => {
  applyTranslations();

  const form = document.getElementById('register-form');
  const errorAlert = document.getElementById('error-alert');
  const btnSubmit = document.getElementById('btn-submit');
  const btnSubmitText = document.getElementById('btn-submit-text');

  form?.addEventListener('submit', async (e) => {
    e.preventDefault();
    errorAlert.style.display = 'none';

    const fullName = document.getElementById('fullName').value.trim();
    const businessName = document.getElementById('businessName').value.trim();
    const email = document.getElementById('email').value.trim();
    const phoneNumber = document.getElementById('phoneNumber').value.trim();
    const password = document.getElementById('password').value;
    const preferredLanguage = document.getElementById('preferredLanguage').value;

    if (password.length < 6) {
      errorAlert.textContent = 'Password must be at least 6 characters.';
      errorAlert.style.display = 'block';
      return;
    }

    btnSubmit.disabled = true;
    btnSubmitText.textContent = t('saving');

    try {
      await register({
        fullName,
        businessName,
        email,
        phoneNumber,
        password,
        preferredLanguage,
      });
      window.location.href = 'index.html';
    } catch (err) {
      errorAlert.textContent = err.data?.message || err.message || 'Registration failed.';
      errorAlert.style.display = 'block';
      btnSubmit.disabled = false;
      btnSubmitText.textContent = t('completeReg');
    }
  });
});
