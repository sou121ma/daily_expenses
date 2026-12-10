<?php
declare(strict_types=1);

/**
 * Read-Only Public JSON API Endpoint — /api/expenses.php
 * Reads data/Your_Expenses_Backup.json dynamically and returns structured data.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'GET') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Method not allowed. This endpoint is read-only (GET only).',
    ], 405);
}

$payload = buildExpensesApiPayload();

// Optional ?month=YYYY-MM filter for fetching a single month cleanly
$monthFilter = isset($_GET['month']) && is_string($_GET['month']) ? trim($_GET['month']) : '';
if ($monthFilter !== '') {
    if (!preg_match('/^\d{4}-(0[1-9]|1[0-2])$/', $monthFilter)) {
        sendJsonResponse([
            'ok' => false,
            'error' => 'Invalid month parameter. Expected format YYYY-MM.',
        ], 400);
    }
    $matched = null;
    foreach ($payload['months'] as $m) {
        if (($m['id'] ?? '') === $monthFilter) {
            $matched = $m;
            break;
        }
    }
    $payload['selectedMonth'] = $matched;
}

sendJsonResponse($payload, 200);
