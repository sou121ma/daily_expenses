<?php
declare(strict_types=1);

/**
 * Your Expenses (Classic Website) — Shared Mobile-Number Login Endpoint
 * Accepts 10-digit mobile number (convenience-based identity selection), fetches
 * mapping once from MySQL, and starts the shared session across both websites.
 */

require_once __DIR__ . '/includes/functions.php';

sendSecurityHeaders();
sendNoCacheHeaders();

$acceptsJson = isset($_SERVER['HTTP_ACCEPT']) && str_contains((string) $_SERVER['HTTP_ACCEPT'], 'application/json');
$isAjax = $acceptsJson || (isset($_SERVER['HTTP_X_REQUESTED_WITH']) && strtolower((string) $_SERVER['HTTP_X_REQUESTED_WITH']) === 'xmlhttprequest');

if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'POST') {
    if ($isAjax) {
        sendJsonResponse(['ok' => false, 'error' => 'Use POST to log in.'], 405);
    }
    header('Location: ' . appUrl(''));
    exit;
}

$rawMobile = '';
if (isset($_POST['mobile_number']) && is_string($_POST['mobile_number'])) {
    $rawMobile = $_POST['mobile_number'];
} else {
    $body = @file_get_contents('php://input');
    if (is_string($body) && $body !== '') {
        $parsed = json_decode($body, true);
        if (is_array($parsed) && isset($parsed['mobile_number']) && is_string($parsed['mobile_number'])) {
            $rawMobile = $parsed['mobile_number'];
        }
    }
}

$redirectTarget = isset($_POST['redirect']) && is_string($_POST['redirect']) ? trim($_POST['redirect']) : '';
$safeRedirect = ($redirectTarget === 'admin') ? appUrl('admin/') : appUrl('');

$result = yeLoginWithMobile($rawMobile);
if (!$result['ok']) {
    if ($isAjax) {
        sendJsonResponse($result, 400);
    }
    yeStartSharedSession();
    $_SESSION['ye_login_error'] = $result['error'] ?? 'Login failed.';
    header('Location: ' . $safeRedirect);
    exit;
}

if ($isAjax) {
    $result['redirectUrl'] = $safeRedirect;
    sendJsonResponse($result, 200);
}

header('Location: ' . $safeRedirect);
exit;
