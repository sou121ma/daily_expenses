<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Read-Only JSON API Endpoint
 * URL: https://sou121ma.thsite.top/your_expence2/api/expenses.php
 */

require_once dirname(__DIR__) . '/includes/functions.php';

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'GET') {
    sendJsonResponse([
        'ok' => false,
        'error' => 'Method not allowed. Read-only GET endpoint.',
    ], 405);
}

$payload = buildExpensesPayload();

$monthParam = isset($_GET['month']) && is_string($_GET['month']) ? trim($_GET['month']) : '';
if ($monthParam !== '') {
    if (!preg_match('/^\d{4}-(0[1-9]|1[0-2])$/', $monthParam)) {
        sendJsonResponse([
            'ok' => false,
            'error' => 'Invalid month query parameter. Expected YYYY-MM.',
        ], 400);
    }
    $found = null;
    foreach ($payload['months'] as $m) {
        if (($m['id'] ?? '') === $monthParam) {
            $found = $m;
            break;
        }
    }
    $payload['selectedMonth'] = $found;
}

sendJsonResponse($payload, 200);
