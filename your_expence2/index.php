<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Modern Animated Expense Website
 * URL: https://sou121ma.thsite.top/your_expence2
 * - Logged out: Welcome / Introduction + App Download + Mobile Number Login
 * - Logged in without backup: Banglish 7-step Onboarding + Download App + Upload Backup
 * - Logged in with backup: Full Animated Dashboard, 5 KPI Cards, Monthly Details & 5 Charts
 */

require_once __DIR__ . '/includes/functions.php';
require_once __DIR__ . '/includes/auth_views.php';

sendSecurityHeaders();
sendNoCacheHeaders();
yeStartSharedSession();

$loggedInMobile = yeGetLoggedInMobile();
$loginError = null;
if (isset($_SESSION['ye_login_error']) && is_string($_SESSION['ye_login_error'])) {
    $loginError = $_SESSION['ye_login_error'];
    unset($_SESSION['ye_login_error']);
}

$todayDisplay = date('l, d F Y');
$animJsVer = assetVersion('assets/js/animations.js');
$jsVer = assetVersion('assets/js/app.js');
$heroOrbUrl = appUrl('assets/images/hero-orb.svg');
$apiUrl = appUrl('api/expenses.php');
$imgBaseUrl = appUrl('assets/images/');

if ($loggedInMobile === null) {
    $pageTitle = YE2_APP_NAME . ' 2.0 — Welcome & Login';
    $pageMode = 'public';
    $userName = 'Modern Expense Portal';
    $showPreloader = false;

    require __DIR__ . '/includes/header.php';
?>
  <main class="container" id="top">
    <?php ye2RenderWelcomeLoginView('public', $loginError); ?>
  </main>
<?php
    $extraScripts = '
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/gsap.min.js" defer></script>
  <script src="' . e(appUrl('assets/js/animations.js?v=' . rawurlencode($animJsVer))) . '" defer></script>
  <script src="' . e(appUrl('assets/js/auth.js?v=' . rawurlencode(assetVersion('assets/js/auth.js')))) . '" defer></script>
';
    require __DIR__ . '/includes/footer.php';
    exit;
}

$payload = buildExpensesPayload($loggedInMobile);
$hasBackup = !empty($payload['ok']);
$profileName = isset($payload['profile']['fullName']) && is_string($payload['profile']['fullName'])
    ? $payload['profile']['fullName']
    : ('Mobile: ' . $loggedInMobile);
$appVersion = (string) ($payload['meta']['appVersion'] ?? 'V2.0');
$backupFileName = (string) ($payload['fileMeta']['fileName'] ?? yeBuildBackupFilename($loggedInMobile));

$pageTitle = YE2_APP_NAME . ' 2.0 — ' . $profileName;
$pageMode = 'public';
$userName = $profileName . ' • ' . $loggedInMobile;
$showPreloader = $hasBackup;

$bootstrapJson = json_encode(
    $payload,
    JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_HEX_TAG | JSON_HEX_AMP | JSON_HEX_APOS | JSON_HEX_QUOT
);
if ($bootstrapJson === false) {
    $bootstrapJson = '{"ok":false,"error":"Unable to encode initial dashboard payload."}';
}

require __DIR__ . '/includes/header.php';
?>

  <main class="container" id="top">
<?php if (!$hasBackup): ?>
    <?php ye2RenderNoBackupOnboardingView($loggedInMobile, false); ?>
<?php else: ?>
    <!-- Invalid Backup Fallback Container -->
    <section id="globalErrorMount" style="display:none;" aria-live="assertive"></section>

    <!-- Main Read-Only Dynamic Dashboard -->
    <div id="dashboardContent">
      <!-- Homepage Hero Section -->
      <section class="hero" id="dashboard">
        <div class="hero-grid">
          <div class="hero-copy">
            <div class="hero-meta-row">
              <div class="eyebrow">
                <span class="eyebrow-dot"></span>
                <span id="heroAppBadge"><?= e(YE2_APP_NAME) ?> v<?= e($appVersion) ?> &bull; <?= e($loggedInMobile) ?></span>
              </div>
              <span class="hero-date-pill" id="heroCurrentDate">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="14" height="14" aria-hidden="true">
                  <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
                </svg>
                <span><?= e($todayDisplay) ?></span>
              </span>
            </div>

            <h1 class="hero-title">
              <span id="heroGreeting">Welcome back,</span> <span class="gradient-text" id="heroUserName"><?= e($profileName) ?></span>
            </h1>
            <p class="hero-desc" id="heroOverviewText">
              Loading your personal monthly expense overview, daily category breakdown, custom costs, and interactive reports.
            </p>
            <div class="hero-cta-row">
              <a class="btn btn-neon js-magnetic" href="#months">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
                </svg>
                View Expenses
              </a>
              <a class="btn btn-glass js-magnetic" href="#reports">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M3 3v18h18"/><path d="m19 9-5 5-4-4-3 3"/>
                </svg>
                Interactive Reports
              </a>
              <a class="btn btn-glass js-magnetic" href="<?= e(appUrl('admin/')) ?>">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/>
                </svg>
                Upload / Download Backup
              </a>
            </div>
          </div>

          <div class="hero-visual">
            <img class="hero-3d-art" src="<?= e($heroOrbUrl) ?>" alt="Animated Financial Analytics Illustration" width="350" height="310">
          </div>
        </div>
      </section>

      <!-- 5 Animated Dashboard Summary Cards -->
      <section class="stats-grid-5" aria-label="Dashboard Summary Cards">
        <article class="glass glass-hover stat-card js-tilt" data-reveal>
          <div class="stat-top">
            <span class="stat-label">Total Expenses</span>
            <span class="stat-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M6 3h12"/><path d="M6 8h12"/><path d="m6 13 8.5 8"/><path d="M6 13h3a4 4 0 0 0 0-8"/>
              </svg>
            </span>
          </div>
          <div class="stat-value mono" id="kpiTotalExpenses">&#8377;0</div>
          <div class="stat-foot" id="kpiAvgEntry">Avg &#8377;0 / entry</div>
        </article>

        <article class="glass glass-hover stat-card js-tilt" id="kpiCurrentMonthCard" data-reveal>
          <div class="stat-top">
            <span class="stat-label">Current Month</span>
            <span class="stat-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/>
              </svg>
            </span>
          </div>
          <div class="stat-value mono" id="kpiCurrentMonth">&#8377;0</div>
          <div class="stat-foot" id="kpiCurrentMonthSub">—</div>
        </article>

        <article class="glass glass-hover stat-card js-tilt" id="kpiPrevMonthCard" data-reveal>
          <div class="stat-top">
            <span class="stat-label">Previous Month</span>
            <span class="stat-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <polyline points="1 4 1 10 7 10"/><path d="M3.51 15a9 9 0 1 0 2.13-9.36L1 10"/>
              </svg>
            </span>
          </div>
          <div class="stat-value mono" id="kpiPrevMonth">&#8377;0</div>
          <div class="stat-foot" id="kpiPrevMonthSub">—</div>
        </article>

        <article class="glass glass-hover stat-card js-tilt" data-reveal>
          <div class="stat-top">
            <span class="stat-label">Total Months</span>
            <span class="stat-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
              </svg>
            </span>
          </div>
          <div class="stat-value mono" id="kpiTotalMonths">0</div>
          <div class="stat-foot" id="kpiExportedAt">Synced from JSON</div>
        </article>

        <article class="glass glass-hover stat-card js-tilt" data-reveal>
          <div class="stat-top">
            <span class="stat-label">Total Entries</span>
            <span class="stat-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/>
              </svg>
            </span>
          </div>
          <div class="stat-value mono" id="kpiTotalEntries">0</div>
          <div class="stat-foot" id="kpiCustomCount">0 custom costs</div>
        </article>
      </section>

      <!-- Monthly Expenses Section -->
      <section id="months" aria-labelledby="monthsHeading">
        <div class="sec-head">
          <div>
            <h2 class="sec-title" id="monthsHeading">Monthly Expenses</h2>
            <p class="sec-sub">Every recorded month from your personal backup JSON. Tap <strong>View Details</strong> to inspect daily breakdowns, custom costs, and notes.</p>
          </div>
          <span class="status-pill ok" id="monthsCountPill">0 Months Loaded</span>
        </div>

        <div class="months-grid" id="monthsGrid"></div>
      </section>

      <!-- Reports & Interactive Analytics (5 Chart.js Visualizations) -->
      <section id="reports" aria-labelledby="reportsHeading">
        <div class="sec-head">
          <div>
            <h2 class="sec-title" id="reportsHeading">Reports &amp; Interactive Analytics</h2>
            <p class="sec-sub">Live charts automatically computed from your personal JSON expense records.</p>
          </div>
        </div>

        <div class="analytics-grid">
          <article class="glass chart-card" data-reveal>
            <div>
              <h3 class="chart-title">Monthly Expense Comparison</h3>
              <p class="chart-desc">Side-by-side comparison of total monthly spending</p>
            </div>
            <div class="chart-box">
              <canvas id="chartMonthlyComparison" aria-label="Monthly expense comparison bar chart"></canvas>
            </div>
          </article>

          <article class="glass chart-card" data-reveal>
            <div class="chart-head-row">
              <div>
                <h3 class="chart-title">Daily Expense Trend</h3>
                <p class="chart-desc">Day-by-day spending trajectory for the selected month</p>
              </div>
              <label class="sr-only" for="dailyTrendMonthSelect">Select month for daily trend</label>
              <select class="chart-select" id="dailyTrendMonthSelect"></select>
            </div>
            <div class="chart-box">
              <canvas id="chartDailyTrend" aria-label="Daily expense trend area chart"></canvas>
            </div>
          </article>

          <article class="glass chart-card" data-reveal>
            <div>
              <h3 class="chart-title">Category-wise Distribution</h3>
              <p class="chart-desc">Auto, Train, Metro, Tiffin, Bus, Lunch &amp; Custom Costs</p>
            </div>
            <div class="chart-box">
              <canvas id="chartCategoryDistribution" aria-label="Category-wise expense distribution chart"></canvas>
            </div>
          </article>

          <article class="glass chart-card" data-reveal>
            <div>
              <h3 class="chart-title">Custom Costs Breakdown</h3>
              <p class="chart-desc">Individual custom expenses ranked by total amount</p>
            </div>
            <div class="chart-box">
              <canvas id="chartCustomCostsBreakdown" aria-label="Custom costs breakdown horizontal bar chart"></canvas>
            </div>
          </article>

          <article class="glass chart-card full-span" data-reveal>
            <div>
              <h3 class="chart-title">Monthly Spending Overview</h3>
              <p class="chart-desc">Regular Daily Categories vs. Custom Costs stacked with overall monthly spend trend</p>
            </div>
            <div class="chart-box">
              <canvas id="chartTotalOverview" aria-label="Monthly spending overview combined chart"></canvas>
            </div>
          </article>
        </div>
      </section>

      <!-- About Section -->
      <section class="about-section" id="about" aria-labelledby="aboutHeading">
        <div class="sec-head">
          <div>
            <h2 class="sec-title" id="aboutHeading">About Your Expenses 2.0</h2>
            <p class="sec-sub">Multi-user personal expense companion synced across Modern &amp; Classic views with your Android app.</p>
          </div>
        </div>

        <div class="about-grid">
          <article class="glass about-card" data-reveal>
            <h3 class="chart-title" style="margin-bottom:8px;">Personal &amp; Isolated JSON Storage</h3>
            <p class="sec-sub" style="margin:0;">
              Your expense data stays inside your own individual JSON backup file mapped to your mobile number. Upload once in either Admin Panel and immediately view your charts in both Modern and Classic websites.
            </p>
            <div class="about-feature-list">
              <div class="about-feature-item">
                <strong>Individual Backup File</strong>
                <span>Stored privately as <code class="mono"><?= e($backupFileName) ?></code> inside shared storage.</span>
              </div>
              <div class="about-feature-item">
                <strong>Shared Session Sync</strong>
                <span>Log in or log out once — applies instantly across Modern &amp; Classic websites.</span>
              </div>
              <div class="about-feature-item">
                <strong>Dynamic Custom Costs</strong>
                <span>Automatically renders every custom expense item with its true name and amount.</span>
              </div>
              <div class="about-feature-item">
                <strong>Lossless App Compatibility</strong>
                <span>Download your backup anytime from Admin Panel and restore into Your Expenses Android App.</span>
              </div>
            </div>
          </article>

          <article class="glass about-card" data-reveal>
            <h3 class="chart-title" style="margin-bottom:14px;">Live Backup Snapshot</h3>
            <ul class="kv-list" style="margin-bottom:0;">
              <li>
                <span style="color:var(--text-soft);">Profile Owner</span>
                <strong id="aboutProfileName"><?= e($profileName) ?></strong>
              </li>
              <li>
                <span style="color:var(--text-soft);">Logged-in Mobile</span>
                <strong class="mono"><?= e($loggedInMobile) ?></strong>
              </li>
              <li>
                <span style="color:var(--text-soft);">Android App Version</span>
                <strong class="mono" id="aboutAppVersion">v<?= e($appVersion) ?></strong>
              </li>
              <li>
                <span style="color:var(--text-soft);">Personal Backup File</span>
                <strong class="mono"><?= e($backupFileName) ?></strong>
              </li>
              <li>
                <span style="color:var(--text-soft);">Last Backup Sync</span>
                <strong class="mono" id="aboutLastSync"><?= e((string) ($payload['meta']['exportedAtDisplay'] ?? '—')) ?></strong>
              </li>
            </ul>
          </article>
        </div>
      </section>
    </div>
<?php endif; ?>
  </main>

<?php if ($hasBackup): ?>
  <!-- Daily Expense Details Modal -->
  <div class="modal-overlay" id="monthModal" role="dialog" aria-modal="true" aria-labelledby="modalMonthTitle" aria-hidden="true">
    <div class="modal-sheet">
      <div class="modal-head">
        <div>
          <h2 class="sec-title" id="modalMonthTitle" style="font-size:1.35rem;">Monthly Expense Details</h2>
          <p class="sec-sub" id="modalMonthMeta" style="margin-top:2px;"></p>
        </div>
        <button type="button" class="icon-pill-btn" id="closeMonthModal" aria-label="Close month details">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
          </svg>
        </button>
      </div>

      <div class="modal-body">
        <div class="cat-summary-row" id="modalCatStrip"></div>

        <div class="modal-tools">
          <div class="search-input-wrap">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>
            </svg>
            <input type="search" id="modalSearch" placeholder="Search date, custom cost, or note..." autocomplete="off">
          </div>

          <div class="view-switch" role="group" aria-label="Entry layout mode">
            <button type="button" id="viewCardsBtn" class="active">Daily Cards</button>
            <button type="button" id="viewTableBtn">Table View</button>
          </div>
        </div>

        <div id="modalEntriesMount"></div>
      </div>
    </div>
  </div>
<?php endif; ?>

<?php
if ($hasBackup) {
    $extraScripts = '
  <script>
    window.__YE2_INITIAL__ = ' . $bootstrapJson . ';
    window.__YE2_API_URL__ = ' . json_encode($apiUrl, JSON_UNESCAPED_SLASHES) . ';
    window.__YE2_IMG_BASE__ = ' . json_encode($imgBaseUrl, JSON_UNESCAPED_SLASHES) . ';
  </script>
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/gsap.min.js" defer></script>
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/ScrollTrigger.min.js" defer></script>
  <script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.7/dist/chart.umd.min.js" defer></script>
  <script src="' . e(appUrl('assets/js/animations.js?v=' . rawurlencode($animJsVer))) . '" defer></script>
  <script src="' . e(appUrl('assets/js/app.js?v=' . rawurlencode($jsVer))) . '" defer></script>
';
} else {
    $extraScripts = '
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/gsap.min.js" defer></script>
  <script src="' . e(appUrl('assets/js/animations.js?v=' . rawurlencode($animJsVer))) . '" defer></script>
  <script src="' . e(appUrl('assets/js/auth.js?v=' . rawurlencode(assetVersion('assets/js/auth.js')))) . '" defer></script>
';
}

require __DIR__ . '/includes/footer.php';
