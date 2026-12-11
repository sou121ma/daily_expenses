<?php
declare(strict_types=1);

/**
 * Your Expenses (Classic Website) — Download Logged-In User's Current Backup JSON Verbatim
 * Strictly isolated to the active shared session mobile number.
 * Never accepts URL parameters to download another user's file.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

sendSecurityHeaders();
sendNoCacheHeaders();

$mobile = yeGetLoggedInMobile();
if ($mobile === null) {
    header('Location: ' . appUrl('admin/'));
    exit;
}

$fileName = yeGetSessionBackupFilename() ?? yeBuildBackupFilename($mobile);
$storageDir = realpath(yeGetBackupStorageDir());
$filePath = yeResolveUserBackupPath($mobile, $fileName);
$realFile = realpath($filePath);

if (
    $storageDir === false ||
    $realFile === false ||
    !str_starts_with($realFile, $storageDir . DIRECTORY_SEPARATOR) ||
    !is_file($realFile) ||
    !is_readable($realFile)
) {
    http_response_code(404);
    header('Content-Type: text/plain; charset=UTF-8');
    echo 'No backup file found for your mobile number. Upload a backup from Admin Panel first.';
    exit;
}

$downloadName = yeBuildBackupFilename($mobile);
$size = (int) (@filesize($realFile) ?: 0);

header('Content-Type: application/json; charset=UTF-8');
header('Content-Disposition: attachment; filename="' . $downloadName . '"');
if ($size > 0) {
    header('Content-Length: ' . $size);
}

readfile($realFile);
exit;
