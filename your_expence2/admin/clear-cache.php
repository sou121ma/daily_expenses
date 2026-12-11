<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Admin AJAX Clear Cache Endpoint
 * Safely deletes temporary files inside your_expence2/cache/ only.
 * Never touches shared user JSON backups or shared PHP sessions.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'POST') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid request method. Use POST to clear cache.',
    ], 405);
}

$mobile = yeGetLoggedInMobile();
if ($mobile === null) {
    sendJsonResponse([
        'ok' => false,
        'status' => 'unauthenticated',
        'error' => 'Please login with your mobile number first.',
    ], 401);
}

$result = clearTemporaryCache();
$deletedCount = (int) $result['deletedCount'];

$freshPayload = buildExpensesPayload($mobile);
$updatedCache = getCacheStats();

sendJsonResponse([
    'ok' => $result['ok'],
    'message' => $result['ok']
        ? "Cleared {$deletedCount} temporary cache " . ($deletedCount === 1 ? 'file' : 'files') . " ({$result['clearedFormatted']} freed). All user backup files & sessions remain untouched."
        : ($result['error'] ?? 'Cache clearing finished with warnings.'),
    'deletedCount' => $deletedCount,
    'clearedBytes' => $result['clearedBytes'],
    'clearedFormatted' => $result['clearedFormatted'],
    'newAssetVersion' => $result['newAssetVersion'],
    'cache' => $updatedCache,
    'summary' => $freshPayload['summary'],
], $result['ok'] ? 200 : 500);
