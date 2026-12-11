<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 (Modern Website) — Core & Shared Configuration
 * Hosted at: https://sou121ma.thsite.top/your_expence2/
 * PHP 8.0+ compatible.
 *
 * TIP: To manage database credentials and APP_DOWNLOAD_URL in ONE file for BOTH
 * websites (/your_expence and /your_expence2), create public_html/shared_config.php
 * and define DB_HOST, DB_NAME, DB_USERNAME, DB_PASSWORD, APP_DOWNLOAD_URL, etc. there.
 * If shared_config.php exists in the parent directory, it is loaded automatically below.
 */

if (!defined('YE2_ROOT_DIR')) {
    define('YE2_ROOT_DIR', dirname(__DIR__));
}

// Optional single shared configuration file in parent directory (e.g. public_html/shared_config.php)
$ye2SharedConfigFile = dirname(YE2_ROOT_DIR) . DIRECTORY_SEPARATOR . 'shared_config.php';
if (is_file($ye2SharedConfigFile) && is_readable($ye2SharedConfigFile)) {
    require_once $ye2SharedConfigFile;
}

// ---------------------------------------------------------------------------
// 1. Shared MySQL Database Configuration (stores mobile_number -> file_name)
//    NEVER commit or ship real database passwords in ZIP deliverables.
// ---------------------------------------------------------------------------
if (!defined('DB_HOST')) {
    define('DB_HOST', 'localhost');
}
if (!defined('DB_PORT')) {
    define('DB_PORT', 3306);
}
if (!defined('DB_NAME')) {
    define('DB_NAME', 'your_expenses_db');
}
if (!defined('DB_USERNAME')) {
    define('DB_USERNAME', 'your_db_username');
}
if (!defined('DB_PASSWORD')) {
    define('DB_PASSWORD', '');
}
if (!defined('DB_CHARSET')) {
    define('DB_CHARSET', 'utf8mb4');
}

// ---------------------------------------------------------------------------
// 2. Android App Download URL (edit once here or in shared_config.php)
//    Leave empty ('') to show a clean fallback notice until APK link is ready.
// ---------------------------------------------------------------------------
if (!defined('APP_DOWNLOAD_URL')) {
    define('APP_DOWNLOAD_URL', '');
}

// ---------------------------------------------------------------------------
// 3. Shared Individual JSON Backup Folder & Shared PHP Session Settings
//    Both /your_expence (Classic) and /your_expence2 (Modern) MUST use identical
//    BACKUP_STORAGE_PATH, SHARED_SESSION_NAME, SHARED_SESSION_PATH, and SESSION_COOKIE_PATH.
// ---------------------------------------------------------------------------
if (!defined('BACKUP_STORAGE_PATH')) {
    define('BACKUP_STORAGE_PATH', dirname(YE2_ROOT_DIR) . DIRECTORY_SEPARATOR . 'shared_data' . DIRECTORY_SEPARATOR . 'backups');
}
if (!defined('SHARED_SESSION_NAME')) {
    define('SHARED_SESSION_NAME', 'YE_SHARED_SESSID');
}
if (!defined('SHARED_SESSION_PATH')) {
    define('SHARED_SESSION_PATH', dirname(YE2_ROOT_DIR) . DIRECTORY_SEPARATOR . 'shared_data' . DIRECTORY_SEPARATOR . 'sessions');
}
if (!defined('SESSION_COOKIE_PATH')) {
    define('SESSION_COOKIE_PATH', '/');
}

// Cross-site links
if (!defined('YE_MODERN_SITE_URL')) {
    define('YE_MODERN_SITE_URL', 'https://sou121ma.thsite.top/your_expence2');
}
if (!defined('YE_CLASSIC_SITE_URL')) {
    define('YE_CLASSIC_SITE_URL', 'https://sou121ma.thsite.top/your_expence');
}

// ---------------------------------------------------------------------------
// 4. Modern Website Constants
// ---------------------------------------------------------------------------
define('YE2_APP_NAME', 'Your Expenses');
define('YE2_SITE_VERSION', '2.0');
define('YE2_SITE_URL', YE_MODERN_SITE_URL);
define('YE2_DEFAULT_BASE_PATH', '/your_expence2');

define('YE2_DATA_DIR', YE2_ROOT_DIR . DIRECTORY_SEPARATOR . 'data');
define('YE2_CACHE_DIR', YE2_ROOT_DIR . DIRECTORY_SEPARATOR . 'cache');
define('YE2_CACHE_VERSION_FILE', YE2_CACHE_DIR . DIRECTORY_SEPARATOR . 'cache_version.json');

// Maximum JSON backup upload size: 12 MB
define('YE2_MAX_UPLOAD_BYTES', 12 * 1024 * 1024);

date_default_timezone_set('Asia/Kolkata');
