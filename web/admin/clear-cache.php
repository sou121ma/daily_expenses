<?php
declare(strict_types=1);

/**
 * Admin Cache Management Endpoint — /admin/clear-cache.php
 * Requires an active shared session. Safely clears ONLY temporary generated cache files
 * inside /cache without touching shared backup files or shared PHP session files.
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
        'error' => 'Session expired. Please log in with your mobile number first.',
    ], 401);
}

$result = clearTemporaryCache();

// Re-warm current user's cache if they already have a backup
buildExpensesApiPayload($mobile);
$updatedCache = getCacheStats();

sendJsonResponse([
    'ok' => $result['ok'],
    'message' => $result['ok']
        ? "Temporary website cache cleared ({$result['clearedFormatted']} freed) and asset versions refreshed. All user backup files remain completely untouched."
        : ($result['error'] ?? 'Cache clearing completed with warnings.'),
    'clearedFiles' => $result['clearedFiles'],
    'clearedBytes' => $result['clearedBytes'],
    'clearedFormatted' => $result['clearedFormatted'],
    'newAssetVersion' => $result['newAssetVersion'],
    'cache' => $updatedCache,
], $result['ok'] ? 200 : 500);
