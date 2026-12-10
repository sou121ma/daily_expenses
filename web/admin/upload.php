<?php
declare(strict_types=1);

/**
 * Admin JSON Upload & Fixed File Replacement Endpoint — /admin/upload.php
 * Validates uploaded JSON backup thoroughly, writes to a temporary file,
 * and atomically replaces data/Your_Expenses_Backup.json.
 * No login/password required per specification; strict validation enforced.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'POST') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid request method. Use POST to upload a backup file.',
    ], 405);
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
        UPLOAD_ERR_FORM_SIZE => 'Uploaded file exceeds the maximum allowed size (20 MB).',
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
        'error' => 'File is too large. Maximum allowed backup size is 20 MB.',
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

// Safe atomic replacement of data/Your_Expenses_Backup.json (verbatim user JSON)
$replaceResult = atomicReplaceBackupFile($rawJson);
if (!$replaceResult['ok']) {
    sendJsonResponse([
        'ok' => false,
        'error' => $replaceResult['error'] ?? 'Failed to save backup file.',
    ], 500);
}

// Rebuild fresh payload & stats so Admin Panel updates immediately
$freshPayload = buildExpensesApiPayload();
$cacheStats = getCacheStats();

sendJsonResponse([
    'ok' => true,
    'message' => 'Backup uploaded successfully! Your_Expenses_Backup.json has been replaced and the website is now updated.',
    'fileMeta' => $freshPayload['fileMeta'],
    'meta' => $freshPayload['meta'],
    'profile' => $freshPayload['profile'],
    'summary' => $freshPayload['summary'],
    'cache' => $cacheStats,
], 200);
