<?php
declare(strict_types=1);

/**
 * Your Expenses (Classic Website) — Public Expense Dashboard Homepage
 * Uses shared mobile-number session across Classic (/your_expence) & Modern (/your_expence2).
 */

require_once __DIR__ . '/includes/functions.php';
require_once __DIR__ . '/includes/auth_views.php';

sendSecurityHeaders();
sendNoCacheHeaders();

$loggedInMobile = yeGetLoggedInMobile();
$loginError = null;
if ($loggedInMobile === null && !empty($_SESSION['ye_login_error']) && is_string($_SESSION['ye_login_error'])) {
    $loginError = $_SESSION['ye_login_error'];
    unset($_SESSION['ye_login_error']);
}

$initialPayload = $loggedInMobile !== null ? buildExpensesApiPayload($loggedInMobile) : null;
$hasBackupData = $initialPayload !== null && ($initialPayload['ok'] ?? false);
$isMissingBackup = $initialPayload !== null && (($initialPayload['status'] ?? '') === 'missing');
$userName = $hasBackupData
    ? ((string) ($initialPayload['profile']['fullName'] ?? 'Expense Ledger'))
    : ($loggedInMobile !== null ? ('Mobile ' . $loggedInMobile) : 'Welcome');
$backupFileName = $initialPayload !== null
    ? ((string) ($initialPayload['fileMeta']['fileName'] ?? yeBuildBackupFilename((string) $loggedInMobile)))
    : '';

$cssVer = assetVersion('assets/css/style.css');
$jsVer = assetVersion('assets/js/app.js');
$authJsVer = assetVersion('assets/js/auth.js');
$cacheToken = getCacheVersionToken();
?>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="description" content="Your Expenses — Responsive personal expense ledger, monthly analytics, and interactive spending reports.">
  <link rel="canonical" href="<?= e(YE_SITE_URL) ?>/">
  <meta property="og:title" content="Your Expenses — <?= e($userName) ?>">
  <meta property="og:url" content="<?= e(YE_SITE_URL) ?>/">
  <title>Your Expenses — <?= e($userName) ?></title>
  <link rel="icon" type="image/svg+xml" href="<?= e(appUrl('assets/images/favicon.svg')) ?>">
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link href="https://fonts.googleapis.com/css2?family=JetBrains+Mono:wght@500;700&family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap" rel="stylesheet">
  <link rel="stylesheet" href="<?= e(appUrl('assets/css/style.css?v=' . $cssVer)) ?>">
  <script>
    (function () {
      var saved = localStorage.getItem('ye_theme');
      var prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
      document.documentElement.setAttribute('data-theme', saved || (prefersDark ? 'dark' : 'light'));
    })();
  </script>
</head>
<body>
  <div class="ambient-bg" aria-hidden="true"></div>

<?php if ($loggedInMobile === null): ?>
  <!-- Logged-Out Welcome & Shared Mobile Login Layout -->
  <div class="classic-auth-page">
    <header class="classic-auth-topbar">
      <div class="brand-block" style="padding:0;">
        <img src="<?= e(appUrl('assets/images/logo.svg')) ?>" alt="Your Expenses Logo">
        <div>
          <div class="brand-title">Your Expenses</div>
          <div class="brand-user">Classic Web Portal v<?= e(YE_WEB_VERSION) ?></div>
        </div>
      </div>

      <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap;">
        <a href="<?= e(YE_MODERN_SITE_URL) ?>" class="btn btn-secondary btn-sm">Modern View</a>
        <a href="<?= e(appUrl('admin/')) ?>" class="btn btn-secondary btn-sm">Admin Panel</a>
        <button type="button" class="icon-btn" id="themeToggleBtn" aria-label="Toggle light or dark theme" title="Toggle Light / Dark Mode">
          <svg id="themeIconSun" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/></svg>
          <svg id="themeIconMoon" style="display:none;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>
          <span class="btn-label-desktop" id="themeLabel">Theme</span>
        </button>
      </div>
    </header>

    <main class="classic-auth-main">
      <?php yeClassicRenderWelcomeLoginView('public', $loginError); ?>
    </main>

    <footer class="site-footer" style="max-width:1180px; width:100%; margin:0 auto;">
      <span>Your Expenses Classic Portal v<?= e(YE_WEB_VERSION) ?> &bull; Created by Soumajit Maity</span>
      <span>Shared Multi-User Session &bull; Individual JSON Backups</span>
    </footer>
  </div>

  <script src="<?= e(appUrl('assets/js/auth.js?v=' . $authJsVer)) ?>" defer></script>
</body>
</html>
<?php exit; endif; ?>

  <!-- Smooth Initial Page Loader -->
  <div class="page-loader" id="pageLoader" aria-hidden="true">
    <div class="loader-card">
      <img src="<?= e(appUrl('assets/images/logo.svg')) ?>" alt="Your Expenses" class="loader-logo">
      <div class="loader-spinner"></div>
    </div>
  </div>

  <!-- Mobile Sidebar Backdrop -->
  <div class="sidebar-backdrop" id="sidebarBackdrop"></div>

  <div class="app-shell">
    <!-- Responsive Navigation Sidebar -->
    <aside class="sidebar" id="sidebar" aria-label="Main navigation">
      <div class="brand-block">
        <img src="<?= e(appUrl('assets/images/logo.svg')) ?>" alt="Your Expenses Logo">
        <div style="min-width:0;">
          <div class="brand-title">Your Expenses</div>
          <div class="brand-user" id="sidebarUserName"><?= e($userName) ?></div>
        </div>
      </div>

      <nav class="nav-list" role="navigation">
        <button type="button" class="nav-item active" data-section="dashboard">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="7" height="9" rx="2"/><rect x="14" y="3" width="7" height="5" rx="2"/><rect x="14" y="12" width="7" height="9" rx="2"/><rect x="3" y="16" width="7" height="5" rx="2"/></svg>
          <span>Dashboard</span>
        </button>

        <button type="button" class="nav-item" data-section="months">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
          <span>Monthly Expenses</span>
        </button>

        <button type="button" class="nav-item" data-section="reports">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
          <span>Reports</span>
        </button>

        <button type="button" class="nav-item" data-section="about">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
          <span>About</span>
        </button>

        <a href="<?= e(appUrl('admin/')) ?>" class="nav-item" style="text-decoration:none;">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
          <span>Admin Panel</span>
        </a>

        <a href="<?= e(YE_MODERN_SITE_URL) ?>" class="nav-item" style="text-decoration:none;">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
          <span>Modern Website</span>
        </a>
      </nav>

      <div class="sidebar-footer">
        <div class="readonly-pill">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"/></svg>
          <span class="mono"><?= e($loggedInMobile) ?></span>
        </div>
        <button type="button" class="btn btn-secondary btn-sm" id="refreshDataBtn">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
          <span>Refresh Live Data</span>
        </button>
      </div>
    </aside>

    <!-- Main Workspace -->
    <div class="main-wrap">
      <header class="topbar">
        <div class="topbar-left">
          <button type="button" class="menu-btn" id="menuToggleBtn" aria-label="Open menu">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
          </button>
          <div class="topbar-heading">
            <h1 class="topbar-title" id="topbarTitle">Dashboard</h1>
            <p class="topbar-subtitle" id="topbarSubtitle">Synced with <?= e($backupFileName) ?></p>
          </div>
        </div>

        <div class="topbar-actions">
          <button type="button" class="icon-btn" id="themeToggleBtn" aria-label="Toggle light or dark theme" title="Toggle Light / Dark Mode">
            <svg id="themeIconSun" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/></svg>
            <svg id="themeIconMoon" style="display:none;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>
            <span class="btn-label-desktop" id="themeLabel">Theme</span>
          </button>

          <a href="<?= e(appUrl('logout.php')) ?>" class="btn btn-logout btn-sm" title="Log out across both Classic and Modern websites">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
            <span>Logout</span>
          </a>
        </div>
      </header>

      <main class="content">
        <?php if ($isMissingBackup): ?>
          <?php yeClassicRenderNoBackupOnboardingView($loggedInMobile, false); ?>
        <?php endif; ?>

        <!-- Error / Missing Backup State Container -->
        <div id="globalStateContainer" style="display:none;"></div>

        <!-- 1. DASHBOARD VIEW -->
        <section id="view-dashboard" class="view-section <?= $isMissingBackup ? '' : 'active' ?>" aria-label="Dashboard">
          <div class="hero-banner">
            <div class="hero-grid">
              <div>
                <div class="hero-badge">
                  <span>Your Expenses v<span id="heroAppVersion">2.0</span></span>
                </div>
                <h2 class="hero-title" id="heroGreeting">Welcome, <?= e($userName) ?></h2>
                <p class="hero-sub">Real-time read-only overview of your monthly commute, daily lunch, and custom expenses synced directly from your personal Android backup.</p>
              </div>
              <div class="hero-meta-pills">
                <div class="hero-pill">
                  <span class="hero-pill-label">Last Backup Sync</span>
                  <span class="hero-pill-value mono" id="heroLastSync">—</span>
                </div>
                <div class="hero-pill">
                  <span class="hero-pill-label">Avg / Active Day</span>
                  <span class="hero-pill-value mono" id="heroAvgEntry">₹0</span>
                </div>
              </div>
            </div>
          </div>

          <!-- 5 Summary KPI Cards -->
          <div class="kpi-grid" id="dashboardKpiGrid">
            <article class="glass-card interactive kpi-card">
              <div class="kpi-head">
                <span class="kpi-label">Total Expenses</span>
                <span class="kpi-icon"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 3h12M6 8h12M6 13l8.5 8M6 13h3a4 4 0 0 0 0-8"/></svg></span>
              </div>
              <div class="kpi-value mono" id="kpiTotalExpenses">₹0</div>
              <div class="kpi-foot" id="kpiTotalExpensesFoot">Across all saved months</div>
            </article>

            <article class="glass-card interactive kpi-card">
              <div class="kpi-head">
                <span class="kpi-label">Total Months</span>
                <span class="kpi-icon gold"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="3" y1="10" x2="21" y2="10"/></svg></span>
              </div>
              <div class="kpi-value mono" id="kpiTotalMonths">0</div>
              <div class="kpi-foot">Monthly ledgers recorded</div>
            </article>

            <article class="glass-card interactive kpi-card">
              <div class="kpi-head">
                <span class="kpi-label">Total Expense Entries</span>
                <span class="kpi-icon"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg></span>
              </div>
              <div class="kpi-value mono" id="kpiTotalEntries">0</div>
              <div class="kpi-foot" id="kpiCustomCostsFoot">0 custom cost items</div>
            </article>

            <article class="glass-card interactive kpi-card" id="kpiCurrentMonthCard" style="cursor:pointer;">
              <div class="kpi-head">
                <span class="kpi-label">Current Month Expenses</span>
                <span class="kpi-icon"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 6 13.5 15.5 8.5 10.5 1 18"/><polyline points="17 6 23 6 23 12"/></svg></span>
              </div>
              <div class="kpi-value mono" id="kpiCurrentMonth">₹0</div>
              <div class="kpi-foot" id="kpiCurrentMonthLabel">—</div>
            </article>

            <article class="glass-card interactive kpi-card" id="kpiPrevMonthCard" style="cursor:pointer;">
              <div class="kpi-head">
                <span class="kpi-label">Previous Month Expenses</span>
                <span class="kpi-icon gold"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg></span>
              </div>
              <div class="kpi-value mono" id="kpiPrevMonth">₹0</div>
              <div class="kpi-foot" id="kpiPrevMonthLabel">—</div>
            </article>
          </div>

          <!-- Dashboard Recent Months Preview -->
          <div class="section-header">
            <div>
              <h3 class="section-title">Recent Monthly Ledgers</h3>
              <p class="section-sub">Click any month card to inspect daily expenses and custom costs</p>
            </div>
            <button type="button" class="btn btn-secondary btn-sm" id="dashViewAllMonthsBtn">
              <span>All Months</span>
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
            </button>
          </div>
          <div class="months-grid" id="dashboardRecentMonths"></div>

          <!-- Dashboard Mini Charts Preview -->
          <div class="section-header" style="margin-top:28px;">
            <div>
              <h3 class="section-title">Quick Spending Snapshot</h3>
              <p class="section-sub">Monthly trend &amp; category distribution at a glance</p>
            </div>
            <button type="button" class="btn btn-secondary btn-sm" id="dashOpenReportsBtn">
              <span>Full Reports</span>
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
            </button>
          </div>
          <div class="charts-grid">
            <div class="glass-card chart-card">
              <div class="chart-head">
                <div>
                  <h4 class="chart-title">Monthly Expense Comparison</h4>
                  <p class="chart-subtitle">Grand total spent per month (₹)</p>
                </div>
              </div>
              <div class="chart-canvas-wrap">
                <canvas id="dashMonthlyChart"></canvas>
              </div>
            </div>
            <div class="glass-card chart-card">
              <div class="chart-head">
                <div>
                  <h4 class="chart-title">Category-wise Breakdown</h4>
                  <p class="chart-subtitle">Predefined categories &amp; Custom Costs</p>
                </div>
              </div>
              <div class="chart-canvas-wrap">
                <canvas id="dashCategoryChart"></canvas>
              </div>
            </div>
          </div>
        </section>

        <!-- 2. MONTHLY EXPENSES LIST VIEW -->
        <section id="view-months" class="view-section" aria-label="Monthly Expenses">
          <div class="section-header">
            <div>
              <h2 class="section-title">All Monthly Expenses</h2>
              <p class="section-sub" id="monthsSubtitle">Browse every saved monthly expense ledger from your backup</p>
            </div>
          </div>
          <div class="months-grid" id="allMonthsGrid"></div>
        </section>

        <!-- 2B. DAILY EXPENSE DETAILS VIEW -->
        <section id="view-month-detail" class="view-section" aria-label="Daily Expense Details">
          <div class="detail-toolbar">
            <button type="button" class="btn btn-secondary btn-sm" id="backToMonthsBtn">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/></svg>
              <span>Back to Months</span>
            </button>

            <div class="search-box">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
              <input type="search" id="detailSearchInput" placeholder="Filter by date, note, or custom cost..." aria-label="Filter daily expenses">
            </div>

            <div class="segmented-control" role="tablist" aria-label="Display layout">
              <button type="button" class="segmented-btn active" id="viewCardsBtn" data-layout="cards">Daily Cards</button>
              <button type="button" class="segmented-btn" id="viewTableBtn" data-layout="table">Table View</button>
            </div>
          </div>

          <div class="hero-banner" style="margin-bottom:18px; padding:22px 24px;">
            <div class="hero-grid">
              <div>
                <div class="hero-badge" id="detailMonthBadge">Monthly Ledger</div>
                <h2 class="hero-title" id="detailMonthTitle">—</h2>
                <p class="hero-sub" id="detailMonthMeta">—</p>
              </div>
              <div class="hero-meta-pills">
                <div class="hero-pill">
                  <span class="hero-pill-label">Monthly Grand Total</span>
                  <span class="hero-pill-value mono" id="detailMonthGrandTotal" style="font-size:1.35rem; color:#f9d982;">₹0</span>
                </div>
                <div class="hero-pill">
                  <span class="hero-pill-label">Daily Average</span>
                  <span class="hero-pill-value mono" id="detailMonthAvg">₹0</span>
                </div>
              </div>
            </div>
          </div>

          <!-- Category Totals Strip (Auto, Train, Metro, Tiffin, Bus, Lunch, Custom Costs) -->
          <div class="cat-strip" id="detailCategoryStrip"></div>

          <!-- Daily Entries Container (Cards or Responsive Table) -->
          <div id="detailEntriesContainer"></div>
        </section>

        <!-- 3. REPORTS & CHARTS VIEW -->
        <section id="view-reports" class="view-section" aria-label="Reports and Charts">
          <div class="section-header">
            <div>
              <h2 class="section-title">Interactive Expense Reports</h2>
              <p class="section-sub">Charts update automatically whenever you upload a new JSON backup</p>
            </div>
          </div>

          <div class="charts-grid">
            <div class="glass-card chart-card">
              <div class="chart-head">
                <div>
                  <h3 class="chart-title">Monthly Expense Comparison</h3>
                  <p class="chart-subtitle">Total monthly spending side-by-side</p>
                </div>
              </div>
              <div class="chart-canvas-wrap">
                <canvas id="reportMonthlyChart"></canvas>
              </div>
            </div>

            <div class="glass-card chart-card">
              <div class="chart-head">
                <div>
                  <h3 class="chart-title">Category-wise Breakdown</h3>
                  <p class="chart-subtitle">Auto, Train, Metro, Tiffin, Bus, Lunch &amp; Custom Costs</p>
                </div>
              </div>
              <div class="chart-canvas-wrap">
                <canvas id="reportCategoryChart"></canvas>
              </div>
            </div>

            <div class="glass-card chart-card wide">
              <div class="chart-head">
                <div>
                  <h3 class="chart-title">Daily Expense Trend</h3>
                  <p class="chart-subtitle">Day-by-day spending flow for the selected month</p>
                </div>
                <select id="trendMonthSelect" class="select-input" aria-label="Select month for daily trend"></select>
              </div>
              <div class="chart-canvas-wrap tall">
                <canvas id="reportDailyTrendChart"></canvas>
              </div>
            </div>

            <div class="glass-card chart-card">
              <div class="chart-head">
                <div>
                  <h3 class="chart-title">Custom Costs Breakdown</h3>
                  <p class="chart-subtitle">Spending grouped by custom cost name</p>
                </div>
              </div>
              <div class="chart-canvas-wrap">
                <canvas id="reportCustomCostsChart"></canvas>
              </div>
            </div>

            <div class="glass-card chart-card">
              <div class="chart-head">
                <div>
                  <h3 class="chart-title">Total Expense Overview</h3>
                  <p class="chart-subtitle">Predefined commute/meal categories vs. Custom Costs per month</p>
                </div>
              </div>
              <div class="chart-canvas-wrap">
                <canvas id="reportOverviewChart"></canvas>
              </div>
            </div>
          </div>
        </section>

        <!-- 4. ABOUT VIEW -->
        <section id="view-about" class="view-section" aria-label="About Your Expenses">
          <div class="section-header">
            <div>
              <h2 class="section-title">About Your Expenses</h2>
              <p class="section-sub">Classic Web Dashboard companion for Your Expenses Android App (Version V2.0)</p>
            </div>
          </div>

          <div class="about-grid">
            <article class="glass-card about-card">
              <h3 style="margin:0 0 8px;">Backup &amp; Profile Overview</h3>
              <p style="margin:0; font-size:0.88rem; color:var(--text-secondary);">
                This dashboard displays read-only insights generated directly from your individual JSON backup file exported by the Your Expenses Android app.
              </p>
              <ul class="about-list" id="aboutMetaList">
                <li><span style="color:var(--text-muted);">Account Holder</span><strong id="aboutUserName">—</strong></li>
                <li><span style="color:var(--text-muted);">Logged-in Mobile</span><strong class="mono"><?= e($loggedInMobile) ?></strong></li>
                <li><span style="color:var(--text-muted);">App Version</span><strong class="mono" id="aboutAppVersion">2.0</strong></li>
                <li><span style="color:var(--text-muted);">Backup File</span><strong class="mono" id="aboutFileName"><?= e($backupFileName) ?></strong></li>
                <li><span style="color:var(--text-muted);">Last Exported</span><strong class="mono" id="aboutExportedAt">—</strong></li>
                <li><span style="color:var(--text-muted);">Backup Size</span><strong class="mono" id="aboutFileSize">—</strong></li>
              </ul>
            </article>

            <article class="glass-card about-card">
              <h3 style="margin:0 0 8px;">Created by Soumajit Maity</h3>
              <p style="margin:0; font-size:0.88rem; color:var(--text-secondary);">
                Designed for effortless daily commute, lunch, and custom expense tracking — with shared multi-user access across both Classic and Modern websites.
              </p>
              <ul class="about-list">
                <li><span style="color:var(--text-muted);">Creator</span><strong>Soumajit Maity</strong></li>
                <li><span style="color:var(--text-muted);">Contact</span><strong class="mono">7585081578</strong></li>
                <li><span style="color:var(--text-muted);">Storage Engine</span><strong>Individual JSON Files + MySQL Mapping</strong></li>
                <li><span style="color:var(--text-muted);">Modern Portal</span><a href="<?= e(YE_MODERN_SITE_URL) ?>" style="color:var(--brand-primary); font-weight:700;">Open Modern View</a></li>
              </ul>
              <div class="social-row">
                <a class="btn btn-secondary btn-sm" href="https://wa.me/917585081578" target="_blank" rel="noopener noreferrer">WhatsApp</a>
                <a class="btn btn-secondary btn-sm" href="https://www.facebook.com/sou121ma" target="_blank" rel="noopener noreferrer">Facebook</a>
                <a class="btn btn-secondary btn-sm" href="https://www.instagram.com/sou121ma" target="_blank" rel="noopener noreferrer">Instagram</a>
              </div>
            </article>
          </div>
        </section>
      </main>

      <footer class="site-footer">
        <span>Your Expenses Classic Dashboard v<?= e(YE_WEB_VERSION) ?> &bull; Created by Soumajit Maity</span>
        <span>Logged in as <?= e($loggedInMobile) ?> &bull; Individual JSON Isolation</span>
      </footer>
    </div>
  </div>

  <!-- Toast Stack -->
  <div class="toast-stack" id="toastStack" aria-live="polite"></div>

  <script>
    window.__YE_INITIAL_DATA__ = <?= json_encode($initialPayload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_HEX_TAG | JSON_HEX_AMP | JSON_HEX_APOS | JSON_HEX_QUOT) ?>;
    window.__YE_CACHE_TOKEN__ = <?= json_encode($cacheToken) ?>;
    window.__YE_API_URL__ = <?= json_encode(appUrl('api/expenses.php')) ?>;
    window.__YE_LOGIN_URL__ = <?= json_encode(appUrl('')) ?>;
    window.__YE_HAS_ONBOARDING__ = <?= $isMissingBackup ? 'true' : 'false' ?>;
  </script>
  <script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.7/dist/chart.umd.min.js" defer></script>
  <script src="<?= e(appUrl('assets/js/app.js?v=' . $jsVer)) ?>" defer></script>
</body>
</html>
