<?php
declare(strict_types=1);

/**
 * Your Expenses — Shared Multi-User Session, MySQL Mapping & User Isolation Layer
 * Used identically by both Modern (/your_expence2) and Classic (/your_expence) sites.
 *
 * SECURITY NOTE:
 * Mobile-number-only login (no password, no OTP) is convenience-based identity
 * selection intended for quick personal dashboard access—not verified authentication.
 */

require_once __DIR__ . '/config.php';

/**
 * Detect whether current request uses HTTPS (including reverse proxies).
 */
function yeIsHttpsRequest(): bool
{
    if (!empty($_SERVER['HTTPS']) && strtolower((string) $_SERVER['HTTPS']) !== 'off') {
        return true;
    }
    if (isset($_SERVER['SERVER_PORT']) && (int) $_SERVER['SERVER_PORT'] === 443) {
        return true;
    }
    if (!empty($_SERVER['HTTP_X_FORWARDED_PROTO']) && strtolower((string) $_SERVER['HTTP_X_FORWARDED_PROTO']) === 'https') {
        return true;
    }
    return false;
}

/**
 * Create a private storage directory and add .htaccess + index.php guards so
 * raw backups or session files are never browsable via HTTP.
 */
function yeEnsureProtectedDirectory(string $dir): bool
{
    if (!is_dir($dir)) {
        if (!@mkdir($dir, 0755, true) && !is_dir($dir)) {
            return false;
        }
    }

    $htaccess = $dir . DIRECTORY_SEPARATOR . '.htaccess';
    if (!is_file($htaccess)) {
        $rules = "Options -Indexes\n<IfModule mod_authz_core.c>\n  Require all denied\n</IfModule>\n<IfModule !mod_authz_core.c>\n  Order allow,deny\n  Deny from all\n</IfModule>\n";
        @file_put_contents($htaccess, $rules);
    }

    $guardIndex = $dir . DIRECTORY_SEPARATOR . 'index.php';
    if (!is_file($guardIndex)) {
        @file_put_contents($guardIndex, "<?php http_response_code(403); exit('Forbidden');\n");
    }

    return is_dir($dir);
}

/**
 * Start the shared PHP session configured identically across /your_expence and /your_expence2.
 */
function yeStartSharedSession(): void
{
    if (session_status() === PHP_SESSION_ACTIVE) {
        return;
    }

    if (defined('SHARED_SESSION_PATH') && SHARED_SESSION_PATH !== '') {
        if (yeEnsureProtectedDirectory(SHARED_SESSION_PATH) && is_writable(SHARED_SESSION_PATH)) {
            @session_save_path(SHARED_SESSION_PATH);
        }
    }

    @ini_set('session.use_only_cookies', '1');
    @ini_set('session.use_strict_mode', '1');
    @ini_set('session.cookie_httponly', '1');
    @ini_set('session.gc_maxlifetime', '2592000'); // 30 days

    session_name(SHARED_SESSION_NAME);

    $cookiePath = defined('SESSION_COOKIE_PATH') && SESSION_COOKIE_PATH !== '' ? SESSION_COOKIE_PATH : '/';
    session_set_cookie_params([
        'lifetime' => 2592000,
        'path' => $cookiePath,
        'domain' => '',
        'secure' => yeIsHttpsRequest(),
        'httponly' => true,
        'samesite' => 'Lax',
    ]);

    @session_start();
}

/**
 * Validate and normalize a 10-digit mobile number (matches Android app validation).
 */
function yeNormalizeMobileNumber(string $input): ?string
{
    $digits = preg_replace('/\D+/', '', trim($input));
    if (!is_string($digits) || !preg_match('/^\d{10}$/', $digits)) {
        return null;
    }
    return $digits;
}

/**
 * Derive the canonical individual backup filename from a validated 10-digit mobile number.
 * Never trusts client-supplied filenames.
 */
function yeBuildBackupFilename(string $mobile): string
{
    return $mobile . '_Your_Expenses_Backup.json';
}

/**
 * Validate that a filename strictly matches the individual backup pattern for a given mobile.
 */
function yeIsValidUserBackupFilename(string $mobile, string $fileName): bool
{
    return $fileName === yeBuildBackupFilename($mobile)
        && (bool) preg_match('/^\d{10}_Your_Expenses_Backup\.json$/', $fileName);
}

/**
 * Return configured shared backup storage directory, ensuring protection guards exist.
 */
function yeGetBackupStorageDir(): string
{
    $dir = defined('BACKUP_STORAGE_PATH') && BACKUP_STORAGE_PATH !== ''
        ? rtrim(BACKUP_STORAGE_PATH, '/\\')
        : (dirname(__DIR__) . DIRECTORY_SEPARATOR . 'data');
    yeEnsureProtectedDirectory($dir);
    return $dir;
}

/**
 * Resolve the absolute file path for a logged-in user's backup inside BACKUP_STORAGE_PATH.
 * Strictly prevents directory traversal or cross-user file access.
 */
function yeResolveUserBackupPath(string $mobile, ?string $mappedFileName = null): string
{
    $validMobile = yeNormalizeMobileNumber($mobile);
    if ($validMobile === null) {
        throw new RuntimeException('Invalid session mobile number.');
    }

    $canonical = yeBuildBackupFilename($validMobile);
    $safeFileName = ($mappedFileName !== null && yeIsValidUserBackupFilename($validMobile, basename($mappedFileName)))
        ? basename($mappedFileName)
        : $canonical;

    $storageDir = yeGetBackupStorageDir();
    $realDir = realpath($storageDir);
    $baseDir = $realDir !== false ? $realDir : $storageDir;

    return $baseDir . DIRECTORY_SEPARATOR . $safeFileName;
}

/**
 * Obtain singleton PDO connection to MySQL and ensure user_expense_backups exists.
 * Never exposes database credentials in error messages.
 */
function yeGetPdo(): PDO
{
    static $pdo = null;
    if ($pdo instanceof PDO) {
        return $pdo;
    }

    if (!class_exists('PDO')) {
        throw new RuntimeException('PHP PDO extension is not enabled on this server.');
    }

    $host = (string) DB_HOST;
    $port = (int) DB_PORT;
    $dbName = (string) DB_NAME;
    $charset = (string) DB_CHARSET;
    $username = (string) DB_USERNAME;
    $password = (string) DB_PASSWORD;

    if ($host === '' || $dbName === '' || $username === '' || $username === 'your_db_username') {
        throw new RuntimeException(
            'Database is not configured yet. Please update DB_HOST, DB_NAME, DB_USERNAME, and DB_PASSWORD in includes/config.php (or shared_config.php).'
        );
    }

    $dsn = "mysql:host={$host};port={$port};dbname={$dbName};charset={$charset}";
    try {
        $pdo = new PDO($dsn, $username, $password, [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false,
        ]);
    } catch (Throwable $ex) {
        error_log('[YourExpenses] MySQL connection failed: ' . $ex->getMessage());
        throw new RuntimeException(
            'Could not connect to the MySQL database. Please verify your database settings in includes/config.php.'
        );
    }

    // Safely ensure mapping table exists without dropping or modifying existing tables
    try {
        $pdo->exec(
            'CREATE TABLE IF NOT EXISTS user_expense_backups (
                id INT AUTO_INCREMENT PRIMARY KEY,
                mobile_number VARCHAR(20) NOT NULL UNIQUE,
                file_name VARCHAR(255) NOT NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4'
        );
    } catch (Throwable $ex) {
        error_log('[YourExpenses] Table ensure failed: ' . $ex->getMessage());
        throw new RuntimeException(
            'Connected to MySQL, but could not verify the user_expense_backups table. Please run the SQL setup from README.txt.'
        );
    }

    return $pdo;
}

/**
 * Look up a user's mapped backup filename in MySQL using a prepared statement.
 */
function yeFetchDbBackupMapping(string $mobile): ?string
{
    $pdo = yeGetPdo();
    $stmt = $pdo->prepare('SELECT file_name FROM user_expense_backups WHERE mobile_number = :mobile LIMIT 1');
    $stmt->execute([':mobile' => $mobile]);
    $row = $stmt->fetch();
    if (!is_array($row) || empty($row['file_name']) || !is_string($row['file_name'])) {
        return null;
    }
    $name = basename(trim($row['file_name']));
    return yeIsValidUserBackupFilename($mobile, $name) ? $name : yeBuildBackupFilename($mobile);
}

/**
 * Upsert mobile_number -> file_name mapping in MySQL using a prepared statement.
 * Never deletes existing mappings or drops tables.
 */
function yeUpsertDbBackupMapping(string $mobile, string $fileName): void
{
    if (!yeIsValidUserBackupFilename($mobile, $fileName)) {
        throw new RuntimeException('Invalid backup filename for user mapping.');
    }
    $pdo = yeGetPdo();
    $stmt = $pdo->prepare(
        'INSERT INTO user_expense_backups (mobile_number, file_name)
         VALUES (:mobile, :file_name)
         ON DUPLICATE KEY UPDATE file_name = VALUES(file_name)'
    );
    $stmt->execute([
        ':mobile' => $mobile,
        ':file_name' => $fileName,
    ]);
}

/**
 * Return the currently logged-in 10-digit mobile number from the shared session, or null.
 */
function yeGetLoggedInMobile(): ?string
{
    yeStartSharedSession();
    if (empty($_SESSION['ye_mobile_number']) || !is_string($_SESSION['ye_mobile_number'])) {
        return null;
    }
    return yeNormalizeMobileNumber($_SESSION['ye_mobile_number']);
}

/**
 * Return the cached backup filename for the logged-in user (no extra DB query needed).
 */
function yeGetSessionBackupFilename(): ?string
{
    $mobile = yeGetLoggedInMobile();
    if ($mobile === null) {
        return null;
    }
    $cached = isset($_SESSION['ye_backup_filename']) && is_string($_SESSION['ye_backup_filename'])
        ? basename($_SESSION['ye_backup_filename'])
        : '';
    if (yeIsValidUserBackupFilename($mobile, $cached)) {
        return $cached;
    }
    $canonical = yeBuildBackupFilename($mobile);
    $_SESSION['ye_backup_filename'] = $canonical;
    return $canonical;
}

/**
 * Perform mobile-number login (convenience-based identity selection), fetch mapping once
 * from MySQL, and persist user identity in the shared PHP session.
 *
 * @return array{ok: bool, mobile?: string, fileName?: string, hasMapping?: bool, hasBackupFile?: bool, error?: string}
 */
function yeLoginWithMobile(string $rawMobile): array
{
    $mobile = yeNormalizeMobileNumber($rawMobile);
    if ($mobile === null) {
        return [
            'ok' => false,
            'error' => 'অনুগ্রহ করে সঠিক 10-digit Mobile Number দিন (Please enter a valid 10-digit mobile number).',
        ];
    }

    try {
        $mapped = yeFetchDbBackupMapping($mobile);
    } catch (Throwable $ex) {
        return [
            'ok' => false,
            'error' => $ex->getMessage(),
        ];
    }

    $canonical = yeBuildBackupFilename($mobile);
    $fileName = $mapped ?? $canonical;

    yeStartSharedSession();
    @session_regenerate_id(true);
    $_SESSION['ye_mobile_number'] = $mobile;
    $_SESSION['ye_backup_filename'] = $fileName;
    $_SESSION['ye_has_db_mapping'] = ($mapped !== null);
    $_SESSION['ye_logged_in_at'] = time();

    $backupPath = yeResolveUserBackupPath($mobile, $fileName);
    $hasFile = is_file($backupPath) && is_readable($backupPath) && ((int) (@filesize($backupPath) ?: 0) > 0);

    return [
        'ok' => true,
        'mobile' => $mobile,
        'fileName' => $fileName,
        'hasMapping' => ($mapped !== null),
        'hasBackupFile' => $hasFile,
    ];
}

/**
 * Log the user out across ALL 4 locations (Modern site, Modern admin, Classic site, Classic admin).
 */
function yeLogoutSharedSession(): void
{
    yeStartSharedSession();
    $_SESSION = [];

    if (ini_get('session.use_cookies')) {
        $cookiePath = defined('SESSION_COOKIE_PATH') && SESSION_COOKIE_PATH !== '' ? SESSION_COOKIE_PATH : '/';
        setcookie(
            SHARED_SESSION_NAME,
            '',
            [
                'expires' => time() - 42000,
                'path' => $cookiePath,
                'domain' => '',
                'secure' => yeIsHttpsRequest(),
                'httponly' => true,
                'samesite' => 'Lax',
            ]
        );
    }

    @session_destroy();
}

/**
 * Return configured Android App download URL (trimmed), or empty string if not configured.
 */
function yeGetAppDownloadUrl(): string
{
    if (!defined('APP_DOWNLOAD_URL')) {
        return '';
    }
    $url = trim((string) APP_DOWNLOAD_URL);
    if ($url === '') {
        return '';
    }
    if (preg_match('#^https?://#i', $url)) {
        return $url;
    }
    return '';
}
