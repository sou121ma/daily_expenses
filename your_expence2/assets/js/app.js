/* ==========================================================================
   Your Expenses 2.0 — Public Dashboard Controller
   - Dynamic Greeting, Live Date & Hero Overview
   - 5 Animated KPI Summary Cards (Total, Current Month, Previous Month, Months, Entries)
   - Dynamic Monthly Expense Cards + Daily Details Modal (Cards / Table + Search)
   - 5 Interactive Chart.js Reports (Monthly Comparison, Daily Trend, Categories,
     Custom Costs Breakdown, Monthly Spending Overview)
   - Live AJAX Sync with Same-Origin Credentials
   ========================================================================== */

(function () {
  'use strict';

  const A = window.YE2Anim;
  let currentPayload = window.__YE2_INITIAL__ || null;
  let activeMonth = null;
  let selectedTrendMonthId = null;
  let modalViewMode = 'cards';

  let charts = {
    monthly: null,
    dailyTrend: null,
    category: null,
    customCosts: null,
    overview: null,
  };

  /* ------------------------------------------------------------------------
     Greeting & Local Date Helper
     ------------------------------------------------------------------------ */
  function updateGreetingAndDate() {
    const now = new Date();
    const hour = now.getHours();
    const greeting =
      hour < 12 ? 'Good morning,' : hour < 17 ? 'Good afternoon,' : 'Good evening,';

    const gEl = document.getElementById('heroGreeting');
    if (gEl) gEl.textContent = greeting;

    const dateSpan = document.querySelector('#heroCurrentDate span');
    if (dateSpan) {
      try {
        dateSpan.textContent = now.toLocaleDateString('en-IN', {
          weekday: 'long',
          day: '2-digit',
          month: 'long',
          year: 'numeric',
        });
      } catch (e) {}
    }
  }

  /* ------------------------------------------------------------------------
     Render Full Dashboard from Live JSON Payload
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
          A.escapeHtml((payload && payload.error) || 'Your_Expenses_Backup.json is missing or invalid.') +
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
    const appVer = (payload.meta && payload.meta.appVersion) || '1.1';
    const summary = payload.summary || {};

    const navUser = document.getElementById('navUserName');
    const heroUser = document.getElementById('heroUserName');
    const heroBadge = document.getElementById('heroAppBadge');
    const heroOverview = document.getElementById('heroOverviewText');
    const aboutProf = document.getElementById('aboutProfileName');
    const aboutVer = document.getElementById('aboutAppVersion');
    const aboutSync = document.getElementById('aboutLastSync');

    if (navUser) navUser.textContent = profileName;
    if (heroUser) heroUser.textContent = profileName;
    if (heroBadge) {
      heroBadge.textContent =
        ((payload.meta && payload.meta.appName) || 'Your Expenses') +
        ' v' +
        appVer +
        ' • Read-Only Live JSON';
    }
    if (heroOverview) {
      const mCount = Number(summary.totalMonths) || 0;
      const eCount = Number(summary.totalEntries) || 0;
      heroOverview.textContent =
        'Tracking ' +
        A.formatINR(summary.totalExpenses || 0) +
        ' across ' +
        mCount +
        (mCount === 1 ? ' month' : ' months') +
        ' and ' +
        eCount +
        (eCount === 1 ? ' daily entry' : ' daily entries') +
        ', synced live from your Your Expenses backup.';
    }
    if (aboutProf) aboutProf.textContent = profileName;
    if (aboutVer) aboutVer.textContent = 'v' + appVer;
    if (aboutSync) aboutSync.textContent = (payload.meta && payload.meta.exportedAtDisplay) || '—';

    // 5 Animated Summary KPI Cards
    A.animateCounter(document.getElementById('kpiTotalExpenses'), summary.totalExpenses || 0, true);
    A.animateCounter(document.getElementById('kpiTotalMonths'), summary.totalMonths || 0, false);
    A.animateCounter(document.getElementById('kpiTotalEntries'), summary.totalEntries || 0, false);

    const avgEl = document.getElementById('kpiAvgEntry');
    if (avgEl) avgEl.textContent = 'Avg ' + A.formatINR(summary.averagePerEntry || 0) + ' / entry';

    const expAtEl = document.getElementById('kpiExportedAt');
    if (expAtEl) {
      expAtEl.textContent = 'Synced ' + ((payload.meta && payload.meta.exportedAtDisplay) || 'recently');
    }

    const cusEl = document.getElementById('kpiCustomCount');
    if (cusEl) {
      const cCount = Number(summary.totalCustomCostsCount) || 0;
      cusEl.textContent =
        cCount +
        ' custom ' +
        (cCount === 1 ? 'cost' : 'costs') +
        ' (' +
        A.formatINR(summary.totalCustomCostsAmount || 0) +
        ')';
    }

    // Current Month & Previous Month KPI Cards
    bindMonthKpiCard(
      'kpiCurrentMonthCard',
      'kpiCurrentMonth',
      'kpiCurrentMonthSub',
      summary.currentMonth
    );
    bindMonthKpiCard(
      'kpiPrevMonthCard',
      'kpiPrevMonth',
      'kpiPrevMonthSub',
      summary.previousMonth
    );

    renderMonthlyCards(payload.months || []);
    populateTrendSelector(payload.months || []);
    renderAllCharts(payload);
    A.bindTiltCards();
    A.bindMagneticButtons();
  }

  function bindMonthKpiCard(cardId, valId, subId, monthObj) {
    const card = document.getElementById(cardId);
    const valEl = document.getElementById(valId);
    const subEl = document.getElementById(subId);
    if (!monthObj) {
      if (valEl) valEl.textContent = '₹0';
      if (subEl) subEl.textContent = 'No data';
      return;
    }

    A.animateCounter(valEl, monthObj.total || 0, true);
    if (subEl) {
      const cnt = Number(monthObj.entryCount) || 0;
      subEl.textContent = monthObj.existsInBackup
        ? monthObj.label + ' • ' + cnt + (cnt === 1 ? ' entry' : ' entries')
        : monthObj.label + ' • No records';
    }

    if (card) {
      if (monthObj.existsInBackup) {
        card.style.cursor = 'pointer';
        card.setAttribute('tabindex', '0');
        card.setAttribute('role', 'button');
        card.setAttribute('aria-label', 'View details for ' + monthObj.label);
        card.onclick = function () {
          openMonthById(monthObj.id);
        };
        card.onkeydown = function (ev) {
          if (ev.key === 'Enter' || ev.key === ' ') {
            ev.preventDefault();
            openMonthById(monthObj.id);
          }
        };
      } else {
        card.style.cursor = '';
        card.removeAttribute('tabindex');
        card.removeAttribute('role');
        card.onclick = null;
        card.onkeydown = null;
      }
    }
  }

  /* ------------------------------------------------------------------------
     Render Monthly Expense Cards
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

    const maxMonthSpend = months.reduce(function (mx, m) {
      return Math.max(mx, Number(m.monthGrandTotal) || 0);
    }, 0);
    const imgBase = window.__YE2_IMG_BASE__ || 'assets/images/';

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
        const relativePct = maxMonthSpend > 0 ? Math.max(6, Math.round((grand / maxMonthSpend) * 100)) : 0;
        const artSrc = imgBase + encodeURIComponent(m.artFile || 'month-winter.svg');

        return (
          '<article class="glass glass-hover month-card js-tilt" data-month-id="' +
          A.escapeHtml(m.id) +
          '">' +
          '<div class="month-card-header">' +
          '<div>' +
          '<h3 class="month-name">' +
          A.escapeHtml(m.label) +
          '</h3>' +
          '<span class="month-entries-badge">' +
          A.escapeHtml(String(m.entryCount)) +
          (m.entryCount === 1 ? ' Expense Entry' : ' Expense Entries') +
          '</span>' +
          '</div>' +
          '<img class="month-art" src="' +
          A.escapeHtml(artSrc) +
          '" alt="' +
          A.escapeHtml(m.monthName) +
          ' seasonal illustration" loading="lazy" width="86" height="60">' +
          '</div>' +
          '<div class="month-amount mono">' +
          A.escapeHtml(A.formatINR(grand)) +
          '</div>' +
          '<div>' +
          '<div class="month-split-bar" title="Daily vs Custom split (' +
          relativePct +
          '% of highest month)" aria-hidden="true">' +
          '<div class="split-reg" style="width:' +
          regPct +
          '%"></div>' +
          '<div class="split-cus" style="width:' +
          cusPct +
          '%"></div>' +
          '</div>' +
          '<div class="month-split-legend" style="margin-top:6px;">' +
          '<span>Daily: <strong class="mono">' +
          A.escapeHtml(A.formatINR(regTotal)) +
          '</strong></span>' +
          '<span>Custom: <strong class="mono">' +
          A.escapeHtml(A.formatINR(cusTotal)) +
          '</strong></span>' +
          '</div>' +
          '</div>' +
          '<button type="button" class="btn btn-neon btn-sm js-magnetic js-explore-month" data-month-id="' +
          A.escapeHtml(m.id) +
          '" style="width:100%;margin-top:auto;">' +
          'View Details' +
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
     Daily Expense Details Modal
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
        'Monthly Grand Total: ' +
        A.formatINR(found.monthGrandTotal) +
        ' • ' +
        found.entryCount +
        (found.entryCount === 1 ? ' Entry' : ' Entries') +
        ' • Avg ' +
        A.formatINR(found.averagePerEntry) +
        '/entry';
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
            A.escapeHtml(pair[0]) +
            '</span><strong class="mono">' +
            A.escapeHtml(A.formatINR(pair[1] || 0)) +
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
        '<h3 class="chart-title">No Matching Expense Entries</h3>' +
        '<p class="sec-sub">Try clearing or refining your search query.</p>' +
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
                      A.escapeHtml(cc.name) +
                      ': <strong class="mono">' +
                      A.escapeHtml(A.formatINR(cc.amount)) +
                      '</strong></span>'
                    );
                  })
                  .join('')
              : '<span style="color:var(--text-muted);">—</span>';

          return (
            '<tr>' +
            '<td style="white-space:nowrap;"><strong>' +
            A.escapeHtml(en.dateFormatted) +
            '</strong><br><small style="color:var(--text-muted);">' +
            A.escapeHtml(en.dayOfWeek || '') +
            '</small></td>' +
            '<td class="num mono">' +
            A.escapeHtml(A.formatINR(en.autoAmount)) +
            '</td>' +
            '<td class="num mono">' +
            A.escapeHtml(A.formatINR(en.trainAmount)) +
            '</td>' +
            '<td class="num mono">' +
            A.escapeHtml(A.formatINR(en.metroAmount)) +
            '</td>' +
            '<td class="num mono">' +
            A.escapeHtml(A.formatINR(en.tiffinAmount)) +
            '</td>' +
            '<td class="num mono">' +
            A.escapeHtml(A.formatINR(en.busAmount)) +
            '</td>' +
            '<td class="num mono">' +
            A.escapeHtml(A.formatINR(en.lunchAmount)) +
            '</td>' +
            '<td>' +
            customTags +
            '</td>' +
            '<td style="max-width:200px;color:var(--text-soft);">' +
            (en.note ? A.escapeHtml(en.note) : '<span style="color:var(--text-muted);">—</span>') +
            '</td>' +
            '<td class="num mono" style="font-weight:800;color:var(--cyan);">' +
            A.escapeHtml(A.formatINR(en.totalAmount)) +
            '</td>' +
            '</tr>'
          );
        })
        .join('');

      mount.innerHTML =
        '<div class="table-scroll">' +
        '<table class="data-table">' +
        '<thead><tr>' +
        '<th>Date</th><th class="num">Auto (&#8377;)</th><th class="num">Train (&#8377;)</th><th class="num">Metro (&#8377;)</th>' +
        '<th class="num">Tiffin (&#8377;)</th><th class="num">Bus (&#8377;)</th><th class="num">Lunch (&#8377;)</th>' +
        '<th>Custom Costs</th><th>Note</th><th class="num">Total Amount (&#8377;)</th>' +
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
              A.escapeHtml(c[0]) +
              ': <strong class="mono">' +
              A.escapeHtml(A.formatINR(c[1])) +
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
                    A.escapeHtml(cc.name) +
                    '</span><strong class="mono">' +
                    A.escapeHtml(A.formatINR(cc.amount)) +
                    '</strong></div>'
                  );
                })
                .join('') +
              '</div>'
            : '';

        const noteBlock = en.note
          ? '<div class="note-line"><strong>Note:</strong> ' + A.escapeHtml(en.note) + '</div>'
          : '';

        return (
          '<article class="daily-card">' +
          '<div class="daily-card-top">' +
          '<div style="display:flex;align-items:center;gap:11px;">' +
          '<div class="day-badge"><small>' +
          A.escapeHtml(en.dayOfWeek || 'Day') +
          '</small><b>' +
          A.escapeHtml(String(en.dayOfMonth).padStart(2, '0')) +
          '</b></div>' +
          '<div><div style="font-weight:700;font-size:0.95rem;">' +
          A.escapeHtml(en.dateFormatted) +
          '</div><div style="font-size:0.75rem;color:var(--text-muted);">Daily Record</div></div>' +
          '</div>' +
          '<div class="mono" style="font-size:1.12rem;font-weight:800;color:var(--cyan);">' +
          A.escapeHtml(A.formatINR(en.totalAmount)) +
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
     5 Theme-Aware Interactive Chart.js Reports
     ------------------------------------------------------------------------ */
  function populateTrendSelector(months) {
    const sel = document.getElementById('dailyTrendMonthSelect');
    if (!sel) return;
    if (!months.length) {
      sel.innerHTML = '<option value="">No Months</option>';
      selectedTrendMonthId = null;
      return;
    }
    const stillExists = months.some(function (m) {
      return m.id === selectedTrendMonthId;
    });
    if (!stillExists) {
      selectedTrendMonthId = months[0].id;
    }
    sel.innerHTML = months
      .map(function (m) {
        return (
          '<option value="' +
          A.escapeHtml(m.id) +
          '"' +
          (m.id === selectedTrendMonthId ? ' selected' : '') +
          '>' +
          A.escapeHtml(m.label) +
          '</option>'
        );
      })
      .join('');
  }

  function destroyChart(key) {
    if (charts[key]) {
      charts[key].destroy();
      charts[key] = null;
    }
  }

  function getChartColors() {
    const isLight = document.documentElement.getAttribute('data-theme') === 'light';
    return {
      isLight: isLight,
      text: isLight ? '#334155' : '#cbd5e1',
      grid: isLight ? 'rgba(15, 23, 42, 0.08)' : 'rgba(148, 163, 255, 0.12)',
      tooltipBg: isLight ? '#0f172a' : '#0b1126',
    };
  }

  function renderDailyTrendChart(payload) {
    if (typeof window.Chart === 'undefined') return;
    destroyChart('dailyTrend');

    const canvas = document.getElementById('chartDailyTrend');
    if (!canvas || !canvas.getContext) return;
    const ctx = canvas.getContext('2d');
    const c = getChartColors();

    const trends = (payload.charts && payload.charts.dailyTrends) || {};
    const trendObj = (selectedTrendMonthId && trends[selectedTrendMonthId]) || null;
    const pts = (trendObj && trendObj.points) || [];

    const areaGrad = ctx.createLinearGradient(0, 0, 0, 290);
    areaGrad.addColorStop(0, 'rgba(34, 211, 238, 0.36)');
    areaGrad.addColorStop(1, 'rgba(139, 92, 246, 0.02)');

    charts.dailyTrend = new window.Chart(ctx, {
      type: 'line',
      data: {
        labels: pts.length ? pts.map(function (p) { return p.label; }) : ['No Entries'],
        datasets: [
          {
            label: (trendObj && trendObj.label) || 'Daily Spend',
            data: pts.length ? pts.map(function (p) { return p.total; }) : [0],
            borderColor: '#22d3ee',
            backgroundColor: areaGrad,
            pointBackgroundColor: '#8b5cf6',
            pointBorderColor: '#22d3ee',
            pointBorderWidth: 2,
            pointRadius: 4,
            pointHoverRadius: 6,
            borderWidth: 2.8,
            tension: 0.34,
            fill: true,
          },
        ],
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        animation: { duration: A.prefersReduced ? 0 : 850 },
        plugins: {
          legend: { display: false },
          tooltip: {
            backgroundColor: c.tooltipBg,
            padding: 12,
            cornerRadius: 10,
            callbacks: {
              label: function (ctxItem) {
                return ' Daily Spend: ' + A.formatINR(ctxItem.parsed.y);
              },
            },
          },
        },
        scales: {
          x: { ticks: { color: c.text, maxRotation: 45 }, grid: { display: false } },
          y: {
            beginAtZero: true,
            ticks: { color: c.text, callback: function (v) { return '₹' + v; } },
            grid: { color: c.grid },
          },
        },
      },
    });
  }

  function renderAllCharts(payload) {
    if (typeof window.Chart === 'undefined') return;
    ['monthly', 'dailyTrend', 'category', 'customCosts', 'overview'].forEach(destroyChart);

    const c = getChartColors();
    const series = (payload.charts && payload.charts.monthlyComparison) || [];
    const catDist = (payload.charts && payload.charts.categoryDistribution) || [];
    const customList = (payload.charts && payload.charts.customCostsBreakdown) || [];

    // 1. Monthly Expense Comparison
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
          animation: { duration: A.prefersReduced ? 0 : 900 },
          plugins: {
            legend: { display: false },
            tooltip: {
              backgroundColor: c.tooltipBg,
              padding: 12,
              cornerRadius: 10,
              callbacks: {
                label: function (item) {
                  return ' Monthly Total: ' + A.formatINR(item.parsed.y);
                },
              },
            },
          },
          scales: {
            x: { ticks: { color: c.text }, grid: { display: false } },
            y: {
              beginAtZero: true,
              ticks: { color: c.text, callback: function (v) { return '₹' + v; } },
              grid: { color: c.grid },
            },
          },
        },
      });
    }

    // 2. Daily Expense Trend
    renderDailyTrendChart(payload);

    // 3. Category-wise Expense Distribution
    const c3 = document.getElementById('chartCategoryDistribution');
    if (c3 && c3.getContext) {
      const activeCats = catDist.filter(function (item) { return Number(item.amount) > 0; });
      const labels3 = activeCats.length ? activeCats.map(function (i) { return i.label; }) : ['No Data'];
      const vals3 = activeCats.length ? activeCats.map(function (i) { return i.amount; }) : [1];
      const palette = ['#8b5cf6', '#3b82f6', '#22d3ee', '#10b981', '#f59e0b', '#ec4899', '#a855f7'];

      charts.category = new window.Chart(c3.getContext('2d'), {
        type: 'doughnut',
        data: {
          labels: labels3,
          datasets: [
            {
              data: vals3,
              backgroundColor: activeCats.length ? palette.slice(0, labels3.length) : ['rgba(148,163,184,0.25)'],
              borderColor: c.isLight ? '#ffffff' : '#0f1631',
              borderWidth: 3,
              hoverOffset: 8,
            },
          ],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          cutout: '62%',
          animation: { duration: A.prefersReduced ? 0 : 950 },
          plugins: {
            legend: {
              position: 'bottom',
              labels: { color: c.text, boxWidth: 12, padding: 14, usePointStyle: true },
            },
            tooltip: {
              backgroundColor: c.tooltipBg,
              padding: 12,
              cornerRadius: 10,
              callbacks: {
                label: function (item) {
                  if (!activeCats.length) return ' No expenses recorded';
                  return ' ' + item.label + ': ' + A.formatINR(item.parsed);
                },
              },
            },
          },
        },
      });
    }

    // 4. Custom Costs Breakdown (Horizontal Bar Chart)
    const c4 = document.getElementById('chartCustomCostsBreakdown');
    if (c4 && c4.getContext) {
      const topCustom = customList.slice(0, 8);
      const hasCustom = topCustom.length > 0;
      const ctx4 = c4.getContext('2d');
      const cusGrad = ctx4.createLinearGradient(0, 0, 320, 0);
      cusGrad.addColorStop(0, '#8b5cf6');
      cusGrad.addColorStop(1, '#ec4899');

      charts.customCosts = new window.Chart(ctx4, {
        type: 'bar',
        data: {
          labels: hasCustom ? topCustom.map(function (x) { return x.name; }) : ['No Custom Costs'],
          datasets: [
            {
              label: 'Custom Cost Total',
              data: hasCustom ? topCustom.map(function (x) { return x.amount; }) : [0],
              backgroundColor: hasCustom ? cusGrad : 'rgba(148,163,184,0.25)',
              borderRadius: 8,
              maxBarThickness: 28,
            },
          ],
        },
        options: {
          indexAxis: 'y',
          responsive: true,
          maintainAspectRatio: false,
          animation: { duration: A.prefersReduced ? 0 : 900 },
          plugins: {
            legend: { display: false },
            tooltip: {
              backgroundColor: c.tooltipBg,
              padding: 12,
              cornerRadius: 10,
              callbacks: {
                label: function (item) {
                  if (!hasCustom) return ' No custom costs in backup';
                  const row = topCustom[item.dataIndex];
                  const cnt = row ? row.count : 1;
                  return ' ' + A.formatINR(item.parsed.x) + ' (' + cnt + (cnt === 1 ? ' item)' : ' items)');
                },
              },
            },
          },
          scales: {
            x: {
              beginAtZero: true,
              ticks: { color: c.text, callback: function (v) { return '₹' + v; } },
              grid: { color: c.grid },
            },
            y: { ticks: { color: c.text }, grid: { display: false } },
          },
        },
      });
    }

    // 5. Monthly Spending Overview (Stacked Regular vs Custom + Total Trend Line)
    const c5 = document.getElementById('chartTotalOverview');
    if (c5 && c5.getContext) {
      charts.overview = new window.Chart(c5.getContext('2d'), {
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
          animation: { duration: A.prefersReduced ? 0 : 1000 },
          plugins: {
            legend: {
              position: 'top',
              labels: { color: c.text, usePointStyle: true, padding: 16 },
            },
            tooltip: {
              backgroundColor: c.tooltipBg,
              padding: 12,
              cornerRadius: 10,
              callbacks: {
                label: function (item) {
                  return ' ' + item.dataset.label + ': ' + A.formatINR(item.parsed.y);
                },
              },
            },
          },
          scales: {
            x: { stacked: true, ticks: { color: c.text }, grid: { display: false } },
            y: {
              stacked: true,
              beginAtZero: true,
              ticks: { color: c.text, callback: function (v) { return '₹' + v; } },
              grid: { color: c.grid },
            },
          },
        },
      });
    }
  }

  /* ------------------------------------------------------------------------
     Live AJAX Sync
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
      .then(function (res) { return res.json(); })
      .then(function (data) {
        renderDashboard(data);
        if (data && data.ok) {
          A.showToast('Live Data Synced', 'Dashboard refreshed from Your_Expenses_Backup.json.', 'success');
        } else {
          A.showToast('Sync Notice', (data && data.error) || 'Could not load backup.', 'error');
        }
      })
      .catch(function () {
        A.showToast('Network Error', 'Unable to reach live expenses API right now.', 'error');
      })
      .finally(function () {
        if (btn) btn.disabled = false;
      });
  }

  /* ------------------------------------------------------------------------
     Boot
     ------------------------------------------------------------------------ */
  document.addEventListener('DOMContentLoaded', function () {
    updateGreetingAndDate();
    A.initThemeToggle(function () {
      if (currentPayload && currentPayload.ok) {
        renderAllCharts(currentPayload);
      }
    });
    A.initMobileNav();
    A.initParticles();
    initModalControls();

    const trendSel = document.getElementById('dailyTrendMonthSelect');
    if (trendSel) {
      trendSel.addEventListener('change', function () {
        selectedTrendMonthId = trendSel.value;
        if (currentPayload && currentPayload.ok) {
          renderDailyTrendChart(currentPayload);
        }
      });
    }

    const syncBtn = document.getElementById('refreshDataBtn');
    if (syncBtn) syncBtn.addEventListener('click', refreshLiveData);

    renderDashboard(currentPayload);
    A.hidePreloader();
    A.runPageReveals();
  });
})();
