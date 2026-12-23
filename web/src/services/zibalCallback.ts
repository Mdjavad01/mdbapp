/**
 * @file services/zibalCallback.ts
 * @description تشخیص و پاک‌سازی پارامترهای کال‌بک درگاه زیبال (v1.8.7 — همهٔ چیدمان‌های URL)
 *
 * زیبال پس از پرداخت، کاربر را به آدرس کال‌بکِ ثبت‌شده برمی‌گرداند. افزونه این آدرس را
 * چنین می‌سازد (class-payment-controller.php):
 *   {frontend_url}/#/payment/callback?orderId={order_id}&cb_token={cb_token}
 * و زیبال خودش trackId/success/status/orderId را اضافه می‌کند.
 *
 * سه چیدمان واقعی دیده/گزارش شده که همه باید یکسان پارس شوند:
 *   ۱) همه‌چیز داخل fragment (زیبال با «&» یا «?» به انتهای همان رشته می‌چسباند):
 *        /#/payment/callback?orderId=..&cb_token=..&trackId=..&success=1
 *        /#/payment/callback?orderId=..&cb_token=..?trackId=..&success=1
 *   ۲) زیبال با URL واقعی (new URL + searchParams) پارامترهایش را به query «قبل از #»
 *      می‌گذارد و fragment دست‌نخورده می‌ماند:
 *        /?trackId=..&success=1&status=2&orderId=MD-19983#/payment/callback?orderId=..&cb_token=..
 *      ← این چیدمان در v1.8.6 کال‌بک را «ناقص» می‌دید (trackId فقط در search بود) و
 *      هیچ verify‌ای نمی‌زد؛ سفارش پرداخت‌شده «در انتظار پرداخت» می‌ماند.
 *   ۳) مسیر سرور:  /payment/callback?orderId=..&cb_token=..&trackId=..&success=..
 *
 * به همین دلیل پارامترها از «هر دو» منبع (query هش + query واقعی) خوانده و با
 * اولویتِ هش ادغام می‌شوند (orderId داخل هش، شناسهٔ سفارش خودِ ماست؛ orderId در
 * search پژواکِ زیبال است). پارامترها بلافاصله پس از تشخیص با history.replaceState
 * پاک می‌شوند تا refresh صفحه هرگز دوباره verify نزند.
 */

export interface ZibalCallbackParams {
  trackId: string;
  /** مقدار خام success زیبال ('1' پرداخت‌شده، '2' قبلاً تاییدشده، ... — سرور تصمیم می‌گیرد) */
  success: string;
  cbToken: string;
  orderId: string;
  source: 'search' | 'hash';
}

const CALLBACK_PATH_SEGMENT = '/payment/callback';

/** کلیدهایی که فقط کال‌بک زیبال می‌سازد و پس از تشخیص باید از URL حذف شوند. */
const CALLBACK_KEYS = ['cb_token', 'trackId', 'track_id', 'success', 'status', 'orderId'] as const;

/**
 * Hardening (prelive 18-b — یافتهٔ 2-16): پارس «سلخت‌گرا»ی query کال‌بک.
 * زیبال گاهی پارامترهای خودش را به‌جای «&» با «?» به انتهای URL (که از قبل
 * query دارد) می‌چسباند: "...&cb_token=abc?trackId=123&success=1". پارس
 * استاندارد در این حالت cb_token را «abc?trackId=123» می‌خواند و trackId را
 * گم می‌کند. این هلپر رشتهٔ raw را روی «?» قطعه‌قطعه می‌کند، هر قطعه را جدا
 * پارس می‌کند و اولین مقدار هر کلید را برنده می‌دهد.
 */
function parseLooseQuery(raw: string): URLSearchParams {
  const cleaned = raw.startsWith('?') ? raw.slice(1) : raw;
  const segments = cleaned.split('?').filter((segment) => segment !== '');
  const merged = new URLSearchParams();
  for (const segment of segments) {
    const part = new URLSearchParams(segment);
    part.forEach((value, key) => {
      if (!merged.has(key)) merged.set(key, value);
    });
  }
  return merged;
}

/** اولین مقدار موجود میان چند نام ممکن (زیبال/سرور camelCase و snake_case را هر دو پوشش می‌دهد). */
function firstParam(search: URLSearchParams, keys: readonly string[]): string {
  for (const key of keys) {
    const value = search.get(key);
    if (value && value.trim() !== '') return value.trim();
  }
  return '';
}

/** تفکیک URL جاری به query واقعی (قبل از #) و query داخل fragment (بعد از #). */
function splitLocation(): { searchParams: URLSearchParams; hashParams: URLSearchParams; hashPath: string } {
  const hash = window.location.hash || '';
  const queryIndex = hash.indexOf('?');
  return {
    searchParams: parseLooseQuery(window.location.search || ''),
    hashParams: queryIndex >= 0 ? parseLooseQuery(hash.slice(queryIndex + 1)) : new URLSearchParams(),
    hashPath: queryIndex >= 0 ? hash.slice(0, queryIndex) : hash,
  };
}

/**
 * تشخیص کال‌بک زیبال در URL جاری (هر سه چیدمان). اگر cb_token موجود باشد ولی
 * trackId نداشته باشد (کال‌بک ناقص/خراب)، پارامترها پاک می‌شوند و null برمی‌گردد
 * تا حلقهٔ refresh رخ ندهد.
 */
export function detectZibalCallback(): ZibalCallbackParams | null {
  if (typeof window === 'undefined') return null;

  const { searchParams, hashParams, hashPath } = splitLocation();

  // ادغام: اول پارامترهای fragment (orderId ما)، بعد query واقعی (پژواک زیبال).
  const merged = new URLSearchParams();
  hashParams.forEach((value, key) => {
    if (!merged.has(key)) merged.set(key, value);
  });
  searchParams.forEach((value, key) => {
    if (!merged.has(key)) merged.set(key, value);
  });

  const cbToken = firstParam(merged, ['cb_token']);
  if (!cbToken) return null;

  const onHashPath = hashPath.includes(CALLBACK_PATH_SEGMENT);
  const onSearchPath = window.location.pathname.includes(CALLBACK_PATH_SEGMENT);
  let source: 'search' | 'hash';
  if (onHashPath) {
    source = 'hash';
  } else if (onSearchPath) {
    source = 'search';
  } else {
    // پارامترها بدون مسیر کال‌بک (مثلاً روتر هش را جلوتر بازنویسی کرده) — هر جا
    // cb_token نشسته باشد منبع همان است.
    source = searchParams.has('cb_token') || searchParams.has('trackId') || searchParams.has('track_id')
      ? 'search'
      : 'hash';
  }

  const trackId = firstParam(merged, ['trackId', 'track_id']);
  if (!trackId) {
    clearZibalCallbackParams(source);
    return null;
  }

  return {
    trackId,
    success: firstParam(merged, ['success']),
    cbToken,
    orderId: firstParam(merged, ['orderId']),
    source,
  };
}

/**
 * پاک‌سازی پارامترهای کال‌بک از URL (history.replaceState — بدون reload و بدون
 * آلودگی تاریخچه) تا refresh صفحه هرگز دوباره verify نزند. فقط کلیدهای کال‌بک
 * حذف می‌شوند؛ query بی‌ربط (utm و…) دست‌نخورده می‌ماند.
 */
export function clearZibalCallbackParams(source: 'search' | 'hash'): void {
  try {
    const pathname = window.location.pathname;
    const remaining = new URLSearchParams(window.location.search || '');
    for (const key of CALLBACK_KEYS) remaining.delete(key);
    const rest = remaining.toString();
    const searchPart = rest ? `?${rest}` : '';

    if (source === 'search') {
      // مسیر سرور: کلیدهای کال‌بک از query حذف می‌شوند (مسیریابی اپ روی hash است).
      window.history.replaceState(null, '', `${pathname}${searchPart}`);
      return;
    }
    // مسیر هش: هش به ریشه بازمی‌گردد؛ pathname و query بی‌ربط دست‌نخورده می‌مانند.
    window.history.replaceState(null, '', `${pathname}${searchPart}#/`);
  } catch {
    // برخی مرورگرها replaceState را در شرایط خاص محدود می‌کنند — fatal نیست.
  }
}
