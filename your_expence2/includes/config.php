<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Core Configuration
 * Hosted at: https://sou121ma.thsite.top/your_expence2/
 * PHP 8.0+ compatible, JSON-only storage (no database required).
 */

if (!defined('YE2_ROOT_DIR')) {
    define('YE2_ROOT_DIR', dirname(__DIR__));
}

define('YE2_APP_NAME', 'Your Expenses');
define('YE2_SITE_VERSION', '2.0');
define('YE2_SITE_URL', 'https://sou121ma.thsite.top/your_expence2');
define('YE2_DEFAULT_BASE_PATH', '/your_expence2');

define('YE2_DATA_DIR', YE2_ROOT_DIR . DIRECTORY_SEPARATOR . 'data');
define('YE2_CACHE_DIR', YE2_ROOT_DIR . DIRECTORY_SEPARATOR . 'cache');
define('YE2_BACKUP_FILENAME', 'Your_Expenses_Backup.json');
define('YE2_BACKUP_FILE_PATH', YE2_DATA_DIR . DIRECTORY_SEPARATOR . YE2_BACKUP_FILENAME);
define('YE2_CACHE_VERSION_FILE', YE2_CACHE_DIR . DIRECTORY_SEPARATOR . 'cache_version.json');
define('YE2_PAYLOAD_CACHE_FILE', YE2_CACHE_DIR . DIRECTORY_SEPARATOR . 'expenses_v2_cache.json');

// Maximum JSON backup upload size: 12 MB
define('YE2_MAX_UPLOAD_BYTES', 12 * 1024 * 1024);

date_default_timezone_set('Asia/Kolkata');
