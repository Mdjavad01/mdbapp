/**
 * @file tests/web/coursePrice.test.ts
 * @description v1.8.2 — قیمت دوره از فیلد `price` سرور
 *
 * چرا تست: سرور قیمت را `price` می‌فرستد و نرمال‌ساز فقط `priceToman` را
 * می‌خواند. نتیجه این بود که هر دوره ۰ تومان می‌شد و دکمهٔ «خرید این دوره»
 * (که به `priceToman > 0` وابسته است) روی سایت هرگز ظاهر نمی‌شد — بی‌صدا، بدون
 * هیچ خطایی. این تست همان قرارداد را قفل می‌کند.
 */

import { describe, expect, it } from 'vitest';
import { normalizeApiCourse } from '../../src/services/courseService';

const base = {
  id: 'دوره-تست',
  title: 'دوره آموزش جت بافت',
  productId: 12360,
};

describe('normalizeApiCourse — price', () => {
  it('reads the server `price` when `priceToman` is absent', () => {
    const course = normalizeApiCourse({ ...base, price: 3_200_000 });

    expect(course.priceToman).toBe(3_200_000);
  });

  it('prefers an explicit `priceToman` when both are present', () => {
    const course = normalizeApiCourse({ ...base, price: 3_200_000, priceToman: 2_900_000 });

    expect(course.priceToman).toBe(2_900_000);
  });

  it('keeps a missing price at zero instead of NaN', () => {
    const course = normalizeApiCourse({ ...base });

    expect(course.priceToman).toBe(0);
  });

  it('a paid course with a product id is directly buyable', () => {
    const course = normalizeApiCourse({ ...base, price: 3_200_000 });

    // همان شرطی که CourseDetailView برای نمایش دکمه استفاده می‌کند
    expect(course.priceToman > 0 && typeof course.productId === 'number').toBe(true);
  });
});
