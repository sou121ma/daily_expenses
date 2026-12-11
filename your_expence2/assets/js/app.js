/* ==========================================================================
   Your Expenses 2.0 — Public Dashboard Interactive & Animation Engine
   - Particle Starfield Canvas (60fps mobile-aware, respects reduced motion)
   - GSAP + ScrollTrigger Entrance & Scroll Animations
   - Animated KPI Counters & Subtle 3D Card Tilt
   - Dynamic Monthly Expense Cards + Explore Month Animated Modal
   - Chart.js 4 Dynamic Theme-Aware Financial Analytics
   - Live AJAX Sync without Page Reload
   ========================================================================== */

(function () {
  'use strict';

  const prefersReduced =
    window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  let currentPayload = window.__YE2_INITIAL__ || null;
  let activeMonth = null;
  let modalViewMode = 'cards';
  let charts = {
    monthly: null,
    category: null,
    overview: null,
  };

  /* ------------------------------------------------------------------------
     Utility Helpers (XSS-Safe Escaping & Indian Rupee Formatting)
     ------------------------------------------------------------------------ */
  function escapeHtml(val) {
    return String(val ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function formatINR(num) {
    const n = Number(num) || 0;
    const isInt = Math.abs(n - Math.round(n)) < 0.005;
    try {
      return (
        '₹' +
        n.toLocaleString('en-IN', {
          minimumFractionDigits: isInt ? 0 : 2,
          maximumFractionDigits: 2,
        })
      );
    } catch (e) {
      return '₹' + (isInt ? Math.round(n) : n.toFixed(2));
    }
  }

  function showToast(title, message, type) {
    const stack = document.getElementById('toastStack');
    if (!stack) return;
    const el = document.createElement('div');
    el.className = 'toast ' + (type || 'info');
    el.innerHTML =
      '<h5>' + escapeHtml(title) + '</h5><p>' + escapeHtml(message) + '</p>';
    stack.appendChild(el);
    window.setTimeout(function () {
      el.style.opacity = '0';
      el.style.transform = 'translateX(24px)';
      el.style.transition = 'opacity 240ms ease, transform 240ms ease';
      window.setTimeout(function () {
        if (el.parentNode) el.parentNode.removeChild(el);
      }, 260);
    }, 3600);
  }

  function animateCounter(el, target, isCurrency) {
    if (!el) return;
    const end = Number(target) || 0;
    if (prefersReduced) {
      el.textContent = isCurrency ? formatINR(end) : String(Math.round(end));
      return;
    }
    const duration = 850;
    const startTime = performance.now();
    function tick(now) {
      const t = Math.min(1, (now - startTime) / duration);
      const eased = 1 - Math.pow(1 - t, 3);
      const val = end * eased;
      el.textContent = isCurrency ? formatINR(val) : String(Math.round(val));
      if (t < 1) {
        requestAnimationFrame(tick);
      } else {
        el.textContent = isCurrency ? formatINR(end) : String(Math.round(end));
      }
    }
    requestAnimationFrame(tick);
  }

  /* ------------------------------------------------------------------------
     Theme Switcher (Dark Default + Light Mode)
     ------------------------------------------------------------------------ */
  function syncThemeIcons(theme) {
    const sun = document.getElementById('themeIconSun');
    const moon = document.getElementById('themeIconMoon');
    if (sun && moon) {
      sun.style.display = theme === 'dark' ? 'block' : 'none';
      moon.style.display = theme === 'light' ? 'block' : 'none';
    }
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) {
      metaTheme.setAttribute('content', theme === 'dark' ? '#050816' : '#f2f5ff');
    }
  }

  function initThemeToggle() {
    const btn = document.getElementById('themeToggle');
    const current = document.documentElement.getAttribute('data-theme') || 'dark';
    syncThemeIcons(current);
    if (!btn) return;
    btn.addEventListener('click', function () {
      const next =
        document.documentElement.getAttribute('data-theme') === 'light'
          ? 'dark'
          : 'light';
      document.documentElement.setAttribute('data-theme', next);
      try {
        localStorage.setItem('ye2_theme', next);
      } catch (e) {}
      syncThemeIcons(next);
      if (currentPayload && currentPayload.ok) {
        renderCharts(currentPayload);
      }
    });
  }

  /* ------------------------------------------------------------------------
     Mobile Drawer & Nav Active Link Highlighting
     ------------------------------------------------------------------------ */
  function initMobileMenu() {
    const toggle = document.getElementById('mobileMenuBtn');
    const drawer = document.getElementById('mobileDrawer');
    if (!toggle || !drawer) return;

    function setOpen(open) {
      drawer.classList.toggle('open', open);
      toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
    }

    toggle.addEventListener('click', function () {
      setOpen(!drawer.classList.contains('open'));
    });

    drawer.querySelectorAll('a').forEach(function (link) {
      link.addEventListener('click', function () {
        setOpen(false);
      });
    });

    document.addEventListener('click', function (ev) {
      if (
        drawer.classList.contains('open') &&
        !drawer.contains(ev.target) &&
        !toggle.contains(ev.target)
      ) {
        setOpen(false);
      }
    });
  }

  /* ------------------------------------------------------------------------
     Lightweight Futuristic Particle Canvas
     ------------------------------------------------------------------------ */
  function initParticles() {
    if (prefersReduced) return;
    const canvas = document.getElementById('bgParticles');
    if (!canvas || !canvas.getContext) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let width = 0;
    let height = 0;
    let particles = [];
    let rafId = null;

    function resize() {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      const count = width < 640 ? 22 : width < 1024 ? 36 : 52;
      particles = [];
      for (let i = 0; i < count; i++) {
        particles.push({
          x: Math.random() * width,
          y: Math.random() * height,
          vx: (Math.random() - 0.5) * 0.35,
          vy: (Math.random() - 0.5) * 0.35,
          r: Math.random() * 1.8 + 0.8,
          hue: i % 3 === 0 ? '139, 92, 246' : i % 3 === 1 ? '59, 130, 246' : '34, 211, 238',
        });
      }
    }

    function draw() {
      if (document.hidden) {
        rafId = requestAnimationFrame(draw);
        return;
      }
      ctx.clearRect(0, 0, width, height);
      const isLight = document.documentElement.getAttribute('data-theme') === 'light';
      const maxDist = width < 640 ? 95 : 130;

      for (let i = 0; i < particles.length; i++) {
        const p = particles[i];
        p.x += p.vx;
        p.y += p.vy;
        if (p.x < 0 || p.x > width) p.vx *= -1;
        if (p.y < 0 || p.y > height) p.vy *= -1;

        ctx.beginPath();
        ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(' + p.hue + ',' + (isLight ? 0.35 : 0.65) + ')';
        ctx.fill();

        for (let j = i + 1; j < particles.length; j++) {
          const q = particles[j];
          const dx = p.x - q.x;
          const dy = p.y - q.y;
          const dist = Math.sqrt(dx * dx + dy * dy);
          if (dist < maxDist) {
            const alpha = (1 - dist / maxDist) * (isLight ? 0.1 : 0.18);
            ctx.beginPath();
            ctx.moveTo(p.x, p.y);
            ctx.lineTo(q.x, q.y);
            ctx.strokeStyle = 'rgba(56, 189, 248,' + alpha.toFixed(3) + ')';
            ctx.lineWidth = 0.8;
            ctx.stroke();
          }
        }
      }
      rafId = requestAnimationFrame(draw);
    }

    resize();
    window.addEventListener('resize', resize, { passive: true });
    rafId = requestAnimationFrame(draw);

    window.addEventListener('beforeunload', function () {
      if (rafId) cancelAnimationFrame(rafId);
    });
  }

  /* ------------------------------------------------------------------------
     Subtle Desktop 3D Hover Tilt
     ------------------------------------------------------------------------ */
  function bindTiltCards() {
    if (prefersReduced || window.innerWidth < 900) return;
    document.querySelectorAll('.js-tilt').forEach(function (card) {
      if (card.dataset.tiltBound === '1') return;
      card.dataset.tiltBound = '1';
      card.addEventListener('mousemove', function (ev) {
        const rect = card.getBoundingClientRect();
        const px = (ev.clientX - rect.left) / rect.width - 0.5;
        const py = (ev.clientY - rect.top) / rect.height - 0.5;
        card.style.transform =
          'perspective(800px) rotateX(' +
          (-py * 5).toFixed(2) +
          'deg) rotateY(' +
          (px * 6).toFixed(2) +
          'deg) translateY(-4px)';
      });
      card.addEventListener('mouseleave', function () {
        card.style.transform = '';
      });
    });
  }

  /* ------------------------------------------------------------------------
     GSAP + ScrollTrigger Animations
     ------------------------------------------------------------------------ */
  function runEntranceAnimations() {
    if (prefersReduced || typeof window.gsap === 'undefined') return;
    const gsap = window.gsap;
    if (window.ScrollTrigger) {
      gsap.registerPlugin(window.ScrollTrigger);
    }

    gsap.from('.hero-copy > *', {
      y: 22,
      opacity: 0,
      duration: 0.7,
      stagger: 0.08,
      ease: 'power3.out',
      clearProps: 'transform,opacity',
    });

    gsap.from('.hero-visual', {
      scale: 0.9,
      opacity: 0,
      duration: 0.85,
      ease: 'power3.out',
      clearProps: 'transform,opacity',
    });

    gsap.utils.toArray('[data-reveal]').forEach(function (el, idx) {
      gsap.from(el, {
        y: 24,
        opacity: 0,
        duration: 0.65,
        delay: Math.min(idx * 0.05, 0.25),
        ease: 'power2.out',
        clearProps: 'transform,opacity',
        scrollTrigger: window.ScrollTrigger
          ? {
              trigger: el,
              start: 'top 90%',
              once: true,
            }
          : undefined,
      });
    });
  }

  /* ------------------------------------------------------------------------
     Render Dashboard State from Payload
     ------------------------------------------------------------------------ */
  function renderDashboard(payload) {
    currentPayload = payload;
    const errMount = document.getElementById('globalErrorMount');
    const dashContent = document.getElementById('dashboardContent');

    if (!payload || !payload.ok) {
      if (dashContent) dashContent.style.display = 'none';
      if (errMount) {
        errMount.style.display = 'block';
        errMount.innerHTML =
          '<div class="glass state-panel">' +
          '<h2 class="sec-title" style="margin-bottom:10px;">Backup Data Unavailable</h2>' +
          '<p class="sec-sub" style="margin-bottom:20px;">' +
          escapeHtml((payload && payload.error) || 'Your_Expenses_Backup.json is missing or invalid.') +
          '</p>' +
          '<button type="button" class="btn btn-neon" id="retryLoadBtn">Retry Loading Data</button>' +
          '</div>';
        const retry = document.getElementById('retryLoadBtn');
        if (retry) retry.addEventListener('click', refreshLiveData);
      }
      return;
    }

    if (errMount) errMount.style.display = 'none';
    if (dashContent) dashContent.style.display = 'block';

    const profileName = (payload.profile && payload.profile.fullName) || 'Personal Dashboard';
    const navUser = document.getElementById('navUserName');
    const heroUser = document.getElementById('heroUserName');
    const heroBadge = document.getElementById('heroAppBadge');
    if (navUser) navUser.textContent = profileName;
    if (heroUser) heroUser.textContent = profileName;
    if (heroBadge) {
      heroBadge.textContent =
        ((payload.meta && payload.meta.appName) || 'Your Expenses') +
        ' v' +
        ((payload.meta && payload.meta.appVersion) || '1.1') +
        ' • Live JSON';
    }

    const summary = payload.summary || {};
    animateCounter(document.getElementById('kpiTotalExpenses'), summary.totalExpenses || 0, true);
    animateCounter(document.getElementById('kpiTotalMonths'), summary.totalMonths || 0, false);
    animateCounter(document.getElementById('kpiTotalEntries'), summary.totalEntries || 0, false);

    const avgEl = document.getElementById('kpiAvgEntry');
    if (avgEl) avgEl.textContent = 'Avg ' + formatINR(summary.averagePerEntry || 0) + ' / active day';

    const expAtEl = document.getElementById('kpiExportedAt');
    if (expAtEl) {
      expAtEl.textContent =
        'Updated ' + ((payload.meta && payload.meta.exportedAtDisplay) || 'recently');
    }

    const cusEl = document.getElementById('kpiCustomCount');
    if (cusEl) {
      const cCount = Number(summary.totalCustomCostsCount) || 0;
      cusEl.textContent =
        cCount +
        ' custom ' +
        (cCount === 1 ? 'cost' : 'costs') +
        ' (' +
        formatINR(summary.totalCustomCostsAmount || 0) +
        ')';
    }

    const latest = summary.latestMonth;
    const latestVal = document.getElementById('kpiLatestMonth');
    const latestSub = document.getElementById('kpiLatestMonthSub');
    const latestCard = document.getElementById('kpiLatestCard');
    if (latest) {
      animateCounter(latestVal, latest.total || 0, true);
      if (latestSub) {
        latestSub.textContent =
          latest.label + ' • ' + latest.entryCount + (latest.entryCount === 1 ? ' entry' : ' entries');
      }
      if (latestCard) {
        latestCard.onclick = function () {
          openMonthById(latest.id);
        };
        latestCard.onkeydown = function (ev) {
          if (ev.key === 'Enter' || ev.key === ' ') {
            ev.preventDefault();
            openMonthById(latest.id);
          }
        };
      }
    } else {
      if (latestVal) latestVal.textContent = '₹0';
      if (latestSub) latestSub.textContent = 'No months recorded';
    }

    renderMonthlyCards(payload.months || []);
    renderCharts(payload);
    bindTiltCards();
  }

  /* ------------------------------------------------------------------------
     Render Monthly Expense Cards Grid
     ------------------------------------------------------------------------ */
  function renderMonthlyCards(months) {
    const grid = document.getElementById('monthsGrid');
    const pill = document.getElementById('monthsCountPill');
    if (pill) {
      pill.textContent = months.length + (months.length === 1 ? ' Month Loaded' : ' Months Loaded');
    }
    if (!grid) return;

    if (!months.length) {
      grid.innerHTML =
        '<div class="glass state-panel" style="grid-column:1/-1;margin:0 auto;">' +
        '<h3 class="chart-title">No Monthly Expense Files Found</h3>' +
        '<p class="sec-sub">Export a JSON backup from Your Expenses and upload it via the Admin Panel.</p>' +
        '</div>';
      return;
    }

    const imgBase = window.__YE2_IMG_BASE__ || 'assets/img/';
    grid.innerHTML = months
      .map(function (m) {
        const cats = m.categoryTotals || {};
        const regTotal =
          (Number(cats.auto) || 0) +
          (Number(cats.train) || 0) +
          (Number(cats.metro) || 0) +
          (Number(cats.tiffin) || 0) +
          (Number(cats.bus) || 0) +
          (Number(cats.lunch) || 0);
        const cusTotal = Number(cats.custom) || 0;
        const grand = Number(m.monthGrandTotal) || 0;
        const sumParts = regTotal + cusTotal;
        const regPct = sumParts > 0 ? Math.round((regTotal / sumParts) * 100) : 100;
        const cusPct = Math.max(0, 100 - regPct);
        const artSrc = imgBase + encodeURIComponent(m.artFile || 'month-winter.svg');

        return (
          '<article class="glass glass-hover month-card js-tilt" data-month-id="' +
          escapeHtml(m.id) +
          '">' +
          '<div class="month-card-header">' +
          '<div>' +
          '<h3 class="month-name">' +
          escapeHtml(m.label) +
          '</h3>' +
          '<span class="month-entries-badge">' +
          escapeHtml(String(m.entryCount)) +
          (m.entryCount === 1 ? ' Daily Entry' : ' Daily Entries') +
          '</span>' +
          '</div>' +
          '<img class="month-art" src="' +
          escapeHtml(artSrc) +
          '" alt="' +
          escapeHtml(m.monthName) +
          ' visual" loading="lazy" width="86" height="60">' +
          '</div>' +
          '<div class="month-amount mono">' +
          escapeHtml(formatINR(grand)) +
          '</div>' +
          '<div>' +
          '<div class="month-split-bar" aria-hidden="true">' +
          '<div class="split-reg" style="width:' +
          regPct +
          '%"></div>' +
          '<div class="split-cus" style="width:' +
          cusPct +
          '%"></div>' +
          '</div>' +
          '<div class="month-split-legend" style="margin-top:6px;">' +
          '<span>Daily: <strong class="mono">' +
          escapeHtml(formatINR(regTotal)) +
          '</strong></span>' +
          '<span>Custom: <strong class="mono">' +
          escapeHtml(formatINR(cusTotal)) +
          '</strong></span>' +
          '</div>' +
          '</div>' +
          '<button type="button" class="btn btn-neon btn-sm js-explore-month" data-month-id="' +
          escapeHtml(m.id) +
          '" style="width:100%;margin-top:auto;">' +
          'Explore Month' +
          '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>' +
          '</button>' +
          '</article>'
        );
      })
      .join('');

    grid.querySelectorAll('.js-explore-month').forEach(function (btn) {
      btn.addEventListener('click', function () {
        openMonthById(btn.getAttribute('data-month-id'));
      });
    });
  }

  /* ------------------------------------------------------------------------
     Explore Month Modal (Daily Cards & Table View + Live Search)
     ------------------------------------------------------------------------ */
  function openMonthById(monthId) {
    if (!currentPayload || !Array.isArray(currentPayload.months)) return;
    const found = currentPayload.months.find(function (m) {
      return m.id === monthId;
    });
    if (!found) return;
    activeMonth = found;

    const modal = document.getElementById('monthModal');
    const titleEl = document.getElementById('modalMonthTitle');
    const metaEl = document.getElementById('modalMonthMeta');
    const searchEl = document.getElementById('modalSearch');
    const catStrip = document.getElementById('modalCatStrip');

    if (titleEl) titleEl.textContent = found.label;
    if (metaEl) {
      metaEl.textContent =
        'Monthly Total: ' +
        formatINR(found.monthGrandTotal) +
        ' • ' +
        found.entryCount +
        (found.entryCount === 1 ? ' Daily Entry' : ' Daily Entries') +
        ' • Avg ' +
        formatINR(found.averagePerEntry) +
        '/day';
    }
    if (searchEl) searchEl.value = '';

    if (catStrip) {
      const c = found.categoryTotals || {};
      const items = [
        ['Auto', c.auto],
        ['Train', c.train],
        ['Metro', c.metro],
        ['Tiffin', c.tiffin],
        ['Bus', c.bus],
        ['Lunch', c.lunch],
        ['Custom Costs', c.custom],
      ];
      catStrip.innerHTML = items
        .map(function (pair) {
          return (
            '<div class="cat-pill-card"><span>' +
            escapeHtml(pair[0]) +
            '</span><strong class="mono">' +
            escapeHtml(formatINR(pair[1] || 0)) +
            '</strong></div>'
          );
        })
        .join('');
    }

    renderModalEntries('');

    if (modal) {
      modal.classList.add('open');
      modal.setAttribute('aria-hidden', 'false');
      document.body.style.overflow = 'hidden';
    }
  }

  function closeMonthModal() {
    const modal = document.getElementById('monthModal');
    if (modal) {
      modal.classList.remove('open');
      modal.setAttribute('aria-hidden', 'true');
      document.body.style.overflow = '';
    }
  }

  function filterMonthEntries(entries, query) {
    const q = (query || '').trim().toLowerCase();
    if (!q) return entries;
    return entries.filter(function (en) {
      if ((en.dateFormatted || '').toLowerCase().includes(q)) return true;
      if ((en.dayOfWeek || '').toLowerCase().includes(q)) return true;
      if (String(en.dayOfMonth || '').includes(q)) return true;
      if ((en.note || '').toLowerCase().includes(q)) return true;
      if (Array.isArray(en.customCosts)) {
        for (let i = 0; i < en.customCosts.length; i++) {
          if ((en.customCosts[i].name || '').toLowerCase().includes(q)) return true;
        }
      }
      return false;
    });
  }

  function renderModalEntries(query) {
    const mount = document.getElementById('modalEntriesMount');
    if (!mount || !activeMonth) return;
    const filtered = filterMonthEntries(activeMonth.entries || [], query);

    if (!filtered.length) {
      mount.innerHTML =
        '<div class="state-panel" style="margin:12px auto;padding:28px 16px;">' +
        '<h3 class="chart-title">No Matching Daily Entries</h3>' +
        '<p class="sec-sub">Try clearing or adjusting your search query.</p>' +
        '</div>';
      return;
    }

    if (modalViewMode === 'table') {
      const rows = filtered
        .map(function (en) {
          const customTags =
            Array.isArray(en.customCosts) && en.customCosts.length
              ? en.customCosts
                  .map(function (cc) {
                    return (
                      '<span class="custom-tag">' +
                      escapeHtml(cc.name) +
                      ': <strong class="mono">' +
                      escapeHtml(formatINR(cc.amount)) +
                      '</strong></span>'
                    );
                  })
                  .join('')
              : '<span style="color:var(--text-muted);">—</span>';

          return (
            '<tr>' +
            '<td style="white-space:nowrap;"><strong>' +
            escapeHtml(en.dateFormatted) +
            '</strong><br><small style="color:var(--text-muted);">' +
            escapeHtml(en.dayOfWeek || '') +
            '</small></td>' +
            '<td class="num mono">' +
            escapeHtml(formatINR(en.autoAmount)) +
            '</td>' +
            '<td class="num mono">' +
            escapeHtml(formatINR(en.trainAmount)) +
            '</td>' +
            '<td class="num mono">' +
            escapeHtml(formatINR(en.metroAmount)) +
            '</td>' +
            '<td class="num mono">' +
            escapeHtml(formatINR(en.tiffinAmount)) +
            '</td>' +
            '<td class="num mono">' +
            escapeHtml(formatINR(en.busAmount)) +
            '</td>' +
            '<td class="num mono">' +
            escapeHtml(formatINR(en.lunchAmount)) +
            '</td>' +
            '<td>' +
            customTags +
            '</td>' +
            '<td class="num mono" style="font-weight:800;color:var(--cyan);">' +
            escapeHtml(formatINR(en.totalAmount)) +
            '</td>' +
            '<td style="max-width:200px;color:var(--text-soft);">' +
            (en.note ? escapeHtml(en.note) : '<span style="color:var(--text-muted);">—</span>') +
            '</td>' +
            '</tr>'
          );
        })
        .join('');

      mount.innerHTML =
        '<div class="table-scroll">' +
        '<table class="data-table">' +
        '<thead><tr>' +
        '<th>Date</th><th class="num">Auto</th><th class="num">Train</th><th class="num">Metro</th>' +
        '<th class="num">Tiffin</th><th class="num">Bus</th><th class="num">Lunch</th>' +
        '<th>Custom Costs</th><th class="num">Daily Total</th><th>Notes</th>' +
        '</tr></thead>' +
        '<tbody>' +
        rows +
        '</tbody></table></div>';
      return;
    }

    // Daily Cards View
    const cardsHtml = filtered
      .map(function (en) {
        const cats = [
          ['Auto', en.autoAmount],
          ['Train', en.trainAmount],
          ['Metro', en.metroAmount],
          ['Tiffin', en.tiffinAmount],
          ['Bus', en.busAmount],
          ['Lunch', en.lunchAmount],
        ];
        const chips = cats
          .filter(function (c) {
            return Number(c[1]) > 0;
          })
          .map(function (c) {
            return (
              '<span class="cat-chip">' +
              escapeHtml(c[0]) +
              ': <strong class="mono">' +
              escapeHtml(formatINR(c[1])) +
              '</strong></span>'
            );
          })
          .join('');

        const customBlock =
          Array.isArray(en.customCosts) && en.customCosts.length
            ? '<div class="custom-panel">' +
              '<div class="custom-panel-title">Custom Costs</div>' +
              en.customCosts
                .map(function (cc) {
                  return (
                    '<div class="custom-item-line"><span>' +
                    escapeHtml(cc.name) +
                    '</span><strong class="mono">' +
                    escapeHtml(formatINR(cc.amount)) +
                    '</strong></div>'
                  );
                })
                .join('') +
              '</div>'
            : '';

        const noteBlock = en.note
          ? '<div class="note-line"><strong>Note:</strong> ' + escapeHtml(en.note) + '</div>'
          : '';

        return (
          '<article class="daily-card">' +
          '<div class="daily-card-top">' +
          '<div style="display:flex;align-items:center;gap:11px;">' +
          '<div class="day-badge"><small>' +
          escapeHtml(en.dayOfWeek || 'Day') +
          '</small><b>' +
          escapeHtml(String(en.dayOfMonth).padStart(2, '0')) +
          '</b></div>' +
          '<div><div style="font-weight:700;font-size:0.95rem;">' +
          escapeHtml(en.dateFormatted) +
          '</div><div style="font-size:0.75rem;color:var(--text-muted);">Daily Record</div></div>' +
          '</div>' +
          '<div class="mono" style="font-size:1.12rem;font-weight:800;color:var(--cyan);">' +
          escapeHtml(formatINR(en.totalAmount)) +
          '</div>' +
          '</div>' +
          (chips ? '<div class="chip-wrap">' + chips + '</div>' : '') +
          customBlock +
          noteBlock +
          '</article>'
        );
      })
      .join('');

    mount.innerHTML = '<div class="daily-grid">' + cardsHtml + '</div>';
  }

  function initModalControls() {
    const modal = document.getElementById('monthModal');
    const closeBtn = document.getElementById('closeMonthModal');
    const searchEl = document.getElementById('modalSearch');
    const cardsBtn = document.getElementById('viewCardsBtn');
    const tableBtn = document.getElementById('viewTableBtn');

    if (closeBtn) closeBtn.addEventListener('click', closeMonthModal);
    if (modal) {
      modal.addEventListener('click', function (ev) {
        if (ev.target === modal) closeMonthModal();
      });
    }
    document.addEventListener('keydown', function (ev) {
      if (ev.key === 'Escape' && modal && modal.classList.contains('open')) {
        closeMonthModal();
      }
    });

    if (searchEl) {
      searchEl.addEventListener('input', function () {
        renderModalEntries(searchEl.value);
      });
    }

    if (cardsBtn && tableBtn) {
      cardsBtn.addEventListener('click', function () {
        modalViewMode = 'cards';
        cardsBtn.classList.add('active');
        tableBtn.classList.remove('active');
        renderModalEntries(searchEl ? searchEl.value : '');
      });
      tableBtn.addEventListener('click', function () {
        modalViewMode = 'table';
        tableBtn.classList.add('active');
        cardsBtn.classList.remove('active');
        renderModalEntries(searchEl ? searchEl.value : '');
      });
    }
  }

  /* ------------------------------------------------------------------------
     Chart.js Dynamic Theme-Aware Financial Analytics
     ------------------------------------------------------------------------ */
  function destroyCharts() {
    ['monthly', 'category', 'overview'].forEach(function (k) {
      if (charts[k]) {
        charts[k].destroy();
        charts[k] = null;
      }
    });
  }

  function renderCharts(payload) {
    if (typeof window.Chart === 'undefined') return;
    destroyCharts();

    const isLight = document.documentElement.getAttribute('data-theme') === 'light';
    const textColor = isLight ? '#334155' : '#cbd5e1';
    const gridColor = isLight ? 'rgba(15, 23, 42, 0.08)' : 'rgba(148, 163, 255, 0.12)';
    const tooltipBg = isLight ? '#0f172a' : '#0b1126';

    const series = (payload.charts && payload.charts.monthlyComparison) || [];
    const catDist = (payload.charts && payload.charts.categoryDistribution) || [];

    // 1. Monthly Expense Comparison (Gradient Bar Chart)
    const c1 = document.getElementById('chartMonthlyComparison');
    if (c1 && c1.getContext) {
      const ctx1 = c1.getContext('2d');
      const barGrad = ctx1.createLinearGradient(0, 0, 0, 300);
      barGrad.addColorStop(0, '#22d3ee');
      barGrad.addColorStop(0.55, '#3b82f6');
      barGrad.addColorStop(1, '#8b5cf6');

      charts.monthly = new window.Chart(ctx1, {
        type: 'bar',
        data: {
          labels: series.map(function (s) { return s.label; }),
          datasets: [
            {
              label: 'Monthly Total',
              data: series.map(function (s) { return s.total; }),
              backgroundColor: barGrad,
              borderRadius: 10,
              maxBarThickness: 48,
            },
          ],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          animation: { duration: prefersReduced ? 0 : 900 },
          plugins: {
            legend: { display: false },
            tooltip: {
              backgroundColor: tooltipBg,
              padding: 12,
              cornerRadius: 10,
              callbacks: {
                label: function (ctx) {
                  return ' Total: ' + formatINR(ctx.parsed.y);
                },
              },
            },
          },
          scales: {
            x: { ticks: { color: textColor }, grid: { display: false } },
            y: {
              beginAtZero: true,
              ticks: {
                color: textColor,
                callback: function (v) { return '₹' + v; },
              },
              grid: { color: gridColor },
            },
          },
        },
      });
    }

    // 2. Category-wise Expense Distribution (Doughnut Chart)
    const c2 = document.getElementById('chartCategoryDistribution');
    if (c2 && c2.getContext) {
      const activeCats = catDist.filter(function (c) { return Number(c.amount) > 0; });
      const labels2 = activeCats.length ? activeCats.map(function (c) { return c.label; }) : ['No Data'];
      const values2 = activeCats.length ? activeCats.map(function (c) { return c.amount; }) : [1];
      const palette = ['#8b5cf6', '#3b82f6', '#22d3ee', '#10b981', '#f59e0b', '#ec4899', '#a855f7'];

      charts.category = new window.Chart(c2.getContext('2d'), {
        type: 'doughnut',
        data: {
          labels: labels2,
          datasets: [
            {
              data: values2,
              backgroundColor: activeCats.length ? palette.slice(0, labels2.length) : ['rgba(148,163,184,0.25)'],
              borderColor: isLight ? '#ffffff' : '#0f1631',
              borderWidth: 3,
              hoverOffset: 8,
            },
          ],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          cutout: '62%',
          animation: { duration: prefersReduced ? 0 : 950 },
          plugins: {
            legend: {
              position: 'bottom',
              labels: { color: textColor, boxWidth: 12, padding: 14, usePointStyle: true },
            },
            tooltip: {
              backgroundColor: tooltipBg,
              padding: 12,
              cornerRadius: 10,
              callbacks: {
                label: function (ctx) {
                  if (!activeCats.length) return ' No expenses recorded';
                  return ' ' + ctx.label + ': ' + formatINR(ctx.parsed);
                },
              },
            },
          },
        },
      });
    }

    // 3. Total Spending Overview (Stacked Regular vs Custom + Total Trend Line)
    const c3 = document.getElementById('chartTotalOverview');
    if (c3 && c3.getContext) {
      charts.overview = new window.Chart(c3.getContext('2d'), {
        type: 'bar',
        data: {
          labels: series.map(function (s) { return s.fullLabel; }),
          datasets: [
            {
              type: 'bar',
              label: 'Daily Categories',
              data: series.map(function (s) { return s.regularTotal; }),
              backgroundColor: 'rgba(59, 130, 246, 0.78)',
              borderRadius: 8,
              stack: 'spend',
              maxBarThickness: 44,
            },
            {
              type: 'bar',
              label: 'Custom Costs',
              data: series.map(function (s) { return s.customTotal; }),
              backgroundColor: 'rgba(168, 85, 247, 0.85)',
              borderRadius: 8,
              stack: 'spend',
              maxBarThickness: 44,
            },
            {
              type: 'line',
              label: 'Total Monthly Spend',
              data: series.map(function (s) { return s.total; }),
              borderColor: '#22d3ee',
              backgroundColor: 'rgba(34, 211, 238, 0.16)',
              pointBackgroundColor: '#22d3ee',
              pointBorderColor: '#050816',
              pointBorderWidth: 2,
              pointRadius: 5,
              borderWidth: 3,
              tension: 0.35,
              fill: false,
            },
          ],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          animation: { duration: prefersReduced ? 0 : 1000 },
          plugins: {
            legend: {
              position: 'top',
              labels: { color: textColor, usePointStyle: true, padding: 16 },
            },
            tooltip: {
              backgroundColor: tooltipBg,
              padding: 12,
              cornerRadius: 10,
              callbacks: {
                label: function (ctx) {
                  return ' ' + ctx.dataset.label + ': ' + formatINR(ctx.parsed.y);
                },
              },
            },
          },
          scales: {
            x: { stacked: true, ticks: { color: textColor }, grid: { display: false } },
            y: {
              stacked: true,
              beginAtZero: true,
              ticks: {
                color: textColor,
                callback: function (v) { return '₹' + v; },
              },
              grid: { color: gridColor },
            },
          },
        },
      });
    }
  }

  /* ------------------------------------------------------------------------
     Live AJAX Refresh from /api/expenses.php
     ------------------------------------------------------------------------ */
  function refreshLiveData() {
    const apiUrl = window.__YE2_API_URL__;
    const btn = document.getElementById('refreshDataBtn');
    if (!apiUrl) return;
    if (btn) btn.disabled = true;

    const sep = apiUrl.indexOf('?') === -1 ? '?' : '&';
    fetch(apiUrl + sep + '_t=' + Date.now(), {
      method: 'GET',
      credentials: 'same-origin',
      cache: 'no-store',
      headers: { Accept: 'application/json' },
    })
      .then(function (res) {
        return res.json();
      })
      .then(function (data) {
        renderDashboard(data);
        if (data && data.ok) {
          showToast('Live Data Synced', 'Dashboard refreshed from Your_Expenses_Backup.json.', 'success');
        } else {
          showToast('Sync Notice', (data && data.error) || 'Could not load backup.', 'error');
        }
      })
      .catch(function () {
        showToast('Network Error', 'Unable to reach live expenses API right now.', 'error');
      })
      .finally(function () {
        if (btn) btn.disabled = false;
      });
  }

  /* ------------------------------------------------------------------------
     Dismiss Preloader & Boot App
     ------------------------------------------------------------------------ */
  function hidePreloader() {
    const pre = document.getElementById('preloader');
    if (!pre) return;
    window.setTimeout(function () {
      pre.classList.add('done');
    }, prefersReduced ? 0 : 280);
  }

  document.addEventListener('DOMContentLoaded', function () {
    initThemeToggle();
    initMobileMenu();
    initModalControls();
    initParticles();

    const syncBtn = document.getElementById('refreshDataBtn');
    if (syncBtn) {
      syncBtn.addEventListener('click', refreshLiveData);
    }

    renderDashboard(currentPayload);
    hidePreloader();
    runEntranceAnimations();
  });
})();
