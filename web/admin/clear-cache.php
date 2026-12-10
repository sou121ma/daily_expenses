<?php
declare(strict_types=1);

/**
 * Admin Cache Management Endpoint — /admin/clear-cache.php
 * Safely clears temporary generated cache files inside /cache and bumps
 * the asset cache-busting version without touching Your_Expenses_Backup.json.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'POST') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid request method. Use POST to clear cache.',
    ], 405);
}

$result = clearTemporaryCache();

sendJsonResponse([
    'ok' => $result['ok'],
    'message' => $result['ok']
        ? "Temporary website cache cleared ({$result['clearedFormatted']} freed) and asset versions refreshed. Your_Expenses_Backup.json remains completely untouched."
        : ($result['error'] ?? 'Cache clearing completed with warnings.'),
    'clearedFiles' => $result['clearedFiles'],
    'clearedBytes' => $result['clearedBytes'],
    'clearedFormatted' => $result['clearedFormatted'],
    'newAssetVersion' => $result['newAssetVersion'],
    'cache' => $result['remaining'],
], $result['ok'] ? 200 : 500);
