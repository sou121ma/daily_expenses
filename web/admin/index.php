<?php
declare(strict_types=1);

/**
 * Your Expenses (Classic Website) — Admin Upload, Download & Cache Management (/admin)
 * Uses shared mobile-number session across Classic & Modern websites.
 * Strictly isolated to logged-in user's <mobile>_Your_Expenses_Backup.json.
 */

require_once dirname(__DIR__) . '/includes/functions.php';
require_once dirname(__DIR__) . '/includes/auth_views.php';

sendSecurityHeaders();
sendNoCacheHeaders();

$loggedInMobile = yeGetLoggedInMobile();
$loginError = null;
if ($loggedInMobile === null && !empty($_SESSION['ye_login_error']) && is_string($_SESSION['ye_login_error'])) {
    $loginError = $_SESSION['ye_login_error'];
    unset($_SESSION['ye_login_error']);
}

$cssVer = assetVersion('assets/css/style.css');
$adminJsVer = assetVersion('assets/js/admin.js');
$authJsVer = assetVersion('assets/js/auth.js');

if ($loggedInMobile === null):
?>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="robots" content="noindex, nofollow">
  <title>Admin Login — Your Expenses (Classic)</title>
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
  <div class="classic-auth-page">
    <header class="classic-auth-topbar">
      <div class="brand-block" style="padding:0;">
        <img src="<?= e(appUrl('assets/images/logo.svg')) ?>" alt="Your Expenses Logo">
        <div>
          <div class="brand-title">Your Expenses — Admin</div>
          <div class="brand-user">Classic Backup Manager v<?= e(YE_WEB_VERSION) ?></div>
        </div>
      </div>

      <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap;">
        <a href="<?= e(appUrl('')) ?>" class="btn btn-secondary btn-sm">Classic Home</a>
        <a href="<?= e(YE_MODERN_SITE_URL . '/admin/') ?>" class="btn btn-secondary btn-sm">Modern Admin</a>
        <button type="button" class="icon-btn" id="themeToggleBtn" aria-label="Toggle theme" title="Toggle Light / Dark Mode">
          <svg id="themeIconSun" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/></svg>
          <svg id="themeIconMoon" style="display:none;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>
        </button>
      </div>
    </header>

    <main class="classic-auth-main">
      <?php yeClassicRenderWelcomeLoginView('admin', $loginError); ?>
    </main>

    <footer class="site-footer" style="max-width:1180px; width:100%; margin:0 auto;">
      <span>Your Expenses Classic Admin v<?= e(YE_WEB_VERSION) ?> &bull; Created by Soumajit Maity</span>
      <span>Shared Session &bull; Individual JSON Isolation</span>
    </footer>
  </div>
  <script src="<?= e(appUrl('assets/js/auth.js?v=' . $authJsVer)) ?>" defer></script>
</body>
</html>
<?php
exit;
endif;

$payload = buildExpensesApiPayload($loggedInMobile);
$cacheStats = getCacheStats();
$fileMeta = $payload['fileMeta'];
$summary = $payload['summary'];
$isHealthy = (bool) ($payload['ok'] ?? false);
$hasBackupFile = (bool) ($fileMeta['exists'] ?? false);
$userBackupFileName = (string) ($fileMeta['fileName'] ?? yeBuildBackupFilename($loggedInMobile));
$downloadUrl = appUrl('admin/download.php');
?>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="robots" content="noindex, nofollow">
  <title>Admin Panel — Your Expenses (Classic)</title>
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

  <div class="admin-shell">
    <!-- Top Admin Header -->
    <header class="admin-header">
      <div class="brand-block" style="padding:0;">
        <img src="<?= e(appUrl('assets/images/logo.svg')) ?>" alt="Your Expenses Logo">
        <div>
          <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap;">
            <h1 style="margin:0; font-size:1.35rem; font-weight:800; letter-spacing:-0.02em;">Admin Panel</h1>
            <span class="badge-pill <?= $isHealthy ? 'success' : 'danger' ?>" id="adminWebsiteStatusBadge">
              <?= $isHealthy ? 'Backup Active' : 'No Backup Yet' ?>
            </span>
          </div>
          <div style="font-size:0.84rem; color:var(--text-secondary);">
            Mobile: <strong class="mono"><?= e($loggedInMobile) ?></strong> &bull; Classic Backup Manager v<?= e(YE_WEB_VERSION) ?>
          </div>
        </div>
      </div>

      <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap;">
        <a href="<?= e($downloadUrl) ?>" id="headerDownloadBackupBtn" class="btn btn-primary btn-sm" <?= $hasBackupFile ? '' : 'style="display:none;"' ?>>
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
          <span>Download My Current Backup</span>
        </a>
        <a href="<?= e(appUrl('')) ?>" class="btn btn-secondary btn-sm">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
          <span>View Classic Website</span>
        </a>
        <a href="<?= e(YE_MODERN_SITE_URL . '/admin/') ?>" class="btn btn-secondary btn-sm">
          <span>Modern Admin</span>
        </a>
        <button type="button" class="icon-btn" id="adminThemeToggle" aria-label="Toggle theme" title="Toggle Light / Dark Mode">
          <svg id="adminSunIcon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/></svg>
          <svg id="adminMoonIcon" style="display:none;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>
        </button>
        <a href="<?= e(appUrl('logout.php')) ?>" class="btn btn-logout btn-sm" title="Log out across both Classic and Modern websites">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
          <span>Logout</span>
        </a>
      </div>
    </header>

    <?php if (!$hasBackupFile): ?>
      <div style="margin-bottom:24px;">
        <?php yeClassicRenderNoBackupOnboardingView($loggedInMobile, true); ?>
      </div>
    <?php endif; ?>

    <!-- Status Overview Metric Cards -->
    <section class="admin-grid" aria-label="Backup status overview">
      <article class="glass-card kpi-card">
        <div class="kpi-head">
          <span class="kpi-label">Backup File Status</span>
          <span class="kpi-icon"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></span>
        </div>
        <div class="kpi-value" id="statBackupStatus" style="font-size:1.22rem;">
          <?= $isHealthy ? 'Valid &amp; Active' : e(ucfirst((string) ($payload['status'] ?? 'Missing'))) ?>
        </div>
        <div class="kpi-foot mono" id="statBackupFileName"><?= e($userBackupFileName) ?></div>
      </article>

      <article class="glass-card kpi-card">
        <div class="kpi-head">
          <span class="kpi-label">Last Backup Upload</span>
          <span class="kpi-icon gold"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg></span>
        </div>
        <div class="kpi-value mono" id="statLastUpload" style="font-size:1.05rem;">
          <?= e((string) ($fileMeta['lastModifiedDisplay'] ?? 'Never uploaded')) ?>
        </div>
        <div class="kpi-foot">Current JSON Size: <strong class="mono" id="statFileSize"><?= e((string) ($fileMeta['sizeFormatted'] ?? '0 B')) ?></strong></div>
      </article>

      <article class="glass-card kpi-card">
        <div class="kpi-head">
          <span class="kpi-label">Total Months</span>
          <span class="kpi-icon"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="3" y1="10" x2="21" y2="10"/></svg></span>
        </div>
        <div class="kpi-value mono" id="statTotalMonths"><?= (int) ($summary['totalMonths'] ?? 0) ?></div>
        <div class="kpi-foot">Saved monthly sheets</div>
      </article>

      <article class="glass-card kpi-card">
        <div class="kpi-head">
          <span class="kpi-label">Total Expense Entries</span>
          <span class="kpi-icon gold"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg></span>
        </div>
        <div class="kpi-value mono" id="statTotalEntries"><?= (int) ($summary['totalEntries'] ?? 0) ?></div>
        <div class="kpi-foot">Profile: <strong id="statProfileName"><?= e((string) ($payload['profile']['fullName'] ?? 'Not set')) ?></strong></div>
      </article>
    </section>

    <!-- Main Two-Column Admin Panels -->
    <div class="admin-panels">
      <!-- Left: Animated Drag-and-Drop JSON Backup Upload -->
      <section class="glass-card panel-card" aria-label="Upload JSON Backup">
        <div class="section-header" style="margin-bottom:16px;">
          <div>
            <h2 class="section-title">Upload JSON Backup</h2>
            <p class="section-sub">Saves securely as <strong class="mono" id="targetBackupLabel"><?= e($userBackupFileName) ?></strong></p>
          </div>
          <span class="badge-pill">Per-User Isolated</span>
        </div>

        <form id="uploadForm" novalidate>
          <input type="file" id="backupFileInput" name="backup_file" accept=".json,application/json" class="sr-only">

          <div class="dropzone" id="dropzone" role="button" tabindex="0" aria-label="Drag and drop Your Expenses JSON backup file or click to browse">
            <div class="dropzone-icon">
              <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
            </div>
            <h3 style="margin:0 0 6px; font-size:1.08rem;">Drag &amp; Drop your JSON Backup here</h3>
            <p style="margin:0 0 14px; font-size:0.86rem; color:var(--text-secondary);">or click anywhere in this box to choose a <strong class="mono">.json</strong> file exported from Your Expenses</p>
            <span class="btn btn-secondary btn-sm">Browse JSON File</span>
          </div>

          <!-- Selected File Info Bar -->
          <div class="selected-file-bar" id="selectedFileBar">
            <div style="min-width:0;">
              <div style="font-weight:700; font-size:0.9rem; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;" id="selectedFileName">No file selected</div>
              <div class="mono" style="font-size:0.78rem; color:var(--text-muted);" id="selectedFileSize">0 B</div>
            </div>
            <button type="button" class="btn btn-secondary btn-sm" id="clearSelectedFileBtn">Remove</button>
          </div>

          <!-- Animated Upload Progress -->
          <div class="progress-wrap" id="uploadProgressWrap">
            <div class="progress-track">
              <div class="progress-fill" id="uploadProgressFill"></div>
            </div>
            <div class="progress-meta">
              <span id="uploadProgressStatus">Uploading...</span>
              <span class="mono" id="uploadProgressPercent">0%</span>
            </div>
          </div>

          <div style="margin-top:18px; display:flex; gap:10px; flex-wrap:wrap;">
            <button type="submit" class="btn btn-primary" id="uploadSubmitBtn" disabled style="flex:1; min-width:220px;">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
              <span>Upload &amp; Update Website</span>
            </button>
            <a href="<?= e($downloadUrl) ?>" id="panelDownloadBackupBtn" class="btn btn-secondary" <?= $hasBackupFile ? '' : 'style="display:none;"' ?>>
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
              <span>Download My Current Backup</span>
            </a>
          </div>
        </form>

        <div class="info-note">
          <strong>Safe Atomic Replacement &amp; Lossless Restore:</strong> Every upload is checked for valid JSON and Your Expenses structure, written to a temporary file first, and saved verbatim as <span class="mono"><?= e($userBackupFileName) ?></span> inside the shared storage folder. Uploading here updates BOTH Classic and Modern websites immediately, and downloading returns the exact JSON file ready for Android App Restore.
        </div>
      </section>

      <!-- Right: Cache Management Panel -->
      <section class="glass-card panel-card" aria-label="Cache Management">
        <div class="section-header" style="margin-bottom:16px;">
          <div>
            <h2 class="section-title">Cache Management</h2>
            <p class="section-sub">Refresh temporary server cache &amp; asset versions</p>
          </div>
        </div>

        <ul class="about-list" style="margin-top:0; margin-bottom:20px;">
          <li>
            <span style="color:var(--text-muted);">Server Cache Size</span>
            <strong class="mono" id="cacheSizeValue"><?= e($cacheStats['sizeFormatted']) ?></strong>
          </li>
          <li>
            <span style="color:var(--text-muted);">Temporary Cache Files</span>
            <strong class="mono" id="cacheFileCountValue"><?= (int) $cacheStats['fileCount'] ?></strong>
          </li>
          <li>
            <span style="color:var(--text-muted);">Asset Version Token</span>
            <strong class="mono" id="cacheAssetVersionValue" style="font-size:0.8rem;"><?= e($cacheStats['assetVersion']) ?></strong>
          </li>
          <li>
            <span style="color:var(--text-muted);">Protected Backup Files</span>
            <strong class="mono" style="color:var(--success);">Always Safe</strong>
          </li>
        </ul>

        <button type="button" class="btn btn-danger" id="openClearCacheModalBtn" style="width:100%;">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/></svg>
          <span>Clear Cache</span>
        </button>

        <div class="info-note">
          Clears only temporary generated files inside <span class="mono">/cache</span> and increments CSS/JS cache-busting query versions. Shared user backup files and active shared sessions are never deleted.
        </div>
      </section>
    </div>
  </div>

  <!-- Cache Clearing Confirmation Modal -->
  <div class="modal-backdrop" id="clearCacheModal" role="dialog" aria-modal="true" aria-labelledby="clearCacheModalTitle">
    <div class="modal-box">
      <h3 id="clearCacheModalTitle" style="margin:0 0 8px; font-size:1.15rem;">Clear Temporary Website Cache?</h3>
      <p style="margin:0; font-size:0.9rem; color:var(--text-secondary);">
        This will delete temporary cache files inside <span class="mono">/cache</span> and refresh asset versions so browsers load the newest styles and scripts. Your personal JSON backup file and active login session will remain completely untouched.
      </p>
      <div class="modal-actions">
        <button type="button" class="btn btn-secondary btn-sm" id="cancelClearCacheBtn">Cancel</button>
        <button type="button" class="btn btn-danger btn-sm" id="confirmClearCacheBtn">Yes, Clear Cache</button>
      </div>
    </div>
  </div>

  <!-- Toast Stack -->
  <div class="toast-stack" id="toastStack" aria-live="polite"></div>

  <script>
    window.__YE_UPLOAD_URL__ = <?= json_encode(appUrl('admin/upload.php')) ?>;
    window.__YE_CLEAR_CACHE_URL__ = <?= json_encode(appUrl('admin/clear-cache.php')) ?>;
    window.__YE_DOWNLOAD_URL__ = <?= json_encode($downloadUrl) ?>;
    window.__YE_TARGET_FILENAME__ = <?= json_encode($userBackupFileName) ?>;
  </script>
  <script src="<?= e(appUrl('assets/js/admin.js?v=' . $adminJsVer)) ?>" defer></script>
</body>
</html>
