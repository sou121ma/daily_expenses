<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Password-Free Animated Admin Panel
 * URL: https://sou121ma.thsite.top/your_expence2/admin
 * - No password, no login, no OTP, no authentication.
 * - Drag-and-drop & manual JSON upload (max 12 MB) via AJAX with animated progress bar.
 * - Atomic replacement of /data/Your_Expenses_Backup.json.
 * - Safe temporary /cache cleaner with exact deleted file count & confirmation modal.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

sendSecurityHeaders();
sendNoCacheHeaders();

$payload = buildExpensesPayload();
$fileMeta = $payload['fileMeta'] ?? [];
$summary = $payload['summary'] ?? [];
$cacheStats = getCacheStats();
$isOk = !empty($payload['ok']);

$profileName = isset($payload['profile']['fullName']) && is_string($payload['profile']['fullName'])
    ? $payload['profile']['fullName']
    : 'Admin Control Center';

$pageTitle = YE2_APP_NAME . ' 2.0 — Admin Panel';
$pageMode = 'admin';
$userName = $profileName . ' • Admin';
$showPreloader = false;

$adminJsVer = assetVersion('assets/js/admin.js');
$uploadUrl = appUrl('admin/upload.php');
$clearCacheUrl = appUrl('admin/clear-cache.php');

require dirname(__DIR__) . '/includes/header.php';
?>

  <main class="container" id="top">
    <!-- Admin Header Banner -->
    <section class="hero" style="padding:28px 32px;margin-bottom:26px;">
      <div style="display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:18px;">
        <div>
          <div class="eyebrow">
            <span class="eyebrow-dot"></span>
            <span>Direct Admin Control &bull; No Login Required</span>
          </div>
          <h1 class="hero-title" style="font-size:clamp(1.6rem,3.2vw,2.3rem);margin-bottom:6px;">
            Backup &amp; Cache <span class="gradient-text">Management</span>
          </h1>
          <p class="hero-desc" style="margin-bottom:0;">
            Upload your latest JSON backup exported from the <strong>Your Expenses</strong> Android app to instantly update the live website, or clear temporary server cache files safely.
          </p>
        </div>

        <div style="display:flex;flex-wrap:wrap;gap:10px;align-items:center;">
          <span class="status-pill <?= $isOk ? 'ok' : 'err' ?>" id="adminStatusPill">
            <?= $isOk ? 'Backup Valid &amp; Active' : 'Backup Needs Upload' ?>
          </span>
          <a class="btn btn-glass btn-sm" href="<?= e(appUrl('')) ?>">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/>
            </svg>
            Open Live Dashboard
          </a>
        </div>
      </div>
    </section>

    <!-- Current Backup Information Cards -->
    <section class="admin-stats" aria-label="Current Backup Information">
      <article class="glass stat-card" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Backup Filename</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/>
            </svg>
          </span>
        </div>
        <div class="mono" id="infoFileName" style="font-size:1rem;font-weight:700;word-break:break-word;margin-bottom:6px;">
          <?= e((string) ($fileMeta['fileName'] ?? YE2_BACKUP_FILENAME)) ?>
        </div>
        <div class="stat-foot" id="infoStatusText">
          <?= $isOk ? 'Active fixed backup file' : e((string) ($payload['error'] ?? 'Not uploaded')) ?>
        </div>
      </article>

      <article class="glass stat-card" data-reveal>
        <div class="stat-top">
          <span class="stat-label">File Size</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <ellipse cx="12" cy="5" rx="9" ry="3"/><path d="M3 5v14a9 3 0 0 0 18 0V5"/><path d="M3 12a9 3 0 0 0 18 0"/>
            </svg>
          </span>
        </div>
        <div class="stat-value mono" id="infoFileSize" style="font-size:1.55rem;">
          <?= e((string) ($fileMeta['sizeFormatted'] ?? '0 B')) ?>
        </div>
        <div class="stat-foot">Max allowed upload: 12 MB</div>
      </article>

      <article class="glass stat-card" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Last Modified</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>
            </svg>
          </span>
        </div>
        <div class="mono" id="infoLastModified" style="font-size:1.05rem;font-weight:700;margin-bottom:6px;">
          <?= e((string) ($fileMeta['lastModifiedDisplay'] ?? 'Never uploaded')) ?>
        </div>
        <div class="stat-foot">IST (Asia/Kolkata)</div>
      </article>

      <article class="glass stat-card" data-reveal>
        <div class="stat-top">
          <span class="stat-label">Months &amp; Entries</span>
          <span class="stat-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M3 3v18h18"/><path d="M18 17V9"/><path d="M13 17V5"/><path d="M8 17v-3"/>
            </svg>
          </span>
        </div>
        <div class="stat-value mono" id="infoMonthsEntries" style="font-size:1.45rem;">
          <?= (int) ($summary['totalMonths'] ?? 0) ?>m &bull; <?= (int) ($summary['totalEntries'] ?? 0) ?>d
        </div>
        <div class="stat-foot" id="infoTotalMonthsDetail">
          <?= (int) ($summary['totalMonths'] ?? 0) ?> Months, <?= (int) ($summary['totalEntries'] ?? 0) ?> Daily Entries
        </div>
      </article>
    </section>

    <!-- Main Two-Column Admin Panels -->
    <section class="admin-layout">
      <!-- Left: AJAX JSON Backup Uploader -->
      <article class="glass admin-card" data-reveal>
        <div class="sec-head" style="margin-bottom:18px;">
          <div>
            <h2 class="sec-title" style="font-size:1.3rem;">Upload Backup JSON</h2>
            <p class="sec-sub">Drag and drop your <strong>.json</strong> export or click to browse from your device.</p>
          </div>
        </div>

        <form id="uploadForm" novalidate>
          <input type="file" id="backupFileInput" name="backup_file" accept=".json,application/json" class="sr-only">

          <div class="dropzone" id="dropzone" role="button" tabindex="0" aria-label="Choose or drop Your Expenses JSON backup file">
            <div class="dropzone-badge" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" width="30" height="30">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
                <polyline points="17 8 12 3 7 8"/>
                <line x1="12" y1="3" x2="12" y2="15"/>
              </svg>
            </div>
            <h3 style="margin:0 0 6px;font-family:var(--font-display);font-size:1.12rem;">
              Drop Your Expenses JSON Here
            </h3>
            <p style="margin:0;color:var(--text-soft);font-size:0.86rem;">
              Or click anywhere inside this area to select a <strong>.json</strong> file (up to 12 MB)
            </p>
          </div>

          <!-- Selected File Name & Size Preview -->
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

          <div style="display:flex;flex-wrap:wrap;gap:12px;margin-top:20px;">
            <button type="submit" class="btn btn-neon" id="uploadSubmitBtn" disabled style="flex:1;min-width:210px;">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/>
              </svg>
              Upload &amp; Update Website
            </button>
          </div>
        </form>

        <div class="hint-box">
          <strong>Safe Atomic Replacement:</strong> Every upload is validated for valid JSON syntax and Your Expenses backup structure before being written to a temporary file and atomically replacing <code class="mono">/data/Your_Expenses_Backup.json</code>. Invalid uploads are rejected and your existing backup stays untouched.
        </div>
      </article>

      <!-- Right: Backup Summary & Safe Cache Cleaner -->
      <div style="display:flex;flex-direction:column;gap:22px;">
        <article class="glass admin-card" data-reveal>
          <h2 class="sec-title" style="font-size:1.22rem;margin-bottom:14px;">Live Backup Details</h2>
          <ul class="kv-list">
            <li>
              <span style="color:var(--text-soft);">Profile Name</span>
              <strong id="detailProfileName"><?= e($isOk ? $profileName : '—') ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">App Version</span>
              <strong class="mono" id="detailAppVersion">v<?= e((string) ($payload['meta']['appVersion'] ?? '1.1')) ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">Total Months</span>
              <strong class="mono" id="detailTotalMonths"><?= (int) ($summary['totalMonths'] ?? 0) ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">Total Daily Entries</span>
              <strong class="mono" id="detailTotalEntries"><?= (int) ($summary['totalEntries'] ?? 0) ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">Total Recorded Spend</span>
              <strong class="mono" id="detailTotalSpend" style="color:var(--cyan);">
                &#8377;<?= e(number_format((float) ($summary['totalExpenses'] ?? 0), 0)) ?>
              </strong>
            </li>
          </ul>
        </article>

        <article class="glass admin-card" data-reveal>
          <div class="sec-head" style="margin-bottom:14px;">
            <div>
              <h2 class="sec-title" style="font-size:1.22rem;">Temporary Cache Control</h2>
              <p class="sec-sub">Clear temporary server cache files and force browsers to fetch fresh assets.</p>
            </div>
          </div>

          <ul class="kv-list">
            <li>
              <span style="color:var(--text-soft);">Temporary Cache Files</span>
              <strong class="mono" id="cacheFileCount"><?= (int) ($cacheStats['fileCount'] ?? 0) ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">Cache Storage Used</span>
              <strong class="mono" id="cacheSizeFormatted"><?= e((string) ($cacheStats['sizeFormatted'] ?? '0 B')) ?></strong>
            </li>
            <li>
              <span style="color:var(--text-soft);">Asset Cache Token</span>
              <strong class="mono" id="cacheAssetToken" style="font-size:0.8rem;"><?= e((string) ($cacheStats['assetVersion'] ?? '2.0')) ?></strong>
            </li>
          </ul>

          <button type="button" class="btn btn-danger" id="openCacheModalBtn" style="width:100%;">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <polyline points="3 6 5 6 21 6"/>
              <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>
              <line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/>
            </svg>
            Clear Cache
          </button>

          <div class="hint-box">
            <strong>Protected Files:</strong> Only temporary files inside <code class="mono">/cache</code> are removed. <code class="mono">Your_Expenses_Backup.json</code> and all PHP, CSS, JS, and image files are never touched.
          </div>
        </article>
      </div>
    </section>
  </main>

  <!-- Clear Cache Confirmation Modal -->
  <div class="modal-overlay" id="cacheModal" role="dialog" aria-modal="true" aria-labelledby="cacheModalTitle" aria-hidden="true">
    <div class="confirm-box">
      <h2 class="sec-title" id="cacheModalTitle" style="font-size:1.25rem;margin-bottom:8px;">
        Clear Temporary Cache?
      </h2>
      <p style="margin:0 0 20px;color:var(--text-soft);font-size:0.9rem;">
        This removes temporary files inside <code class="mono">/cache</code> and refreshes the live dashboard cache. Your backup JSON (<code class="mono">Your_Expenses_Backup.json</code>) and website source files remain completely safe.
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
    window.__YE2_CLEAR_CACHE_URL__ = ' . json_encode($clearCacheUrl, JSON_UNESCAPED_SLASHES) . ';
    window.__YE2_MAX_BYTES__ = ' . (int) YE2_MAX_UPLOAD_BYTES . ';
  </script>
  <script src="https://cdn.jsdelivr.net/npm/gsap@3.12.5/dist/gsap.min.js" defer></script>
  <script src="' . e(appUrl('assets/js/admin.js?v=' . rawurlencode($adminJsVer))) . '" defer></script>
';

require dirname(__DIR__) . '/includes/footer.php';
