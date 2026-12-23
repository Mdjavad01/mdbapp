/**
 * @file views/CatalogueView.tsx
 * @description Course catalogue — v1.8.8: dark «سرفصل‌های دوره‌ها» panel
 *
 * همان زبان بصریِ هیروی خانه (شبقیقهٔ کهربایی/سنگی + بافت نقطه‌ای) و همان ساختار
 * بخش دوره‌های پنل آموزشی: نوار آمار، جستجو و آکاردئون دوره‌ها — هر دوره یک
 * کارت شیشه‌ای با کاشی آیکن طلایی، عنوان، «X جلسه · Y ساعت» و فلش بازشدن؛ با باز
 * شدن، فهرست جلسه‌ها (شمارهٔ دایره‌ای، عنوان، مدت، نشان پیش‌نمایش رایگان) از
 * جزئیات دوره خوانده و نشان داده می‌شود.
 *
 * داده: GET /courses فهرست را بدون درس‌ها می‌دهد (lessonsCount/duration دارد)، پس
 * جلسه‌ها فقط وقتی دوره باز می‌شود از GET /courses/by-id/{productId} (getCourseById)
 * یک‌بار گرفته و کش می‌شوند. در دمو sections همان اول موجود است و درخواستی زده
 * نمی‌شود.
 */

import React, { useState, useEffect, useRef, useMemo, useCallback } from 'react';
import {
  Search,
  BookOpen,
  Clock,
  Play,
  X,
  AlertTriangle,
  Sparkles,
  ChevronDown,
  ArrowLeft,
  CheckCircle,
} from '../components/icons/Iconsax';
import { Course, CourseCategory, Lesson, UserProfile } from '../types';
import { courseService } from '../services/courseService';
import { membershipService } from '../services/membershipService';
import { isRealApiMode } from '../services/apiClient';
import { useOnlineRefetch } from '../hooks/useOnlineRefetch';
import { formatDurationFa } from '../utils/format';

interface CatalogueViewProps {
  initialCategory?: CourseCategory | 'all';
  onNavigate: (view: string, param?: any) => void;
  /** v1.8.8: درس اختیاری — ردیف‌های «پیش‌نمایش رایگان» همان درس را پخش می‌کنند */
  onOpenLessonPreview: (course: Course, lesson?: Lesson) => void;
  currentUser: UserProfile | null;
}

interface DetailEntry {
  status: 'loading' | 'ready' | 'error';
  course?: Course;
}

const fa = (n: number): string => n.toLocaleString('fa-IR');

/** مدت دوره به دقیقه — سرور `duration` (دقیقه) می‌دهد؛ دمو فقط totalDurationHours دارد. */
const courseMinutes = (course: Course): number => {
  const durationMinutes = course.durationMinutes ?? 0;
  if (durationMinutes > 0) return durationMinutes;
  const hours = course.totalDurationHours ?? 0;
  return hours > 0 ? Math.round(hours * 60) : 0;
};

const flatLessons = (course: Course | null | undefined): Lesson[] =>
  course ? course.sections.flatMap((s) => s.lessons) : [];

export const CatalogueView: React.FC<CatalogueViewProps> = ({
  initialCategory = 'all',
  onNavigate,
  onOpenLessonPreview,
  currentUser,
}) => {
  const [courses, setCourses] = useState<Course[]>([]);
  const [searchTerm, setSearchTerm] = useState('');
  // selectedCategory فقط برای سازگاری لینک‌های عمیق قدیمی (#/catalogue?cat=…)
  // نگه داشته می‌شود و رابط کاربری ندارد (v1.2.8: دسته‌بندی حذف شد).
  const [selectedCategory, setSelectedCategory] = useState<CourseCategory | 'all'>(initialCategory);
  const [isLoading, setIsLoading] = useState(true);
  // BUG-42: explicit error state + retry tick (the old effect had no catch →
  // an rejected getCourses left the spinner spinning forever)
  const [loadError, setLoadError] = useState(false);
  const [reloadTick, setReloadTick] = useState(0);
  const requestSeqRef = useRef(0);

  // v1.8.8: آکاردئون — فقط یک دوره باز است؛ جزئیات (جلسه‌ها) با اولین بازشدن کش می‌شود
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [details, setDetails] = useState<Record<string, DetailEntry>>({});

  // DEV-2 follow-up: keep the address bar in sync so a filtered view is
  // copy/share-able (deep link format matches App's serializeRoute exactly:
  // #/catalogue?cat=…). history.replaceState — not pushState — so Back still
  // leaves the catalogue entirely and no popstate echo is fired.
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

  // BUG-42: 300ms debounce + request counter (stale responses dropped) + catch →
  // error card with retry.
  useEffect(() => {
    const myRequest = ++requestSeqRef.current;
    const timer = window.setTimeout(() => {
      setIsLoading(true);
      setLoadError(false);
      courseService
        .getCourses({
          category: selectedCategory,
          searchTerm,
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
  }, [selectedCategory, searchTerm, reloadTick]);

  // v1.3.0 — بازگشت اتصال → یک refetch بی‌صدا وقتی آخرین بار خطا خورده بود
  useOnlineRefetch(loadError, () => setReloadTick((t) => t + 1));

  // دورهٔ بازشده با تغییر جستجو از فهرست حذف شد → بسته می‌شود
  useEffect(() => {
    if (expandedId && !isLoading && !courses.some((c) => c.id === expandedId)) {
      setExpandedId(null);
    }
  }, [courses, isLoading, expandedId]);

  const loadDetail = useCallback((courseId: string) => {
    setDetails((prev) => ({ ...prev, [courseId]: { status: 'loading' } }));
    courseService
      .getCourseById(courseId)
      .then((full) => {
        if (full && flatLessons(full).length > 0) {
          setDetails((prev) => ({ ...prev, [courseId]: { status: 'ready', course: full } }));
        } else {
          setDetails((prev) => ({ ...prev, [courseId]: { status: 'error' } }));
        }
      })
      .catch(() => {
        setDetails((prev) => ({ ...prev, [courseId]: { status: 'error' } }));
      });
  }, []);

  const toggleCourse = (course: Course) => {
    if (expandedId === course.id) {
      setExpandedId(null);
      return;
    }
    setExpandedId(course.id);
    // فهرست واقعی درس‌ها را ندارد؛ جلسه‌ها فقط در دمو از همان اول در sections هستند
    const inline = flatLessons(course).length;
    if (inline === 0 && !details[course.id]) {
      loadDetail(course.id);
    }
  };

  const userHasAccess = useCallback(
    (course: Course): boolean => {
      if (currentUser?.role === 'admin') return true;
      if (course.owned === true) return true;
      if (!membershipService.isMembershipLive(currentUser)) return false;
      const tier = currentUser?.membership?.tier;
      return (
        course.requiredTier === 'bronze' ||
        (course.requiredTier === 'silver' && tier !== 'bronze') ||
        (course.requiredTier === 'gold' && tier === 'gold')
      );
    },
    [currentUser]
  );

  const totals = useMemo(() => {
    let lessons = 0;
    let minutes = 0;
    for (const c of courses) {
      lessons += c.totalLessonsCount || 0;
      minutes += courseMinutes(c);
    }
    return { courses: courses.length, lessons, hours: Math.round(minutes / 60) };
  }, [courses]);

  return (
    <div className="max-w-5xl mx-auto px-4 pt-4 pb-24">
      {/* پنل تیرهٔ «سرفصل‌های دوره‌ها» — هم‌خانوادهٔ هیروی خانه و پنل آموزشی */}
      <section className="relative overflow-hidden rounded-3xl border border-amber-800/40 bg-gradient-to-br from-amber-950 via-stone-900 to-amber-900 text-white shadow-xl">
        {/* بافت نقطه‌ای و هالهٔ کهربایی */}
        <div className="pointer-events-none absolute inset-0 opacity-[0.13] bg-[radial-gradient(#fbbf24_1px,transparent_1px)] [background-size:20px_20px]" />
        <div className="pointer-events-none absolute -right-20 -top-24 h-72 w-72 rounded-full bg-amber-600/25 blur-3xl" />
        <div className="pointer-events-none absolute -left-24 bottom-0 h-64 w-64 rounded-full bg-amber-800/20 blur-3xl" />

        <div className="relative z-10 space-y-5 p-4 sm:p-8">
          {/* سربرگ */}
          <div className="space-y-2.5">
            <span className="inline-flex items-center gap-1.5 rounded-full border border-amber-500/40 bg-amber-500/10 px-3 py-1 text-[11px] font-semibold text-amber-200">
              <Sparkles className="h-3.5 w-3.5 text-amber-300" />
              کتابخانهٔ آموزش
            </span>
            <div className="min-w-0">
                <div className="flex items-center gap-2.5">
                  <h1 className="text-xl font-black leading-tight text-amber-50 sm:text-3xl">
                    سرفصل‌های دوره‌ها
                  </h1>
                  <span className="mt-1 h-1 w-7 shrink-0 rounded-full bg-amber-400 sm:w-9" aria-hidden="true" />
                </div>
                <p className="mt-1.5 text-xs leading-relaxed text-stone-300/90 sm:text-sm">
                  روی هر دوره بزن تا فهرست جلسه‌ها، مدت و پیش‌نمایش رایگانش را ببینی.
                </p>
              </div>
          </div>

          {/* نوار آمار */}
          <div className="grid grid-cols-3 overflow-hidden rounded-2xl border border-white/10 bg-white/[0.04] backdrop-blur-sm">
            <StatCell
              icon={<BookOpen className="h-4 w-4" />}
              value={isLoading ? '…' : fa(totals.courses)}
              label="دورهٔ آموزشی"
            />
            <StatCell
              icon={<Play className="h-4 w-4" />}
              value={isLoading ? '…' : fa(totals.lessons)}
              label="جلسهٔ آموزشی"
            />
            <StatCell
              icon={<Clock className="h-4 w-4" />}
              value={isLoading ? '…' : totals.hours > 0 ? fa(totals.hours) : '—'}
              label="ساعت آموزش"
            />
          </div>

          {/* جستجو — v1.8.6: تنها فیلترِ کاتالوگ جستجو است (سطح آموزشی حذف شد) */}
          <div className="relative">
            <input
              type="text"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="جستجو در سرفصل‌ها و جلسات…"
              aria-label="جستجو در دوره‌ها"
              className="min-h-12 w-full rounded-2xl border border-white/10 bg-white/[0.05] py-3 pl-10 pr-11 text-xs text-amber-50 placeholder-stone-400 transition focus:border-amber-500/60 focus:bg-white/[0.08] focus:outline-none focus:ring-2 focus:ring-amber-500/20 sm:text-sm"
            />
            <Search className="absolute right-4 top-4 h-4 w-4 text-amber-300/80" />
            {searchTerm && (
              <button
                onClick={() => setSearchTerm('')}
                aria-label="پاک کردن جستجو"
                className="absolute left-3 top-3 grid h-6 w-6 place-items-center rounded-lg text-stone-400 transition hover:bg-white/10 hover:text-amber-200"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            )}
          </div>

          {/* بدنه: بارگذاری / خطا / خالی / فهرست آکاردئونی */}
          {isLoading ? (
            <div className="space-y-2.5" aria-busy="true">
              {[0, 1, 2, 3].map((i) => (
                <div
                  key={i}
                  className="flex animate-pulse items-center gap-3 rounded-2xl border border-white/10 bg-white/[0.04] p-3.5"
                >
                  <div className="h-11 w-11 shrink-0 rounded-xl bg-white/[0.07]" />
                  <div className="min-w-0 flex-1 space-y-2">
                    <div className="h-3.5 w-2/3 rounded-full bg-white/[0.09]" />
                    <div className="h-2.5 w-1/3 rounded-full bg-white/[0.06]" />
                  </div>
                </div>
              ))}
              <p className="pt-1 text-center text-[11px] text-stone-400">در حال بارگذاری دوره‌ها…</p>
            </div>
          ) : loadError ? (
            // BUG-42: rejection is no longer an infinite spinner — error card + retry
            <div className="rounded-2xl border border-white/10 bg-white/[0.04] px-4 py-10 text-center">
              <AlertTriangle className="mx-auto h-10 w-10 text-amber-400" />
              <h3 className="mt-3 text-sm font-bold text-amber-50">بارگذاری دوره‌ها با خطا مواجه شد</h3>
              <p className="mt-1 text-xs text-stone-400">لطفاً اتصال خود را بررسی کنید و دوباره تلاش کنید.</p>
              <button
                onClick={() => setReloadTick((t) => t + 1)}
                className="mt-4 inline-flex min-h-11 items-center gap-1.5 rounded-xl bg-amber-500 px-5 py-2.5 text-xs font-extrabold text-stone-950 transition hover:bg-amber-400"
              >
                تلاش مجدد
              </button>
            </div>
          ) : courses.length === 0 ? (
            <div className="rounded-2xl border border-white/10 bg-white/[0.04] px-4 py-10 text-center">
              <BookOpen className="mx-auto h-10 w-10 text-stone-500" />
              <h3 className="mt-3 text-sm font-bold text-amber-50">هیچ دوره‌ای با این مشخصات یافت نشد</h3>
              <p className="mt-1 text-xs text-stone-400">عبارت جستجو را تغییر دهید.</p>
              <button
                onClick={() => {
                  setSearchTerm('');
                  setSelectedCategory('all');
                }}
                className="mt-3 text-xs font-semibold text-amber-300 underline underline-offset-4 hover:text-amber-200"
              >
                پاک کردن فیلترها
              </button>
            </div>
          ) : (
            <div className="space-y-2.5">
              <p className="px-1 text-[11px] text-stone-400">{fa(courses.length)} دوره یافت شد</p>

              {courses.map((course) => {
                const open = expandedId === course.id;
                const inline = flatLessons(course);
                const detail = details[course.id];
                const lessons = inline.length > 0 ? inline : flatLessons(detail?.course);
                const access = userHasAccess(course);
                const hasFreePreview = isRealApiMode
                  ? (course.freePreviewCount ?? 0) > 0 || lessons.some((l) => l.isFreePreview)
                  : lessons.some((l) => l.isFreePreview) || course.sections.length === 0;
                const durationLabel = formatDurationFa(courseMinutes(course));
                const panelId = `course-syllabus-${course.id}`;

                return (
                  <div
                    key={course.id}
                    className={`overflow-hidden rounded-2xl border backdrop-blur-sm transition ${
                      open
                        ? 'border-amber-500/40 bg-white/[0.07] shadow-[0_18px_40px_-24px_rgba(245,158,11,0.55)]'
                        : 'border-white/10 bg-white/[0.04] hover:border-amber-500/25 hover:bg-white/[0.06]'
                    }`}
                  >
                    {/* ردیف دوره — کل ردیف باز/بسته می‌کند */}
                    <button
                      type="button"
                      onClick={() => toggleCourse(course)}
                      aria-expanded={open}
                      aria-controls={panelId}
                      className="flex w-full items-center gap-3 p-3.5 text-right focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-400/60"
                    >
                      <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl border border-amber-500/30 bg-gradient-to-br from-amber-400/25 to-amber-600/10 text-amber-300">
                        <BookOpen className="h-5 w-5" />
                      </span>

                      <span className="min-w-0 flex-1">
                        <span className="block text-sm font-extrabold leading-snug text-amber-50 sm:text-[15px]">
                          {course.title}
                        </span>
                        <span className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-[11px] text-stone-400">
                          <span>{fa(course.totalLessonsCount || lessons.length)} جلسه</span>
                          {durationLabel && (
                            <>
                              <span className="text-stone-600">·</span>
                              <span>{durationLabel}</span>
                            </>
                          )}
                          {access ? (
                            <span className="inline-flex items-center gap-1 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-2 py-0.5 text-[10px] font-bold text-emerald-300">
                              <CheckCircle className="h-3 w-3" />
                              دسترسی فعال
                            </span>
                          ) : course.priceToman === 0 ? (
                            <span className="font-bold text-amber-300">رایگان</span>
                          ) : (
                            <>
                              <span className="text-stone-600">·</span>
                              <span className="font-mono font-bold text-amber-300">
                                {fa(course.priceToman)} تومان
                              </span>
                            </>
                          )}
                          {!access && hasFreePreview && (
                            <span className="rounded-full border border-amber-500/30 bg-amber-500/10 px-2 py-0.5 text-[10px] font-bold text-amber-200">
                              پیش‌نمایش رایگان
                            </span>
                          )}
                        </span>
                      </span>

                      <span
                        className={`grid h-8 w-8 shrink-0 place-items-center rounded-lg border transition ${
                          open
                            ? 'border-amber-500/40 bg-amber-500/15 text-amber-300'
                            : 'border-white/10 text-stone-400'
                        }`}
                        aria-hidden="true"
                      >
                        <ChevronDown className={`h-4 w-4 transition-transform duration-200 ${open ? 'rotate-180' : ''}`} />
                      </span>
                    </button>

                    {/* سرفصل‌ها — با باز شدن، جلسه‌ها از جزئیات دوره */}
                    {open && (
                      <div id={panelId} className="border-t border-white/10 px-3.5 pb-3.5 pt-3">
                        {detail?.status === 'loading' ? (
                          <div className="space-y-1.5" aria-busy="true">
                            {[0, 1, 2, 3, 4].map((i) => (
                              <div key={i} className="flex animate-pulse items-center gap-2.5 rounded-xl px-2 py-1.5">
                                <div className="h-7 w-7 shrink-0 rounded-full bg-white/[0.07]" />
                                <div className="h-3 flex-1 rounded-full bg-white/[0.07]" />
                                <div className="h-2.5 w-12 rounded-full bg-white/[0.05]" />
                              </div>
                            ))}
                            <p className="pt-1 text-center text-[11px] text-stone-400">در حال خواندن سرفصل‌ها…</p>
                          </div>
                        ) : detail?.status === 'error' && lessons.length === 0 ? (
                          <div className="rounded-xl border border-white/10 bg-white/[0.03] px-3 py-5 text-center">
                            <p className="text-xs text-stone-300">خواندن سرفصل‌های این دوره ممکن نشد.</p>
                            <button
                              onClick={() => loadDetail(course.id)}
                              className="mt-2 text-xs font-bold text-amber-300 underline underline-offset-4 hover:text-amber-200"
                            >
                              تلاش مجدد
                            </button>
                          </div>
                        ) : lessons.length === 0 ? (
                          <p className="rounded-xl border border-white/10 bg-white/[0.03] px-3 py-5 text-center text-xs text-stone-400">
                            هنوز جلسه‌ای برای این دوره ثبت نشده است.
                          </p>
                        ) : (
                          <>
                            <div className="mb-1.5 flex items-center justify-between px-1">
                              <span className="text-[11px] font-bold text-amber-200/90">سرفصل‌های دوره</span>
                              <span className="text-[11px] text-stone-400">{fa(lessons.length)} جلسه</span>
                            </div>

                            <ol className="space-y-0.5">
                              {lessons.map((lesson, index) => {
                                const durLabel = formatDurationFa(lesson.durationMinutes);
                                const canPreview = lesson.isFreePreview;
                                return (
                                  <li key={lesson.id}>
                                    <div
                                      className={`flex items-center gap-2.5 rounded-xl px-2 py-2 ${
                                        canPreview ? 'cursor-pointer hover:bg-white/[0.06]' : ''
                                      }`}
                                      onClick={
                                        canPreview
                                          ? () => onOpenLessonPreview(detail?.course ?? course, lesson)
                                          : undefined
                                      }
                                      role={canPreview ? 'button' : undefined}
                                      tabIndex={canPreview ? 0 : undefined}
                                      onKeyDown={
                                        canPreview
                                          ? (e) => {
                                              if (e.key === 'Enter' || e.key === ' ') {
                                                e.preventDefault();
                                                onOpenLessonPreview(detail?.course ?? course, lesson);
                                              }
                                            }
                                          : undefined
                                      }
                                    >
                                      <span className="grid h-7 w-7 shrink-0 place-items-center rounded-full border border-white/10 bg-white/[0.06] font-mono text-[11px] font-bold text-amber-200">
                                        {fa(index + 1)}
                                      </span>
                                      <span className="min-w-0 flex-1 text-xs leading-snug text-stone-200">
                                        {lesson.title}
                                      </span>
                                      {canPreview && (
                                        <span className="inline-flex shrink-0 items-center gap-1 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-1.5 py-0.5 text-[10px] font-bold text-emerald-300">
                                          <Play className="h-2.5 w-2.5 fill-emerald-300" />
                                          رایگان
                                        </span>
                                      )}
                                      {durLabel && (
                                        <span className="shrink-0 font-mono text-[10px] text-stone-400">
                                          {durLabel}
                                        </span>
                                      )}
                                    </div>
                                  </li>
                                );
                              })}
                            </ol>

                            <div className="mt-3 flex flex-wrap items-center gap-2">
                              <button
                                onClick={() => onNavigate('course_detail', { courseId: course.id })}
                                className="inline-flex min-h-11 flex-1 items-center justify-center gap-1.5 rounded-xl bg-amber-500 px-4 text-xs font-extrabold text-stone-950 transition hover:bg-amber-400"
                              >
                                مشاهدهٔ دوره و شروع یادگیری
                                <ArrowLeft className="h-4 w-4" />
                              </button>
                              {hasFreePreview && (
                                <button
                                  onClick={() => onOpenLessonPreview(detail?.course ?? course)}
                                  className="inline-flex min-h-11 items-center justify-center gap-1.5 rounded-xl border border-amber-500/40 bg-amber-500/10 px-4 text-xs font-bold text-amber-200 transition hover:bg-amber-500/20"
                                >
                                  <Play className="h-3.5 w-3.5" />
                                  پیش‌نمایش رایگان
                                </button>
                              )}
                            </div>
                          </>
                        )}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </section>
    </div>
  );
};

// ── قطعه‌ها ────────────────────────────────────────────────────────────────

const StatCell: React.FC<{ icon: React.ReactNode; value: string; label: string }> = ({
  icon,
  value,
  label,
}) => (
  <div className="flex flex-col items-center gap-1 px-2 py-3 text-center [&:not(:last-child)]:border-e [&:not(:last-child)]:border-white/10">
    <span className="grid h-8 w-8 place-items-center rounded-lg border border-amber-500/30 bg-amber-500/10 text-amber-300">
      {icon}
    </span>
    <span className="font-mono text-base font-black text-amber-50 sm:text-lg">{value}</span>
    <span className="text-[10px] text-stone-400 sm:text-[11px]">{label}</span>
  </div>
);
