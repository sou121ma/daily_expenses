<?php
declare(strict_types=1);

/**
 * Your Expenses (Classic Website) — Reusable Welcome/Login & No-Backup Onboarding Views
 * Preserves the Classic emerald/gold visual design system.
 */

/**
 * Render the Classic-styled Welcome / Introduction & Mobile Number Login Page (logged-out state).
 */
function yeClassicRenderWelcomeLoginView(string $redirectTarget = 'public', ?string $loginError = null): void
{
    $downloadUrl = yeGetAppDownloadUrl();
    $loginUrl = appUrl('login.php');
    $logoUrl = appUrl('assets/images/logo.svg');
    $isForAdmin = ($redirectTarget === 'admin');
?>
    <section class="classic-welcome-shell">
      <div class="classic-welcome-grid">
        <!-- Left: Introduction & Workflow -->
        <div class="classic-welcome-copy">
          <div class="badge-pill" style="margin-bottom:14px;">
            <span>Your Expenses V2.0 &bull; Classic Expense Portal</span>
          </div>

          <h1 class="classic-welcome-title">
            নিজের খরচের হিসাব দেখুন <span>Classic ড্যাশবোর্ডে</span>
          </h1>

          <p class="classic-welcome-desc">
            <strong>Your Expenses</strong> একটি সহজ, ব্যক্তিগত ও অফলাইন-ফার্স্ট Android অ্যাপ। প্রতিদিন আপনার Auto, Train, Metro, Tiffin, Bus, Lunch ও Custom Costs অ্যাপে লিখে রাখুন, JSON Backup তৈরি করুন এবং <strong>Classic</strong> বা <strong>Modern</strong> ওয়েবসাইটে সুন্দর চার্ট ও মাসিক রিপোর্ট দেখুন।
          </p>

          <div class="classic-feature-grid">
            <div class="glass-card classic-feat-card">
              <strong>1. Daily Tracking (App)</strong>
              <span>Android অ্যাপে প্রতিদিনের খরচ ও Custom Costs দ্রুত সেভ করুন — সম্পূর্ণ অফলাইনে।</span>
            </div>
            <div class="glass-card classic-feat-card">
              <strong>2. JSON Backup &amp; Restore</strong>
              <span>এক ক্লিকে নিজের সম্পূর্ণ ডেটার JSON Backup তৈরি করুন ও যেকোনো সময় Restore করুন।</span>
            </div>
            <div class="glass-card classic-feat-card">
              <strong>3. Dual Website Views</strong>
              <span>একবার Mobile Number দিয়ে Login করলে Classic এবং Modern — দুটি ওয়েবসাইটেই ডেটা দেখতে পাবেন।</span>
            </div>
            <div class="glass-card classic-feat-card">
              <strong>4. Admin Upload &amp; Download</strong>
              <span>Admin Panel থেকে নিজের Backup Upload করুন অথবা যেকোনো সময় ডাউনলোড করে অ্যাপে Restore করুন।</span>
            </div>
          </div>

          <div class="classic-download-row">
            <?php if ($downloadUrl !== ''): ?>
              <a class="btn btn-primary" href="<?= e($downloadUrl) ?>" target="_blank" rel="noopener noreferrer">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
                  <polyline points="7 10 12 15 17 10"/>
                  <line x1="12" y1="15" x2="12" y2="3"/>
                </svg>
                <span>Download Your Expenses App</span>
              </a>
            <?php else: ?>
              <div class="classic-download-fallback">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="18" height="18" aria-hidden="true">
                  <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
                </svg>
                <span><strong>Download Your Expenses App:</strong> APK download link coming soon (set <code class="mono">APP_DOWNLOAD_URL</code> in config).</span>
              </div>
            <?php endif; ?>

            <a class="btn btn-secondary btn-sm" href="<?= e(YE_MODERN_SITE_URL) ?>">
              <span>Switch to Modern Website</span>
            </a>
          </div>
        </div>

        <!-- Right: Clean Mobile Number Login Card -->
        <div class="classic-login-col">
          <div class="glass-card classic-login-card">
            <div class="classic-login-head">
              <img src="<?= e($logoUrl) ?>" alt="Your Expenses Logo" width="48" height="48">
              <div>
                <h2 style="margin:0 0 4px; font-size:1.25rem; font-weight:800;">
                  <?= $isForAdmin ? 'Admin Panel Login' : 'Mobile Number দিয়ে Login করুন' ?>
                </h2>
                <p style="margin:0; font-size:0.84rem; color:var(--text-secondary);">
                  <?= $isForAdmin ? 'আপনার ব্যক্তিগত JSON Backup Upload বা Download করতে 10-digit Mobile Number দিন।' : 'আপনার ব্যক্তিগত খরচের হিসাব দেখতে 10-digit Mobile Number দিন।' ?>
                </p>
              </div>
            </div>

            <?php if ($loginError !== null && $loginError !== ''): ?>
              <div class="classic-auth-alert err" role="alert"><?= e($loginError) ?></div>
            <?php endif; ?>
            <div class="classic-auth-alert err" id="loginErrorBox" style="display:none;" role="alert"></div>

            <form id="mobileLoginForm" method="POST" action="<?= e($loginUrl) ?>" novalidate>
              <input type="hidden" name="redirect" value="<?= e($isForAdmin ? 'admin' : 'public') ?>">
              <div class="classic-form-group">
                <label class="classic-form-label" for="loginMobileInput">Mobile Number (10 Digits)</label>
                <input
                  type="tel"
                  id="loginMobileInput"
                  name="mobile_number"
                  class="classic-form-input mono"
                  inputmode="numeric"
                  pattern="[0-9]{10}"
                  maxlength="10"
                  autocomplete="tel"
                  placeholder="যেমন: 7585081578"
                  required
                >
                <div class="classic-form-hint">অ্যাপে যে Mobile Number দিয়েছেন, সেটিই এখানে লিখুন।</div>
              </div>

              <button type="submit" class="btn btn-primary" id="loginSubmitBtn" style="width:100%; margin-top:14px;">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"/>
                  <polyline points="10 17 15 12 10 7"/>
                  <line x1="15" y1="12" x2="3" y2="12"/>
                </svg>
                <span><?= $isForAdmin ? 'Open Admin Panel' : 'View My Expenses' ?></span>
              </button>
            </form>

            <div class="info-note" style="margin-top:16px;">
              <strong>Note (Convenience Access):</strong> এই Mobile Number লগইন কোনো Password বা OTP ছাড়াই দ্রুত নিজের ব্যক্তিগত ফাইল বেছে নেওয়ার সুবিধা দেয় — এটি verified authentication নয়। ব্যবহার শেষে উপরে ডানদিকে <strong>Logout</strong> বাটনে ক্লিক করুন।
            </div>
          </div>
        </div>
      </div>
    </section>
<?php
}

/**
 * Render the Classic-styled No-Backup Onboarding State when user is logged in but has no backup file yet.
 */
function yeClassicRenderNoBackupOnboardingView(string $mobile, bool $isAdmin = false): void
{
    $downloadUrl = yeGetAppDownloadUrl();
    $adminUrl = appUrl('admin/');
?>
    <section class="glass-card classic-onboarding-card" id="noBackupOnboarding">
      <div class="badge-pill gold" style="margin-bottom:14px;">
        <span>Mobile: <strong class="mono"><?= e($mobile) ?></strong></span>
        <span>&bull;</span>
        <span>No Backup Found</span>
      </div>

      <h2 class="section-title" style="font-size:clamp(1.3rem, 2.5vw, 1.75rem); margin-bottom:8px;">
        আপনার কোনো Backup File পাওয়া যায়নি!
      </h2>
      <p class="section-sub" style="margin-bottom:20px; max-width:720px; font-size:0.93rem;">
        আপনার <strong><?= e($mobile) ?></strong> নম্বরের সাথে যুক্ত কোনো JSON Backup File এখনো সার্ভারে Upload করা হয়নি। শুরু করতে নিচের সহজ ৭টি ধাপ অনুসরণ করুন:
      </p>

      <ol class="classic-onboarding-steps">
        <li>প্রথমে নিচের বাটন থেকে <strong>Your Expenses</strong> Android App ডাউনলোড ও ইনস্টল করুন।</li>
        <li>অ্যাপ খুলে আপনার নাম এবং এই একই Mobile Number (<strong class="mono"><?= e($mobile) ?></strong>) দিয়ে Profile সেটআপ করুন।</li>
        <li>অ্যাপের মধ্যে <strong>নতুন মাস তৈরি করুন (Create New Month)</strong> এবং প্রতিদিনের খরচ লিখুন।</li>
        <li>অ্যাপের Home Page থেকে <strong>Backup তৈরি করুন (Create Backup)</strong> বাটনে ক্লিক করে JSON ফাইলটি ফোনে সেভ করুন।</li>
        <li>এরপর Website-এর <strong>Admin Panel</strong>-এ আসুন (আপনার সেশন ইতিমধ্যেই লগইন আছে)।</li>
        <li>সেভ করা JSON Backup ফাইলটি সিলেক্ট করে <strong>Upload &amp; Update Website</strong> বাটনে ক্লিক করুন।</li>
        <li>Upload সম্পন্ন হলেই Classic ও Modern — দুটি ওয়েবসাইটেই আপনার সম্পূর্ণ খরচের হিসাব ও চার্ট দেখতে পাবেন!</li>
      </ol>

      <div class="classic-onboarding-actions">
        <?php if ($downloadUrl !== ''): ?>
          <a class="btn btn-secondary" href="<?= e($downloadUrl) ?>" target="_blank" rel="noopener noreferrer">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
              <polyline points="7 10 12 15 17 10"/>
              <line x1="12" y1="15" x2="12" y2="3"/>
            </svg>
            <span>Download Your Expenses App</span>
          </a>
        <?php else: ?>
          <span class="classic-download-fallback">
            App download link not configured yet (<code class="mono">APP_DOWNLOAD_URL</code>).
          </span>
        <?php endif; ?>

        <?php if (!$isAdmin): ?>
          <a class="btn btn-primary" href="<?= e($adminUrl) ?>">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
              <polyline points="17 8 12 3 7 8"/>
              <line x1="12" y1="3" x2="12" y2="15"/>
            </svg>
            <span>Upload Backup</span>
          </a>
        <?php else: ?>
          <a class="btn btn-primary" href="#uploadForm">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
              <polyline points="17 8 12 3 7 8"/>
              <line x1="12" y1="3" x2="12" y2="15"/>
            </svg>
            <span>Upload Backup Now</span>
          </a>
        <?php endif; ?>
      </div>
    </section>
<?php
}
