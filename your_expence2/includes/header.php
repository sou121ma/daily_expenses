<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Reusable HTML Head, Animated Background, Preloader & Glass Navbar
 *
 * Expected variables before including:
 * - string $pageTitle
 * - string $pageMode ('public' | 'admin')
 * - string $userName
 * - bool   $showPreloader
 */

$pageTitle = $pageTitle ?? 'Your Expenses 2.0';
$pageMode = $pageMode ?? 'public';
$userName = isset($userName) && trim((string) $userName) !== '' ? trim((string) $userName) : 'Personal Dashboard';
$showPreloader = $showPreloader ?? ($pageMode === 'public');

$cssVer = assetVersion('assets/css/style.css');
$logoUrl = appUrl('assets/img/logo.svg');
$faviconUrl = appUrl('assets/img/favicon.svg');
$homeUrl = appUrl('');
?>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta name="theme-color" content="#050816">
  <meta name="description" content="Your Expenses 2.0 — Futuristic animated personal expense analytics dashboard powered by Your Expenses JSON backup.">
  <title><?= e($pageTitle) ?></title>
  <link rel="icon" type="image/svg+xml" href="<?= e($faviconUrl) ?>">
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link href="https://fonts.googleapis.com/css2?family=JetBrains+Mono:wght@500;700&family=Plus+Jakarta+Sans:wght@400;500;600;700;800&family=Space+Grotesk:wght@600;700&display=swap" rel="stylesheet">
  <script>
    (function () {
      try {
        var saved = localStorage.getItem('ye2_theme');
        var theme = saved === 'light' ? 'light' : 'dark';
        document.documentElement.setAttribute('data-theme', theme);
      } catch (err) {
        document.documentElement.setAttribute('data-theme', 'dark');
      }
    })();
  </script>
  <link rel="stylesheet" href="<?= e(appUrl('assets/css/style.css?v=' . rawurlencode($cssVer))) ?>">
</head>
<body data-page="<?= e($pageMode) ?>">
  <!-- Animated Cosmic Gradient Orbs + Particle Canvas -->
  <div class="cosmos-bg" aria-hidden="true">
    <div class="orb orb-1"></div>
    <div class="orb orb-2"></div>
    <div class="orb orb-3"></div>
  </div>
  <canvas id="bgParticles" aria-hidden="true"></canvas>

<?php if ($showPreloader): ?>
  <!-- Animated Futuristic Loading Screen -->
  <div class="preloader" id="preloader" aria-hidden="true">
    <div class="preloader-ring">
      <img src="<?= e($logoUrl) ?>" alt="" width="46" height="46">
    </div>
    <div class="preloader-text">Loading Your Expenses 2.0</div>
  </div>
<?php endif; ?>

  <!-- Sticky Frosted-Glass Navigation -->
  <header class="navbar">
    <div class="nav-inner">
      <a class="brand" href="<?= e($homeUrl) ?>">
        <img src="<?= e($logoUrl) ?>" alt="Your Expenses Logo" width="42" height="42">
        <div style="min-width:0;">
          <div class="brand-name"><?= e(YE2_APP_NAME) ?></div>
          <div class="brand-sub" id="navUserName"><?= e($userName) ?></div>
        </div>
      </a>

      <nav class="nav-links" aria-label="Primary Navigation">
<?php if ($pageMode === 'public'): ?>
        <a class="nav-link active" href="#overview">Overview</a>
        <a class="nav-link" href="#months">Monthly Files</a>
        <a class="nav-link" href="#analytics">Analytics</a>
<?php else: ?>
        <a class="nav-link" href="<?= e($homeUrl) ?>">Public Dashboard</a>
        <a class="nav-link active" href="<?= e(appUrl('admin/')) ?>">Admin Panel</a>
<?php endif; ?>
      </nav>

      <div class="nav-actions">
<?php if ($pageMode === 'public'): ?>
        <button type="button" class="icon-pill-btn" id="refreshDataBtn" title="Refresh live JSON data" aria-label="Refresh live JSON data">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M21 12a9 9 0 0 0-9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"/>
            <path d="M3 3v5h5"/>
            <path d="M3 12a9 9 0 0 0 9 9 9.75 9.75 0 0 0 6.74-2.74L21 16"/>
            <path d="M16 16h5v5"/>
          </svg>
          <span class="hide-xs">Sync</span>
        </button>
<?php else: ?>
        <a class="icon-pill-btn" href="<?= e($homeUrl) ?>" title="Open Public Dashboard" style="text-decoration:none;">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/>
            <polyline points="15 3 21 3 21 9"/>
            <line x1="10" y1="14" x2="21" y2="3"/>
          </svg>
          <span class="hide-xs">Live Site</span>
        </a>
<?php endif; ?>

        <button type="button" class="icon-pill-btn" id="themeToggle" title="Toggle Dark / Light Theme" aria-label="Toggle Dark or Light Theme">
          <svg id="themeIconSun" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <circle cx="12" cy="12" r="4"/>
            <path d="M12 2v2"/><path d="M12 20v2"/><path d="m4.93 4.93 1.41 1.41"/><path d="m17.66 17.66 1.41 1.41"/>
            <path d="M2 12h2"/><path d="M20 12h2"/><path d="m6.34 17.66-1.41 1.41"/><path d="m19.07 4.93-1.41 1.41"/>
          </svg>
          <svg id="themeIconMoon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="display:none;" aria-hidden="true">
            <path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"/>
          </svg>
        </button>

        <button type="button" class="icon-pill-btn mobile-toggle" id="mobileMenuBtn" aria-label="Open menu" aria-expanded="false" aria-controls="mobileDrawer">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <line x1="4" y1="7" x2="20" y2="7"/>
            <line x1="4" y1="12" x2="20" y2="12"/>
            <line x1="4" y1="17" x2="20" y2="17"/>
          </svg>
        </button>
      </div>
    </div>
  </header>

  <!-- Mobile Animated Navigation Drawer -->
  <nav class="mobile-drawer" id="mobileDrawer" aria-label="Mobile Navigation">
<?php if ($pageMode === 'public'): ?>
    <a class="nav-link active" href="#overview">Overview &amp; KPIs</a>
    <a class="nav-link" href="#months">Monthly Expense Files</a>
    <a class="nav-link" href="#analytics">Expense Analytics &amp; Charts</a>
<?php else: ?>
    <a class="nav-link" href="<?= e($homeUrl) ?>">View Public Dashboard</a>
    <a class="nav-link active" href="<?= e(appUrl('admin/')) ?>">Admin Backup &amp; Cache Panel</a>
<?php endif; ?>
  </nav>
