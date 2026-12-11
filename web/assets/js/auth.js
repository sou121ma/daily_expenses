/**
 * Your Expenses (Classic Website) — Shared Mobile Login & Theme Controller
 */
(function () {
  'use strict';

  function syncThemeIcons() {
    const isDark = document.documentElement.getAttribute('data-theme') === 'dark';
    const sun = document.getElementById('themeIconSun');
    const moon = document.getElementById('themeIconMoon');
    const label = document.getElementById('themeLabel');
    if (sun) sun.style.display = isDark ? 'none' : 'block';
    if (moon) moon.style.display = isDark ? 'block' : 'none';
    if (label) label.textContent = isDark ? 'Light' : 'Dark';
  }

  function toggleTheme() {
    const current = document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light';
    const next = current === 'dark' ? 'light' : 'dark';
    document.documentElement.setAttribute('data-theme', next);
    localStorage.setItem('ye_theme', next);
    syncThemeIcons();
  }

  function showError(msg) {
    const box = document.getElementById('loginErrorBox');
    if (!box) return;
    box.textContent = msg;
    box.style.display = 'block';
  }

  function clearError() {
    const box = document.getElementById('loginErrorBox');
    if (!box) return;
    box.textContent = '';
    box.style.display = 'none';
  }

  document.addEventListener('DOMContentLoaded', function () {
    syncThemeIcons();
    document.getElementById('themeToggleBtn')?.addEventListener('click', toggleTheme);

    const form = document.getElementById('mobileLoginForm');
    const input = document.getElementById('loginMobileInput');
    const btn = document.getElementById('loginSubmitBtn');

    input?.addEventListener('input', function () {
      const cleaned = input.value.replace(/\D+/g, '').slice(0, 10);
      if (input.value !== cleaned) {
        input.value = cleaned;
      }
      clearError();
    });

    form?.addEventListener('submit', async function (event) {
      event.preventDefault();
      clearError();

      const digits = (input ? input.value : '').replace(/\D+/g, '');
      if (!/^\d{10}$/.test(digits)) {
        showError('অনুগ্রহ করে সঠিক 10-digit Mobile Number দিন (Please enter a valid 10-digit mobile number).');
        input?.focus();
        return;
      }

      if (btn) {
        btn.disabled = true;
      }

      try {
        const formData = new FormData(form);
        formData.set('mobile_number', digits);

        const res = await fetch(form.action, {
          method: 'POST',
          body: formData,
          credentials: 'same-origin',
          cache: 'no-store',
          headers: {
            'Accept': 'application/json',
            'X-Requested-With': 'XMLHttpRequest'
          }
        });

        let json = null;
        try {
          json = await res.json();
        } catch (_e) {
          json = null;
        }

        if (res.ok && json && json.ok) {
          window.location.href = json.redirectUrl || window.location.href;
          return;
        }

        showError((json && json.error) ? json.error : 'Login failed. Please try again.');
      } catch (_err) {
        showError('Network error while logging in. Please check your connection and try again.');
      } finally {
        if (btn) {
          btn.disabled = false;
        }
      }
    });
  });
})();
