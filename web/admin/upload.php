<?php
declare(strict_types=1);

/**
 * Admin JSON Upload & Per-User Individual Backup Replacement Endpoint — /admin/upload.php
 * Requires an active shared mobile-number session. Validates uploaded JSON backup strictly,
 * writes to a temporary file, atomically saves <mobile>_Your_Expenses_Backup.json inside
 * shared BACKUP_STORAGE_PATH, and upserts the MySQL mapping.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'POST') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid request method. Use POST to upload a backup file.',
    ], 405);
}

$mobile = yeGetLoggedInMobile();
if ($mobile === null) {
    sendJsonResponse([
        'ok' => false,
        'status' => 'unauthenticated',
        'error' => 'Session expired. Please log in with your 10-digit mobile number first.',
    ], 401);
}

if (!isset($_FILES['backup_file']) || !is_array($_FILES['backup_file'])) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'No file received. Please select a valid Your Expenses JSON backup file.',
    ], 400);
}

$file = $_FILES['backup_file'];
$uploadError = (int) ($file['error'] ?? UPLOAD_ERR_NO_FILE);

if ($uploadError !== UPLOAD_ERR_OK) {
    $errorMessages = [
        UPLOAD_ERR_INI_SIZE => 'Uploaded file exceeds the server upload_max_filesize limit.',
        UPLOAD_ERR_FORM_SIZE => 'Uploaded file exceeds the maximum allowed size (12 MB).',
        UPLOAD_ERR_PARTIAL => 'File upload was interrupted. Please try again.',
        UPLOAD_ERR_NO_FILE => 'No JSON file was selected.',
        UPLOAD_ERR_NO_TMP_DIR => 'Server temporary upload folder is missing.',
        UPLOAD_ERR_CANT_WRITE => 'Server failed to write uploaded file to disk.',
        UPLOAD_ERR_EXTENSION => 'A server extension blocked the file upload.',
    ];
    sendJsonResponse([
        'ok' => false,
        'error' => $errorMessages[$uploadError] ?? 'File upload failed due to an unexpected error.',
    ], 400);
}

$originalName = (string) ($file['name'] ?? '');
$tmpPath = (string) ($file['tmp_name'] ?? '');
$sizeBytes = (int) ($file['size'] ?? 0);

if ($sizeBytes <= 0) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Uploaded file is empty. Existing backup was kept intact.',
    ], 400);
}

if ($sizeBytes > YE_MAX_UPLOAD_BYTES) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'File is too large. Maximum allowed backup size is 12 MB.',
    ], 413);
}

$ext = strtolower(pathinfo($originalName, PATHINFO_EXTENSION));
if ($ext !== 'json') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Only .json backup files exported from Your Expenses are accepted.',
    ], 400);
}

if ($tmpPath === '' || !is_uploaded_file($tmpPath)) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid upload source detected. Please upload using the Admin form.',
    ], 400);
}

$rawJson = @file_get_contents($tmpPath);
if ($rawJson === false) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Unable to read the uploaded file on the server.',
    ], 500);
}

// Strict JSON + Your Expenses schema validation BEFORE replacing anything
$validation = validateBackupJsonString($rawJson);
if (!$validation['valid']) {
    sendJsonResponse([
        'ok' => false,
        'error' => ($validation['error'] ?? 'Invalid Your Expenses JSON backup.') . ' Your previous working backup was preserved.',
    ], 422);
}

// Safe atomic per-user replacement + MySQL upsert (verbatim user JSON bytes)
$replaceResult = atomicReplaceUserBackup($mobile, $rawJson);
if (!$replaceResult['ok']) {
    sendJsonResponse([
        'ok' => false,
        'error' => $replaceResult['error'] ?? 'Failed to save backup file.',
    ], 500);
}

$savedFileName = (string) ($replaceResult['fileName'] ?? yeBuildBackupFilename($mobile));

// Rebuild fresh payload & stats for this user so Admin Panel updates immediately
$freshPayload = buildExpensesApiPayload($mobile);
$cacheStats = getCacheStats();

sendJsonResponse([
    'ok' => true,
    'message' => "Backup uploaded successfully! Saved as {$savedFileName} and synced across both Classic & Modern websites.",
    'fileName' => $savedFileName,
    'downloadUrl' => appUrl('admin/download.php'),
    'fileMeta' => $freshPayload['fileMeta'],
    'meta' => $freshPayload['meta'],
    'profile' => $freshPayload['profile'],
    'summary' => $freshPayload['summary'],
    'cache' => $cacheStats,
], 200);
