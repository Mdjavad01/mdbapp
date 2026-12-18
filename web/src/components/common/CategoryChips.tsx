/**
 * @file components/common/CategoryChips.tsx
 * @description v1.8.5 — ردیف چیپ‌های دسته‌بندی/فیلتر، مشترک بین خانه، کاتالوگ و فروشگاه.
 *
 * چرا یک کامپوننت: خانه (دسته‌های محصولات)، کاتالوگ (سطح آموزشی) و فروشگاه
 * (زیردسته‌ها) هر سه یک ردیف قرص افقی با اسنپ هستند. وقتی هر کدام کلاس خودش را
 * داشتند، سه ظاهر مختلف می‌ساختند. اینجا یک ظاهر است — همان که اپ اندروید با
 * `SnappChip` می‌سازد — و رنگ فعال از `aria-pressed` می‌آید (index.css).
 */

import React from 'react';

export interface CategoryChipItem {
  /** کلید پایدار (نه برچسب) — برای انتخاب و key */
  key: string;
  label: string;
  /** عدد اختیاری سمت چپ برچسب (مثلاً تعداد محصول) */
  count?: number;
}

interface CategoryChipsProps {
  items: CategoryChipItem[];
  selectedKey: string;
  onSelect: (key: string) => void;
  /** نام گروه برای صفحه‌خوان */
  ariaLabel: string;
  className?: string;
}

export const CategoryChips: React.FC<CategoryChipsProps> = ({
  items,
  selectedKey,
  onSelect,
  ariaLabel,
  className = '',
}) => {
  if (items.length === 0) return null;

  return (
    <div
      role="group"
      aria-label={ariaLabel}
      className={`snapp-rail ${className}`}
    >
      {items.map((item) => {
        const active = item.key === selectedKey;
        return (
          <button
            key={item.key}
            type="button"
            aria-pressed={active}
            onClick={() => onSelect(item.key)}
            className="snapp-chip"
          >
            <span>{item.label}</span>
            {typeof item.count === 'number' && (
              <span className="snapp-chip-count">{item.count.toLocaleString('fa-IR')}</span>
            )}
          </button>
        );
      })}
    </div>
  );
};
