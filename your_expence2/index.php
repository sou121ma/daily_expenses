<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Public Animated Financial Dashboard Homepage
 * URL: https://sou121ma.thsite.top/your_expence2/
 */

require_once __DIR__ . '/includes/functions.php';

sendSecurityHeaders();
sendNoCacheHeaders();

$payload = buildExpensesPayload();
$profileName = isset($payload['profile']['fullName']) && is_string($payload['profile']['fullName'])
    ? $payload['profile']['fullName']
    : 'Personal Dashboard';
$appVersion = (string) ($payload['meta']['appVersion'] ?? '1.1');

$pageTitle = YE2_APP_NAME . ' 2.0 — ' . $profileName;
$pageMode = 'public';
$userName = $profileName;
$showPreloader = true;

$jsVer = assetVersion('assets/js/app.js');
$heroOrbUrl = appUrl('assets/img/hero-orb.svg');
$apiUrl = appUrl('api/expenses.php');
$imgBaseUrl = appUrl('assets/img/');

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
    <!-- Missing / Invalid Backup Fallback Container -->
    <section id="globalErrorMount" style="display:none;" aria-live="assertive"></section>

    <!-- Main Dynamic Dashboard -->
    <div id="dashboardContent">
      <!-- Futuristic Hero Banner -->
      <section class="hero" id="overview">
        <div class="hero-grid">
          <div class="hero-copy">
            <div class="eyebrow">
              <span class="eyebrow-dot"></span>
              <span id="heroAppBadge"><?= e(YE2_APP_NAME) ?> v<?= e($appVersion) ?> &bull; Live JSON</span>
            </div>
            <h1 class="hero-title">
              Smart Financial Clarity for <span class="gradient-text" id="heroUserName"><?= e($profileName) ?></span>
            </h1>
            <p class="hero-desc" id="heroSubtitle">
              Real-time monthly expense summaries, daily category breakdowns, custom costs, and animated interactive analytics synced directly from your Your Expenses backup.
            </p>
            <div class="hero-cta-row">
              <a class="btn btn-neon" href="#months">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <rect x="3" y="4" width="18" height="18" rx="2"/>
                  <line x1="16" y1="2" x2="16" y2="6"/>
                  <line x1="8" y1="2" x2="8" y2="6"/>
                  <line x1="3" y1="10" x2="21" y2="10"/>
                </svg>
                Explore Monthly Files
              </a>
              <a class="btn btn-glass" href="#analytics">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M3 3v18h18"/>
                  <path d="m19 9-5 5-4-4-3 3"/>
                </svg>
                View Analytics
              </a>
            </div>
          </div>

          <div class="hero-visual">
            <img class="hero-3d-art" src="<?= e($heroOrbUrl) ?>" alt="Futuristic 3D Expense Telemetry Orb" width="350" height="310">
          </div>
        </div>
      </section>

      <!-- 4 Animated KPI Summary Cards -->
      <section class="stats-grid" aria-label="Expense Key Metrics">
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
          <div class="stat-foot" id="kpiAvgEntry">Avg &#8377;0 / active day</div>
        </article>

        <article class="glass glass-hover stat-card js-tilt" data-reveal>
          <div class="stat-top">
            <span class="stat-label">Months Tracked</span>
            <span class="stat-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
              </svg>
            </span>
          </div>
          <div class="stat-value mono" id="kpiTotalMonths">0</div>
          <div class="stat-foot" id="kpiExportedAt">Synced from backup</div>
        </article>

        <article class="glass glass-hover stat-card js-tilt" data-reveal>
          <div class="stat-top">
            <span class="stat-label">Total Daily Entries</span>
            <span class="stat-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/>
              </svg>
            </span>
          </div>
          <div class="stat-value mono" id="kpiTotalEntries">0</div>
          <div class="stat-foot" id="kpiCustomCount">0 custom cost entries</div>
        </article>

        <article class="glass glass-hover stat-card js-tilt" id="kpiLatestCard" data-reveal style="cursor:pointer;" tabindex="0" role="button" aria-label="Explore latest month expenses">
          <div class="stat-top">
            <span class="stat-label">Latest Month</span>
            <span class="stat-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/>
              </svg>
            </span>
          </div>
          <div class="stat-value mono" id="kpiLatestMonth">&#8377;0</div>
          <div class="stat-foot" id="kpiLatestMonthSub">No months yet</div>
        </article>
      </section>

      <!-- Monthly Expense Files Grid -->
      <section id="months" aria-labelledby="monthsHeading">
        <div class="sec-head">
          <div>
            <h2 class="sec-title" id="monthsHeading">Monthly Expense Files</h2>
            <p class="sec-sub">Tap <strong>Explore Month</strong> on any card to inspect every daily breakdown, custom cost, and note.</p>
          </div>
          <span class="status-pill ok" id="monthsCountPill">0 Months Loaded</span>
        </div>

        <div class="months-grid" id="monthsGrid"></div>
      </section>

      <!-- Interactive Expense Analytics (Chart.js) -->
      <section id="analytics" aria-labelledby="analyticsHeading">
        <div class="sec-head">
          <div>
            <h2 class="sec-title" id="analyticsHeading">Expense Analytics</h2>
            <p class="sec-sub">Dynamic visual insights automatically calculated from your live backup JSON.</p>
          </div>
        </div>

        <div class="analytics-grid">
          <article class="glass chart-card" data-reveal>
            <div>
              <h3 class="chart-title">Monthly Expense Comparison</h3>
              <p class="chart-desc">Total spending recorded across each tracked calendar month</p>
            </div>
            <div class="chart-box">
              <canvas id="chartMonthlyComparison" aria-label="Monthly expense comparison bar chart"></canvas>
            </div>
          </article>

          <article class="glass chart-card" data-reveal>
            <div>
              <h3 class="chart-title">Category-wise Distribution</h3>
              <p class="chart-desc">Share of Auto, Train, Metro, Tiffin, Bus, Lunch &amp; Custom Costs</p>
            </div>
            <div class="chart-box">
              <canvas id="chartCategoryDistribution" aria-label="Category-wise expense distribution doughnut chart"></canvas>
            </div>
          </article>

          <article class="glass chart-card full-span" data-reveal>
            <div>
              <h3 class="chart-title">Total Spending Overview</h3>
              <p class="chart-desc">Regular Daily Categories vs. Custom Costs stacked with overall spending trajectory</p>
            </div>
            <div class="chart-box">
              <canvas id="chartTotalOverview" aria-label="Total spending overview combined chart"></canvas>
            </div>
          </article>
        </div>
      </section>
    </div>
  </main>

  <!-- Explore Month Animated Detailed Modal -->
  <div class="modal-overlay" id="monthModal" role="dialog" aria-modal="true" aria-labelledby="modalMonthTitle" aria-hidden="true">
    <div class="modal-sheet">
      <div class="modal-head">
        <div>
          <h2 class="sec-title" id="modalMonthTitle" style="font-size:1.35rem;">Month Details</h2>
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

<?php
$extraScripts = '
  <script>
    window.__YE2_INITIAL__ = ' . $bootstrapJson . ';
    window.__YE2_API_URL__ = ' . json_encode($apiUrl, JSON_UNESCAPED_SLASHES) . ';
    window.__YE2_IMG_BASE__ = ' . json_encode($imgBaseUrl, JSON_UNESCAPED_SLASHES) . ';
  </script>
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/gsap.min.js" defer></script>
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/ScrollTrigger.min.js" defer></script>
  <script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.7/dist/chart.umd.min.js" defer></script>
  <script src="' . e(appUrl('assets/js/app.js?v=' . rawurlencode($jsVer))) . '" defer></script>
';

require __DIR__ . '/includes/footer.php';
