<?php
/**
 * تست ایندکس یکتای zibal_track_id (test-unique-track) — بدون وردپرس
 *
 * اجرا: php tests/php/test-unique-track.php
 *
 * چرا این تست: این تنها جایی است که پلاگین به یک جدول زنده ALTER می‌زند. اگر
 * منطق گارد اشتباه باشد، بدترین حالتش این است که روی نصب با دادهٔ تکراری،
 * ALTER شکست بخورد و سایت با نسخهٔ اسکیمای بامپ‌شده ولی بدون ایندکس رها شود.
 * پس هر شش حالت تصمیم‌گیری با یک $wpdb ساختگی سنجیده می‌شود.
 */

define('ABSPATH', '/tmp/');

class Mrd_Fake_Wpdb {
    public $prefix = 'wp_';
    public $last_error = '';
    public $queries = array();

    public $table_exists = true;
    /** null | object{Non_unique:int} */
    public $index = null;
    /** null | string */
    public $duplicate = null;
    public $alter_fails = false;

    public function prepare($sql, $arg) {
        return str_replace('%s', "'" . $arg . "'", $sql);
    }

    public function get_var($sql) {
        if (false !== strpos($sql, 'SHOW TABLES LIKE')) {
            return $this->table_exists ? 'wp_mrdastbaaf_orders' : null;
        }
        if (false !== strpos($sql, 'GROUP BY')) {
            return $this->duplicate;
        }
        return null;
    }

    public function get_row($sql) {
        if (false !== strpos($sql, 'SHOW INDEX')) {
            return $this->index;
        }
        return null;
    }

    public function query($sql) {
        $this->queries[] = $sql;
        if ($this->alter_fails && 0 === strpos($sql, 'ALTER TABLE')) {
            $this->last_error = 'Duplicate entry';
            return false;
        }
        return 1;
    }

    public function alters() {
        return array_values(array_filter($this->queries, function ($q) {
            return 0 === strpos($q, 'ALTER TABLE');
        }));
    }
}

require_once __DIR__ . '/../../includes/class-database.php';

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

function fake($setup) {
    $db = new Mrd_Fake_Wpdb();
    $setup($db);
    $GLOBALS['wpdb'] = $db;
    return $db;
}

// ── ۱) جدول نیست → هیچ کاری نکن ─────────────────────────────────────────────
$db = fake(function ($d) { $d->table_exists = false; });
mrd_assert('جدول غایب → false', MrDastbaaf_Database::ensure_unique_zibal_track(), false);
mrd_assert('جدول غایب → هیچ ALTER ای', $db->alters(), array());

// ── ۲) از قبل یکتاست → دست نزن ──────────────────────────────────────────────
$db = fake(function ($d) { $d->index = (object) array('Non_unique' => 0); });
mrd_assert('از قبل یکتا → true', MrDastbaaf_Database::ensure_unique_zibal_track(), true);
mrd_assert('از قبل یکتا → هیچ ALTER ای', $db->alters(), array());

// ── ۳) دادهٔ تکراری → ALTER ممنوع ───────────────────────────────────────────
$db = fake(function ($d) {
    $d->index = (object) array('Non_unique' => 1);
    $d->duplicate = 'zibal-777';
});
mrd_assert('تکراری → false', MrDastbaaf_Database::ensure_unique_zibal_track(), false);
mrd_assert('تکراری → هیچ ALTER ای (سایت نمی‌شکند)', $db->alters(), array());

// ── ۴) ایندکس غیریکتا موجود → DROP + ADD UNIQUE ─────────────────────────────
$db = fake(function ($d) { $d->index = (object) array('Non_unique' => 1); });
mrd_assert('مسیر عادی → true', MrDastbaaf_Database::ensure_unique_zibal_track(), true);
$alters = $db->alters();
mrd_assert('یک ALTER زده شد', count($alters), 1);
mrd_assert('DROP + ADD UNIQUE', false !== strpos($alters[0], 'DROP INDEX zibal_track_id') && false !== strpos($alters[0], 'ADD UNIQUE KEY'), true);
mrd_assert('رشتهٔ خالی قبلش NULL شد', (bool) preg_grep("/SET zibal_track_id = NULL/", $db->queries), true);

// ── ۵) ایندکس اصلاً نیست → فقط ADD UNIQUE ───────────────────────────────────
$db = fake(function ($d) { $d->index = null; });
mrd_assert('بدون ایندکس → true', MrDastbaaf_Database::ensure_unique_zibal_track(), true);
$alters = $db->alters();
mrd_assert('فقط ADD (بدون DROP)', 0 === strpos($alters[0], 'ALTER TABLE wp_mrdastbaaf_orders ADD UNIQUE KEY'), true);

// ── ۶) ALTER شکست می‌خورد → false، نه استثنا ────────────────────────────────
$db = fake(function ($d) {
    $d->index = (object) array('Non_unique' => 1);
    $d->alter_fails = true;
});
mrd_assert('ALTER ناموفق → false', MrDastbaaf_Database::ensure_unique_zibal_track(), false);

echo "\n================ نتیجه: {$pass} پاس / {$fail} شکست ================\n";
exit($fail === 0 ? 0 : 1);
