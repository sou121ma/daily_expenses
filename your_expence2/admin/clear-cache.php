<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Admin AJAX Clear Cache Endpoint
 * Safely deletes temporary files inside /cache only and returns deleted file count.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'POST') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Invalid request method. Use POST to clear cache.',
    ], 405);
}

$result = clearTemporaryCache();
$deletedCount = (int) $result['deletedCount'];

// Immediately warm the derived summary cache so temporary content is freshly regenerated
$freshPayload = buildExpensesPayload();
$updatedCache = getCacheStats();

sendJsonResponse([
    'ok' => $result['ok'],
    'message' => $result['ok']
        ? "Cleared {$deletedCount} temporary cache " . ($deletedCount === 1 ? 'file' : 'files') . " ({$result['clearedFormatted']} freed) and refreshed live data cache. Your_Expenses_Backup.json remains untouched."
        : ($result['error'] ?? 'Cache clearing finished with warnings.'),
    'deletedCount' => $deletedCount,
    'clearedBytes' => $result['clearedBytes'],
    'clearedFormatted' => $result['clearedFormatted'],
    'newAssetVersion' => $result['newAssetVersion'],
    'cache' => $updatedCache,
    'summary' => $freshPayload['summary'],
], $result['ok'] ? 200 : 500);
