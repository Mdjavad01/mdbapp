/**
 * @file views/CatalogueView.tsx
 * @description Course catalogue view with search, level filters, and access status badges
 */

import React, { useState, useEffect, useRef } from 'react';
import { Search, BookOpen, Clock, Play, X, AlertTriangle, Sparkles, ChevronLeft } from 'lucide-react';
import { Course, CourseCategory, UserProfile } from '../types';
import { courseService } from '../services/courseService';
import { membershipService } from '../services/membershipService';
import { isRealApiMode } from '../services/apiClient';
import { useOnlineRefetch } from '../hooks/useOnlineRefetch';
// v1.5.7: آواتار برند شدهٔ مدرس — عکس قابل‌لود از پیشخوان، فال‌بک حرف اول نام
import { CategoryChips } from '../components/common/CategoryChips';

interface CatalogueViewProps {
  initialCategory?: CourseCategory | 'all';
  onNavigate: (view: string, param?: any) => void;
  onOpenLessonPreview: (course: Course) => void;
  currentUser: UserProfile | null;
}

export const CatalogueView: React.FC<CatalogueViewProps> = ({
  initialCategory = 'all',
  onNavigate,
  onOpenLessonPreview,
  currentUser,
}) => {
  const [courses, setCourses] = useState<Course[]>([]);
  const [searchTerm, setSearchTerm] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<CourseCategory | 'all'>(initialCategory);
  const [selectedLevel, setSelectedLevel] = useState<string>('all');
  const [isLoading, setIsLoading] = useState(true);
  // BUG-42: explicit error state + retry tick (the old effect had no catch →
  // an rejected getCourses left the spinner spinning forever)
  const [loadError, setLoadError] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);
  const requestSeqRef = useRef(0);

  // v1.2.8: چیپ‌های دسته‌بندی حذف شدند (به درخواست کارفرما — دوره‌ها دسته‌بندی
  // لازم ندارند). selectedCategory فقط برای سازگاری لینک‌های عمیق قدیمی
  // (#/catalogue?cat=…) نگه داشته می‌شود و رابط کاربری ندارد.

  const levels = ['all', 'مقدماتی', 'متوسط', 'پیشرفته'];

  // DEV-2 follow-up: keep the address bar in sync when the user switches
  // categories inside the catalogue, so a filtered view is copy/share-able
  // (deep link format matches App's serializeRoute exactly: #/catalogue?cat=…).
  // history.replaceState — not pushState — so Back still leaves the catalogue
  // entirely (no per-category history spam) and no popstate echo is fired.
  useEffect(() => {
    if (typeof window === 'undefined') return;
    const hash =
      selectedCategory && selectedCategory !== 'all'
        ? `#/catalogue?cat=${encodeURIComponent(selectedCategory)}`
        : '#/catalogue';
    if (window.location.hash !== hash) {
      window.history.replaceState(window.history.state, '', hash);
    }
  }, [selectedCategory]);

  // BUG-42: the old effect fired getCourses on every keystroke (200ms artificial
  // delay each) with no catch and no stale-response guard. Now: a 300ms debounce
  // timer (cleaned up on re-render), a request counter so a slower older response
  // can never overwrite a newer one, and try/catch → error card with retry.
  useEffect(() => {
    const myRequest = ++requestSeqRef.current;
    const timer = window.setTimeout(() => {
      setIsLoading(true);
      setLoadError(false);
      courseService
        .getCourses({
          category: selectedCategory,
          searchTerm,
          level: selectedLevel,
        })
        .then((res) => {
          if (requestSeqRef.current !== myRequest) return; // stale response
          setCourses(res);
          setIsLoading(false);
        })
        .catch(() => {
          if (requestSeqRef.current !== myRequest) return; // stale failure
          setLoadError(true);
          setIsLoading(false);
        });
    }, 300);

    return () => window.clearTimeout(timer);
  }, [selectedCategory, searchTerm, selectedLevel, reloadTick]);

  // v1.3.0 — بازگشت اتصال → یک refetch بی‌صدا وقتی آخرین بار خطا خورده بود
  // (reloadTick اثر بارگذاری بالا را دوباره می‌چرخاند)
  useOnlineRefetch(loadError, () => setReloadTick((t) => t + 1));

  return (
    <div className="max-w-5xl mx-auto px-4 py-6 space-y-5 pb-20">
      {/* Header */}
      <div className="space-y-1">
        <h1 className="text-xl sm:text-2xl font-black text-amber-950">کاتالوگ دوره‌های آموزشی</h1>
        <p className="text-xs sm:text-sm text-stone-600">
          مجموعه جامع مسترکلاس‌های تخصصی صنایع دستی، قالی‌بافی و هنرهای اصیل دستباف
        </p>
      </div>

      {/* Filter and Search Bar — v1.8.5: همان ظاهر «اسنپ‌ساخت» (کارت + قرص‌ها) */}
      <div className="snapp-card p-4 space-y-3">
        {/* Search Input */}
        <div className="relative">
          <input
            type="text"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="جستجو بر اساس نام دوره، تکنیک، یا نام استاد..."
            className="w-full min-h-11 pl-9 pr-10 py-2.5 bg-stone-50 border border-stone-200 rounded-2xl text-xs sm:text-sm text-stone-800 placeholder-stone-400 focus:outline-none focus:ring-2 focus:ring-amber-700/30 focus:border-amber-700 transition"
          />
          <Search className="w-4 h-4 text-stone-400 absolute right-3.5 top-3.5" />
          {searchTerm && (
            <button
              onClick={() => setSearchTerm('')}
              aria-label="پاک کردن جستجو"
              className="absolute left-3 top-3 text-stone-400 hover:text-stone-700"
            >
              <X className="w-4 h-4" />
            </button>
          )}
        </div>

        {/* Level Filter — v1.8.5: CategoryChips (همان چیپ اپ) */}
        <div className="pt-1 border-t border-stone-100">
          <CategoryChips
            ariaLabel="فیلتر سطح آموزشی"
            items={levels.map((lvl) => ({
              key: lvl,
              label: lvl === 'all' ? 'همه سطوح' : lvl,
            }))}
            selectedKey={selectedLevel}
            onSelect={setSelectedLevel}
          />
        </div>
      </div>

      {/* Courses List */}
      {isLoading ? (
        <div className="py-16 text-center text-stone-500 text-xs">
          <div className="w-8 h-8 border-3 border-amber-800 border-t-transparent rounded-full animate-spin mx-auto mb-3" />
          در حال بارگذاری دوره‌ها...
        </div>
      ) : loadError ? (
        // BUG-42: rejection is no longer an infinite spinner — error card + retry
        <div className="snapp-card p-12 text-center text-stone-500 space-y-3">
          <AlertTriangle className="w-12 h-12 text-red-400 mx-auto" />
          <h3 className="font-bold text-sm text-stone-800">بارگذاری دوره‌ها با خطا مواجه شد</h3>
          <p className="text-xs text-stone-500">لطفاً اتصال خود را بررسی کنید و دوباره تلاش کنید.</p>
          <button
            onClick={() => setReloadTick((t) => t + 1)}
            className="inline-flex min-h-11 items-center gap-1.5 bg-amber-800 hover:bg-amber-900 text-white text-xs font-bold px-4 py-2.5 rounded-xl transition"
          >
            تلاش مجدد
          </button>
        </div>
      ) : courses.length === 0 ? (
        <div className="snapp-card p-12 text-center text-stone-500 space-y-3">
          <BookOpen className="w-12 h-12 text-stone-300 mx-auto" />
          <h3 className="font-bold text-sm text-stone-800">هیچ دوره‌ای با این مشخصات یافت نشد</h3>
          <p className="text-xs text-stone-500">عبارت جستجو یا فیلتر سطح آموزشی را تغییر دهید.</p>
          <button
            onClick={() => {
              setSearchTerm('');
              setSelectedCategory('all');
              setSelectedLevel('all');
            }}
            className="text-xs text-amber-800 font-semibold underline"
          >
            پاک کردن فیلترها
          </button>
        </div>
      ) : (
        <div className="space-y-3">
          {/* BUG-42: results count (Persian digits) */}
          <p className="text-[11px] text-stone-500">
            {courses.length.toLocaleString('fa-IR')} دوره یافت شد
          </p>

          {/* v1.8.5: کارت ردیفی — دقیقاً همان کارت LazyColumn اپ (تصویر ۱۰۴px
              راست، عنوان، متا، قیمت و فلش). قبلاً کارت عمودی بزرگ بود و اپ و وب
              دو ظاهر متفاوت داشتند. */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {courses.map((course) => {
            // BUG-41: «دسترسی کامل فعال» previously only checked membership.status —
            // an EXPIRED membership still showed the green badge. The shared
            // isMembershipLive() (status + live expiry date) closes that gap.
            const userHasAccess =
              currentUser?.role === 'admin' ||
              (membershipService.isMembershipLive(currentUser) &&
                (course.requiredTier === 'bronze' ||
                  (course.requiredTier === 'silver' && currentUser?.membership?.tier !== 'bronze') ||
                  (course.requiredTier === 'gold' && currentUser?.membership?.tier === 'gold')));

            // v1.2.6: کل کارت کلیک‌پذیر است (باز شدن صفحهٔ دوره) — دکمه‌های داخلی
            // با stopPropagation رفتار مستقل خود را حفظ می‌کنند.
            const openCourse = () => onNavigate('course_detail', { courseId: course.id });
            // v1.2.6: دکمهٔ پیش‌نمایش فقط وقتی معنا دارد که درسِ رایگان وجود دارد
            // (در حالت Real از freePreviewCount سرور؛ در دمو دوره‌ها پیش‌نمایش دارند)
            const hasFreePreview = isRealApiMode
              ? (course.freePreviewCount ?? 0) > 0
              : course.sections.some((s) => s.lessons.some((l) => l.isFreePreview)) || course.sections.length === 0;

            return (
              <div
                key={course.id}
                onClick={openCourse}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    openCourse();
                  }
                }}
                tabIndex={0}
                role="link"
                aria-label={`مشاهده دورهٔ ${course.title}`}
                className="snapp-card flex items-center gap-3 p-3 cursor-pointer focus-visible:ring-2 focus-visible:ring-amber-600 focus-visible:outline-none"
              >
                {/* Thumbnail */}
                <div className="relative w-[104px] h-[104px] shrink-0 rounded-2xl overflow-hidden bg-stone-100">
                  <img
                    src={course.coverImageUrl}
                    alt={course.title}
                    className="w-full h-full object-cover"
                    loading="lazy"
                  />
                  {/* Entitlement badge */}
                  <div className="absolute bottom-1.5 right-1.5 left-1.5 flex">
                    {userHasAccess ? (
                      <span className="bg-emerald-900/90 backdrop-blur-xs text-emerald-100 text-[9px] px-1.5 py-0.5 rounded-full font-bold shadow-xs truncate">
                        دسترسی فعال
                      </span>
                    ) : hasFreePreview ? (
                      <span className="flex items-center gap-0.5 bg-emerald-700/90 backdrop-blur-xs text-emerald-50 text-[9px] px-1.5 py-0.5 rounded-full font-bold shadow-xs">
                        <Sparkles className="w-2.5 h-2.5" />
                        پیش‌نمایش
                      </span>
                    ) : (
                      <span className="bg-black/60 backdrop-blur-xs text-white text-[9px] px-1.5 py-0.5 rounded-full font-medium shadow-xs truncate">
                        {course.requiredTier === 'gold'
                          ? 'اشتراک طلایی'
                          : course.requiredTier === 'silver'
                          ? 'اشتراک نقره‌ای'
                          : 'اشتراک برنزی'}
                      </span>
                    )}
                  </div>
                </div>

                {/* Body */}
                <div className="min-w-0 flex-1 flex flex-col justify-between py-0.5 self-stretch">
                  <div>
                    <h3 className="font-bold text-sm text-stone-900 leading-snug line-clamp-2">
                      {course.title}
                    </h3>
                    <p className="text-[11px] text-stone-500 mt-1 line-clamp-1">
                      {[course.level, course.category].filter(Boolean).join(' • ')}
                      {course.totalDurationHours > 0 && (
                        <span className="inline-flex items-center gap-1 mr-1">
                          <Clock className="w-3 h-3 text-stone-400" />
                          {course.totalDurationHours} ساعت
                        </span>
                      )}
                    </p>
                  </div>

                  <div className="flex items-center justify-between gap-2">
                    <span className="font-black text-sm text-amber-900 font-mono">
                      {course.priceToman === 0
                        ? 'رایگان'
                        : `${course.priceToman.toLocaleString('fa-IR')} تومان`}
                    </span>
                    <div className="flex items-center gap-1.5">
                      <span className="text-[11px] text-stone-500">
                        {course.totalLessonsCount.toLocaleString('fa-IR')} جلسه
                      </span>
                      {hasFreePreview && (
                        <button
                          onClick={(e) => {
                            e.stopPropagation();
                            onOpenLessonPreview(course);
                          }}
                          aria-label={`پیش‌نمایش رایگان دورهٔ ${course.title}`}
                          title="مشاهده پیش‌نمایش رایگان"
                          className="p-1.5 text-amber-800 hover:bg-amber-50 rounded-lg transition"
                        >
                          <Play className="w-3.5 h-3.5 fill-amber-800" />
                        </button>
                      )}
                      <ChevronLeft className="w-4 h-4 text-stone-400" />
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
          </div>
        </div>
      )}
    </div>
  );
};
