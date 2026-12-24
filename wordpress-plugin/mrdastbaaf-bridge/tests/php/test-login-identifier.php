<?php
/**
 * تست مستقل کاندیداهای ورود با رمز (test-login-identifier) — بدون وردپرس
 *
 * اجرای روی سرور: php tests/php/test-login-identifier.php
 *
 * پوشش: MrDastbaaf_Auth_Controller::login_candidate_logins() — تابع خالصی که
 * برای POST /auth/login (v1.7.30) فهرست user_loginهای قابل تطبیق را می‌سازد:
 * خود شناسه + همهٔ فرم‌های شماره (ایرانی: ۰۹…/۹…/۹۸…/+۹۸…/۰۰۹۸…؛ خارجی: ارقام و
 * +ارقام)؛ ارقام فارسی/عربی به ASCII تبدیل می‌شوند.
 */

define('ABSPATH', '/tmp/');

require_once __DIR__ . '/../../includes/class-auth-controller.php';

$pass = 0;
$fail = 0;

function mrd_assert($label, $actual, $expected) {
    global $pass, $fail;
    if ($actual === $expected) {
        $pass++;
        echo "PASS: {$label}\n";
    } else {
        $fail++;
        echo "FAIL: {$label} — expected: " . var_export($expected, true) . " | got: " . var_export($actual, true) . "\n";
    }
}

function mrd_has($label, $list, $needle) {
    mrd_assert($label, in_array($needle, $list, true), true);
}

// ─── ۱) شمارهٔ ایرانی استاندارد ───
$ir = MrDastbaaf_Auth_Controller::login_candidate_logins('09123456789');
mrd_has('iranian: keeps 09 form', $ir, '09123456789');
mrd_has('iranian: 9xxxxxxxxx form', $ir, '9123456789');
mrd_has('iranian: 98xxxxxxxxx form', $ir, '989123456789');
mrd_has('iranian: +98 form', $ir, '+989123456789');
mrd_has('iranian: 0098 form', $ir, '00989123456789');
mrd_assert('iranian: no duplicates', count($ir), count(array_unique($ir)));

// ─── ۲) ارقام فارسی و فرم +98 با فاصله ───
$fa = MrDastbaaf_Auth_Controller::login_candidate_logins('۰۹۱۲۳۴۵۶۷۸۹');
mrd_has('persian digits normalized to 09', $fa, '09123456789');

$plus = MrDastbaaf_Auth_Controller::login_candidate_logins('+98 912 345 6789');
mrd_has('+98 with spaces → 09 form', $plus, '09123456789');

// ─── ۳) شمارهٔ خارجی (مشتری خارج از کشور) ───
$uk = MrDastbaaf_Auth_Controller::login_candidate_logins('+447911123456');
mrd_has('foreign: +digits kept', $uk, '+447911123456');
mrd_has('foreign: bare digits', $uk, '447911123456');

$uk_bare = MrDastbaaf_Auth_Controller::login_candidate_logins('447911123456');
mrd_has('foreign bare digits: exact', $uk_bare, '447911123456');

// ─── ۴) ایمیل و نام کاربری ───
$email = MrDastbaaf_Auth_Controller::login_candidate_logins('User@Example.com');
mrd_assert('email: only itself', $email, array('User@Example.com'));

$username = MrDastbaaf_Auth_Controller::login_candidate_logins('ali');
mrd_assert('username: only itself', $username, array('ali'));

// ─── ۵) ورودی خالی/فاصله ───
mrd_assert('empty → []', MrDastbaaf_Auth_Controller::login_candidate_logins('   '), array());

// ─── ۶) ثابت‌های محدودیت تلاش ───
mrd_assert('max attempts per identifier', MrDastbaaf_Auth_Controller::LOGIN_MAX_ATTEMPTS, 8);
mrd_assert('max attempts per ip', MrDastbaaf_Auth_Controller::LOGIN_MAX_ATTEMPTS_PER_IP, 25);
mrd_assert('window is 15 minutes', MrDastbaaf_Auth_Controller::LOGIN_WINDOW_SECONDS, 900);
mrd_assert('dummy hash looks like phpass (34 chars)', strlen(MrDastbaaf_Auth_Controller::LOGIN_DUMMY_HASH), 34);

echo "\n{$pass} passed, {$fail} failed\n";
exit($fail > 0 ? 1 : 0);
