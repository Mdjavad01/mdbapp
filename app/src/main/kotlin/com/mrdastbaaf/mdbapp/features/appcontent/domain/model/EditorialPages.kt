package com.mrdastbaaf.mdbapp.features.appcontent.domain.model

/**
 * v1.7.7 — the three editorial guides the web ships inside its bundle.
 *
 * Why bundled and not fetched: on the web these pages are *not* WordPress pages
 * (`adminService.getEditorialPageBySlug` reads them from the bundled data, even
 * in Real-API mode) — the owner's WordPress pages go through `/app-pages`
 * instead, and the app already renders those. Bundling the same three guides is
 * what makes the app's menu sheet list the same entries as the site's: about us,
 * the membership guide, and the FAQ. `membership` is not here — it switches to
 * the plans tab.
 *
 * The text is copied verbatim from `web/src/data/mockData.ts`
 * (`INITIAL_EDITORIAL_PAGES`); if the site's copy changes, update both.
 */
object EditorialPages {

    data class Page(
        val id: String,
        val title: String,
        val updatedAtJalali: String,
        val body: String,
    )

    private val pages: List<Page> = listOf(
        Page(
            id = "about-us",
            title = "درباره مستر دستباف (mrdastbaaf.com)",
            updatedAtJalali = "۱۴۰۵/۰۷/۱۰",
            body = """
                مستر دستباف حاصل بیش از دو دهه تجربه عملی در کارگاه‌های سنتی قالی‌بافی و دغدغه حفظ و اشاعه هنرهای فراموش‌شده اصیل ایرانی است. ما باور داریم که هنر دست، تنها یک مهارت فنی نیست؛ بلکه شکلی ناب از آرامش، خلاقیت و خودکفایی پایدار است.

                در این آکادمی، با بهره‌گیری از ویدیوهای باکیفیت و ساختارمند، پیچیده‌ترین مفاهیم چله‌کشی، گره‌زنی، نقشه‌خوانی و رنگرزی را به گونه‌ای آموزش می‌دهیم که هر هنرجو در هر کجای ایران یا جهان بتواند با یک دار کوچک خانگی، اثری شایسته خلق کند.

                سیستم آموزشی مستر دستباف با الهام از آموزش‌های استاد-شاگردی طراحی شده تا هنرجویان گام به گام تا مرحله استادی و خلق ارزش هدایت شوند.
            """.trimIndent(),
        ),
        Page(
            id = "guide-membership",
            title = "راهنمای خرید اشتراک و تمدید دستی",
            updatedAtJalali = "۱۴۰۵/۰۷/۱۵",
            body = """
                در مستر دستباف، دسترسی به درس‌های ویدئویی از طریق «عضویت دستی» فراهم می‌شود.

                نکات مهم پیرامون پلن‌های عضویت:

                ۱. تمدید کاملاً دستی است: هیچ‌گونه برداشت خودکار از حساب بانکی شما انجام نمی‌شود. پس از پایان مهلت اشتراک، در صورت تمایل می‌توانید اشتراک جدید خریداری کنید.

                ۲. دو روش پرداخت معتبر:

                - درگاه اینترنتی زیبال (Zibal): فعال‌سازی آنی پس از تایید سروری تراکنش.

                - کارت به کارت / حواله پایا: ثبت شماره پیگیری و تصویر فیش؛ تایید نهایی پس از بررسی کارشناسان پشتیبانی ظرف ۲ الی ۶ ساعت کاری.

                ۳. دسترسی به درس‌ها بر اساس سطح اشتراک: دوره‌های مقدماتی با اشتراک برنزی، دوره‌های متوسط با نقره‌ای و تمام دوره‌های پیشرفته با اشتراک طلایی در دسترس خواهند بود.
            """.trimIndent(),
        ),
        Page(
            id = "faq",
            title = "پرسش‌های متداول هنرجویان",
            updatedAtJalali = "۱۴۰۵/۰۷/۱۸",
            body = """
                ۱. آیا بدون داشتن سابقه قبلی می‌توانم قالی‌بافی را یاد بگیرم؟
                بله، دوره‌های مقدماتی مستر دستباف با این فرض طراحی شده‌اند که شما هیچ پیش‌زمینه‌ای ندارید و از نحوه در دست گرفتن قلاب و بستن دار شروع می‌کنید.

                ۲. ابزار و مواد اولیه را از کجا تهیه کنیم؟
                در جلسه اول هر دوره، لیست کامل ابزارها به همراه ابعاد دقیق معرفی می‌شود. همچنین هنرجویان اشتراک طلایی بسته هدیه الیاف و نخ چله دریافت می‌کنند.

                ۳. آیا امکان دانلود مستقیم فایل‌های ویدیویی به صورت فایل خام وجود دارد؟
                خیر؛ به منظور صیانت از حقوق مادی و معنوی اساتید و جلوگیری از انتشار غیرقانونی، ویدیوها منحصراً در پلیر تحت وب پلتفرم با واترمارک اختصاصی شناسه هنرجو نمایش داده می‌شوند.

                ۴. آیا می‌توانم هم‌زمان روی گوشی و تبلت ویدیوها را تماشا کنم؟
                بله، با ورود از طریق شماره موبایل ثبت‌نامی خود به پلتفرم می‌توانید در تمامی دستگاه‌های هوشمند خود به محتوا دسترسی داشته باشید.
            """.trimIndent(),
        ),
    )

    fun find(id: String): Page? = pages.firstOrNull { it.id == id.trim() }
}
