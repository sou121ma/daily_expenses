<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Core Reusable PHP Functions
 * Strict JSON backup validation, atomic file replacement, dynamic analytics,
 * subdirectory-safe URL generation, and confined temporary cache clearing.
 */

require_once __DIR__ . '/config.php';

/**
 * Escape text safely for HTML output.
 */
function e(?string $value): string
{
    return htmlspecialchars((string) ($value ?? ''), ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

/**
 * Send security response headers.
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
 * Send strict no-cache headers so visitors always receive fresh backup data.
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
 * Send JSON HTTP response and exit.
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
 * Ensure directory exists.
 */
function ensureDir(string $dir): bool
{
    if (is_dir($dir)) {
        return true;
    }
    return @mkdir($dir, 0755, true) || is_dir($dir);
}

/**
 * Resolve subdirectory base path dynamically (e.g. /your_expence2).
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
        return $base;
    }
    return rtrim(YE2_DEFAULT_BASE_PATH, '/');
}

/**
 * Build a clean subdirectory-aware URL.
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
 * Read current cache-busting asset version token.
 */
function getCacheVersionToken(): string
{
    if (is_file(YE2_CACHE_VERSION_FILE) && is_readable(YE2_CACHE_VERSION_FILE)) {
        $raw = @file_get_contents(YE2_CACHE_VERSION_FILE);
        if ($raw !== false) {
            $decoded = json_decode($raw, true);
            if (is_array($decoded) && !empty($decoded['version']) && is_string($decoded['version'])) {
                return preg_replace('/[^a-zA-Z0-9._-]/', '', $decoded['version']) ?: '2.0';
            }
        }
    }
    return YE2_SITE_VERSION . '.0';
}

/**
 * Generate a fresh cache-busting asset version token in /cache/cache_version.json.
 */
function bumpCacheVersionToken(): string
{
    ensureDir(YE2_CACHE_DIR);
    $token = YE2_SITE_VERSION . '.' . time() . '.' . substr(bin2hex(random_bytes(3)), 0, 6);
    $json = json_encode(
        [
            'version' => $token,
            'updatedAt' => date('c'),
        ],
        JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES
    );
    if ($json !== false) {
        @file_put_contents(YE2_CACHE_VERSION_FILE, $json, LOCK_EX);
    }
    return $token;
}

/**
 * Compute asset version query string combining file mtime and cache version token.
 */
function assetVersion(string $relativePath): string
{
    $full = YE2_ROOT_DIR . DIRECTORY_SEPARATOR . ltrim(str_replace(['/', '\\'], DIRECTORY_SEPARATOR, $relativePath), DIRECTORY_SEPARATOR);
    $mtime = is_file($full) ? (string) @filemtime($full) : '0';
    return $mtime . '-' . getCacheVersionToken();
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
    $pow = min((int) floor(log((float) $bytes, 1024)), count($units) - 1);
    $val = $bytes / (1024 ** $pow);
    return ($pow === 0 ? (string) $bytes : number_format($val, 2)) . ' ' . $units[$pow];
}

/**
 * Return English month name for 1..12.
 */
function monthNameFromNumber(int $month): string
{
    $names = [
        1 => 'January', 2 => 'February', 3 => 'March', 4 => 'April',
        5 => 'May', 6 => 'June', 7 => 'July', 8 => 'August',
        9 => 'September', 10 => 'October', 11 => 'November', 12 => 'December',
    ];
    return $names[$month] ?? 'Unknown';
}

/**
 * Validate numeric expense value (non-negative, finite).
 *
 * @param mixed $value
 * @return array{ok: bool, value: float, error?: string}
 */
function validateAmount(mixed $value, string $label): array
{
    if ($value === null || $value === '') {
        return ['ok' => true, 'value' => 0.0];
    }
    if (is_bool($value) || (!is_int($value) && !is_float($value) && !is_numeric($value))) {
        return ['ok' => false, 'value' => 0.0, 'error' => "Invalid numeric amount for '{$label}'."];
    }
    $num = (float) $value;
    if (!is_finite($num) || $num < 0.0 || $num > 10000000.0) {
        return ['ok' => false, 'value' => 0.0, 'error' => "Amount out of valid range for '{$label}'."];
    }
    return ['ok' => true, 'value' => round($num, 2)];
}

/**
 * Validate JSON backup string against the Your Expenses application backup format.
 * Compatible with App v1.1 (backupVersion 2) and legacy v1.0 (backupVersion 1).
 *
 * @return array{valid: bool, data?: array<string, mixed>, error?: string}
 */
function validateBackupJson(string $rawJson): array
{
    if (trim($rawJson) === '') {
        return ['valid' => false, 'error' => 'The uploaded JSON file is empty.'];
    }
    if (strlen($rawJson) > YE2_MAX_UPLOAD_BYTES) {
        return ['valid' => false, 'error' => 'File exceeds the maximum upload limit of 12 MB.'];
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

    $isList = is_array($decoded) && $decoded !== [] && array_keys($decoded) === range(0, count($decoded) - 1);
    if (!is_array($decoded) || $isList) {
        return ['valid' => false, 'error' => 'Invalid backup format: root JSON must be an object.'];
    }

    $appName = isset($decoded['appName']) && is_string($decoded['appName']) ? trim($decoded['appName']) : '';
    if ($appName !== YE2_APP_NAME) {
        return ['valid' => false, 'error' => 'Invalid backup structure: appName must be "Your Expenses".'];
    }

    if (!isset($decoded['backupVersion']) || !is_numeric($decoded['backupVersion']) || (int) $decoded['backupVersion'] < 1) {
        return ['valid' => false, 'error' => 'Invalid backup structure: backupVersion is missing or invalid.'];
    }

    if (!array_key_exists('profile', $decoded) || ($decoded['profile'] !== null && !is_array($decoded['profile']))) {
        return ['valid' => false, 'error' => 'Invalid backup structure: required "profile" field must be an object or null.'];
    }

    if (!isset($decoded['months']) || !is_array($decoded['months'])) {
        return ['valid' => false, 'error' => 'Invalid backup structure: missing "months" array.'];
    }

    foreach ($decoded['months'] as $mIdx => $month) {
        if (!is_array($month)) {
            return ['valid' => false, 'error' => "Invalid month item at index {$mIdx}."];
        }
        $year = isset($month['year']) && is_numeric($month['year']) ? (int) $month['year'] : -1;
        $monthNum = isset($month['month']) && is_numeric($month['month']) ? (int) $month['month'] : -1;
        if ($year < 2000 || $year > 2100 || $monthNum < 1 || $monthNum > 12) {
            return ['valid' => false, 'error' => "Invalid year/month value at month index {$mIdx}."];
        }

        if (isset($month['entries']) && $month['entries'] !== null && !is_array($month['entries'])) {
            return ['valid' => false, 'error' => "Invalid entries array in {$year}-{$monthNum}."];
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

            foreach (['autoAmount', 'trainAmount', 'metroAmount', 'tiffinAmount', 'busAmount', 'lunchAmount', 'launchAmount', 'extraAmount', 'totalAmount'] as $field) {
                if (array_key_exists($field, $entry)) {
                    $chk = validateAmount($entry[$field], $field);
                    if (!$chk['ok']) {
                        return ['valid' => false, 'error' => $chk['error'] ?? "Invalid {$field}."];
                    }
                }
            }

            if (isset($entry['customCosts']) && $entry['customCosts'] !== null) {
                if (!is_array($entry['customCosts'])) {
                    return ['valid' => false, 'error' => "customCosts must be an array on day {$day} of {$year}-{$monthNum}."];
                }
                foreach ($entry['customCosts'] as $cIdx => $cc) {
                    if (!is_array($cc)) {
                        return ['valid' => false, 'error' => "Invalid customCost entry #{$cIdx} on day {$day}."];
                    }
                    $ccName = isset($cc['name']) && is_string($cc['name']) ? trim($cc['name']) : '';
                    if ($ccName === '') {
                        return ['valid' => false, 'error' => "Empty custom cost name on day {$day} of {$year}-{$monthNum}."];
                    }
                    $ccAmt = validateAmount($cc['amount'] ?? null, "customCosts[{$cIdx}].amount");
                    if (!$ccAmt['ok']) {
                        return ['valid' => false, 'error' => $ccAmt['error'] ?? 'Invalid custom cost amount.'];
                    }
                }
            }
        }
    }

    return ['valid' => true, 'data' => $decoded];
}

/**
 * Safely write validated raw JSON to a temporary file and atomically replace
 * /data/Your_Expenses_Backup.json. Preserves existing backup on any failure.
 *
 * @return array{ok: bool, error?: string, bytesWritten?: int}
 */
function atomicReplaceBackup(string $rawJson): array
{
    if (!ensureDir(YE2_DATA_DIR)) {
        return ['ok' => false, 'error' => 'Could not create /data directory. Check hosting folder permissions (755).'];
    }
    if (!is_writable(YE2_DATA_DIR)) {
        return ['ok' => false, 'error' => 'The /data directory is not writable. Set folder permissions to 755.'];
    }

    $tmpPath = YE2_DATA_DIR . DIRECTORY_SEPARATOR . YE2_BACKUP_FILENAME . '.tmp.' . bin2hex(random_bytes(6));
    $expectedLen = strlen($rawJson);
    $written = @file_put_contents($tmpPath, $rawJson, LOCK_EX);

    if ($written === false || $written !== $expectedLen) {
        if (is_file($tmpPath)) {
            @unlink($tmpPath);
        }
        return ['ok' => false, 'error' => 'Failed writing temporary backup file. Existing backup was preserved.'];
    }

    $verify = @file_get_contents($tmpPath);
    if ($verify === false || strlen($verify) !== $expectedLen) {
        @unlink($tmpPath);
        return ['ok' => false, 'error' => 'Temporary file integrity check failed. Existing backup was preserved.'];
    }

    if (!@rename($tmpPath, YE2_BACKUP_FILE_PATH)) {
        $copied = @copy($tmpPath, YE2_BACKUP_FILE_PATH);
        @unlink($tmpPath);
        if (!$copied) {
            return ['ok' => false, 'error' => 'Failed to replace Your_Expenses_Backup.json. Check file permissions.'];
        }
    }

    @chmod(YE2_BACKUP_FILE_PATH, 0644);

    // Invalidate derived server cache & bump asset version
    if (is_file(YE2_PAYLOAD_CACHE_FILE)) {
        @unlink(YE2_PAYLOAD_CACHE_FILE);
    }
    bumpCacheVersionToken();

    return ['ok' => true, 'bytesWritten' => $written];
}

/**
 * Load & validate /data/Your_Expenses_Backup.json safely.
 *
 * @return array{
 *   status: 'ok'|'missing'|'empty'|'invalid'|'unreadable',
 *   error?: string,
 *   data?: array<string, mixed>,
 *   fileMeta: array<string, mixed>
 * }
 */
function loadBackupSafe(): array
{
    $exists = is_file(YE2_BACKUP_FILE_PATH);
    $size = $exists ? (int) (@filesize(YE2_BACKUP_FILE_PATH) ?: 0) : 0;
    $mtime = $exists ? (int) (@filemtime(YE2_BACKUP_FILE_PATH) ?: 0) : 0;

    $fileMeta = [
        'fileName' => YE2_BACKUP_FILENAME,
        'exists' => $exists,
        'sizeBytes' => $size,
        'sizeFormatted' => formatBytes($size),
        'lastModifiedTimestamp' => $mtime,
        'lastModifiedIso' => $mtime > 0 ? date('c', $mtime) : null,
        'lastModifiedDisplay' => $mtime > 0 ? date('d M Y, h:i A', $mtime) : 'Never uploaded',
    ];

    if (!$exists) {
        return [
            'status' => 'missing',
            'error' => 'Backup file Your_Expenses_Backup.json was not found. Upload your JSON backup from /admin.',
            'fileMeta' => $fileMeta,
        ];
    }

    if (!is_readable(YE2_BACKUP_FILE_PATH)) {
        return [
            'status' => 'unreadable',
            'error' => 'Your_Expenses_Backup.json cannot be read. Please verify file permissions.',
            'fileMeta' => $fileMeta,
        ];
    }

    $raw = @file_get_contents(YE2_BACKUP_FILE_PATH);
    if ($raw === false) {
        return [
            'status' => 'unreadable',
            'error' => 'Unable to read Your_Expenses_Backup.json.',
            'fileMeta' => $fileMeta,
        ];
    }

    if (trim($raw) === '') {
        return [
            'status' => 'empty',
            'error' => 'Your_Expenses_Backup.json is empty. Upload a valid backup from /admin.',
            'fileMeta' => $fileMeta,
        ];
    }

    $check = validateBackupJson($raw);
    if (!$check['valid']) {
        return [
            'status' => 'invalid',
            'error' => $check['error'] ?? 'Backup JSON is corrupted or invalid.',
            'fileMeta' => $fileMeta,
        ];
    }

    return [
        'status' => 'ok',
        'data' => $check['data'],
        'fileMeta' => $fileMeta,
    ];
}

/**
 * Pick a seasonal vector artwork name dynamically based on calendar month.
 */
function seasonArtForMonth(int $monthNum): string
{
    if (in_array($monthNum, [3, 4, 5], true)) {
        return 'month-spring.svg';
    }
    if (in_array($monthNum, [6, 7, 8], true)) {
        return 'month-summer.svg';
    }
    if (in_array($monthNum, [9, 10, 11], true)) {
        return 'month-autumn.svg';
    }
    return 'month-winter.svg';
}

/**
 * Build full dynamic analytics & dashboard JSON payload from Your_Expenses_Backup.json.
 * Never mutates the source JSON file; caches computed payload inside /cache for speed.
 *
 * @return array<string, mixed>
 */
function buildExpensesPayload(): array
{
    $loaded = loadBackupSafe();
    $fileMeta = $loaded['fileMeta'];

    if ($loaded['status'] !== 'ok' || !isset($loaded['data'])) {
        return [
            'ok' => false,
            'status' => $loaded['status'],
            'error' => $loaded['error'] ?? 'Unable to load backup.',
            'fileMeta' => $fileMeta,
            'meta' => [
                'appName' => YE2_APP_NAME,
                'appVersion' => '1.1',
                'backupVersion' => null,
                'exportedAtDisplay' => '—',
            ],
            'profile' => null,
            'summary' => [
                'totalExpenses' => 0.0,
                'totalMonths' => 0,
                'totalEntries' => 0,
                'totalCustomCostsCount' => 0,
                'totalCustomCostsAmount' => 0.0,
                'averagePerEntry' => 0.0,
                'latestMonth' => null,
            ],
            'months' => [],
            'charts' => [
                'monthlyComparison' => [],
                'categoryDistribution' => [],
                'customCostsBreakdown' => [],
            ],
        ];
    }

    $cacheKey = ($fileMeta['lastModifiedTimestamp'] ?? 0) . ':' . ($fileMeta['sizeBytes'] ?? 0) . ':' . YE2_SITE_VERSION;
    if (is_file(YE2_PAYLOAD_CACHE_FILE) && is_readable(YE2_PAYLOAD_CACHE_FILE)) {
        $cachedRaw = @file_get_contents(YE2_PAYLOAD_CACHE_FILE);
        if ($cachedRaw !== false) {
            $cached = json_decode($cachedRaw, true);
            if (is_array($cached) && ($cached['_cacheKey'] ?? '') === $cacheKey && is_array($cached['payload'] ?? null)) {
                return $cached['payload'];
            }
        }
    }

    $raw = $loaded['data'];
    $profileRaw = is_array($raw['profile'] ?? null) ? $raw['profile'] : null;
    $profile = $profileRaw !== null ? [
        'fullName' => trim((string) ($profileRaw['fullName'] ?? '')) ?: 'User',
        'mobileNumber' => trim((string) ($profileRaw['mobileNumber'] ?? '')),
    ] : null;

    $totalExpenses = 0.0;
    $totalEntries = 0;
    $totalCustomCount = 0;

    $catTotals = [
        'Auto' => 0.0,
        'Train' => 0.0,
        'Metro' => 0.0,
        'Tiffin' => 0.0,
        'Bus' => 0.0,
        'Lunch' => 0.0,
        'Custom Costs' => 0.0,
    ];
    $customGroups = [];
    $monthsList = [];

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

        $entriesRaw = is_array($mObj['entries'] ?? null) ? $mObj['entries'] : [];
        $entriesOut = [];
        $computedMonthSum = 0.0;
        $mCats = [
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
            $lunch = array_key_exists('lunchAmount', $eObj) && $eObj['lunchAmount'] !== null
                ? round((float) $eObj['lunchAmount'], 2)
                : round((float) ($eObj['launchAmount'] ?? 0), 2);
            $note = isset($eObj['note']) && is_string($eObj['note']) ? trim($eObj['note']) : '';

            $customOut = [];
            $customSum = 0.0;
            $rawCustoms = is_array($eObj['customCosts'] ?? null) ? $eObj['customCosts'] : [];
            foreach ($rawCustoms as $cIdx => $cc) {
                $cName = trim((string) ($cc['name'] ?? 'Other'));
                $cAmt = round((float) ($cc['amount'] ?? 0), 2);
                $customOut[] = [
                    'id' => (string) ($cc['id'] ?? "{$monthId}_{$day}_c{$cIdx}"),
                    'name' => $cName,
                    'amount' => $cAmt,
                ];
                $customSum += $cAmt;
                $totalCustomCount++;

                $gKey = strtolower($cName);
                if (!isset($customGroups[$gKey])) {
                    $customGroups[$gKey] = ['name' => $cName, 'amount' => 0.0, 'count' => 0];
                }
                $customGroups[$gKey]['amount'] = round($customGroups[$gKey]['amount'] + $cAmt, 2);
                $customGroups[$gKey]['count']++;
            }

            // Surface non-zero legacy v1.0 extraAmount inside customCosts cleanly (no separate Extra field)
            if (array_key_exists('extraAmount', $eObj) && is_numeric($eObj['extraAmount'])) {
                $legacyExtra = round((float) $eObj['extraAmount'], 2);
                if ($legacyExtra > 0.0) {
                    $hasMigrated = false;
                    foreach ($customOut as $existing) {
                        if (str_starts_with($existing['id'], 'migrated_extra_')) {
                            $hasMigrated = true;
                            break;
                        }
                    }
                    if (!$hasMigrated) {
                        $customOut[] = [
                            'id' => "legacy_extra_{$monthId}_{$day}",
                            'name' => 'Extra',
                            'amount' => $legacyExtra,
                        ];
                        $customSum += $legacyExtra;
                        $totalCustomCount++;
                        if (!isset($customGroups['extra'])) {
                            $customGroups['extra'] = ['name' => 'Extra', 'amount' => 0.0, 'count' => 0];
                        }
                        $customGroups['extra']['amount'] = round($customGroups['extra']['amount'] + $legacyExtra, 2);
                        $customGroups['extra']['count']++;
                    }
                }
            }

            $customSum = round($customSum, 2);
            $calcTotal = round($auto + $train + $metro + $tiffin + $bus + $lunch + $customSum, 2);
            $entryTotal = array_key_exists('totalAmount', $eObj) && is_numeric($eObj['totalAmount'])
                ? round((float) $eObj['totalAmount'], 2)
                : $calcTotal;

            $entriesOut[] = [
                'id' => (string) ($eObj['id'] ?? sprintf('%s_%02d', $monthId, $day)),
                'dayOfMonth' => $day,
                'dateFormatted' => sprintf('%02d %s %04d', $day, substr($monthName, 0, 3), $year),
                'dayOfWeek' => @date('D', mktime(0, 0, 0, $monthNum, $day, $year)) ?: '',
                'autoAmount' => $auto,
                'trainAmount' => $train,
                'metroAmount' => $metro,
                'tiffinAmount' => $tiffin,
                'busAmount' => $bus,
                'lunchAmount' => $lunch,
                'customCosts' => $customOut,
                'customCostsTotal' => $customSum,
                'note' => $note,
                'totalAmount' => $entryTotal,
            ];

            $computedMonthSum = round($computedMonthSum + $entryTotal, 2);
            $mCats['auto'] = round($mCats['auto'] + $auto, 2);
            $mCats['train'] = round($mCats['train'] + $train, 2);
            $mCats['metro'] = round($mCats['metro'] + $metro, 2);
            $mCats['tiffin'] = round($mCats['tiffin'] + $tiffin, 2);
            $mCats['bus'] = round($mCats['bus'] + $bus, 2);
            $mCats['lunch'] = round($mCats['lunch'] + $lunch, 2);
            $mCats['custom'] = round($mCats['custom'] + $customSum, 2);

            $catTotals['Auto'] = round($catTotals['Auto'] + $auto, 2);
            $catTotals['Train'] = round($catTotals['Train'] + $train, 2);
            $catTotals['Metro'] = round($catTotals['Metro'] + $metro, 2);
            $catTotals['Tiffin'] = round($catTotals['Tiffin'] + $tiffin, 2);
            $catTotals['Bus'] = round($catTotals['Bus'] + $bus, 2);
            $catTotals['Lunch'] = round($catTotals['Lunch'] + $lunch, 2);
            $catTotals['Custom Costs'] = round($catTotals['Custom Costs'] + $customSum, 2);
        }

        usort($entriesOut, static fn(array $a, array $b): int => $a['dayOfMonth'] <=> $b['dayOfMonth']);

        $monthTotal = array_key_exists('monthGrandTotal', $mObj) && is_numeric($mObj['monthGrandTotal'])
            ? round((float) $mObj['monthGrandTotal'], 2)
            : $computedMonthSum;

        $entryCount = count($entriesOut);
        $totalExpenses = round($totalExpenses + $monthTotal, 2);
        $totalEntries += $entryCount;

        $monthsList[] = [
            'id' => $monthId,
            'year' => $year,
            'month' => $monthNum,
            'monthName' => $monthName,
            'label' => "{$monthName} {$year}",
            'shortLabel' => substr($monthName, 0, 3) . " {$year}",
            'daysInMonth' => $daysInMonth,
            'artFile' => seasonArtForMonth($monthNum),
            'monthGrandTotal' => $monthTotal,
            'entryCount' => $entryCount,
            'averagePerEntry' => $entryCount > 0 ? round($monthTotal / $entryCount, 2) : 0.0,
            'categoryTotals' => $mCats,
            'entries' => $entriesOut,
        ];
    }

    // Sort newest month first
    usort($monthsList, static function (array $a, array $b): int {
        if ($a['year'] !== $b['year']) {
            return $b['year'] <=> $a['year'];
        }
        return $b['month'] <=> $a['month'];
    });

    $latestMonth = $monthsList[0] ?? null;
    $latestMonthSummary = $latestMonth !== null ? [
        'id' => $latestMonth['id'],
        'label' => $latestMonth['label'],
        'total' => $latestMonth['monthGrandTotal'],
        'entryCount' => $latestMonth['entryCount'],
        'averagePerEntry' => $latestMonth['averagePerEntry'],
    ] : null;

    // Identify Current Calendar Month & Previous Calendar Month from JSON backup
    $curYear = (int) date('Y');
    $curMonthNum = (int) date('n');
    $curId = sprintf('%04d-%02d', $curYear, $curMonthNum);
    $curLabel = monthNameFromNumber($curMonthNum) . ' ' . $curYear;

    $prevMonthNum = $curMonthNum === 1 ? 12 : $curMonthNum - 1;
    $prevYear = $curMonthNum === 1 ? $curYear - 1 : $curYear;
    $prevId = sprintf('%04d-%02d', $prevYear, $prevMonthNum);
    $prevLabel = monthNameFromNumber($prevMonthNum) . ' ' . $prevYear;

    $currentMonthSummary = [
        'id' => $curId,
        'label' => $curLabel,
        'total' => 0.0,
        'entryCount' => 0,
        'existsInBackup' => false,
    ];
    $previousMonthSummary = [
        'id' => $prevId,
        'label' => $prevLabel,
        'total' => 0.0,
        'entryCount' => 0,
        'existsInBackup' => false,
    ];

    $dailyTrends = [];
    foreach ($monthsList as $m) {
        if ($m['id'] === $curId) {
            $currentMonthSummary = [
                'id' => $m['id'],
                'label' => $m['label'],
                'total' => $m['monthGrandTotal'],
                'entryCount' => $m['entryCount'],
                'existsInBackup' => true,
            ];
        }
        if ($m['id'] === $prevId) {
            $previousMonthSummary = [
                'id' => $m['id'],
                'label' => $m['label'],
                'total' => $m['monthGrandTotal'],
                'entryCount' => $m['entryCount'],
                'existsInBackup' => true,
            ];
        }

        $pts = [];
        foreach ($m['entries'] as $en) {
            $pts[] = [
                'day' => $en['dayOfMonth'],
                'label' => sprintf('%02d %s', $en['dayOfMonth'], substr($m['monthName'], 0, 3)),
                'total' => $en['totalAmount'],
            ];
        }
        $dailyTrends[$m['id']] = [
            'id' => $m['id'],
            'label' => $m['label'],
            'points' => $pts,
        ];
    }

    // Chronological series for charts
    $monthlyComparison = [];
    foreach (array_reverse($monthsList) as $m) {
        $regSum = round(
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
            'regularTotal' => $regSum,
            'customTotal' => $m['categoryTotals']['custom'],
            'entryCount' => $m['entryCount'],
        ];
    }

    $customBreakdown = array_values($customGroups);
    usort($customBreakdown, static fn(array $a, array $b): int => $b['amount'] <=> $a['amount']);

    $exportedAtMs = isset($raw['exportedAt']) && is_numeric($raw['exportedAt']) ? (int) $raw['exportedAt'] : null;
    $exportedAtDisplay = $exportedAtMs !== null
        ? date('d M Y, h:i A', (int) floor($exportedAtMs / 1000))
        : ($fileMeta['lastModifiedDisplay'] ?? '—');

    $payload = [
        'ok' => true,
        'status' => 'ok',
        'fileMeta' => $fileMeta,
        'meta' => [
            'appName' => (string) ($raw['appName'] ?? YE2_APP_NAME),
            'appVersion' => (string) ($raw['appVersion'] ?? '1.1'),
            'backupVersion' => (int) ($raw['backupVersion'] ?? 2),
            'exportedAt' => $exportedAtMs,
            'exportedAtDisplay' => $exportedAtDisplay,
        ],
        'profile' => $profile,
        'summary' => [
            'totalExpenses' => $totalExpenses,
            'totalMonths' => count($monthsList),
            'totalEntries' => $totalEntries,
            'totalCustomCostsCount' => $totalCustomCount,
            'totalCustomCostsAmount' => $catTotals['Custom Costs'],
            'averagePerEntry' => $totalEntries > 0 ? round($totalExpenses / $totalEntries, 2) : 0.0,
            'latestMonth' => $latestMonthSummary,
            'currentMonth' => $currentMonthSummary,
            'previousMonth' => $previousMonthSummary,
        ],
        'months' => $monthsList,
        'charts' => [
            'monthlyComparison' => $monthlyComparison,
            'categoryDistribution' => [
                ['label' => 'Auto', 'amount' => $catTotals['Auto']],
                ['label' => 'Train', 'amount' => $catTotals['Train']],
                ['label' => 'Metro', 'amount' => $catTotals['Metro']],
                ['label' => 'Tiffin', 'amount' => $catTotals['Tiffin']],
                ['label' => 'Bus', 'amount' => $catTotals['Bus']],
                ['label' => 'Lunch', 'amount' => $catTotals['Lunch']],
                ['label' => 'Custom Costs', 'amount' => $catTotals['Custom Costs']],
            ],
            'customCostsBreakdown' => $customBreakdown,
            'dailyTrends' => $dailyTrends,
        ],
    ];

    // Write temporary derived cache inside /cache
    if (ensureDir(YE2_CACHE_DIR) && is_writable(YE2_CACHE_DIR)) {
        $envelope = json_encode(
            [
                '_cacheKey' => $cacheKey,
                'cachedAt' => date('c'),
                'payload' => $payload,
            ],
            JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES
        );
        if ($envelope !== false) {
            @file_put_contents(YE2_PAYLOAD_CACHE_FILE, $envelope, LOCK_EX);
        }
    }

    return $payload;
}

/**
 * Inspect /cache temporary files safely (excludes dotfiles and guard index files).
 *
 * @return array{sizeBytes: int, sizeFormatted: string, fileCount: int, assetVersion: string}
 */
function getCacheStats(): array
{
    $size = 0;
    $count = 0;
    $protected = ['.htaccess', '.gitkeep', 'index.php', 'index.html'];

    $realCache = realpath(YE2_CACHE_DIR);
    if ($realCache !== false && is_dir($realCache)) {
        $items = @scandir($realCache);
        if (is_array($items)) {
            foreach ($items as $item) {
                if ($item === '.' || $item === '..' || in_array($item, $protected, true)) {
                    continue;
                }
                $full = $realCache . DIRECTORY_SEPARATOR . $item;
                $realItem = realpath($full);
                if (
                    $realItem === false ||
                    !str_starts_with($realItem, $realCache . DIRECTORY_SEPARATOR) ||
                    is_link($full)
                ) {
                    continue;
                }
                if (is_file($realItem)) {
                    $size += (int) (@filesize($realItem) ?: 0);
                    $count++;
                }
            }
        }
    }

    return [
        'sizeBytes' => $size,
        'sizeFormatted' => formatBytes($size),
        'fileCount' => $count,
        'assetVersion' => getCacheVersionToken(),
    ];
}

/**
 * Safely clear ONLY temporary files inside /cache.
 * Never touches /data/Your_Expenses_Backup.json, PHP/CSS/JS/img source files, or .htaccess guards.
 *
 * @return array{ok: bool, deletedCount: int, clearedBytes: int, clearedFormatted: string, failedCount: int, newAssetVersion: string, remaining: array<string, mixed>, error?: string}
 */
function clearTemporaryCache(): array
{
    if (!ensureDir(YE2_CACHE_DIR)) {
        return [
            'ok' => false,
            'deletedCount' => 0,
            'clearedBytes' => 0,
            'clearedFormatted' => '0 B',
            'failedCount' => 0,
            'newAssetVersion' => getCacheVersionToken(),
            'remaining' => getCacheStats(),
            'error' => 'Cache directory is missing and could not be created.',
        ];
    }

    $realCache = realpath(YE2_CACHE_DIR);
    if ($realCache === false) {
        return [
            'ok' => false,
            'deletedCount' => 0,
            'clearedBytes' => 0,
            'clearedFormatted' => '0 B',
            'failedCount' => 0,
            'newAssetVersion' => getCacheVersionToken(),
            'remaining' => getCacheStats(),
            'error' => 'Unable to resolve /cache path.',
        ];
    }

    $protected = ['.htaccess', '.gitkeep', 'index.php', 'index.html'];
    $deleted = 0;
    $bytes = 0;
    $failed = 0;

    $items = @scandir($realCache);
    if (is_array($items)) {
        foreach ($items as $item) {
            if ($item === '.' || $item === '..' || in_array($item, $protected, true)) {
                continue;
            }
            $full = $realCache . DIRECTORY_SEPARATOR . $item;
            $realItem = realpath($full);
            if (
                $realItem === false ||
                !str_starts_with($realItem, $realCache . DIRECTORY_SEPARATOR) ||
                is_link($full)
            ) {
                continue;
            }
            if (is_file($realItem)) {
                $sz = (int) (@filesize($realItem) ?: 0);
                if (@unlink($realItem)) {
                    $deleted++;
                    $bytes += $sz;
                } else {
                    $failed++;
                }
            }
        }
    }

    clearstatcache(true);
    if (function_exists('opcache_reset')) {
        @opcache_reset();
    }

    $newToken = bumpCacheVersionToken();

    return [
        'ok' => $failed === 0,
        'deletedCount' => $deleted,
        'clearedBytes' => $bytes,
        'clearedFormatted' => formatBytes($bytes),
        'failedCount' => $failed,
        'newAssetVersion' => $newToken,
        'remaining' => getCacheStats(),
        'error' => $failed > 0 ? "Could not delete {$failed} temporary cache file(s)." : null,
    ];
}
