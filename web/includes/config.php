<?php
declare(strict_types=1);

/**
 * Your Expenses — Core Configuration
 * PHP 8.0+ compatible, zero database dependencies.
 */

if (!defined('YE_ROOT_DIR')) {
    define('YE_ROOT_DIR', dirname(__DIR__));
}

define('YE_APP_NAME', 'Your Expenses');
define('YE_WEB_VERSION', '1.1');
define('YE_SITE_URL', 'https://sou121ma.thsite.top/your_expence');
define('YE_DEFAULT_BASE_PATH', '/your_expence');
define('YE_DATA_DIR', YE_ROOT_DIR . DIRECTORY_SEPARATOR . 'data');
define('YE_CACHE_DIR', YE_ROOT_DIR . DIRECTORY_SEPARATOR . 'cache');
define('YE_BACKUP_FILENAME', 'Your_Expenses_Backup.json');
define('YE_BACKUP_FILE_PATH', YE_DATA_DIR . DIRECTORY_SEPARATOR . YE_BACKUP_FILENAME);
define('YE_CACHE_VERSION_FILE', YE_CACHE_DIR . DIRECTORY_SEPARATOR . 'cache_version.json');
define('YE_PAYLOAD_CACHE_FILE', YE_CACHE_DIR . DIRECTORY_SEPARATOR . 'expenses_summary_cache.json');
define('YE_MAX_UPLOAD_BYTES', 20 * 1024 * 1024); // 20 MB

// Use India Standard Time by default to align with INR & Android app dates
if (!@date_default_timezone_get()) {
    date_default_timezone_set('Asia/Kolkata');
} else {
    date_default_timezone_set('Asia/Kolkata');
}
