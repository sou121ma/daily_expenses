================================================================================
YOUR EXPENSES 2.0 — MODERN ANIMATED WEBSITE (MULTI-USER SHARED BACKEND)
================================================================================
Live URL:        https://sou121ma.thsite.top/your_expence2
Admin Panel URL: https://sou121ma.thsite.top/your_expence2/admin
Companion Site:  https://sou121ma.thsite.top/your_expence (Classic Website)
Android App:     Your Expenses V2.0 (100% compatible with v1.1 & v1.0 JSON backups)
PHP Requirement: PHP 8.0+ with PDO MySQL extension (`pdo_mysql`)

--------------------------------------------------------------------------------
1. SHARED HOSTING DIRECTORY LAYOUT
--------------------------------------------------------------------------------
Extract the TWO separate ZIP archives into sibling folders under `public_html/`:

  public_html/
  ├── shared_config.php          (OPTIONAL — single config file shared by both sites!)
  ├── shared_data/               (AUTO-CREATED with .htaccess deny + index.php 403)
  │   ├── backups/               (Stores <mobile>_Your_Expenses_Backup.json per user)
  │   └── sessions/              (Shared PHP session files for both websites)
  ├── your_expence/              (Extract your_expence.zip directly here)
  └── your_expence2/             (Extract your_expence2.zip directly here)

IMPORTANT:
- Extract `your_expence2.zip` directly into `public_html/your_expence2/` so
  `index.php` sits at `public_html/your_expence2/index.php`.
- Do NOT mix files between `your_expence/` and `your_expence2/`.

--------------------------------------------------------------------------------
2. DATABASE CONFIGURATION & TABLE SETUP (MySQL / MariaDB)
--------------------------------------------------------------------------------
Both websites store ONLY the mobile-number-to-filename mapping in MySQL.
Actual expense data remains inside each user's private JSON backup file.

OPTION A (Recommended — Single Shared Config File):
Create `public_html/shared_config.php` with your real credentials (NEVER commit
real passwords to ZIPs or public repositories):

  <?php
  define('DB_HOST', 'sqlXXX.epizy.com');       // Your hosting MySQL host
  define('DB_PORT', 3306);
  define('DB_NAME', 'your_database_name');
  define('DB_USERNAME', 'your_database_user');
  define('DB_PASSWORD', 'your_database_pass');
  define('DB_CHARSET', 'utf8mb4');
  define('APP_DOWNLOAD_URL', 'https://your-link-to/YourExpenses_V2.0.apk');

OPTION B (Per-Site Config):
Edit `includes/config.php` in BOTH `your_expence2/` and `your_expence/` with the
EXACT SAME `DB_*`, `APP_DOWNLOAD_URL`, `BACKUP_STORAGE_PATH`, `SHARED_SESSION_NAME`,
`SHARED_SESSION_PATH`, and `SESSION_COOKIE_PATH` values.

SQL TABLE (Auto-created automatically on first connection, or run manually):

  CREATE TABLE IF NOT EXISTS user_expense_backups (
      id INT AUTO_INCREMENT PRIMARY KEY,
      mobile_number VARCHAR(20) NOT NULL UNIQUE,
      file_name VARCHAR(255) NOT NULL
  ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

--------------------------------------------------------------------------------
3. SHARED LOGIN & LOGOUT ACROSS ALL 4 LOCATIONS
--------------------------------------------------------------------------------
Both sites use identical session settings:
- SHARED_SESSION_NAME : 'YE_SHARED_SESSID'
- SESSION_COOKIE_PATH : '/'
- SHARED_SESSION_PATH : dirname(ROOT) . '/shared_data/sessions'

Logging in with a 10-digit mobile number on ANY of the 4 pages:
  1. https://sou121ma.thsite.top/your_expence2
  2. https://sou121ma.thsite.top/your_expence2/admin
  3. https://sou121ma.thsite.top/your_expence
  4. https://sou121ma.thsite.top/your_expence/admin
automatically logs the user into ALL 4 locations.

Clicking the top-right Logout button on ANY of the 4 pages destroys the shared
session cookie and logs the user out across ALL 4 locations immediately.

SECURITY DISCLOSURE:
Mobile-number-only login (without password or OTP) is convenience-based identity
selection for quick access to personal expense dashboards — it is NOT verified
cryptographic authentication.

--------------------------------------------------------------------------------
4. PER-USER INDIVIDUAL BACKUP ISOLATION & LOSSLESS DOWNLOAD
--------------------------------------------------------------------------------
- Each user's uploaded JSON is strictly named from their logged-in session mobile:
    `<mobile_number>_Your_Expenses_Backup.json`
    Example: `7585081578_Your_Expenses_Backup.json`
- Original JSON bytes are validated and stored verbatim (never mutated).
- Inside Admin Panel, clicking "Download My Current Backup" streams the logged-in
  user's exact JSON file so it can be restored directly in Your Expenses Android App.
- URL parameters can NEVER access another user's backup file.

--------------------------------------------------------------------------------
5. FOLDER PERMISSIONS
--------------------------------------------------------------------------------
- `public_html/shared_data/`          : 0755 (writable by PHP)
- `public_html/shared_data/backups/`  : 0755 (protected by .htaccess + index.php)
- `public_html/shared_data/sessions/` : 0755 (protected by .htaccess + index.php)
- `public_html/your_expence2/cache/`  : 0755 (temporary per-user cache only)

Clearing cache in Admin Panel deletes ONLY temporary files inside
`your_expence2/cache/` and NEVER touches shared JSON backups or active sessions.
