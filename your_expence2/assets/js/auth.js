/* ==========================================================================
   Your Expenses 2.0 — Welcome / Login & Onboarding Interactive Controller
   ========================================================================== */

(function () {
  'use strict';

  const A = window.YE2Anim;

  function initLoginForm() {
    const form = document.getElementById('mobileLoginForm');
    const input = document.getElementById('loginMobileInput');
    const btn = document.getElementById('loginSubmitBtn');
    const errBox = document.getElementById('loginErrorBox');

    if (!form || !input) return;

    input.addEventListener('input', function () {
      const cleaned = input.value.replace(/\D+/g, '').slice(0, 10);
      if (input.value !== cleaned) input.value = cleaned;
      if (errBox) errBox.style.display = 'none';
    });

    form.addEventListener('submit', function (ev) {
      ev.preventDefault();
      const digits = (input.value || '').replace(/\D+/g, '');
      if (digits.length !== 10) {
        if (errBox) {
          errBox.textContent = 'অনুগ্রহ করে সঠিক 10-digit Mobile Number দিন।';
          errBox.style.display = 'block';
        }
        input.focus();
        return;
      }

      if (btn) btn.disabled = true;
      if (errBox) errBox.style.display = 'none';

      const fd = new FormData(form);
      fd.set('mobile_number', digits);

      fetch(form.action + (form.action.indexOf('?') === -1 ? '?' : '&') + '_t=' + Date.now(), {
        method: 'POST',
        body: fd,
        credentials: 'same-origin',
        cache: 'no-store',
        headers: {
          Accept: 'application/json',
          'X-Requested-With': 'XMLHttpRequest',
        },
      })
        .then(function (res) {
          return res.json().catch(function () {
            return { ok: false, error: 'Server returned an unexpected response.' };
          });
        })
        .then(function (resp) {
          if (resp && resp.ok) {
            window.location.href = resp.redirectUrl || window.location.href;
          } else {
            if (btn) btn.disabled = false;
            if (errBox) {
              errBox.textContent = (resp && resp.error) || 'Login failed. Please try again.';
              errBox.style.display = 'block';
            }
          }
        })
        .catch(function () {
          // Graceful fallback to standard form submission
          form.submit();
        });
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    if (A) {
      A.initThemeToggle();
      A.initMobileNav();
      A.initParticles();
      A.bindMagneticButtons();
      A.runPageReveals();
    }
    initLoginForm();
  });
})();
