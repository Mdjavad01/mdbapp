# Changelog

Three products, three version numbers. They move independently — an app release
does not imply a plugin release — but the "Pairs with" column says what was
tested together.

Release assets: [GitHub Releases](https://github.com/Mdjavad01/mdbapp/releases).
Plugin history before 1.7.16, and web history before the import, are in
[`web/CHANGELOG.md`](web/CHANGELOG.md).

---

## Android app

| Version | Code | What changed |
|---|---|---|
| **1.7.11** | 31 | sign in with a password, for students outside Iran whose number cannot receive Iranian SMS: the login screen gains a «ورود با رمز عبور» tab next to the SMS code — identifier (phone with any country code, email or username) + the password set on the site, with a show/hide toggle. Same session and Bearer token as OTP; a wrong password is shown verbatim and never treated as an expired session |
| 1.7.10 | 30 | the payment callback parser now reads Zibal's parameters from every URL shape it has been seen to produce — inside the fragment, glued with `?`, or in the real query before `#` — so an in-app purchase always reaches «تایید پرداخت» instead of failing with an invalid callback token |
| 1.7.9 | 29 | the player now matches the web player: the video sits at the top and the course's lesson list («سرفصل‌ها») sits below it, so switching lessons no longer means leaving the player; the quality selector is a visible pill on the video («کیفیت: خودکار / ۷۲۰p / ۱۰۸۰p») and a choice pins that exact rendition (floor + ceiling) instead of only capping the maximum; the video frame follows the real aspect ratio, so portrait ۹:۱۶ courses get a taller box instead of a thin letterboxed strip. The «کد به‌محض رسیدن پیامک خودکار پر و تأیید می‌شود» hint is gone — the code never filled itself in the app |
| 1.7.8 | 28 | Iconsax icons everywhere (rounded, solid, local SVG on the web and VectorDrawables in the app — no icon font, no runtime package); courses have a single level, so the level chips and «سطح» labels are gone on both clients; the shop menu shows each category's children right on its card (نخ و نقشه‌ها is one tap under مواد اولیه) and the home rail's chips open shop categories; the OTP code fills itself from the SMS (SMS Retriever API) and auto-verifies like the web; login no longer mentions WordPress/Otino |
| 1.7.7 | 27 | the Snapp-like pass, mirrored with the web: shared `SnappCard` / `SnappChip` / `SnappSectionHeader`; the home page gains the shop rail with category chips (the web's `physical_products`), the featured rail and cards match the web, and the guide/pages list moves into a bottom-sheet «منو» — the web's MenuSheet. The app now ships the same three editorial guides as the web (about us, membership guide, FAQ) and opens them without a round-trip. The catalogue gains the web's search box and level chips, with a «پاک کردن فیلترها» empty state |
| 1.7.6 | 26 | dock parity with the web: the app gains the «عضویت» tab (خانه، دوره‌ها، فروشگاه، عضویت، داشبورد) — `PlansScreen` can now be shown as a tab, without its back arrow |
| 1.7.5 | 25 | the instructor card from the panel finally reaches the app (it has shown on the web since 1.5.7) — name, photo and bio, dropped entirely when the panel has no name. Plus single-course purchase in the app: the course screen offers «خرید این دوره» next to the subscription, using the same Zibal handshake and the same in-app payment WebView as the shop. The web has had this since 1.4.0; until now a user who wanted one course had no way to pay for it |
| 1.7.4 | 24 | store-ready: `compileSdk`/`targetSdk` 36 (Play rejects anything below Android 16 for new apps since 2026-08-31), which also moves AGP to 8.9.2 and Gradle to 8.11.1. Adds a signed-release workflow producing the APK for Bazaar and the AAB for Play, and `docs/PUBLISHING.md` |
| 1.7.3 | 23 | the palette comes from the panel: `GET /app-ui` → `theme` feeds `MdbTheme(brand = …)` through a `BrandViewModel`, so a recolour is a save in WordPress, not a release. A bad hex falls back anchor by anchor |
| 1.7.2 | 22 | HLS playback with a real quality menu: the renditions come from the manifest and are selected through the track selector, not by swapping URLs. MP4 keeps the old path |
| 1.7.1 | 21 | every request now carries `X-MDB-Client: android/<version>`, so the bridge can record whether a sale came from the app or the site |
| 1.7.0 | 20 | shop is a category menu → section page with breadcrumb, subcategory chips and paged products |
| 1.6.0 | 19 | data layer for `/shop/categories` + `/shop/catalog` (1800 products, paginated) |
| 1.5.0 | 18 | bottom bar follows the panel's `dock` switches; `/app-ui` fetched once behind a mutex; 20 MB disk cache for the three public endpoints |
| 1.4.0 | 17 | membership plans became a duration ladder (1/3/6/12 months) with a computed per-month price and saving badge; tier names gone from the UI |
| 1.3.0 | 16 | shop opened as menu → submenu instead of one long scroll |
| 1.2.0 | 15 | the site's palette (terracotta/saffron/cream) derived from four anchors, so a recolour is four numbers |
| 1.1.3 | 14 | in-app plans screen; SMS autofill; haptics on a wrong code; calmer, centred login field |
| 1.1.2 | 13 | the OTP field no longer locks after a wrong code; digit boxes fill left to right |
| 1.1.1 | 12 | course detail and checkout restyled — hero with price chip, lesson cards, gradient app bar |
| 1.1.0 | 11 | shop cards rebuilt to match the catalogue |
| 1.0.9 | 10 | home hero with a drawn kilim texture; deeper sections and guide list |
| 1.0.8 | 9 | catalogue: segmented filter and richer course cards |
| 1.0.7 | 8 | account: gradient profile hero, staggered sections, plan and order cards |
| 1.0.6 | 7 | login and OTP rebuilt: gradient header, shared primary action, six digit boxes over one hidden field |
| 1.0.5 | 6 | release signing from `keystore.properties`; tiled, drifting watermark on the player |
| 1.0.4 | 5 | subscriptions purchasable inside the app, same gateway as the shop |
| 1.0.3 | 4 | fixed the shop crash on duplicate list keys; rebuilt the hero layout; brand-gradient app bar on every tab |
| 1.0.2 | 3 | home tab driven by `/app-ui` and `/app-pages` |
| 1.0.1 | 2 | shop tab, shipping form, in-app Zibal payment; versioned APK filename |
| 1.0.0 | 1 | scaffold, auth, catalogue, course detail, player |

---

## WordPress plugin (`mrdastbaaf-bridge`)

| Version | What changed | Pairs with |
|---|---|---|
| **1.7.30** | `POST /auth/login` — sign in with a password for students outside Iran: `{identifier, password}` where the identifier is a phone (Iranian or foreign, any stored shape), email or username, checked with `wp_check_password` against the account's site password. Returns the same `{token, user}` as verify-otp and follows the same role guard (subscriber/customer only). Wrong credentials are a 400 `invalid_credentials` with one identical message for "no such user" and "wrong password"; 8 failures per identifier and 25 per IP in 15 minutes → 429. OTP is untouched | app 1.7.11 · web 1.8.9 |
| 1.7.29 | a paid order no longer sits at «در انتظار پرداخت»: `GET /me/orders` first asks Zibal about that user's pending orders older than 45 seconds (rate-limited by `updated_at`, max 3 per call), so opening the dashboard settles a payment whose browser callback was lost — no waiting for the 10-minute cron; and the verify core can now re-claim a `failed` order when the gateway's callback arrives late (an early 202 must not block the real payment). The verify endpoint logs a missing order / bad callback token, which it never did before |
| 1.7.28 | out-of-stock products no longer appear in the shop: the catalogue query (and the legacy `/shop/products` list) only returns `instock`/`onbackorder` products, and the shaper drops anything that slipped through. The filter is in the query so pagination counts stay correct |
| 1.7.27 | `menu.dock` gains `shop`: the app has always had a فروشگاه tab and the web did not, so on a phone you had to scroll the home page to reach products. The dock is now the same five items in both clients (خانه، دوره‌ها، فروشگاه، عضویت، داشبورد) and the panel can switch the shop tab off | app 1.7.6 · web 1.8.3 |
| 1.7.26 | fixes a sales blocker: the purchase validator only accepted products from the two hand-ticked panel lists, so anything the 1.8.0 catalogue showed could be added to the cart and then refused with «این محصول برای فروش در وب‌اپلیکیشن فعال نیست». Catalogue products (published, not hidden from catalog) are now purchasable, and an out-of-stock product is refused with its own message instead of an order being created | app 1.7.5 · web 1.8.2 |
| 1.7.25 | `zibal_track_id` gets a UNIQUE index, added by a guarded migration that refuses to ALTER when a duplicate already exists (a failed ALTER would leave the site with a bumped schema version and no index). The `?mrdapp` canvas view sends `X-Robots-Tag: noindex, nofollow` and carries the meta tag, so it cannot compete with the real product pages in search | app 1.7.4 · web 1.8.1 |
| 1.7.24 | fixes 1.7.23: `get_app_ui()` built its response array by hand and dropped the `theme` block that `get_defaults()` had just produced — so the colour fields saved fine and no client ever saw them. The block is now in the response, with `test-app-ui-theme.php` (11 cases) guarding it | app 1.7.3 · web 1.8.0 |
| 1.7.23 | `GET /app-ui` returns a `theme` block (primary/accent/canvas/success) and the settings page finally has the four colour fields for it — a recolour is a save in WordPress, not two releases. An invalid hex keeps the previous value instead of repainting the app | app 1.7.3 · web 1.8.0 |
| 1.7.21 | playback reports `videoType` (hls/mp4) and an HLS lesson returns no separate qualities; the PHP stream proxy is bypassed for HLS; the lesson form explains where `master.m3u8` goes | app 1.7.2 · web 1.6.0 |
| 1.7.20 | `source` column on orders (app/web), detected from `X-MDB-Client` or the OkHttp agent; `_mrdastbaaf_source` on WooCommerce orders; new «سفارش‌ها» screen with filters and CSV export; `created_at` index | app 1.7.1 |
| 1.7.19 | receipt status tabs sit in a card; fixed column widths so the table stops scrolling sideways | app 1.7.0 |
| 1.7.18 | receipt page uses the full width; the category cache key includes the plugin version, so a release takes effect immediately | app 1.7.0 |
| 1.7.17 | the course category is excluded from the shop tree | app 1.7.0 |
| 1.7.16 | `GET /shop/categories` (tree, `parent`, `count`, 10-minute transient) and `GET /shop/catalog` (24 products per page) — the shop for 1800 products | app 1.7.0 |
| 1.7.15 | *imported from the team repository* — shop products, plans, manual receipts, playback | app 1.0.0 |

---

## Web app (PWA)

| Version | What changed |
|---|---|
| **1.8.9** | the login modal gains a «ورود با رمز عبور» tab beside «کد تایید پیامکی» — identifier (phone with any country code, email or username) and the site password, with a show/hide toggle and a note pointing to the site's account page for a forgotten password. It calls `POST /auth/login` and builds the session exactly like OTP; in demo mode the tab is hidden. Built for students outside Iran whose number cannot receive SMS |
| 1.8.8 | the courses section is a dark «سرفصل‌های دوره‌ها» panel in the home hero's palette: a stats strip (courses / sessions / hours), a glass search pill, and each course as an accordion card with a gold icon tile, «X جلسه · مدت · قیمت» and a chevron. Opening a course reads its syllabus (`GET /courses/by-id/{productId}`, cached) and lists the sessions — numbered circle, title, duration, a «رایگان» chip on preview lessons that plays that exact lesson, plus «مشاهدهٔ دوره» and «پیش‌نمایش رایگان». Access badge comes from the same live-membership/owned rules as before |
| 1.8.7 | the Zibal callback is recognised in every URL shape — the parser now merges the fragment query with the real query before `#` (Zibal's `trackId`/`success` can land there while our `orderId`/`cb_token` stay in the hash). That mismatch is what left a paid order at «در انتظار پرداخت»: the callback looked incomplete and was silently dropped. A dashboard with a pending order re-reads `/me/orders` twice (6s and 15s) so a payment that settles late flips to «تکمیل شده» without a manual refresh |
| 1.8.6 | Iconsax icons (local SVG components, same shapes as the app's drawables); courses have one level — the level chips and «سطح» labels are gone, the catalogue keeps only the search box; the shop is «فروشگاه مستر دستباف» (was دست‌بافت‌ها) and its menu cards carry the child categories as chips (نخ و نقشه‌ها one tap under مواد اولیه); the home shop chips open shop categories instead of filtering featured items; the OTP modal fills itself via WebOTP where the browser supports it, and its subtitle no longer mentions WordPress/Otino |
| 1.8.5 | the Snapp-like design language shared with the app: `.snapp-card` (white, 20px corners, hairline border, soft shadow, press feedback), `.snapp-chip` (pill filter chips; active = brand fill), `.snapp-rail` (horizontal snap rail). The catalogue's big vertical cards become the app's row cards (104px thumbnail, title, meta, price, lessons, chevron) in a 1/2-column grid, with `CategoryChips` for the level filter; the shop and the home rails use the same card and chip |
| 1.8.4 | the featured courses on the home page are a horizontal snap carousel (270px cards, swipeable) instead of a vertical grid — the same interaction the app's LazyRow has. Plus the first step of the Snapp-like polish |
| 1.8.3 | the mobile dock gets the فروشگاه tab the app always had — same five items, same order, same labels. Older bridges that do not send the key still show the tab (inserted after دوره‌ها); a tab the owner switched off stays off. Dock items tighten slightly when there are five |
| 1.8.2 | the course price was read from `priceToman`, which the bridge never sends — it sends `price`. Every course therefore had a price of 0, and since «خرید این دوره» requires a positive price, the button never appeared on the site. Now reads `price` (with `priceToman` still winning if present) |
| 1.8.1 | the palette actually scales: the whole amber and emerald scales are re-derived from the four panel anchors, so every button, link, chip, border and heading follows a recolour — no component knows a hex value. Button labels flip to dark when the primary is light, and brand-coloured text is darkened until it passes 4.5:1 (7:1 for headings). The default palette renders byte-identically to 1.8.0 |
| 1.8.0 | the shop is a real catalogue: `#/shop` is a category menu → section page with breadcrumb, subcategory chips and 24 products per page from `GET /shop/categories` + `GET /shop/catalog` — so a new WooCommerce product shows up on the site without being hand-ticked. Membership lost the برنزی/نقرهای table and shows duration plans with a per-month price and a saving badge, like the app. The palette now comes from the panel as CSS variables |
| 1.7.3 | network-stall retries and a visibility resume in the player |
| 1.7.2 | the black screen was `canPlayType` lying about HLS — hls.js now runs whenever it is supported; `#/debug` player self-test added |
| 1.7.0–1.7.1 | hls.js player with a quality menu built from the manifest, and the playback error overlay that names the real reason |
| 1.6.0 | the player uses hls.js for `videoType: hls` and builds its quality menu from the manifest; Safari keeps native playback and no menu. **First change to the web app in this repository** — it now diverges from upstream, see below |
| 1.5.7 | imported from `mrdb` at `0e310d4` — mobile login bottom-sheet, instructor avatar, receipt image upload |

From 1.6.0 the web app is **ahead of upstream** (`mrdb` is still at 1.5.7), so
`tools/sync-from-team.sh` skips it instead of overwriting. Those changes have to
go upstream before the two can be reconciled. The rest of the history is in
[`web/CHANGELOG.md`](web/CHANGELOG.md).
