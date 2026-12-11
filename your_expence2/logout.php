<?php
declare(strict_types=1);

/**
 * Your Expenses 2.0 — Shared Logout Endpoint
 * Destroys the shared session cookie across BOTH Modern & Classic sites and Admin panels.
 */

require_once __DIR__ . '/includes/functions.php';

sendSecurityHeaders();
sendNoCacheHeaders();

yeLogoutSharedSession();

$acceptsJson = isset($_SERVER['HTTP_ACCEPT']) && str_contains((string) $_SERVER['HTTP_ACCEPT'], 'application/json');
if ($acceptsJson && (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'POST')) {
    sendJsonResponse([
        'ok' => true,
        'message' => 'Logged out across Modern & Classic websites.',
        'redirectUrl' => appUrl(''),
    ], 200);
}

header('Location: ' . appUrl(''));
exit;
