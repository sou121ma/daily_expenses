<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Reusable Footer, Mobile Bottom Nav, Toast Stack & Scripts
 */

$pageMode = $pageMode ?? 'public';
$homeUrl = appUrl('');
$footerLoggedIn = (yeGetLoggedInMobile() !== null);
$footerHasBackup = !empty($hasBackup);
?>
  <footer class="site-footer">
    <div class="footer-inner">
      <div>
        <strong><?= e(YE2_APP_NAME) ?> 2.0</strong> &bull; Personal Multi-User Expense Dashboard
      </div>
      <div class="footer-links">
<?php if ($pageMode === 'public' && $footerLoggedIn && $footerHasBackup): ?>
        <a href="#dashboard">Dashboard</a>
        <a href="#months">Monthly Expenses</a>
        <a href="#reports">Reports</a>
        <a href="<?= e(appUrl('admin/')) ?>">Admin Panel</a>
        <a href="#top">Top &uarr;</a>
<?php else: ?>
        <a href="<?= e($homeUrl) ?>">Modern View</a>
        <a href="<?= e(YE_CLASSIC_SITE_URL) ?>">Classic View</a>
        <a href="<?= e(appUrl('admin/')) ?>">Admin Panel</a>
        <a href="#top">Top &uarr;</a>
<?php endif; ?>
      </div>
    </div>
  </footer>

<?php if ($pageMode === 'public' && $footerLoggedIn && $footerHasBackup): ?>
  <!-- Touch-Friendly Mobile Bottom Navigation Bar -->
  <nav class="mobile-bottom-nav" aria-label="Quick Mobile Navigation">
    <a class="bottom-nav-item active" href="#dashboard">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <rect x="3" y="3" width="7" height="9" rx="1.5"/><rect x="14" y="3" width="7" height="5" rx="1.5"/><rect x="14" y="12" width="7" height="9" rx="1.5"/><rect x="3" y="16" width="7" height="5" rx="1.5"/>
      </svg>
      <span>Dashboard</span>
    </a>
    <a class="bottom-nav-item" href="#months">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <rect x="3" y="4" width="18" height="18" rx="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>
      </svg>
      <span>Months</span>
    </a>
    <a class="bottom-nav-item" href="#reports">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M3 3v18h18"/><path d="m19 9-5 5-4-4-3 3"/>
      </svg>
      <span>Reports</span>
    </a>
    <a class="bottom-nav-item" href="<?= e(appUrl('admin/')) ?>">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/>
      </svg>
      <span>Admin</span>
    </a>
  </nav>
<?php endif; ?>

  <!-- Animated Floating Toast Stack -->
  <div class="toasts" id="toastStack" aria-live="polite" aria-atomic="true"></div>

<?php if (!empty($extraScripts)) { echo $extraScripts; } ?>
</body>
</html>
