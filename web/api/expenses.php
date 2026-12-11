<?php
declare(strict_types=1);

/**
 * Read-Only Authenticated JSON API Endpoint — /api/expenses.php
 * Strictly isolated to the active shared session mobile number.
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'GET') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Method not allowed. This endpoint is read-only (GET only).',
    ], 405);
}

$mobile = yeGetLoggedInMobile();
if ($mobile === null) {
    sendJsonResponse([
        'ok' => false,
        'status' => 'unauthenticated',
        'error' => 'Please log in with your 10-digit mobile number to view your expenses.',
    ], 401);
}

$payload = buildExpensesApiPayload($mobile);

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
