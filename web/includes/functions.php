<?php
declare(strict_types=1);

/**
 * Your Expenses — Reusable Backend Functions
 * Handles JSON validation, safe atomic replacement, dynamic summary calculation,
 * server-side temporary cache management, and safe HTML/JSON output.
 */

require_once __DIR__ . '/config.php';
require_once __DIR__ . '/shared_auth.php';

/**
 * Safely escape HTML output.
 */
function e(?string $value): string
{
    return htmlspecialchars((string) ($value ?? ''), ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

/**
 * Send baseline security response headers.
 */
function sendSecurityHeaders(): void
{
    if (headers_sent()) {
        return;
    }
    header('X-Content-Type-Options: nosniff');
    header('Referrer-Policy: same-origin');
    header('X-Frame-Options: SAMEORIGIN');
}

/**
 * Send strict no-cache headers for dynamic HTML and JSON API responses
 * so visitors always see the latest uploaded backup data.
 */
function sendNoCacheHeaders(): void
{
    if (headers_sent()) {
        return;
    }
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('Pragma: no-cache');
    header('Expires: 0');
}

/**
 * Emit a JSON HTTP response and exit cleanly.
 *
 * @param array<string, mixed> $payload
 */
function sendJsonResponse(array $payload, int $statusCode = 200): void
{
    sendSecurityHeaders();
    sendNoCacheHeaders();
    http_response_code($statusCode);
    header('Content-Type: application/json; charset=UTF-8');
    echo json_encode(
        $payload,
        JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE
    );
    exit;
}

/**
 * Ensure a directory exists and is writable.
 */
function ensureDirectoryExists(string $dir): bool
{
    if (is_dir($dir)) {
        return true;
    }
    return @mkdir($dir, 0755, true) || is_dir($dir);
}

/**
 * Read or initialize the asset cache-busting version token.
 */
function getCacheVersionToken(): string
{
    if (is_file(YE_CACHE_VERSION_FILE) && is_readable(YE_CACHE_VERSION_FILE)) {
        $raw = @file_get_contents(YE_CACHE_VERSION_FILE);
        if ($raw !== false) {
            $decoded = json_decode($raw, true);
            if (is_array($decoded) && !empty($decoded['version']) && is_string($decoded['version'])) {
                return preg_replace('/[^a-zA-Z0-9._-]/', '', $decoded['version']) ?: '1';
            }
        }
    }
    return YE_WEB_VERSION . '.0';
}

/**
 * Bump the asset cache-busting token inside cache/cache_version.json.
 */
function bumpCacheVersionToken(): string
{
    ensureDirectoryExists(YE_CACHE_DIR);
    $token = YE_WEB_VERSION . '.' . time() . '.' . substr(bin2hex(random_bytes(3)), 0, 6);
    $payload = json_encode(
        [
            'version' => $token,
            'updatedAt' => date('c'),
        ],
        JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES
    );
    if ($payload !== false) {
        @file_put_contents(YE_CACHE_VERSION_FILE, $payload, LOCK_EX);
    }
    return $token;
}

/**
 * Build a cache-busted query string for CSS/JS static assets.
 */
function assetVersion(string $relativePath): string
{
    $fullPath = YE_ROOT_DIR . DIRECTORY_SEPARATOR . ltrim(str_replace(['/', '\\'], DIRECTORY_SEPARATOR, $relativePath), DIRECTORY_SEPARATOR);
    $mtime = is_file($fullPath) ? (string) @filemtime($fullPath) : '0';
    return $mtime . '-' . getCacheVersionToken();
}

/**
 * Resolve the web base path dynamically so the app works reliably in
 * /your_expence (e.g. https://sou121ma.thsite.top/your_expence) with or without trailing slash.
 */
function getAppBasePath(): string
{
    $scriptName = str_replace('\\', '/', (string) ($_SERVER['SCRIPT_NAME'] ?? ''));
    if ($scriptName !== '') {
        $base = preg_replace('#/(?:admin|api)/[^/]+$#', '', $scriptName);
        if ($base === $scriptName) {
            $base = preg_replace('#/[^/]+$#', '', $scriptName);
        }
        $base = rtrim((string) $base, '/');
        if ($base !== '') {
            return $base;
        }
        return '';
    }
    return rtrim(YE_DEFAULT_BASE_PATH, '/');
}

/**
 * Build a root-relative URL inside the app subfolder.
 */
function appUrl(string $path = ''): string
{
    $base = getAppBasePath();
    $clean = ltrim($path, '/');
    if ($clean === '') {
        return ($base === '' ? '' : $base) . '/';
    }
    return ($base === '' ? '' : $base) . '/' . $clean;
}

/**
 * Format bytes into human-readable units.
 */
function formatBytes(int $bytes): string
{
    if ($bytes <= 0) {
        return '0 B';
    }
    $units = ['B', 'KB', 'MB', 'GB'];
    $pow = (int) floor(log((float) $bytes, 1024));
    $pow = min($pow, count($units) - 1);
    $val = $bytes / (1024 ** $pow);
    return ($pow === 0 ? (string) $bytes : number_format($val, 2)) . ' ' . $units[$pow];
}

/**
 * Month number (1..12) to full English name.
 */
function monthNameFromNumber(int $month): string
{
    $names = [
        1 => 'January',
        2 => 'February',
        3 => 'March',
        4 => 'April',
        5 => 'May',
        6 => 'June',
        7 => 'July',
        8 => 'August',
        9 => 'September',
        10 => 'October',
        11 => 'November',
        12 => 'December',
    ];
    return $names[$month] ?? 'Unknown';
}

/**
 * Validate a numeric expense amount (non-negative, finite, <= 10,000,000).
 *
 * @param mixed $value
 * @return array{ok: bool, value: float, error?: string}
 */
function parseValidAmount(mixed $value, string $fieldLabel): array
{
    if ($value === null || $value === '') {
        return ['ok' => true, 'value' => 0.0];
    }
    if (is_bool($value) || (!is_int($value) && !is_float($value) && !is_numeric($value))) {
        return ['ok' => false, 'value' => 0.0, 'error' => "Invalid numeric amount for '{$fieldLabel}'."];
    }
    $num = (float) $value;
    if (!is_finite($num) || $num < 0.0 || $num > 10000000.0) {
        return ['ok' => false, 'value' => 0.0, 'error' => "Amount out of valid range for '{$fieldLabel}'."];
    }
    return ['ok' => true, 'value' => round($num, 2)];
}

/**
 * Validate raw JSON text against the Your Expenses backup structure.
 * Supports both App v1.1 (backupVersion 2) and legacy v1.0 (backupVersion 1).
 *
 * @return array{valid: bool, data?: array<string, mixed>, error?: string}
 */
function validateBackupJsonString(string $rawJson): array
{
    if (trim($rawJson) === '') {
        return ['valid' => false, 'error' => 'The JSON file is empty.'];
    }
    if (strlen($rawJson) > YE_MAX_UPLOAD_BYTES) {
        return ['valid' => false, 'error' => 'File exceeds the maximum allowed size of 12 MB.'];
    }

    // Strip UTF-8 BOM if present
    if (str_starts_with($rawJson, "\xEF\xBB\xBF")) {
        $rawJson = substr($rawJson, 3);
    }

    try {
        $decoded = json_decode($rawJson, true, 64, JSON_THROW_ON_ERROR);
    } catch (JsonException $ex) {
        return ['valid' => false, 'error' => 'Invalid JSON syntax: ' . $ex->getMessage()];
    }

    $isList = $decoded !== [] && array_keys($decoded) === range(0, count($decoded) - 1);
    if (!is_array($decoded) || $isList) {
        return ['valid' => false, 'error' => 'Invalid backup format: root JSON value must be an object.'];
    }

    $appName = isset($decoded['appName']) && is_string($decoded['appName']) ? trim($decoded['appName']) : '';
    if ($appName !== YE_APP_NAME) {
        return [
            'valid' => false,
            'error' => 'Wrong JSON structure: appName must be "Your Expenses".',
        ];
    }

    if (!isset($decoded['backupVersion']) || !is_numeric($decoded['backupVersion']) || (int) $decoded['backupVersion'] < 1) {
        return [
            'valid' => false,
            'error' => 'Wrong JSON structure: backupVersion is missing or invalid.',
        ];
    }

    if (isset($decoded['profile']) && $decoded['profile'] !== null && !is_array($decoded['profile'])) {
        return [
            'valid' => false,
            'error' => 'Wrong JSON structure: profile must be an object or null.',
        ];
    }

    if (!isset($decoded['months']) || !is_array($decoded['months'])) {
        return [
            'valid' => false,
            'error' => 'Wrong JSON structure: missing "months" array.',
        ];
    }

    foreach ($decoded['months'] as $mIdx => $month) {
        if (!is_array($month)) {
            return ['valid' => false, 'error' => "Invalid month record at index {$mIdx}."];
        }
        $year = isset($month['year']) && is_numeric($month['year']) ? (int) $month['year'] : -1;
        $monthNum = isset($month['month']) && is_numeric($month['month']) ? (int) $month['month'] : -1;
        if ($year < 2000 || $year > 2100 || $monthNum < 1 || $monthNum > 12) {
            return ['valid' => false, 'error' => "Invalid month/year values in month index {$mIdx}."];
        }

        if (isset($month['entries']) && $month['entries'] !== null && !is_array($month['entries'])) {
            return ['valid' => false, 'error' => "Invalid entries list in {$year}-{$monthNum}."];
        }

        $entries = is_array($month['entries'] ?? null) ? $month['entries'] : [];
        foreach ($entries as $eIdx => $entry) {
            if (!is_array($entry)) {
                return ['valid' => false, 'error' => "Invalid entry object at index {$eIdx} in {$year}-{$monthNum}."];
            }
            $day = isset($entry['dayOfMonth']) && is_numeric($entry['dayOfMonth']) ? (int) $entry['dayOfMonth'] : -1;
            if ($day < 1 || $day > 31) {
                return ['valid' => false, 'error' => "Invalid dayOfMonth ({$day}) in {$year}-{$monthNum}."];
            }

            foreach (['autoAmount', 'trainAmount', 'metroAmount', 'tiffinAmount', 'busAmount', 'lunchAmount', 'launchAmount', 'extraAmount', 'totalAmount'] as $amountField) {
                if (array_key_exists($amountField, $entry)) {
                    $parsed = parseValidAmount($entry[$amountField], $amountField);
                    if (!$parsed['ok']) {
                        return ['valid' => false, 'error' => $parsed['error'] ?? "Invalid {$amountField}."];
                    }
                }
            }

            if (isset($entry['customCosts']) && $entry['customCosts'] !== null) {
                if (!is_array($entry['customCosts'])) {
                    return ['valid' => false, 'error' => "customCosts must be an array on day {$day} of {$year}-{$monthNum}."];
                }
                foreach ($entry['customCosts'] as $cIdx => $cost) {
                    if (!is_array($cost)) {
                        return ['valid' => false, 'error' => "Invalid customCost item #{$cIdx} on day {$day}."];
                    }
                    $cName = isset($cost['name']) && is_string($cost['name']) ? trim($cost['name']) : '';
                    if ($cName === '') {
                        return ['valid' => false, 'error' => "Custom cost name is empty on day {$day} of {$year}-{$monthNum}."];
                    }
                    $parsedCost = parseValidAmount($cost['amount'] ?? null, "customCosts[{$cIdx}].amount");
                    if (!$parsedCost['ok']) {
                        return ['valid' => false, 'error' => $parsedCost['error'] ?? 'Invalid custom cost amount.'];
                    }
                }
            }
        }
    }

    return ['valid' => true, 'data' => $decoded];
}

/**
 * Return per-user temporary payload cache file inside /cache (never shared across users).
 */
function getUserPayloadCachePath(string $mobile): string
{
    $valid = yeNormalizeMobileNumber($mobile);
    if ($valid === null) {
        throw new RuntimeException('Invalid mobile for cache path.');
    }
    return YE_CACHE_DIR . DIRECTORY_SEPARATOR . 'payload_' . $valid . '.json';
}

/**
 * Safely write validated raw JSON bytes to a temp file, atomically replace the
 * logged-in user's individual backup file (<mobile>_Your_Expenses_Backup.json)
 * in the shared BACKUP_STORAGE_PATH, and upsert the MySQL mapping.
 * Preserves uploaded JSON bytes verbatim without modification.
 *
 * @return array{ok: bool, fileName?: string, error?: string, bytesWritten?: int}
 */
function atomicReplaceUserBackup(string $mobile, string $rawJson): array
{
    $validMobile = yeNormalizeMobileNumber($mobile);
    if ($validMobile === null) {
        return ['ok' => false, 'error' => 'Invalid logged-in mobile number. Please log in again.'];
    }

    $storageDir = yeGetBackupStorageDir();
    if (!is_dir($storageDir) || !is_writable($storageDir)) {
        return ['ok' => false, 'error' => 'Shared backup storage directory is not writable. Please check folder permissions (755) on BACKUP_STORAGE_PATH.'];
    }

    $fileName = yeBuildBackupFilename($validMobile);
    $targetPath = yeResolveUserBackupPath($validMobile, $fileName);
    $tempPath = $targetPath . '.tmp.' . bin2hex(random_bytes(6));
    $expectedLen = strlen($rawJson);
    $written = @file_put_contents($tempPath, $rawJson, LOCK_EX);

    if ($written === false || $written !== $expectedLen) {
        if (is_file($tempPath)) {
            @unlink($tempPath);
        }
        return ['ok' => false, 'error' => 'Failed to write temporary backup file. Existing backup was preserved.'];
    }

    // Re-read temporary file to confirm exact byte integrity before replacing
    $verifyContent = @file_get_contents($tempPath);
    if ($verifyContent === false || strlen($verifyContent) !== $expectedLen) {
        @unlink($tempPath);
        return ['ok' => false, 'error' => 'Temporary file verification failed. Existing backup was preserved.'];
    }

    if (!@rename($tempPath, $targetPath)) {
        $copied = @copy($tempPath, $targetPath);
        @unlink($tempPath);
        if (!$copied) {
            return ['ok' => false, 'error' => 'Permission denied while saving your backup file. Existing backup was preserved.'];
        }
    }

    @chmod($targetPath, 0644);

    // Upsert MySQL mobile_number -> file_name mapping
    try {
        yeUpsertDbBackupMapping($validMobile, $fileName);
    } catch (Throwable $ex) {
        return [
            'ok' => false,
            'error' => 'Backup file saved, but database mapping update failed: ' . $ex->getMessage(),
        ];
    }

    yeStartSharedSession();
    $_SESSION['ye_backup_filename'] = $fileName;
    $_SESSION['ye_has_db_mapping'] = true;

    // Clear ONLY this user's derived payload cache & bump asset version token
    $userCache = getUserPayloadCachePath($validMobile);
    if (is_file($userCache)) {
        @unlink($userCache);
    }
    bumpCacheVersionToken();

    return ['ok' => true, 'fileName' => $fileName, 'bytesWritten' => $written];
}

/**
 * Read and validate ONLY the logged-in user's individual JSON backup file safely.
 *
 * @return array{
 *   status: 'ok'|'unauthenticated'|'missing'|'empty'|'invalid'|'unreadable',
 *   error?: string,
 *   data?: array<string, mixed>,
 *   fileMeta: array<string, mixed>
 * }
 */
function loadUserBackupSafe(?string $mobile = null): array
{
    $activeMobile = $mobile !== null ? yeNormalizeMobileNumber($mobile) : yeGetLoggedInMobile();
    if ($activeMobile === null) {
        return [
            'status' => 'unauthenticated',
            'error' => 'Please log in with your 10-digit mobile number to view your expenses.',
            'fileMeta' => [
                'fileName' => '',
                'exists' => false,
                'sizeBytes' => 0,
                'sizeFormatted' => '0 B',
                'lastModifiedTimestamp' => 0,
                'lastModifiedIso' => null,
                'lastModifiedDisplay' => 'Not logged in',
            ],
        ];
    }

    $mappedFileName = yeGetSessionBackupFilename() ?? yeBuildBackupFilename($activeMobile);
    $filePath = yeResolveUserBackupPath($activeMobile, $mappedFileName);
    $fileName = basename($filePath);

    $exists = is_file($filePath);
    $sizeBytes = $exists ? (int) (@filesize($filePath) ?: 0) : 0;
    $mtime = $exists ? (int) (@filemtime($filePath) ?: 0) : 0;

    $fileMeta = [
        'fileName' => $fileName,
        'exists' => $exists,
        'sizeBytes' => $sizeBytes,
        'sizeFormatted' => $exists ? formatBytes($sizeBytes) : '0 B',
        'lastModifiedTimestamp' => $mtime,
        'lastModifiedIso' => $mtime > 0 ? date('c', $mtime) : null,
        'lastModifiedDisplay' => $mtime > 0 ? date('d M Y, h:i A', $mtime) : 'Never uploaded',
    ];

    if (!$exists) {
        return [
            'status' => 'missing',
            'error' => 'আপনার কোনো Backup File পাওয়া যায়নি! Admin Panel থেকে আপনার JSON Backup ফাইলটি Upload করুন।',
            'fileMeta' => $fileMeta,
        ];
    }

    if (!is_readable($filePath)) {
        return [
            'status' => 'unreadable',
            'error' => 'The backup file exists on the server but cannot be read. Please check file permissions.',
            'fileMeta' => $fileMeta,
        ];
    }

    $raw = @file_get_contents($filePath);
    if ($raw === false) {
        return [
            'status' => 'unreadable',
            'error' => 'Unable to read your backup file from server storage.',
            'fileMeta' => $fileMeta,
        ];
    }

    if (trim($raw) === '') {
        return [
            'status' => 'empty',
            'error' => 'Your backup file is currently empty. Please upload a valid backup from the Admin Panel.',
            'fileMeta' => $fileMeta,
        ];
    }

    $validation = validateBackupJsonString($raw);
    if (!$validation['valid']) {
        return [
            'status' => 'invalid',
            'error' => $validation['error'] ?? 'Your backup file contains invalid data.',
            'fileMeta' => $fileMeta,
        ];
    }

    return [
        'status' => 'ok',
        'data' => $validation['data'],
        'fileMeta' => $fileMeta,
    ];
}

/**
 * Build the normalized read-only dashboard payload from the logged-in user's validated JSON backup.
 * Strictly isolated per mobile number.
 *
 * @return array<string, mixed>
 */
function buildExpensesApiPayload(?string $mobile = null): array
{
    $activeMobile = $mobile !== null ? yeNormalizeMobileNumber($mobile) : yeGetLoggedInMobile();
    $loaded = loadUserBackupSafe($activeMobile);
    $fileMeta = $loaded['fileMeta'];

    if ($loaded['status'] !== 'ok' || !isset($loaded['data']) || $activeMobile === null) {
        return [
            'ok' => false,
            'status' => $loaded['status'],
            'error' => $loaded['error'] ?? 'Unable to load expense backup.',
            'mobile' => $activeMobile,
            'fileMeta' => $fileMeta,
            'meta' => [
                'appName' => YE_APP_NAME,
                'appVersion' => YE_WEB_VERSION,
                'backupVersion' => null,
                'exportedAt' => null,
                'generatedAt' => date('c'),
            ],
            'profile' => null,
            'summary' => [
                'totalExpenses' => 0.0,
                'totalMonths' => 0,
                'totalEntries' => 0,
                'totalCustomCostsCount' => 0,
                'totalCustomCostsAmount' => 0.0,
                'averagePerEntry' => 0.0,
                'currentMonth' => buildCalendarMonthSummary((int) date('Y'), (int) date('n'), null),
                'previousMonth' => buildPreviousCalendarMonthSummary((int) date('Y'), (int) date('n'), null),
            ],
            'months' => [],
            'charts' => [
                'categories' => [],
                'monthlyComparison' => [],
                'customCostsBreakdown' => [],
            ],
        ];
    }

    // Serve from per-user server-side temporary cache if backup mtime & size haven't changed
    $backupMtime = (int) ($fileMeta['lastModifiedTimestamp'] ?? 0);
    $backupSize = (int) ($fileMeta['sizeBytes'] ?? 0);
    $todayKey = date('Y-m');
    $userCachePath = getUserPayloadCachePath($activeMobile);
    if (is_file($userCachePath) && is_readable($userCachePath)) {
        $cachedRaw = @file_get_contents($userCachePath);
        if ($cachedRaw !== false) {
            $cached = json_decode($cachedRaw, true);
            if (
                is_array($cached) &&
                ($cached['_cacheKey'] ?? '') === "{$activeMobile}:{$backupMtime}:{$backupSize}:{$todayKey}" &&
                isset($cached['payload']) &&
                is_array($cached['payload'])
            ) {
                return $cached['payload'];
            }
        }
    }

    $raw = $loaded['data'];

    $profileRaw = is_array($raw['profile'] ?? null) ? $raw['profile'] : null;
    $profile = $profileRaw !== null ? [
        'fullName' => trim((string) ($profileRaw['fullName'] ?? 'User')) ?: 'User',
        'mobileNumber' => trim((string) ($profileRaw['mobileNumber'] ?? '')),
        'createdAt' => isset($profileRaw['createdAt']) && is_numeric($profileRaw['createdAt']) ? (int) $profileRaw['createdAt'] : null,
        'updatedAt' => isset($profileRaw['updatedAt']) && is_numeric($profileRaw['updatedAt']) ? (int) $profileRaw['updatedAt'] : null,
    ] : null;

    $totalExpenses = 0.0;
    $totalEntries = 0;
    $totalCustomCostsCount = 0;
    $categoryTotals = [
        'Auto' => 0.0,
        'Train' => 0.0,
        'Metro' => 0.0,
        'Tiffin' => 0.0,
        'Bus' => 0.0,
        'Lunch' => 0.0,
        'Custom Costs' => 0.0,
    ];
    $customCostGroups = [];

    $normalizedMonths = [];
    $monthsById = [];

    foreach ($raw['months'] as $mObj) {
        $year = (int) $mObj['year'];
        $monthNum = (int) $mObj['month'];
        $monthId = !empty($mObj['id']) && is_string($mObj['id'])
            ? trim($mObj['id'])
            : sprintf('%04d-%02d', $year, $monthNum);
        $monthName = !empty($mObj['monthName']) && is_string($mObj['monthName'])
            ? trim($mObj['monthName'])
            : monthNameFromNumber($monthNum);
        $daysInMonth = isset($mObj['daysInMonth']) && is_numeric($mObj['daysInMonth'])
            ? (int) $mObj['daysInMonth']
            : (int) date('t', mktime(0, 0, 0, $monthNum, 1, $year));
        $fileName = !empty($mObj['fileName']) && is_string($mObj['fileName'])
            ? trim($mObj['fileName'])
            : "{$monthName}_{$year}_Expenses.csv";

        $entriesRaw = is_array($mObj['entries'] ?? null) ? $mObj['entries'] : [];
        $normalizedEntries = [];
        $computedMonthSum = 0.0;
        $monthCatTotals = [
            'auto' => 0.0,
            'train' => 0.0,
            'metro' => 0.0,
            'tiffin' => 0.0,
            'bus' => 0.0,
            'lunch' => 0.0,
            'custom' => 0.0,
        ];

        foreach ($entriesRaw as $eObj) {
            $day = (int) $eObj['dayOfMonth'];
            $auto = round((float) ($eObj['autoAmount'] ?? 0), 2);
            $train = round((float) ($eObj['trainAmount'] ?? 0), 2);
            $metro = round((float) ($eObj['metroAmount'] ?? 0), 2);
            $tiffin = round((float) ($eObj['tiffinAmount'] ?? 0), 2);
            $bus = round((float) ($eObj['busAmount'] ?? 0), 2);
            // Support v1.1 lunchAmount, gracefully fall back to legacy launchAmount if present
            $lunch = array_key_exists('lunchAmount', $eObj) && $eObj['lunchAmount'] !== null
                ? round((float) $eObj['lunchAmount'], 2)
                : round((float) ($eObj['launchAmount'] ?? 0), 2);
            $note = isset($eObj['note']) && is_string($eObj['note']) ? trim($eObj['note']) : '';

            $customCostsList = [];
            $customSum = 0.0;
            $rawCustomCosts = is_array($eObj['customCosts'] ?? null) ? $eObj['customCosts'] : [];
            foreach ($rawCustomCosts as $cIdx => $cObj) {
                $cName = trim((string) ($cObj['name'] ?? 'Other'));
                $cAmount = round((float) ($cObj['amount'] ?? 0), 2);
                $customCostsList[] = [
                    'id' => (string) ($cObj['id'] ?? "{$monthId}_{$day}_c{$cIdx}"),
                    'name' => $cName,
                    'amount' => $cAmount,
                    'createdAt' => isset($cObj['createdAt']) && is_numeric($cObj['createdAt']) ? (int) $cObj['createdAt'] : null,
                ];
                $customSum += $cAmount;
                $totalCustomCostsCount++;

                $groupKey = strtolower($cName);
                if (!isset($customCostGroups[$groupKey])) {
                    $customCostGroups[$groupKey] = ['name' => $cName, 'amount' => 0.0, 'count' => 0];
                }
                $customCostGroups[$groupKey]['amount'] = round($customCostGroups[$groupKey]['amount'] + $cAmount, 2);
                $customCostGroups[$groupKey]['count']++;
            }

            // If a legacy v1.0 backup still has non-zero extraAmount, display it under Custom Costs
            // (never as a separate Extra field) while preserving original uploaded JSON verbatim on disk.
            if (array_key_exists('extraAmount', $eObj) && is_numeric($eObj['extraAmount'])) {
                $legacyExtra = round((float) $eObj['extraAmount'], 2);
                if ($legacyExtra > 0.0) {
                    $alreadyHasMigrated = false;
                    foreach ($customCostsList as $existingCost) {
                        if (str_starts_with($existingCost['id'], 'migrated_extra_')) {
                            $alreadyHasMigrated = true;
                            break;
                        }
                    }
                    if (!$alreadyHasMigrated) {
                        $customCostsList[] = [
                            'id' => "legacy_extra_{$monthId}_{$day}",
                            'name' => 'Extra',
                            'amount' => $legacyExtra,
                            'createdAt' => isset($eObj['updatedAt']) && is_numeric($eObj['updatedAt']) ? (int) $eObj['updatedAt'] : null,
                        ];
                        $customSum += $legacyExtra;
                        $totalCustomCostsCount++;

                        if (!isset($customCostGroups['extra'])) {
                            $customCostGroups['extra'] = ['name' => 'Extra', 'amount' => 0.0, 'count' => 0];
                        }
                        $customCostGroups['extra']['amount'] = round($customCostGroups['extra']['amount'] + $legacyExtra, 2);
                        $customCostGroups['extra']['count']++;
                    }
                }
            }

            $customSum = round($customSum, 2);
            $calculatedTotal = round($auto + $train + $metro + $tiffin + $bus + $lunch + $customSum, 2);
            // Respect user's original totalAmount when present; fall back to calculated total if missing
            $entryTotal = array_key_exists('totalAmount', $eObj) && is_numeric($eObj['totalAmount'])
                ? round((float) $eObj['totalAmount'], 2)
                : $calculatedTotal;

            $dateFormatted = sprintf('%02d %s %04d', $day, substr($monthName, 0, 3), $year);
            $dayOfWeek = @date('D', mktime(0, 0, 0, $monthNum, $day, $year)) ?: '';

            $normalizedEntries[] = [
                'id' => (string) ($eObj['id'] ?? sprintf('%s_%02d', $monthId, $day)),
                'dayOfMonth' => $day,
                'dateFormatted' => $dateFormatted,
                'dayOfWeek' => $dayOfWeek,
                'autoAmount' => $auto,
                'trainAmount' => $train,
                'metroAmount' => $metro,
                'tiffinAmount' => $tiffin,
                'busAmount' => $bus,
                'lunchAmount' => $lunch,
                'customCosts' => $customCostsList,
                'customCostsTotal' => $customSum,
                'note' => $note,
                'totalAmount' => $entryTotal,
                'createdAt' => isset($eObj['createdAt']) && is_numeric($eObj['createdAt']) ? (int) $eObj['createdAt'] : null,
                'updatedAt' => isset($eObj['updatedAt']) && is_numeric($eObj['updatedAt']) ? (int) $eObj['updatedAt'] : null,
            ];

            $computedMonthSum = round($computedMonthSum + $entryTotal, 2);
            $monthCatTotals['auto'] = round($monthCatTotals['auto'] + $auto, 2);
            $monthCatTotals['train'] = round($monthCatTotals['train'] + $train, 2);
            $monthCatTotals['metro'] = round($monthCatTotals['metro'] + $metro, 2);
            $monthCatTotals['tiffin'] = round($monthCatTotals['tiffin'] + $tiffin, 2);
            $monthCatTotals['bus'] = round($monthCatTotals['bus'] + $bus, 2);
            $monthCatTotals['lunch'] = round($monthCatTotals['lunch'] + $lunch, 2);
            $monthCatTotals['custom'] = round($monthCatTotals['custom'] + $customSum, 2);

            $categoryTotals['Auto'] = round($categoryTotals['Auto'] + $auto, 2);
            $categoryTotals['Train'] = round($categoryTotals['Train'] + $train, 2);
            $categoryTotals['Metro'] = round($categoryTotals['Metro'] + $metro, 2);
            $categoryTotals['Tiffin'] = round($categoryTotals['Tiffin'] + $tiffin, 2);
            $categoryTotals['Bus'] = round($categoryTotals['Bus'] + $bus, 2);
            $categoryTotals['Lunch'] = round($categoryTotals['Lunch'] + $lunch, 2);
            $categoryTotals['Custom Costs'] = round($categoryTotals['Custom Costs'] + $customSum, 2);
        }

        usort($normalizedEntries, static fn(array $a, array $b): int => $a['dayOfMonth'] <=> $b['dayOfMonth']);

        $monthGrandTotal = array_key_exists('monthGrandTotal', $mObj) && is_numeric($mObj['monthGrandTotal'])
            ? round((float) $mObj['monthGrandTotal'], 2)
            : $computedMonthSum;

        $entryCount = count($normalizedEntries);
        $totalExpenses = round($totalExpenses + $monthGrandTotal, 2);
        $totalEntries += $entryCount;

        $monthData = [
            'id' => $monthId,
            'year' => $year,
            'month' => $monthNum,
            'monthName' => $monthName,
            'label' => "{$monthName} {$year}",
            'shortLabel' => substr($monthName, 0, 3) . " {$year}",
            'daysInMonth' => $daysInMonth,
            'fileName' => $fileName,
            'monthGrandTotal' => $monthGrandTotal,
            'entryCount' => $entryCount,
            'averagePerEntry' => $entryCount > 0 ? round($monthGrandTotal / $entryCount, 2) : 0.0,
            'categoryTotals' => $monthCatTotals,
            'createdAt' => isset($mObj['createdAt']) && is_numeric($mObj['createdAt']) ? (int) $mObj['createdAt'] : null,
            'updatedAt' => isset($mObj['updatedAt']) && is_numeric($mObj['updatedAt']) ? (int) $mObj['updatedAt'] : null,
            'entries' => $normalizedEntries,
        ];

        $normalizedMonths[] = $monthData;
        $monthsById[$monthId] = $monthData;
    }

    // Sort newest month first for dashboard & cards
    usort($normalizedMonths, static function (array $a, array $b): int {
        if ($a['year'] !== $b['year']) {
            return $b['year'] <=> $a['year'];
        }
        return $b['month'] <=> $a['month'];
    });

    // Current & Previous calendar months (dynamically determined from server calendar)
    $nowYear = (int) date('Y');
    $nowMonth = (int) date('n');
    $currentMonthId = sprintf('%04d-%02d', $nowYear, $nowMonth);

    $prevYear = $nowMonth === 1 ? $nowYear - 1 : $nowYear;
    $prevMonth = $nowMonth === 1 ? 12 : $nowMonth - 1;
    $prevMonthId = sprintf('%04d-%02d', $prevYear, $prevMonth);

    $currentMonthSummary = buildCalendarMonthSummary($nowYear, $nowMonth, $monthsById[$currentMonthId] ?? null);
    $previousMonthSummary = buildCalendarMonthSummary($prevYear, $prevMonth, $monthsById[$prevMonthId] ?? null);

    // Chronological order for monthly comparison chart
    $chronologicalMonths = array_reverse($normalizedMonths);
    $monthlyComparison = [];
    foreach ($chronologicalMonths as $m) {
        $predefinedSum = round(
            $m['categoryTotals']['auto'] +
            $m['categoryTotals']['train'] +
            $m['categoryTotals']['metro'] +
            $m['categoryTotals']['tiffin'] +
            $m['categoryTotals']['bus'] +
            $m['categoryTotals']['lunch'],
            2
        );
        $monthlyComparison[] = [
            'id' => $m['id'],
            'label' => $m['shortLabel'],
            'fullLabel' => $m['label'],
            'total' => $m['monthGrandTotal'],
            'predefinedTotal' => $predefinedSum,
            'customTotal' => $m['categoryTotals']['custom'],
            'entryCount' => $m['entryCount'],
        ];
    }

    // Sort custom cost groups by total amount descending
    $customBreakdown = array_values($customCostGroups);
    usort($customBreakdown, static fn(array $a, array $b): int => $b['amount'] <=> $a['amount']);

    $exportedAtMs = isset($raw['exportedAt']) && is_numeric($raw['exportedAt']) ? (int) $raw['exportedAt'] : null;
    $exportedAtDisplay = $exportedAtMs !== null
        ? date('d M Y, h:i A', (int) floor($exportedAtMs / 1000))
        : ($fileMeta['lastModifiedDisplay'] ?? 'Unknown');

    $payload = [
        'ok' => true,
        'status' => 'ok',
        'fileMeta' => $fileMeta,
        'meta' => [
            'appName' => (string) ($raw['appName'] ?? YE_APP_NAME),
            'appVersion' => (string) ($raw['appVersion'] ?? YE_WEB_VERSION),
            'backupVersion' => (int) ($raw['backupVersion'] ?? 2),
            'exportedAt' => $exportedAtMs,
            'exportedAtDisplay' => $exportedAtDisplay,
            'generatedAt' => date('c'),
        ],
        'profile' => $profile,
        'summary' => [
            'totalExpenses' => $totalExpenses,
            'totalMonths' => count($normalizedMonths),
            'totalEntries' => $totalEntries,
            'totalCustomCostsCount' => $totalCustomCostsCount,
            'totalCustomCostsAmount' => $categoryTotals['Custom Costs'],
            'averagePerEntry' => $totalEntries > 0 ? round($totalExpenses / $totalEntries, 2) : 0.0,
            'currentMonth' => $currentMonthSummary,
            'previousMonth' => $previousMonthSummary,
        ],
        'months' => $normalizedMonths,
        'charts' => [
            'categories' => [
                ['label' => 'Auto', 'amount' => $categoryTotals['Auto']],
                ['label' => 'Train', 'amount' => $categoryTotals['Train']],
                ['label' => 'Metro', 'amount' => $categoryTotals['Metro']],
                ['label' => 'Tiffin', 'amount' => $categoryTotals['Tiffin']],
                ['label' => 'Bus', 'amount' => $categoryTotals['Bus']],
                ['label' => 'Lunch', 'amount' => $categoryTotals['Lunch']],
                ['label' => 'Custom Costs', 'amount' => $categoryTotals['Custom Costs']],
            ],
            'monthlyComparison' => $monthlyComparison,
            'customCostsBreakdown' => $customBreakdown,
        ],
    ];

    // Write per-user derived temporary cache file inside /cache
    if (ensureDirectoryExists(YE_CACHE_DIR) && is_writable(YE_CACHE_DIR)) {
        $cacheEnvelope = json_encode(
            [
                '_cacheKey' => "{$activeMobile}:{$backupMtime}:{$backupSize}:{$todayKey}",
                'cachedAt' => date('c'),
                'payload' => $payload,
            ],
            JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES
        );
        if ($cacheEnvelope !== false) {
            @file_put_contents($userCachePath, $cacheEnvelope, LOCK_EX);
        }
    }

    return $payload;
}

/**
 * Helper to build current/previous month KPI object.
 *
 * @param array<string, mixed>|null $monthData
 * @return array<string, mixed>
 */
function buildCalendarMonthSummary(int $year, int $month, ?array $monthData): array
{
    $monthName = monthNameFromNumber($month);
    return [
        'id' => sprintf('%04d-%02d', $year, $month),
        'year' => $year,
        'month' => $month,
        'monthName' => $monthName,
        'label' => "{$monthName} {$year}",
        'hasData' => $monthData !== null,
        'total' => $monthData !== null ? (float) $monthData['monthGrandTotal'] : 0.0,
        'entryCount' => $monthData !== null ? (int) $monthData['entryCount'] : 0,
    ];
}

/**
 * Helper for previous calendar month.
 *
 * @param array<string, mixed>|null $monthData
 * @return array<string, mixed>
 */
function buildPreviousCalendarMonthSummary(int $year, int $month, ?array $monthData): array
{
    $prevYear = $month === 1 ? $year - 1 : $year;
    $prevMonth = $month === 1 ? 12 : $month - 1;
    return buildCalendarMonthSummary($prevYear, $prevMonth, $monthData);
}

/**
 * Measure temporary server-side cache directory size (excluding dotfiles and index guards).
 *
 * @return array{sizeBytes: int, sizeFormatted: string, fileCount: int, assetVersion: string}
 */
function getCacheStats(): array
{
    $totalBytes = 0;
    $fileCount = 0;
    $protected = ['.htaccess', '.gitkeep', 'index.html', 'index.php'];

    $realCacheDir = realpath(YE_CACHE_DIR);
    if ($realCacheDir !== false && is_dir($realCacheDir)) {
        $items = @scandir($realCacheDir);
        if (is_array($items)) {
            foreach ($items as $item) {
                if ($item === '.' || $item === '..' || in_array($item, $protected, true)) {
                    continue;
                }
                $fullPath = $realCacheDir . DIRECTORY_SEPARATOR . $item;
                $realItem = realpath($fullPath);
                if (
                    $realItem === false ||
                    !str_starts_with($realItem, $realCacheDir . DIRECTORY_SEPARATOR) ||
                    is_link($fullPath)
                ) {
                    continue;
                }
                if (is_file($realItem)) {
                    $totalBytes += (int) (@filesize($realItem) ?: 0);
                    $fileCount++;
                }
            }
        }
    }

    return [
        'sizeBytes' => $totalBytes,
        'sizeFormatted' => formatBytes($totalBytes),
        'fileCount' => $fileCount,
        'assetVersion' => getCacheVersionToken(),
    ];
}

/**
 * Safely clear ONLY temporary files inside /cache.
 * Never touches /data/Your_Expenses_Backup.json, source files, or .htaccess guards.
 *
 * @return array{ok: bool, clearedFiles: int, clearedBytes: int, clearedFormatted: string, failedFiles: int, newAssetVersion: string, remaining: array<string, mixed>, error?: string}
 */
function clearTemporaryCache(): array
{
    if (!ensureDirectoryExists(YE_CACHE_DIR)) {
        return [
            'ok' => false,
            'clearedFiles' => 0,
            'clearedBytes' => 0,
            'clearedFormatted' => '0 B',
            'failedFiles' => 0,
            'newAssetVersion' => getCacheVersionToken(),
            'remaining' => getCacheStats(),
            'error' => 'Cache directory is missing and could not be created.',
        ];
    }

    $realCacheDir = realpath(YE_CACHE_DIR);
    if ($realCacheDir === false) {
        return [
            'ok' => false,
            'clearedFiles' => 0,
            'clearedBytes' => 0,
            'clearedFormatted' => '0 B',
            'failedFiles' => 0,
            'newAssetVersion' => getCacheVersionToken(),
            'remaining' => getCacheStats(),
            'error' => 'Unable to resolve cache directory path.',
        ];
    }

    $protected = ['.htaccess', '.gitkeep', 'index.html', 'index.php'];
    $clearedFiles = 0;
    $clearedBytes = 0;
    $failedFiles = 0;

    $items = @scandir($realCacheDir);
    if (is_array($items)) {
        foreach ($items as $item) {
            if ($item === '.' || $item === '..' || in_array($item, $protected, true)) {
                continue;
            }
            $fullPath = $realCacheDir . DIRECTORY_SEPARATOR . $item;
            $realItem = realpath($fullPath);
            // Strict path confinement check inside CACHE_DIR
            if (
                $realItem === false ||
                !str_starts_with($realItem, $realCacheDir . DIRECTORY_SEPARATOR) ||
                is_link($fullPath)
            ) {
                continue;
            }
            if (is_file($realItem)) {
                $size = (int) (@filesize($realItem) ?: 0);
                if (@unlink($realItem)) {
                    $clearedFiles++;
                    $clearedBytes += $size;
                } else {
                    $failedFiles++;
                }
            }
        }
    }

    // Clear PHP stat cache & OPcache (if enabled) safely
    clearstatcache(true);
    if (function_exists('opcache_reset')) {
        @opcache_reset();
    }

    // Generate a fresh asset version token so CSS/JS cache-busting query strings update
    $newVersion = bumpCacheVersionToken();

    return [
        'ok' => $failedFiles === 0,
        'clearedFiles' => $clearedFiles,
        'clearedBytes' => $clearedBytes,
        'clearedFormatted' => formatBytes($clearedBytes),
        'failedFiles' => $failedFiles,
        'newAssetVersion' => $newVersion,
        'remaining' => getCacheStats(),
        'error' => $failedFiles > 0 ? "Could not remove {$failedFiles} temporary cache file(s). Check /cache permissions." : null,
    ];
}
