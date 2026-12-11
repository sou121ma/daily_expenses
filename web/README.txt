====================================================================
YOUR EXPENSES — CLASSIC WEBSITE (V2.0)
Shared Multi-User Portal & Admin Backup Manager
URL: https://sou121ma.thsite.top/your_expence/
Admin: https://sou121ma.thsite.top/your_expence/admin/
Modern Companion Site: https://sou121ma.thsite.top/your_expence2/
====================================================================

1. OVERVIEW
--------------------------------------------------------------------
This is the updated Classic Website (your_expence.zip) for Your Expenses
Android App V2.0. It keeps the Classic Emerald & Gold sidebar interface
while adding full shared multi-user mobile-number login, individual JSON
backup isolation, shared session sync with the Modern Website, and
verbatim backup download for Android Restore.

SECURITY NOTE:
Mobile-number-only login (no password, no OTP) is convenience-based
identity selection designed for quick personal dashboard access—not
verified authentication. Users should click Logout when finished.


2. FOLDER STRUCTURE ON SHARED HOSTING (public_html)
--------------------------------------------------------------------
Upload BOTH ZIPs into separate subfolders under your domain root:

  public_html/
  ├── shared_config.php          (OPTIONAL: single config for BOTH sites)
  ├── shared_data/               (AUTO-CREATED with .htaccess 403 guards)
  │   ├── backups/               (Stores <mobile>_Your_Expenses_Backup.json)
  │   └── sessions/              (Shared PHP session files for both sites)
  ├── your_expence/              <-- Extract your_expence.zip here (Classic)
  └── your_expence2/             <-- Extract your_expence2.zip here (Modern)


3. MYSQL DATABASE SETUP (SAFE — NEVER DROPS EXISTING TABLES)
--------------------------------------------------------------------
Run this SQL once in phpMyAdmin on your shared hosting database
(the website also runs CREATE TABLE IF NOT EXISTS automatically):

  CREATE TABLE IF NOT EXISTS user_expense_backups (
      id INT AUTO_INCREMENT PRIMARY KEY,
      mobile_number VARCHAR(20) NOT NULL UNIQUE,
      file_name VARCHAR(255) NOT NULL
  ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

IMPORTANT:
- Only mobile_number -> file_name mappings are stored in MySQL.
- Expense JSON files are stored individually on disk as:
  <mobile_number>_Your_Expenses_Backup.json


4. CONFIGURATION (CHOOSE OPTION A OR OPTION B)
--------------------------------------------------------------------
NEVER commit real database passwords into ZIP archives.

OPTION A (Recommended — Configure ONCE for BOTH websites):
Create a file at:  public_html/shared_config.php

  <?php
  define('DB_HOST', 'sqlXXX.yourhost.com');
  define('DB_PORT', 3306);
  define('DB_NAME', 'your_database_name');
  define('DB_USERNAME', 'your_database_username');
  define('DB_PASSWORD', 'your_database_password');
  define('DB_CHARSET', 'utf8mb4');

  // Paste your direct Android APK download URL here:
  define('APP_DOWNLOAD_URL', 'https://example.com/Your_Expenses_V2.0.apk');

  // Optional: override default shared folder paths if desired
  // define('BACKUP_STORAGE_PATH', __DIR__ . '/shared_data/backups');
  // define('SHARED_SESSION_PATH', __DIR__ . '/shared_data/sessions');

Both /your_expence and /your_expence2 automatically detect and load
../shared_config.php if it exists!

OPTION B (Configure inside each website individually):
Edit includes/config.php in BOTH /your_expence and /your_expence2 and
fill in identical values for:
  - DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD, DB_CHARSET
  - APP_DOWNLOAD_URL
  - BACKUP_STORAGE_PATH (must point to the exact same folder!)
  - SHARED_SESSION_NAME ('YE_SHARED_SESSID')
  - SHARED_SESSION_PATH (must point to the exact same folder!)
  - SESSION_COOKIE_PATH ('/')


5. SHARED SESSION & LOGOUT BEHAVIOR
--------------------------------------------------------------------
- Logging in with a 10-digit mobile number on ANY of the 4 URLs
  (/your_expence, /your_expence/admin, /your_expence2, /your_expence2/admin)
  keeps the user logged in across ALL 4 URLs automatically.
- Clicking the top-right Logout button on ANY of the 4 URLs immediately
  destroys the shared session across ALL 4 URLs.


6. BACKUP UPLOAD & DOWNLOAD (100% ANDROID COMPATIBLE)
--------------------------------------------------------------------
- Uploading any valid Your Expenses JSON backup in Admin Panel saves it
  verbatim as <mobile>_Your_Expenses_Backup.json in BACKUP_STORAGE_PATH
  and updates the MySQL mapping.
- Clicking "Download My Current Backup" downloads the exact unmodified
  JSON bytes so the user can restore directly inside the Android App
  without any data loss or schema mismatch.


7. PERMISSIONS & REQUIREMENTS
--------------------------------------------------------------------
- PHP 8.0 or newer with PDO & pdo_mysql extensions enabled.
- Ensure public_html/shared_data/ (or parent folder) and /your_expence/cache/
  are writable by PHP (chmod 755).
- Clear Cache in Admin Panel clears ONLY temporary files inside /cache
  and never deletes user backups or active shared sessions.

Created by Soumajit Maity
====================================================================
