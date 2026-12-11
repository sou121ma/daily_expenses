<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Multi-User Session-Protected Admin Panel
 * URL: https://sou121ma.thsite.top/your_expence2/admin
 * - Logged out: Shows shared Mobile Number Login & Welcome intro
 * - Logged in:
 *   - 8 animated status & metric cards for THIS user's backup
 *   - Drag-and-drop JSON upload (max 12 MB) saving <mobile>_Your_Expenses_Backup.json + DB upsert
 *   - "Download My Current Backup" button for lossless restore in Android app
 *   - Banglish No-Backup Onboarding when no backup exists yet
 *   - Safe temporary /cache management
 */

require_once dirname(__DIR__) . '/includes/functions.php';
require_once dirname(__DIR__) . '/includes/auth_views.php';

sendSecurityHeaders();
sendNoCacheHeaders();
yeStartSharedSession();

$loggedInMobile = yeGetLoggedInMobile();
$loginError = null;
if (isset($_SESSION['ye_login_error']) && is_string($_SESSION['ye_login_error'])) {
    $loginError = $_SESSION['ye_login_error'];
    unset($_SESSION['ye_login_error']);
}

$animJsVer = assetVersion('assets/js/animations.js');

if ($loggedInMobile === null) {
    $pageTitle = YE2_APP_NAME . ' 2.0 — Admin Login';
    $pageMode = 'admin';
    $userName = 'Admin Panel Login';
    $showPreloader = false;

    require dirname(__DIR__) . '/includes/header.php';
?>
  <main class="container" id="top">
    <?php ye2RenderWelcomeLoginView('admin', $loginError); ?>
  </main>
<?php
    $extraScripts = '
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/gsap.min.js" defer></script>
  <script src="' . e(appUrl('assets/js/animations.js?v=' . rawurlencode($animJsVer))) . '" defer></script>
  <script src="' . e(appUrl('assets/js/auth.js?v=' . rawurlencode(assetVersion('assets/js/auth.js')))) . '" defer></script>
';
    require dirname(__DIR__) . '/includes/footer.php';
    exit;
}

$payload = buildExpensesPayload($loggedInMobile);
$fileMeta = $payload['fileMeta'] ?? [];
$summary = $payload['summary'] ?? [];
$currentMonth = $summary['currentMonth'] ?? ['label' => date('F Y'), 'total' => 0.0, 'entryCount' => 0, 'existsInBackup' => false];
$cacheStats = getCacheStats();
$isOk = !empty($payload['ok']);
$userFileName = (string) ($fileMeta['fileName'] ?? yeBuildBackupFilename($loggedInMobile));

$profileName = isset($payload['profile']['fullName']) && is_string($payload['profile']['fullName'])
    ? $payload['profile']['fullName']
    : ('Mobile: ' . $loggedInMobile);

$pageTitle = YE2_APP_NAME . ' 2.0 — Admin Panel';
$pageMode = 'admin';
$userName = $profileName . ' • Admin';
$showPreloader = false;

$adminJsVer = assetVersion('assets/js/admin.js');
$uploadUrl = appUrl('admin/upload.php');
$downloadUrl = appUrl('admin/download.php');
$clearCacheUrl = appUrl('admin/clear-cache.php');

require dirname(__DIR__) . '/includes/header.php';
?>

  <main class="container" id="top">
    <!-- Admin Header Hero -->
    <section class="admin-hero" data-reveal>
      <div class="admin-hero-row">
        <div>
          <div class="eyebrow" style="margin-bottom:10px;">
            <span class="eyebrow-dot"></span>
            <span>Your Expenses 2.0 Admin &bull; Mobile: <?= e($loggedInMobile) ?></span>
          </div>
          <h1 class="hero-title" style="font-size:clamp(1.55rem,3vw,2.25rem);margin-bottom:6px;">
            Backup &amp; Cache <span class="gradient-text">Control Center</span>
          </h1>
          <p class="hero-desc" style="margin-bottom:0;">
            Upload a JSON backup exported from <strong>Your Expenses Android App</strong> to update your personal file <code class="mono"><?= e($userFileName) ?></code> and sync both Modern &amp; Classic websites instantly.
          </p>
        </div>

        <div style="display:flex;flex-wrap:wrap;gap:10px;align-items:center;">
          <span class="status-pill <?= $isOk ? 'ok' : 'err' ?>" id="adminWebsiteStatusPill">
            <?= $isOk ? 'Backup Active' : 'No Backup Uploaded' ?>
          </span>
          <a class="btn btn-glass btn-sm" id="downloadMyBackupBtn" href="<?= e($downloadUrl) ?>" style="<?= $isOk ? '' : 'display:none;' ?>">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
              <polyline points="7 10 12 15 17 10"/>
              <line x1="12" y1="15" x2="12" y2="3"/>
            </svg>
            Download My Current Backup
          </a>
          <a class="btn btn-neon btn-sm js-magnetic" href="<?= e(appUrl('')) ?>">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/>
            </svg>
            Open Live Dashboard
          </a>
        </div>
      </div>
    </section>

<?php if (!$isOk): ?>
    <div id="adminOnboardingWrap" style="margin-bottom:24px;">
      <?php ye2RenderNoBackupOnboardingView($loggedInMobile, true); ?>
    </div>
<?php endif; ?>

    <!-- 8 Animated Admin Dashboard Summary Cards -->
    <section class="admin-kpi-grid" aria-label="Admin Dashboard Metrics">
      <article class="glass glass-hover admin-kpi-card js-tilt" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Logged-In Mobile</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="m9 12 2 2 4-4"/></svg>
          </span>
        </div>
        <div class="admin-kpi-val mono" id="metricWebsiteStatus"><?= e($loggedInMobile) ?></div>
        <div class="stat-foot">Shared across Modern &amp; Classic</div>
      </article>

      <article class="glass glass-hover admin-kpi-card js-tilt" data-reveal>
        <div class="stat-top">
          <span class="stat-label">JSON Backup Status</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
          </span>
        </div>
        <div class="admin-kpi-val" id="metricBackupStatus"><?= $isOk ? 'Valid Schema' : 'Awaiting Upload' ?></div>
        <div class="stat-foot" id="metricBackupSub"><?= $isOk ? 'Profile &amp; months verified' : 'Upload JSON backup below' ?></div>
      </article>

      <article class="glass glass-hover admin-kpi-card js-tilt" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Personal Backup File</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
          </span>
        </div>
        <div class="admin-kpi-val mono" id="infoFileName" style="font-size:0.86rem;word-break:break-all;"><?= e($userFileName) ?></div>
        <div class="stat-foot">Private per-user JSON file</div>
      </article>

      <article class="glass glass-hover admin-kpi-card js-tilt" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Last Upload Date</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
          </span>
        </div>
        <div class="admin-kpi-val mono" id="infoLastModified" style="font-size:0.98rem;"><?= e((string) ($fileMeta['lastModifiedDisplay'] ?? 'Never uploaded')) ?></div>
        <div class="stat-foot">Asia/Kolkata (IST)</div>
      </article>

      <article class="glass glass-hover admin-kpi-card js-tilt" data-reveal>
        <div class="stat-top">
          <span class="stat-label">JSON File Size</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><ellipse cx="12" cy="5" rx="9" ry="3"/><path d="M3 5v14a9 3 0 0 0 18 0V5"/></svg>
          </span>
        </div>
        <div class="admin-kpi-val mono" id="infoFileSize"><?= e((string) ($fileMeta['sizeFormatted'] ?? '0 B')) ?></div>
        <div class="stat-foot">Max upload size: 12 MB</div>
      </article>

      <article class="glass glass-hover admin-kpi-card js-tilt" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Total Months</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
          </span>
        </div>
        <div class="admin-kpi-val mono" id="detailTotalMonths"><?= (int) ($summary['totalMonths'] ?? 0) ?></div>
        <div class="stat-foot">Months stored in backup</div>
      </article>

      <article class="glass glass-hover admin-kpi-card js-tilt" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Total Entries</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 3v18h18"/><path d="M18 17V9"/><path d="M13 17V5"/><path d="M8 17v-3"/></svg>
          </span>
        </div>
        <div class="admin-kpi-val mono" id="detailTotalEntries"><?= (int) ($summary['totalEntries'] ?? 0) ?></div>
        <div class="stat-foot">Daily expense records</div>
      </article>

      <article class="glass glass-hover admin-kpi-card js-tilt" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Current Month Expenses</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
          </span>
        </div>
        <div class="admin-kpi-val mono" id="infoCurrentMonthSpend" style="color:var(--cyan);">
          &#8377;<?= e(number_format((float) ($currentMonth['total'] ?? 0), 0)) ?>
        </div>
        <div class="stat-foot" id="infoCurrentMonthLabel"><?= e((string) ($currentMonth['label'] ?? date('F Y'))) ?></div>
      </article>
    </section>

    <!-- Main Two-Column Admin Controls -->
    <section class="admin-grid-main">
      <!-- Left: Drag & Drop JSON Upload Area -->
      <article class="glass admin-panel-card" data-reveal>
        <div class="sec-head" style="margin-bottom:18px;">
          <div>
            <h2 class="sec-title" style="font-size:1.3rem;">JSON Backup Upload</h2>
            <p class="sec-sub">Drag and drop your exported <strong>.json</strong> file or browse to update <code class="mono"><?= e($userFileName) ?></code>.</p>
          </div>
        </div>

        <form id="uploadForm" novalidate>
          <input type="file" id="backupFileInput" name="backup_file" accept=".json,application/json" class="sr-only">

          <div class="dropzone-v2" id="dropzone" role="button" tabindex="0" aria-label="Drop or browse Your Expenses JSON backup file">
            <div class="dropzone-badge" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" width="30" height="30">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
                <polyline points="17 8 12 3 7 8"/>
                <line x1="12" y1="3" x2="12" y2="15"/>
              </svg>
            </div>
            <h3 style="margin:0 0 6px;font-family:var(--font-display);font-size:1.12rem;">
              Drop Your Expenses JSON File Here
            </h3>
            <p style="margin:0;color:var(--text-soft);font-size:0.86rem;">
              Supports Your Expenses V2.0, v1.1 &amp; v1.0 JSON exports up to <strong>12 MB</strong>
            </p>
            <div class="dropzone-actions">
              <span class="btn btn-glass btn-sm" style="pointer-events:none;">Browse JSON File</span>
            </div>
          </div>

          <!-- Selected File Preview -->
          <div class="file-preview" id="filePreview">
            <div style="min-width:0;">
              <div id="selectedFileName" style="font-weight:700;font-size:0.92rem;word-break:break-word;">—</div>
              <div id="selectedFileSize" class="mono" style="font-size:0.78rem;color:var(--cyan);">0 B</div>
            </div>
            <button type="button" class="btn btn-glass btn-sm" id="clearSelectedBtn">Remove</button>
          </div>

          <!-- Animated Upload Progress Bar -->
          <div class="progress-box" id="progressBox" aria-live="polite">
            <div class="progress-track">
              <div class="progress-bar" id="progressBar"></div>
            </div>
            <div style="display:flex;justify-content:space-between;font-size:0.8rem;color:var(--text-soft);">
              <span id="progressLabel">Uploading...</span>
              <span class="mono" id="progressPct">0%</span>
            </div>
          </div>

          <!-- Upload Confirmation Banner -->
          <div class="upload-confirm-banner" id="uploadConfirmBanner" role="status"></div>

          <div style="display:flex;flex-wrap:wrap;gap:12px;margin-top:20px;">
            <button type="submit" class="btn btn-neon js-magnetic" id="uploadSubmitBtn" disabled style="flex:1;min-width:210px;">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/>
              </svg>
              Upload &amp; Replace Backup
            </button>
          </div>
        </form>

        <div class="hint-box">
          <strong>Private Per-User Storage:</strong> Your uploaded JSON is validated, saved verbatim as <code class="mono"><?= e($userFileName) ?></code> inside shared storage, and mapped to your mobile number in MySQL. Other users' files are never touched.
        </div>
      </article>

      <!-- Right: Backup Download + Snapshot & Cache Management -->
      <div style="display:flex;flex-direction:column;gap:22px;">
        <article class="glass admin-panel-card" data-reveal>
          <h2 class="sec-title" style="font-size:1.22rem;margin-bottom:14px;">Backup Snapshot &amp; Download</h2>
          <ul class="kv-list" style="margin-bottom:16px;">
            <li>
              <span style="color:var(--text-soft);">Profile Name</span>
              <strong id="detailProfileName"><?= e($isOk ? $profileName : '—') ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">App Version</span>
              <strong class="mono" id="detailAppVersion">v<?= e((string) ($payload['meta']['appVersion'] ?? '1.1')) ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">All-Time Total Spend</span>
              <strong class="mono" id="detailTotalSpend" style="color:var(--cyan);">
                &#8377;<?= e(number_format((float) ($summary['totalExpenses'] ?? 0), 0)) ?>
              </strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">Previous Month Spend</span>
              <strong class="mono" id="detailPrevSpend">
                &#8377;<?= e(number_format((float) ($summary['previousMonth']['total'] ?? 0), 0)) ?>
              </strong>
            </li>
          </ul>

          <a
            href="<?= e($downloadUrl) ?>"
            class="btn btn-glass"
            id="cardDownloadBackupBtn"
            style="width:100%;<?= $isOk ? '' : 'display:none;' ?>"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
              <polyline points="7 10 12 15 17 10"/>
              <line x1="12" y1="15" x2="12" y2="3"/>
            </svg>
            Download My Current Backup
          </a>
          <p id="cardNoDownloadHint" style="margin:0;font-size:0.84rem;color:var(--text-soft);<?= $isOk ? 'display:none;' : '' ?>">
            আপনার প্রথম Backup JSON ফাইল Upload করলে এখান থেকে যেকোনো সময় ডাউনলোড করে Android App-এ Restore করতে পারবেন।
          </p>
        </article>

        <article class="glass admin-panel-card" data-reveal>
          <div class="sec-head" style="margin-bottom:14px;">
            <div>
              <h2 class="sec-title" style="font-size:1.22rem;">Advanced Cache Management</h2>
              <p class="sec-sub">Clear temporary server cache files inside <code class="mono">/cache</code> safely.</p>
            </div>
            <span class="status-pill ok" id="cacheStatusPill">
              <?= ((int) ($cacheStats['fileCount'] ?? 0)) > 0 ? 'Cache Warm' : 'Clean' ?>
            </span>
          </div>

          <ul class="kv-list">
            <li>
              <span style="color:var(--text-soft);">Temporary Cache Files</span>
              <strong class="mono" id="cacheFileCount"><?= (int) ($cacheStats['fileCount'] ?? 0) ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">Measurable Cache Size</span>
              <strong class="mono" id="cacheSizeFormatted"><?= e((string) ($cacheStats['sizeFormatted'] ?? '0 B')) ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">Asset Version Token</span>
              <strong class="mono" id="cacheAssetToken" style="font-size:0.78rem;"><?= e((string) ($cacheStats['assetVersion'] ?? '2.0')) ?></strong>
            </li>
          </ul>

          <button type="button" class="btn btn-danger js-magnetic" id="openCacheModalBtn" style="width:100%;">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <polyline points="3 6 5 6 21 6"/>
              <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>
              <line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/>
            </svg>
            Clear Cache
          </button>

          <!-- Animated Clearing Process Indicator -->
          <div class="cache-pulse-box" id="cachePulseBox" aria-live="polite">
            <span class="mini-spinner" aria-hidden="true"></span>
            <span id="cachePulseText">Clearing temporary cache files and updating asset version...</span>
          </div>

          <div class="hint-box">
            <strong>Safe Scope:</strong> Only temporary files inside <code class="mono">your_expence2/cache/</code> are deleted. Shared user JSON backups, active sessions, and all website source files are strictly protected.
          </div>
        </article>
      </div>
    </section>
  </main>

  <!-- Upload Confirmation Modal -->
  <div class="modal-overlay" id="uploadConfirmModal" role="dialog" aria-modal="true" aria-labelledby="uploadConfirmTitle" aria-hidden="true">
    <div class="confirm-box">
      <h2 class="sec-title" id="uploadConfirmTitle" style="font-size:1.22rem;margin-bottom:8px;">
        Confirm Backup Replacement
      </h2>
      <p id="uploadConfirmDesc" style="margin:0 0 20px;color:var(--text-soft);font-size:0.9rem;">
        This will validate the selected JSON file and replace <code class="mono"><?= e($userFileName) ?></code> across both Modern &amp; Classic websites.
      </p>
      <div style="display:flex;justify-content:flex-end;gap:10px;">
        <button type="button" class="btn btn-glass btn-sm" id="cancelUploadConfirmBtn">Cancel</button>
        <button type="button" class="btn btn-neon btn-sm" id="proceedUploadConfirmBtn">Confirm &amp; Upload</button>
      </div>
    </div>
  </div>

  <!-- Clear Cache Confirmation Modal -->
  <div class="modal-overlay" id="cacheModal" role="dialog" aria-modal="true" aria-labelledby="cacheModalTitle" aria-hidden="true">
    <div class="confirm-box">
      <h2 class="sec-title" id="cacheModalTitle" style="font-size:1.22rem;margin-bottom:8px;">
        Clear Temporary Server Cache?
      </h2>
      <p style="margin:0 0 20px;color:var(--text-soft);font-size:0.9rem;">
        Removes temporary files inside <code class="mono">your_expence2/cache/</code> and updates the asset version token. All user JSON backups and active login sessions remain completely untouched.
      </p>
      <div style="display:flex;justify-content:flex-end;gap:10px;">
        <button type="button" class="btn btn-glass btn-sm" id="cancelCacheBtn">Cancel</button>
        <button type="button" class="btn btn-danger btn-sm" id="confirmCacheBtn">Yes, Clear Cache</button>
      </div>
    </div>
  </div>

<?php
$extraScripts = '
  <script>
    window.__YE2_UPLOAD_URL__ = ' . json_encode($uploadUrl, JSON_UNESCAPED_SLASHES) . ';
    window.__YE2_DOWNLOAD_URL__ = ' . json_encode($downloadUrl, JSON_UNESCAPED_SLASHES) . ';
    window.__YE2_CLEAR_CACHE_URL__ = ' . json_encode($clearCacheUrl, JSON_UNESCAPED_SLASHES) . ';
    window.__YE2_USER_FILE__ = ' . json_encode($userFileName, JSON_UNESCAPED_SLASHES) . ';
    window.__YE2_MAX_BYTES__ = ' . (int) YE2_MAX_UPLOAD_BYTES . ';
  </script>
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/gsap.min.js" defer></script>
  <script src="' . e(appUrl('assets/js/animations.js?v=' . rawurlencode($animJsVer))) . '" defer></script>
  <script src="' . e(appUrl('assets/js/admin.js?v=' . rawurlencode($adminJsVer))) . '" defer></script>
';

require dirname(__DIR__) . '/includes/footer.php';
