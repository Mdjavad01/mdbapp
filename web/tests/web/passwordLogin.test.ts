/**
 * v1.8.9 — قرارداد ورود با رمز عبور (POST /auth/login) برای هنرجویان خارج از کشور.
 *
 * پوشش:
 *  - loginWithPassword → POST /auth/login با بدنهٔ {identifier, password} (بدون
 *    sanitize/دستکاری رمز) → توکن و پروفایل ذخیره می‌شوند و سینک پیشرفت اجرا می‌شود.
 *  - خطای ۴۰۰ invalid_credentials سرور عیناً به کاربر می‌رسد.
 *  - شناسه/رمز خالی بدون تماس شبکه رد می‌شود.
 *  - حالت دمو (بدون VITE_API_BASE_URL) خطای روشن می‌دهد و هیچ fetchی نمی‌زند.
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

type AuthServiceModule = typeof import('../../src/services/authService');

const TOKEN_KEY = 'mrdastbaaf_auth_token';

function createStorageShim() {
  const store = new Map<string, string>();
  return {
    store,
    getItem: (key: string): string | null => (store.has(key) ? (store.get(key) as string) : null),
    setItem: (key: string, value: string): void => {
      store.set(key, String(value));
    },
    removeItem: (key: string): void => {
      store.delete(key);
    },
  };
}

let storage: ReturnType<typeof createStorageShim>;
const fetchMock = vi.fn();
const calls: Array<{ url: string; method: string; headers: Record<string, string>; body: string | undefined }> = [];

function urlWithoutQuery(url: string): string {
  return url.split('?')[0];
}

function jsonResponse(body: unknown, status = 200) {
  return { ok: status >= 200 && status < 300, status, text: async () => JSON.stringify(body) };
}

beforeEach(() => {
  vi.resetModules();
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
  vi.useRealTimers();
  storage = createStorageShim();
  vi.stubGlobal('localStorage', storage);
  vi.stubGlobal('fetch', fetchMock);
  fetchMock.mockReset();
  calls.length = 0;
  fetchMock.mockImplementation(async (url: string, init: { method?: string; headers: Record<string, string>; body?: string }) => {
    calls.push({
      url: String(url),
      method: init.method ?? 'GET',
      headers: init.headers,
      body: init.body,
    });
    if (urlWithoutQuery(String(url)).endsWith('/auth/login')) {
      const body = JSON.parse(init.body ?? '{}');
      if (body.identifier === 'bad@example.com') {
        return jsonResponse(
          {
            code: 'invalid_credentials',
            message: 'شماره موبایل/ایمیل یا رمز عبور صحیح نیست.',
            data: { status: 400 },
          },
          400
        );
      }
      return jsonResponse({
        success: true,
        token: '77.secret',
        user: { id: '77', fullName: 'مشتری خارج از کشور', phone: '09120000000', role: 'student' },
      });
    }
    if (urlWithoutQuery(String(url)).endsWith('/me/progress')) {
      return jsonResponse({ completedLessonIds: [], bookmarkedLessonIds: [] });
    }
    return jsonResponse({}, 404);
  });
});

afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

async function loadRealAuth(): Promise<AuthServiceModule> {
  vi.stubEnv('VITE_API_BASE_URL', 'https://x.example/wp-json/mrdastbaaf/v1');
  return (await import('../../src/services/authService')) as AuthServiceModule;
}

describe('v1.8.9 password login contract', () => {
  it('posts {identifier, password} to /auth/login and stores the session', async () => {
    const auth = await loadRealAuth();

    const { user, token } = await auth.authService.loginWithPassword('  +447911123456 ', 'p@ss<word>%1');
    expect(token).toBe('77.secret');
    expect(user.id).toBe('77');
    expect(user.fullName).toBe('مشتری خارج از کشور');
    expect(storage.getItem(TOKEN_KEY)).toBe('77.secret');
    expect(auth.authService.getCurrentUser()?.id).toBe('77');

    await new Promise((resolve) => setTimeout(resolve, 10));

    const loginCall = calls.find((c) => urlWithoutQuery(c.url).endsWith('/auth/login'));
    expect(loginCall?.method).toBe('POST');
    // شناسه trim می‌شود؛ رمز خام و دست‌نخورده می‌رود (کاراکترهای خاص حفظ می‌شوند).
    expect(JSON.parse(loginCall?.body ?? '{}')).toEqual({
      identifier: '+447911123456',
      password: 'p@ss<word>%1',
    });

    const progressCall = calls.find((c) => urlWithoutQuery(c.url).endsWith('/me/progress'));
    expect(progressCall?.headers.Authorization).toBe('Bearer 77.secret');
  });

  it('surfaces the server 400 invalid_credentials message and keeps the user signed out', async () => {
    const auth = await loadRealAuth();

    await expect(auth.authService.loginWithPassword('bad@example.com', 'wrong')).rejects.toThrow(
      'شماره موبایل/ایمیل یا رمز عبور صحیح نیست.'
    );
    expect(storage.getItem(TOKEN_KEY)).toBeNull();
    expect(auth.authService.getCurrentUser()).toBeNull();
  });

  it('rejects an empty identifier or password before any network call', async () => {
    const auth = await loadRealAuth();

    await expect(auth.authService.loginWithPassword('   ', 'x')).rejects.toThrow('شماره موبایل، ایمیل یا نام کاربری را وارد کنید.');
    await expect(auth.authService.loginWithPassword('09123456789', '')).rejects.toThrow('رمز عبور را وارد کنید.');
    expect(calls.length).toBe(0);
  });

  it('is refused in demo mode (no server, no password registry)', async () => {
    const auth = (await import('../../src/services/authService')) as AuthServiceModule;
    await expect(auth.authService.loginWithPassword('09123456789', 'x')).rejects.toThrow(
      'ورود با رمز عبور فقط در حالت اتصال به سرور فعال است.'
    );
    expect(calls.length).toBe(0);
  });
});
