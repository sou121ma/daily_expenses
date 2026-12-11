<?php
declare(strict_types=1);

/**
 * Your Expenses (Classic Website) — Core & Shared Configuration
 * Hosted at: https://sou121ma.thsite.top/your_expence/
 * PHP 8.0+ compatible.
 *
 * TIP: To manage database credentials and APP_DOWNLOAD_URL in ONE file for BOTH
 * websites (/your_expence and /your_expence2), create public_html/shared_config.php
 * and define DB_HOST, DB_NAME, DB_USERNAME, DB_PASSWORD, APP_DOWNLOAD_URL, etc. there.
 * If shared_config.php exists in the parent directory, it is loaded automatically below.
 */

if (!defined('YE_ROOT_DIR')) {
    define('YE_ROOT_DIR', dirname(__DIR__));
}

// Optional single shared configuration file in parent directory (e.g. public_html/shared_config.php)
$yeSharedConfigFile = dirname(YE_ROOT_DIR) . DIRECTORY_SEPARATOR . 'shared_config.php';
if (is_file($yeSharedConfigFile) && is_readable($yeSharedConfigFile)) {
    require_once $yeSharedConfigFile;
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
    define('BACKUP_STORAGE_PATH', dirname(YE_ROOT_DIR) . DIRECTORY_SEPARATOR . 'shared_data' . DIRECTORY_SEPARATOR . 'backups');
}
if (!defined('SHARED_SESSION_NAME')) {
    define('SHARED_SESSION_NAME', 'YE_SHARED_SESSID');
}
if (!defined('SHARED_SESSION_PATH')) {
    define('SHARED_SESSION_PATH', dirname(YE_ROOT_DIR) . DIRECTORY_SEPARATOR . 'shared_data' . DIRECTORY_SEPARATOR . 'sessions');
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
// 4. Classic Website Constants
// ---------------------------------------------------------------------------
define('YE_APP_NAME', 'Your Expenses');
define('YE_WEB_VERSION', '2.0');
define('YE_SITE_URL', YE_CLASSIC_SITE_URL);
define('YE_DEFAULT_BASE_PATH', '/your_expence');

define('YE_DATA_DIR', YE_ROOT_DIR . DIRECTORY_SEPARATOR . 'data');
define('YE_CACHE_DIR', YE_ROOT_DIR . DIRECTORY_SEPARATOR . 'cache');
define('YE_CACHE_VERSION_FILE', YE_CACHE_DIR . DIRECTORY_SEPARATOR . 'cache_version.json');
define('YE_MAX_UPLOAD_BYTES', 12 * 1024 * 1024); // 12 MB

date_default_timezone_set('Asia/Kolkata');
