<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Admin AJAX Upload, Individual Backup Replacement & DB Mapping Upsert
 * Strictly derives filename from logged-in session mobile: <mobile>_Your_Expenses_Backup.json
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'POST') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid request method. Use POST to upload a backup JSON file.',
    ], 405);
}

$mobile = yeGetLoggedInMobile();
if ($mobile === null) {
    sendJsonResponse([
        'ok' => false,
        'status' => 'unauthenticated',
        'error' => 'Session expired. Please login with your mobile number to upload your backup.',
    ], 401);
}

if (!isset($_FILES['backup_file']) || !is_array($_FILES['backup_file'])) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'No JSON file received. Please choose a valid Your Expenses backup file.',
    ], 400);
}

$file = $_FILES['backup_file'];
$errCode = (int) ($file['error'] ?? UPLOAD_ERR_NO_FILE);

if ($errCode !== UPLOAD_ERR_OK) {
    $messages = [
        UPLOAD_ERR_INI_SIZE => 'Uploaded file exceeds the server PHP upload_max_filesize limit.',
        UPLOAD_ERR_FORM_SIZE => 'Uploaded file exceeds the maximum allowed size (12 MB).',
        UPLOAD_ERR_PARTIAL => 'File upload was interrupted. Please retry.',
        UPLOAD_ERR_NO_FILE => 'No file was selected for upload.',
        UPLOAD_ERR_NO_TMP_DIR => 'Server temporary upload folder is unavailable.',
        UPLOAD_ERR_CANT_WRITE => 'Server failed writing uploaded file to disk.',
        UPLOAD_ERR_EXTENSION => 'A server extension prevented the file upload.',
    ];
    sendJsonResponse([
        'ok' => false,
        'error' => $messages[$errCode] ?? 'Upload failed with an unexpected error.',
    ], 400);
}

$origName = (string) ($file['name'] ?? '');
$tmpPath = (string) ($file['tmp_name'] ?? '');
$sizeBytes = (int) ($file['size'] ?? 0);

if ($sizeBytes <= 0) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Uploaded file is empty. Existing backup was preserved.',
    ], 400);
}

if ($sizeBytes > YE2_MAX_UPLOAD_BYTES) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Uploaded file exceeds the maximum allowed size of 12 MB.',
    ], 413);
}

if (strtolower(pathinfo($origName, PATHINFO_EXTENSION)) !== 'json') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid file type. Only .json backups exported by Your Expenses are allowed.',
    ], 400);
}

if ($tmpPath === '' || !is_uploaded_file($tmpPath)) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid upload source. Please upload through the Admin dashboard.',
    ], 400);
}

$rawJson = @file_get_contents($tmpPath);
if ($rawJson === false) {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Unable to read the uploaded file on the server.',
    ], 500);
}

// 1-3: Validate JSON syntax, schema, and Your Expenses application structure
$check = validateBackupJson($rawJson);
if (!$check['valid']) {
    sendJsonResponse([
        'ok' => false,
        'error' => ($check['error'] ?? 'Invalid Your Expenses backup JSON.') . ' Your existing backup was preserved.',
    ], 422);
}

// 4-5: Atomically save <mobile>_Your_Expenses_Backup.json & upsert MySQL mapping
$replace = atomicReplaceUserBackup($mobile, $rawJson);
if (!$replace['ok']) {
    sendJsonResponse([
        'ok' => false,
        'error' => $replace['error'] ?? 'Could not save your backup file on the server.',
    ], 500);
}

$savedFileName = (string) ($replace['fileName'] ?? yeBuildBackupFilename($mobile));
$fresh = buildExpensesPayload($mobile);
$cache = getCacheStats();

sendJsonResponse([
    'ok' => true,
    'message' => "Backup validated & saved as {$savedFileName}! Both Modern & Classic websites are now live.",
    'fileName' => $savedFileName,
    'downloadUrl' => appUrl('admin/download.php'),
    'fileMeta' => $fresh['fileMeta'],
    'meta' => $fresh['meta'],
    'profile' => $fresh['profile'],
    'summary' => $fresh['summary'],
    'cache' => $cache,
], 200);
