<?php
/**
 * تست «محصول کاتالوگ قابل فروش است» (test-catalog-product) — بدون وردپرس
 *
 * اجرا: php tests/php/test-catalog-product.php
 *
 * چرا این تست: از ۱.۸.۰ فروشگاه از کاتالوگ ووکامرس می‌آید، ولی اعتبارسنجی خرید
 * فقط دو فهرست تیک‌خوردهٔ قدیمی را قبول می‌کرد؛ نتیجه یک باگ فروش بود — محصول
 * در فروشگاه دیده می‌شد و با «این محصول برای فروش فعال نیست» رد می‌شد. این تست
 * همان چهار شرطی را می‌سنجد که کوئری کاتالوگ هم می‌زند.
 */

define('ABSPATH', '/tmp/');

$GLOBALS['mrd_fake_posts'] = array();   // id => array(type, status)
$GLOBALS['mrd_fake_hidden'] = array();  // ids with exclude-from-catalog

if (!function_exists('absint')) {
    function absint($v) { return abs((int) $v); }
}
if (!function_exists('get_post_type')) {
    function get_post_type($id) {
        return $GLOBALS['mrd_fake_posts'][$id][0] ?? false;
    }
}
if (!function_exists('get_post_status')) {
    function get_post_status($id) {
        return $GLOBALS['mrd_fake_posts'][$id][1] ?? false;
    }
}
if (!function_exists('taxonomy_exists')) {
    function taxonomy_exists($tax) { return 'product_visibility' === $tax; }
}
if (!function_exists('has_term')) {
    function has_term($term, $tax, $id) {
        return in_array((int) $id, $GLOBALS['mrd_fake_hidden'], true);
    }
}

require_once __DIR__ . '/../../includes/class-shop-controller.php';

$pass = 0;
$fail = 0;

function mrd_assert($label, $actual, $expected) {
    global $pass, $fail;
    if ($actual === $expected) {
        $pass++;
        echo "PASS: $label\n";
        return;
    }
    $fail++;
    echo "FAIL: $label — expected " . var_export($expected, true) . ', got ' . var_export($actual, true) . "\n";
}

$check = static function ($id) {
    return MrDastbaaf_Shop_Controller::is_catalog_product($id);
};

// ── پذیرفته می‌شود ──────────────────────────────────────────────────────────
$GLOBALS['mrd_fake_posts'][101] = array('product', 'publish');
mrd_assert('محصول منتشرشده → قابل فروش', $check(101), true);

// ── رد می‌شود ───────────────────────────────────────────────────────────────
$GLOBALS['mrd_fake_posts'][102] = array('product', 'draft');
mrd_assert('پیش‌نویس → نه', $check(102), false);

$GLOBALS['mrd_fake_posts'][103] = array('page', 'publish');
mrd_assert('برگه (نه محصول) → نه', $check(103), false);

$GLOBALS['mrd_fake_posts'][104] = array('product', 'publish');
$GLOBALS['mrd_fake_hidden'] = array(104);
mrd_assert('پنهان از کاتالوگ → نه', $check(104), false);

mrd_assert('شناسهٔ صفر → نه', $check(0), false);
mrd_assert('شناسهٔ ناموجود → نه', $check(999999), false);

// ── پنهان‌بودن فقط همان محصول را رد می‌کند ──────────────────────────────────
$GLOBALS['mrd_fake_posts'][105] = array('product', 'publish');
$GLOBALS['mrd_fake_hidden'] = array(104);
mrd_assert('محصول دیگر با وجود یکی پنهان → قابل فروش', $check(105), true);

// ── فیلتر موجودی (v1.7.28) ────────────────────────────────────────────────
$mq = MrDastbaaf_Shop_Controller::in_stock_meta_query();
mrd_assert('فیلتر موجودی روی _stock_status', $mq[0]['key'], '_stock_status');
mrd_assert('فقط instock/onbackorder', $mq[0]['value'], array('instock', 'onbackorder'));
mrd_assert('outofstock در فهرست نیست', in_array('outofstock', $mq[0]['value'], true), false);

echo "\n================ نتیجه: {$pass} پاس / {$fail} شکست ================\n";
exit($fail === 0 ? 0 : 1);
