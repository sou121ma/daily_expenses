/**
 * Your Expenses — Public Dashboard Frontend Controller (Vanilla JS)
 * Read-only, XSS-safe DOM rendering, animated counters, and interactive Chart.js reports.
 */
(function () {
  'use strict';

  const state = {
    data: window.__YE_INITIAL_DATA__ || null,
    activeSection: 'dashboard',
    selectedMonthId: null,
    detailLayout: 'cards',
    detailSearch: '',
    charts: {}
  };

  const CHART_COLORS = [
    '#0f7656', // Auto
    '#2563eb', // Train
    '#7c3aed', // Metro
    '#d99b26', // Tiffin
    '#0891b2', // Bus
    '#e11d48', // Lunch
    '#f59e0b'  // Custom Costs
  ];

  // ---------- Safe Formatting & Escaping Helpers ----------
  function escapeHtml(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function formatInr(amount) {
    const num = Number(amount || 0);
    if (!Number.isFinite(num)) return '₹0';
    const hasFraction = Math.abs(num - Math.round(num)) > 0.001;
    return '₹' + num.toLocaleString('en-IN', {
      minimumFractionDigits: hasFraction ? 2 : 0,
      maximumFractionDigits: 2
    });
  }

  function animateCounter(el, targetValue, isCurrency) {
    if (!el) return;
    const prefersReduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const end = Number(targetValue || 0);
    if (prefersReduced) {
      el.textContent = isCurrency ? formatInr(end) : end.toLocaleString('en-IN');
      return;
    }

    const duration = 680;
    const startTime = performance.now();
    function tick(now) {
      const progress = Math.min((now - startTime) / duration, 1);
      const eased = 1 - Math.pow(1 - progress, 3);
      const current = end * eased;
      el.textContent = isCurrency
        ? formatInr(progress < 1 ? Math.round(current) : end)
        : Math.round(current).toLocaleString('en-IN');
      if (progress < 1) {
        requestAnimationFrame(tick);
      }
    }
    requestAnimationFrame(tick);
  }

  function showToast(title, message, type) {
    const stack = document.getElementById('toastStack');
    if (!stack) return;
    const toast = document.createElement('div');
    toast.className = 'toast ' + (type || 'info');

    const body = document.createElement('div');
    const tEl = document.createElement('div');
    tEl.className = 'toast-title';
    tEl.textContent = title;
    const mEl = document.createElement('div');
    mEl.className = 'toast-msg';
    mEl.textContent = message;

    body.appendChild(tEl);
    body.appendChild(mEl);
    toast.appendChild(body);
    stack.appendChild(toast);

    setTimeout(function () {
      toast.style.opacity = '0';
      toast.style.transform = 'translateX(20px)';
      toast.style.transition = 'all 250ms ease';
      setTimeout(function () { toast.remove(); }, 260);
    }, 3600);
  }

  // ---------- Theme Management ----------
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
    renderAllCharts();
  }

  // ---------- Navigation & Mobile Drawer ----------
  function closeDrawer() {
    document.getElementById('sidebar')?.classList.remove('open');
    document.getElementById('sidebarBackdrop')?.classList.remove('open');
  }

  function openDrawer() {
    document.getElementById('sidebar')?.classList.add('open');
    document.getElementById('sidebarBackdrop')?.classList.add('open');
  }

  function switchSection(sectionName, pushHash) {
    state.activeSection = sectionName;

    document.querySelectorAll('.view-section').forEach(function (sec) {
      sec.classList.remove('active');
    });

    const target = document.getElementById('view-' + sectionName);
    if (target) {
      target.classList.add('active');
    }

    const navSection = sectionName === 'month-detail' ? 'months' : sectionName;
    document.querySelectorAll('.nav-item').forEach(function (btn) {
      btn.classList.toggle('active', btn.getAttribute('data-section') === navSection);
    });

    const titles = {
      dashboard: 'Dashboard',
      months: 'Monthly Expenses',
      'month-detail': 'Daily Expense Details',
      reports: 'Reports & Charts',
      about: 'About'
    };
    const titleEl = document.getElementById('topbarTitle');
    if (titleEl) titleEl.textContent = titles[sectionName] || 'Dashboard';

    closeDrawer();
    window.scrollTo({ top: 0, behavior: 'smooth' });

    if (pushHash !== false) {
      const nextHash = sectionName === 'month-detail' && state.selectedMonthId
        ? '#month/' + encodeURIComponent(state.selectedMonthId)
        : '#' + sectionName;
      if (window.location.hash !== nextHash) {
        history.replaceState(null, '', nextHash);
      }
    }

    if (sectionName === 'reports' || sectionName === 'dashboard') {
      requestAnimationFrame(renderAllCharts);
    }
  }

  // ---------- Empty / Error State Handling ----------
  function renderGlobalErrorOrEmpty(payload) {
    const container = document.getElementById('globalStateContainer');
    const onboarding = document.getElementById('noBackupOnboarding');
    const sections = document.querySelectorAll('.view-section');

    if (payload && payload.ok) {
      if (container) container.style.display = 'none';
      if (onboarding) onboarding.style.display = 'none';
      return false;
    }

    sections.forEach(function (s) { s.classList.remove('active'); });

    // If server rendered the rich Banglish No-Backup Onboarding view, keep it visible
    if (payload && payload.status === 'missing' && onboarding) {
      onboarding.style.display = 'block';
      if (container) container.style.display = 'none';
      return true;
    }

    if (!container) return true;

    const isMissing = !payload || payload.status === 'missing' || payload.status === 'empty';
    const title = isMissing ? 'No Expense Backup Uploaded Yet' : 'Unable to Load Expense Backup';
    const desc = (payload && payload.error)
      ? payload.error
      : 'Please upload a valid Your Expenses JSON backup file from the Admin Panel.';

    container.style.display = 'block';
    container.innerHTML =
      '<div class="glass-card state-card">' +
        '<div class="state-icon ' + (isMissing ? '' : 'error') + '">' +
          '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="12" y1="18" x2="12" y2="12"/><line x1="12" y1="9" x2="12.01" y2="9"/></svg>' +
        '</div>' +
        '<h2 style="margin:0 0 8px;">' + escapeHtml(title) + '</h2>' +
        '<p style="margin:0 0 20px; color:var(--text-secondary);">' + escapeHtml(desc) + '</p>' +
        '<button type="button" class="btn btn-primary" id="retryLoadBtn">Retry Loading</button>' +
      '</div>';

    document.getElementById('retryLoadBtn')?.addEventListener('click', function () {
      fetchLatestData(true);
    });
    return true;
  }

  // ---------- Dashboard & Months Rendering ----------
  function buildMonthCardHtml(m) {
    const predefined = (m.categoryTotals?.auto || 0) +
      (m.categoryTotals?.train || 0) +
      (m.categoryTotals?.metro || 0) +
      (m.categoryTotals?.tiffin || 0) +
      (m.categoryTotals?.bus || 0) +
      (m.categoryTotals?.lunch || 0);
    const custom = m.categoryTotals?.custom || 0;
    const sum = predefined + custom;
    const prePct = sum > 0 ? Math.round((predefined / sum) * 100) : 100;
    const cusPct = sum > 0 ? (100 - prePct) : 0;

    return (
      '<article class="glass-card interactive month-card">' +
        '<div class="month-card-top">' +
          '<div>' +
            '<h4 class="month-card-title">' + escapeHtml(m.label) + '</h4>' +
            '<div class="month-card-meta">' + escapeHtml(m.entryCount) + ' Expense ' + (m.entryCount === 1 ? 'Entry' : 'Entries') + ' &bull; Avg ' + escapeHtml(formatInr(m.averagePerEntry)) + '</div>' +
          '</div>' +
          '<span class="badge-pill">' + escapeHtml(m.daysInMonth) + ' Days</span>' +
        '</div>' +
        '<div class="month-total-amount mono">' + escapeHtml(formatInr(m.monthGrandTotal)) + '</div>' +
        '<div>' +
          '<div class="mini-bar">' +
            '<div class="mini-bar-predefined" style="width:' + prePct + '%"></div>' +
            '<div class="mini-bar-custom" style="width:' + cusPct + '%"></div>' +
          '</div>' +
          '<div class="month-mini-legend" style="margin-top:6px;">' +
            '<span>Regular: <strong class="mono">' + escapeHtml(formatInr(predefined)) + '</strong></span>' +
            '<span>Custom: <strong class="mono">' + escapeHtml(formatInr(custom)) + '</strong></span>' +
          '</div>' +
        '</div>' +
        '<button type="button" class="btn btn-primary btn-sm view-month-btn" data-month-id="' + escapeHtml(m.id) + '">' +
          '<span>View Details</span>' +
          '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>' +
        '</button>' +
      '</article>'
    );
  }

  function bindMonthCardClicks(container) {
    if (!container) return;
    container.querySelectorAll('.view-month-btn').forEach(function (btn) {
      btn.addEventListener('click', function () {
        const monthId = btn.getAttribute('data-month-id');
        if (monthId) openMonthDetail(monthId);
      });
    });
  }

  function renderDashboardAndLists() {
    const payload = state.data;
    if (renderGlobalErrorOrEmpty(payload)) return;

    const userName = payload.profile?.fullName || 'Expense Ledger';
    const summary = payload.summary;
    const months = payload.months || [];

    // Header & Hero
    const sidebarUser = document.getElementById('sidebarUserName');
    if (sidebarUser) sidebarUser.textContent = userName;
    document.title = 'Your Expenses — ' + userName;

    const heroGreeting = document.getElementById('heroGreeting');
    if (heroGreeting) heroGreeting.textContent = userName;
    const heroVer = document.getElementById('heroAppVersion');
    if (heroVer) heroVer.textContent = payload.meta?.appVersion || '1.1';
    const heroLastSync = document.getElementById('heroLastSync');
    if (heroLastSync) heroLastSync.textContent = payload.fileMeta?.lastModifiedDisplay || '—';
    const heroAvgEntry = document.getElementById('heroAvgEntry');
    if (heroAvgEntry) heroAvgEntry.textContent = formatInr(summary.averagePerEntry);

    const topSub = document.getElementById('topbarSubtitle');
    if (topSub) topSub.textContent = userName + ' • Updated ' + (payload.fileMeta?.lastModifiedDisplay || '');

    // 5 KPI Counters
    animateCounter(document.getElementById('kpiTotalExpenses'), summary.totalExpenses, true);
    animateCounter(document.getElementById('kpiTotalMonths'), summary.totalMonths, false);
    animateCounter(document.getElementById('kpiTotalEntries'), summary.totalEntries, false);
    animateCounter(document.getElementById('kpiCurrentMonth'), summary.currentMonth?.total || 0, true);
    animateCounter(document.getElementById('kpiPrevMonth'), summary.previousMonth?.total || 0, true);

    const customFoot = document.getElementById('kpiCustomCostsFoot');
    if (customFoot) {
      customFoot.textContent = summary.totalCustomCostsCount + ' custom cost items (' + formatInr(summary.totalCustomCostsAmount) + ')';
    }
    const curLabel = document.getElementById('kpiCurrentMonthLabel');
    if (curLabel) {
      curLabel.textContent = (summary.currentMonth?.label || '') +
        (summary.currentMonth?.hasData ? ' • ' + summary.currentMonth.entryCount + ' entries' : ' • No records yet');
    }
    const prevLabel = document.getElementById('kpiPrevMonthLabel');
    if (prevLabel) {
      prevLabel.textContent = (summary.previousMonth?.label || '') +
        (summary.previousMonth?.hasData ? ' • ' + summary.previousMonth.entryCount + ' entries' : ' • No records yet');
    }

    // Recent months on dashboard (top 3)
    const recentContainer = document.getElementById('dashboardRecentMonths');
    if (recentContainer) {
      if (months.length === 0) {
        recentContainer.innerHTML = '<div class="glass-card state-card" style="grid-column:1/-1;"><h3 style="margin:0 0 6px;">No Monthly Ledgers Yet</h3><p style="margin:0;color:var(--text-secondary);">Your backup currently has 0 saved months.</p></div>';
      } else {
        recentContainer.innerHTML = months.slice(0, 3).map(buildMonthCardHtml).join('');
        bindMonthCardClicks(recentContainer);
      }
    }

    // All months grid
    const allGrid = document.getElementById('allMonthsGrid');
    const monthsSub = document.getElementById('monthsSubtitle');
    if (monthsSub) {
      monthsSub.textContent = months.length + ' monthly expense ' + (months.length === 1 ? 'ledger' : 'ledgers') + ' loaded dynamically from JSON';
    }
    if (allGrid) {
      if (months.length === 0) {
        allGrid.innerHTML = '<div class="glass-card state-card" style="grid-column:1/-1;"><h3 style="margin:0 0 6px;">No Monthly Records Found</h3><p style="margin:0;color:var(--text-secondary);">Add a month in Your Expenses Android app and upload the backup from /admin.</p></div>';
      } else {
        allGrid.innerHTML = months.map(buildMonthCardHtml).join('');
        bindMonthCardClicks(allGrid);
      }
    }

    // About section metadata
    const setText = function (id, val) {
      const el = document.getElementById(id);
      if (el) el.textContent = val;
    };
    setText('aboutUserName', userName);
    setText('aboutAppVersion', payload.meta?.appVersion || '2.0');
    setText('aboutFileName', payload.fileMeta?.fileName || 'Your_Expenses_Backup.json');
    setText('aboutExportedAt', payload.meta?.exportedAtDisplay || '—');
    setText('aboutFileSize', payload.fileMeta?.sizeFormatted || '0 B');

    // Trend Month Selector in Reports
    const trendSelect = document.getElementById('trendMonthSelect');
    if (trendSelect) {
      const prevVal = trendSelect.value;
      trendSelect.innerHTML = '';
      months.forEach(function (m) {
        const opt = document.createElement('option');
        opt.value = m.id;
        opt.textContent = m.label + ' (' + formatInr(m.monthGrandTotal) + ')';
        trendSelect.appendChild(opt);
      });
      if (prevVal && months.some(function (m) { return m.id === prevVal; })) {
        trendSelect.value = prevVal;
      }
    }

    // Refresh active detail view if open
    if (state.activeSection === 'month-detail' && state.selectedMonthId) {
      renderMonthDetailView();
    }
  }

  // ---------- Daily Expense Details View ----------
  function openMonthDetail(monthId) {
    state.selectedMonthId = monthId;
    state.detailSearch = '';
    const searchEl = document.getElementById('detailSearchInput');
    if (searchEl) searchEl.value = '';
    renderMonthDetailView();
    switchSection('month-detail');
  }

  function renderMonthDetailView() {
    const months = state.data?.months || [];
    const month = months.find(function (m) { return m.id === state.selectedMonthId; });
    if (!month) {
      switchSection('months');
      return;
    }

    document.getElementById('detailMonthBadge').textContent = month.daysInMonth + ' Calendar Days • ' + month.entryCount + ' Entries';
    document.getElementById('detailMonthTitle').textContent = month.label;
    document.getElementById('detailMonthMeta').textContent = 'Source sheet: ' + month.fileName;
    document.getElementById('detailMonthGrandTotal').textContent = formatInr(month.monthGrandTotal);
    document.getElementById('detailMonthAvg').textContent = formatInr(month.averagePerEntry);

    // Category Totals Strip (Auto, Train, Metro, Tiffin, Bus, Lunch, Custom Costs — NO Extra field)
    const cats = [
      ['Auto', month.categoryTotals.auto],
      ['Train', month.categoryTotals.train],
      ['Metro', month.categoryTotals.metro],
      ['Tiffin', month.categoryTotals.tiffin],
      ['Bus', month.categoryTotals.bus],
      ['Lunch', month.categoryTotals.lunch],
      ['Custom Costs', month.categoryTotals.custom]
    ];
    const strip = document.getElementById('detailCategoryStrip');
    if (strip) {
      strip.innerHTML = cats.map(function (c) {
        return '<div class="cat-chip-card">' +
          '<span class="cat-chip-label">' + escapeHtml(c[0]) + '</span>' +
          '<span class="cat-chip-val mono">' + escapeHtml(formatInr(c[1])) + '</span>' +
        '</div>';
      }).join('');
    }

    const q = state.detailSearch.trim().toLowerCase();
    const filtered = (month.entries || []).filter(function (entry) {
      if (!q) return true;
      if ((entry.dateFormatted || '').toLowerCase().includes(q)) return true;
      if ((entry.note || '').toLowerCase().includes(q)) return true;
      return (entry.customCosts || []).some(function (cc) {
        return (cc.name || '').toLowerCase().includes(q);
      });
    });

    const container = document.getElementById('detailEntriesContainer');
    if (!container) return;

    if (filtered.length === 0) {
      container.innerHTML =
        '<div class="glass-card state-card">' +
          '<h3 style="margin:0 0 6px;">No Matching Daily Entries</h3>' +
          '<p style="margin:0;color:var(--text-secondary);">' +
            (q ? 'No entries matched "' + escapeHtml(state.detailSearch) + '".' : 'No daily expense entries recorded for ' + escapeHtml(month.label) + '.') +
          '</p>' +
        '</div>';
      return;
    }

    if (state.detailLayout === 'table') {
      const rowsHtml = filtered.map(function (entry) {
        const customHtml = (entry.customCosts && entry.customCosts.length > 0)
          ? entry.customCosts.map(function (cc) {
              return '<span class="table-custom-chip">' + escapeHtml(cc.name) + ': <strong class="mono">' + escapeHtml(formatInr(cc.amount)) + '</strong></span>';
            }).join('')
          : '<span style="color:var(--text-muted);">—</span>';

        return '<tr>' +
          '<td style="white-space:nowrap;"><strong>' + escapeHtml(entry.dateFormatted) + '</strong><div style="font-size:0.74rem;color:var(--text-muted);">' + escapeHtml(entry.dayOfWeek) + '</div></td>' +
          '<td class="num mono">' + (entry.autoAmount > 0 ? escapeHtml(formatInr(entry.autoAmount)) : '—') + '</td>' +
          '<td class="num mono">' + (entry.trainAmount > 0 ? escapeHtml(formatInr(entry.trainAmount)) : '—') + '</td>' +
          '<td class="num mono">' + (entry.metroAmount > 0 ? escapeHtml(formatInr(entry.metroAmount)) : '—') + '</td>' +
          '<td class="num mono">' + (entry.tiffinAmount > 0 ? escapeHtml(formatInr(entry.tiffinAmount)) : '—') + '</td>' +
          '<td class="num mono">' + (entry.busAmount > 0 ? escapeHtml(formatInr(entry.busAmount)) : '—') + '</td>' +
          '<td class="num mono">' + (entry.lunchAmount > 0 ? escapeHtml(formatInr(entry.lunchAmount)) : '—') + '</td>' +
          '<td>' + customHtml + '</td>' +
          '<td>' + (entry.note ? escapeHtml(entry.note) : '<span style="color:var(--text-muted);">—</span>') + '</td>' +
          '<td class="num mono"><strong style="color:var(--brand-primary);">' + escapeHtml(formatInr(entry.totalAmount)) + '</strong></td>' +
        '</tr>';
      }).join('');

      container.innerHTML =
        '<div class="table-wrap">' +
          '<table class="expense-table">' +
            '<thead><tr>' +
              '<th>Date</th>' +
              '<th class="num">Auto (₹)</th>' +
              '<th class="num">Train (₹)</th>' +
              '<th class="num">Metro (₹)</th>' +
              '<th class="num">Tiffin (₹)</th>' +
              '<th class="num">Bus (₹)</th>' +
              '<th class="num">Lunch (₹)</th>' +
              '<th>Custom Costs</th>' +
              '<th>Note</th>' +
              '<th class="num">Total (₹)</th>' +
            '</tr></thead>' +
            '<tbody>' + rowsHtml + '</tbody>' +
          '</table>' +
        '</div>';
    } else {
      const cardsHtml = filtered.map(function (entry) {
        const pills = [];
        if (entry.autoAmount > 0) pills.push('Auto: ' + formatInr(entry.autoAmount));
        if (entry.trainAmount > 0) pills.push('Train: ' + formatInr(entry.trainAmount));
        if (entry.metroAmount > 0) pills.push('Metro: ' + formatInr(entry.metroAmount));
        if (entry.tiffinAmount > 0) pills.push('Tiffin: ' + formatInr(entry.tiffinAmount));
        if (entry.busAmount > 0) pills.push('Bus: ' + formatInr(entry.busAmount));
        if (entry.lunchAmount > 0) pills.push('Lunch: ' + formatInr(entry.lunchAmount));

        const pillsHtml = pills.length > 0
          ? '<div class="expense-pills">' + pills.map(function (p) { return '<span class="exp-pill mono">' + escapeHtml(p) + '</span>'; }).join('') + '</div>'
          : '';

        const customHtml = (entry.customCosts && entry.customCosts.length > 0)
          ? '<div class="custom-costs-box">' +
              '<div class="custom-costs-title">Custom Costs</div>' +
              entry.customCosts.map(function (cc) {
                return '<div class="custom-cost-row"><span>' + escapeHtml(cc.name) + '</span><strong class="mono">' + escapeHtml(formatInr(cc.amount)) + '</strong></div>';
              }).join('') +
            '</div>'
          : '';

        const noteHtml = entry.note
          ? '<div class="day-note"><strong>Note:</strong> ' + escapeHtml(entry.note) + '</div>'
          : '';

        return '<article class="glass-card interactive day-card">' +
          '<div class="day-card-head">' +
            '<div class="day-date-wrap">' +
              '<div class="day-cal-badge">' +
                '<span class="day-cal-dow">' + escapeHtml(entry.dayOfWeek || 'DAY') + '</span>' +
                '<span class="day-cal-num mono">' + escapeHtml(entry.dayOfMonth) + '</span>' +
              '</div>' +
              '<div>' +
                '<div style="font-weight:800; font-size:0.95rem;">' + escapeHtml(entry.dateFormatted) + '</div>' +
                '<div style="font-size:0.75rem; color:var(--text-muted);">Daily Expense Record</div>' +
              '</div>' +
            '</div>' +
            '<div class="day-total mono">' + escapeHtml(formatInr(entry.totalAmount)) + '</div>' +
          '</div>' +
          pillsHtml +
          customHtml +
          noteHtml +
        '</article>';
      }).join('');

      container.innerHTML = '<div class="daily-cards-grid">' + cardsHtml + '</div>';
    }
  }

  // ---------- Interactive Chart.js Reports ----------
  function destroyChart(key) {
    if (state.charts[key]) {
      state.charts[key].destroy();
      delete state.charts[key];
    }
  }

  function getThemeChartPalette() {
    const isDark = document.documentElement.getAttribute('data-theme') === 'dark';
    return {
      text: isDark ? '#a7c3b8' : '#435c53',
      grid: isDark ? 'rgba(190, 240, 220, 0.08)' : 'rgba(15, 62, 46, 0.08)',
      primary: isDark ? '#2ed19a' : '#0f7656',
      primaryFill: isDark ? 'rgba(46, 209, 154, 0.22)' : 'rgba(15, 118, 86, 0.16)',
      gold: isDark ? '#f3be50' : '#d99b26'
    };
  }

  function renderMonthlyBarChart(canvasId, key) {
    const canvas = document.getElementById(canvasId);
    if (!canvas || typeof Chart === 'undefined') return;
    destroyChart(key);

    const series = state.data?.charts?.monthlyComparison || [];
    const palette = getThemeChartPalette();

    state.charts[key] = new Chart(canvas, {
      type: 'bar',
      data: {
        labels: series.map(function (m) { return m.label; }),
        datasets: [{
          label: 'Monthly Total (₹)',
          data: series.map(function (m) { return m.total; }),
          backgroundColor: palette.primary,
          borderRadius: 10,
          maxBarThickness: 46
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { display: false },
          tooltip: {
            callbacks: {
              label: function (ctx) { return ' Total: ' + formatInr(ctx.parsed.y); }
            }
          }
        },
        scales: {
          x: { ticks: { color: palette.text }, grid: { display: false } },
          y: {
            beginAtZero: true,
            ticks: { color: palette.text, callback: function (v) { return '₹' + v; } },
            grid: { color: palette.grid }
          }
        }
      }
    });
  }

  function renderCategoryDoughnutChart(canvasId, key) {
    const canvas = document.getElementById(canvasId);
    if (!canvas || typeof Chart === 'undefined') return;
    destroyChart(key);

    const cats = (state.data?.charts?.categories || []).filter(function (c) { return c.amount > 0; });
    const palette = getThemeChartPalette();

    state.charts[key] = new Chart(canvas, {
      type: 'doughnut',
      data: {
        labels: cats.length ? cats.map(function (c) { return c.label; }) : ['No Expenses'],
        datasets: [{
          data: cats.length ? cats.map(function (c) { return c.amount; }) : [1],
          backgroundColor: cats.length ? CHART_COLORS.slice(0, cats.length) : [palette.grid],
          borderWidth: 0,
          hoverOffset: 8
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        cutout: '62%',
        plugins: {
          legend: {
            position: 'bottom',
            labels: { color: palette.text, usePointStyle: true, padding: 14 }
          },
          tooltip: {
            callbacks: {
              label: function (ctx) {
                return cats.length ? (' ' + ctx.label + ': ' + formatInr(ctx.parsed)) : ' No expenses yet';
              }
            }
          }
        }
      }
    });
  }

  function renderDailyTrendChart() {
    const canvas = document.getElementById('reportDailyTrendChart');
    if (!canvas || typeof Chart === 'undefined') return;
    destroyChart('reportDailyTrend');

    const months = state.data?.months || [];
    const select = document.getElementById('trendMonthSelect');
    const selectedId = select?.value || (months[0] ? months[0].id : null);
    const month = months.find(function (m) { return m.id === selectedId; }) || months[0];
    const entries = month ? (month.entries || []) : [];
    const palette = getThemeChartPalette();

    state.charts.reportDailyTrend = new Chart(canvas, {
      type: 'line',
      data: {
        labels: entries.map(function (e) { return 'Day ' + e.dayOfMonth; }),
        datasets: [{
          label: month ? (month.label + ' Daily Spending (₹)') : 'Daily Spending (₹)',
          data: entries.map(function (e) { return e.totalAmount; }),
          borderColor: palette.primary,
          backgroundColor: palette.primaryFill,
          fill: true,
          tension: 0.36,
          pointRadius: 5,
          pointHoverRadius: 7,
          pointBackgroundColor: palette.gold,
          pointBorderColor: palette.primary,
          pointBorderWidth: 2
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { labels: { color: palette.text } },
          tooltip: {
            callbacks: {
              label: function (ctx) { return ' Spent: ' + formatInr(ctx.parsed.y); }
            }
          }
        },
        scales: {
          x: { ticks: { color: palette.text }, grid: { display: false } },
          y: {
            beginAtZero: true,
            ticks: { color: palette.text, callback: function (v) { return '₹' + v; } },
            grid: { color: palette.grid }
          }
        }
      }
    });
  }

  function renderCustomCostsChart() {
    const canvas = document.getElementById('reportCustomCostsChart');
    if (!canvas || typeof Chart === 'undefined') return;
    destroyChart('reportCustomCosts');

    const items = (state.data?.charts?.customCostsBreakdown || []).slice(0, 10);
    const palette = getThemeChartPalette();

    state.charts.reportCustomCosts = new Chart(canvas, {
      type: 'bar',
      data: {
        labels: items.length ? items.map(function (i) { return i.name; }) : ['No Custom Costs'],
        datasets: [{
          label: 'Amount (₹)',
          data: items.length ? items.map(function (i) { return i.amount; }) : [0],
          backgroundColor: palette.gold,
          borderRadius: 8,
          maxBarThickness: 26
        }]
      },
      options: {
        indexAxis: 'y',
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { display: false },
          tooltip: {
            callbacks: {
              label: function (ctx) { return ' Total: ' + formatInr(ctx.parsed.x); }
            }
          }
        },
        scales: {
          x: {
            beginAtZero: true,
            ticks: { color: palette.text, callback: function (v) { return '₹' + v; } },
            grid: { color: palette.grid }
          },
          y: { ticks: { color: palette.text }, grid: { display: false } }
        }
      }
    });
  }

  function renderOverviewStackedChart() {
    const canvas = document.getElementById('reportOverviewChart');
    if (!canvas || typeof Chart === 'undefined') return;
    destroyChart('reportOverview');

    const series = state.data?.charts?.monthlyComparison || [];
    const palette = getThemeChartPalette();

    state.charts.reportOverview = new Chart(canvas, {
      type: 'bar',
      data: {
        labels: series.map(function (m) { return m.label; }),
        datasets: [
          {
            label: 'Regular Categories (₹)',
            data: series.map(function (m) { return m.predefinedTotal; }),
            backgroundColor: palette.primary,
            borderRadius: 6
          },
          {
            label: 'Custom Costs (₹)',
            data: series.map(function (m) { return m.customTotal; }),
            backgroundColor: palette.gold,
            borderRadius: 6
          }
        ]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: {
            position: 'bottom',
            labels: { color: palette.text, usePointStyle: true }
          },
          tooltip: {
            callbacks: {
              label: function (ctx) { return ' ' + ctx.dataset.label + ': ' + formatInr(ctx.parsed.y); }
            }
          }
        },
        scales: {
          x: { stacked: true, ticks: { color: palette.text }, grid: { display: false } },
          y: {
            stacked: true,
            beginAtZero: true,
            ticks: { color: palette.text, callback: function (v) { return '₹' + v; } },
            grid: { color: palette.grid }
          }
        }
      }
    });
  }

  function renderAllCharts() {
    if (!state.data || !state.data.ok) return;
    renderMonthlyBarChart('dashMonthlyChart', 'dashMonthly');
    renderCategoryDoughnutChart('dashCategoryChart', 'dashCategory');
    renderMonthlyBarChart('reportMonthlyChart', 'reportMonthly');
    renderCategoryDoughnutChart('reportCategoryChart', 'reportCategory');
    renderDailyTrendChart();
    renderCustomCostsChart();
    renderOverviewStackedChart();
  }

  // ---------- Live API Fetch ----------
  async function fetchLatestData(notify) {
    try {
      const apiBase = window.__YE_API_URL__ || 'api/expenses.php';
      const sep = apiBase.includes('?') ? '&' : '?';
      const res = await fetch(apiBase + sep + '_t=' + Date.now(), {
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { 'Accept': 'application/json' }
      });
      if (res.status === 401) {
        window.location.href = window.__YE_LOGIN_URL__ || './';
        return;
      }
      const json = await res.json();
      state.data = json;
      renderDashboardAndLists();
      renderAllCharts();
      if (notify) {
        if (json.ok) {
          showToast('Data Refreshed', 'Loaded your latest expense records.', 'success');
        } else {
          showToast('Notice', json.error || 'Backup file unavailable.', 'error');
        }
      }
    } catch (_err) {
      if (notify) {
        showToast('Network Error', 'Could not fetch latest backup data from server.', 'error');
      }
    }
  }

  // ---------- Hash Routing ----------
  function handleInitialHash() {
    const hash = (window.location.hash || '').replace(/^#/, '');
    if (hash.startsWith('month/')) {
      const id = decodeURIComponent(hash.slice(6));
      if (state.data?.months?.some(function (m) { return m.id === id; })) {
        openMonthDetail(id);
        return;
      }
    }
    if (['dashboard', 'months', 'reports', 'about'].includes(hash)) {
      switchSection(hash, false);
    }
  }

  // ---------- Bootstrap ----------
  document.addEventListener('DOMContentLoaded', function () {
    syncThemeIcons();

    // Navigation buttons
    document.querySelectorAll('.nav-item').forEach(function (btn) {
      btn.addEventListener('click', function () {
        const sec = btn.getAttribute('data-section');
        if (sec) switchSection(sec);
      });
    });

    document.getElementById('menuToggleBtn')?.addEventListener('click', openDrawer);
    document.getElementById('sidebarBackdrop')?.addEventListener('click', closeDrawer);
    document.getElementById('themeToggleBtn')?.addEventListener('click', toggleTheme);
    document.getElementById('refreshDataBtn')?.addEventListener('click', function () {
      fetchLatestData(true);
    });

    document.getElementById('dashViewAllMonthsBtn')?.addEventListener('click', function () {
      switchSection('months');
    });
    document.getElementById('dashOpenReportsBtn')?.addEventListener('click', function () {
      switchSection('reports');
    });
    document.getElementById('backToMonthsBtn')?.addEventListener('click', function () {
      switchSection('months');
    });

    document.getElementById('kpiCurrentMonthCard')?.addEventListener('click', function () {
      const cur = state.data?.summary?.currentMonth;
      if (cur && cur.hasData) {
        openMonthDetail(cur.id);
      } else {
        showToast('No Records', 'No expense entries found for ' + (cur?.label || 'current month') + '.', 'info');
      }
    });

    document.getElementById('kpiPrevMonthCard')?.addEventListener('click', function () {
      const prev = state.data?.summary?.previousMonth;
      if (prev && prev.hasData) {
        openMonthDetail(prev.id);
      } else {
        showToast('No Records', 'No expense entries found for ' + (prev?.label || 'previous month') + '.', 'info');
      }
    });

    // Detail layout switch & search
    document.querySelectorAll('.segmented-btn').forEach(function (btn) {
      btn.addEventListener('click', function () {
        state.detailLayout = btn.getAttribute('data-layout') || 'cards';
        document.querySelectorAll('.segmented-btn').forEach(function (b) {
          b.classList.toggle('active', b === btn);
        });
        renderMonthDetailView();
      });
    });

    document.getElementById('detailSearchInput')?.addEventListener('input', function (e) {
      state.detailSearch = e.target.value || '';
      renderMonthDetailView();
    });

    document.getElementById('trendMonthSelect')?.addEventListener('change', renderDailyTrendChart);

    // Render initial SSR data immediately
    renderDashboardAndLists();
    handleInitialHash();
    renderAllCharts();

    // Hide page loader smoothly
    setTimeout(function () {
      document.getElementById('pageLoader')?.classList.add('hidden');
    }, 220);
  });
})();
