package com.mrdastbaaf.mdbapp.features.appcontent.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mrdastbaaf.mdbapp.R
import com.mrdastbaaf.mdbapp.core.ui.component.AsyncStateView
import com.mrdastbaaf.mdbapp.core.ui.component.BrandTopAppBar
import com.mrdastbaaf.mdbapp.core.ui.component.KilimPattern
import com.mrdastbaaf.mdbapp.core.ui.component.SnappCard
import com.mrdastbaaf.mdbapp.core.ui.component.SnappChip
import com.mrdastbaaf.mdbapp.core.ui.component.SnappSectionHeader
import com.mrdastbaaf.mdbapp.core.ui.state.UiState
import com.mrdastbaaf.mdbapp.core.ui.theme.BrandGradient
import com.mrdastbaaf.mdbapp.core.ui.theme.LocalBrand
import com.mrdastbaaf.mdbapp.core.ui.theme.Spacing
import com.mrdastbaaf.mdbapp.core.util.PersianFormat
import com.mrdastbaaf.mdbapp.features.appcontent.domain.model.AppGuide
import com.mrdastbaaf.mdbapp.features.appcontent.domain.model.AppPage
import com.mrdastbaaf.mdbapp.features.appcontent.domain.model.Hero
import com.mrdastbaaf.mdbapp.features.appcontent.domain.model.Instructor
import com.mrdastbaaf.mdbapp.features.catalogue.domain.model.Course
import com.mrdastbaaf.mdbapp.features.shop.domain.model.ShopCatalog
import com.mrdastbaaf.mdbapp.features.shop.domain.model.ShopProduct

/**
 * The landing screen — the one that has to look like the product.
 *
 * The hero is the brand gradient with a drawn kilim lattice over it. A carpet
 * photograph was the obvious idea and the wrong one: it is busy exactly where
 * the headline needs quiet, it fights dark mode, and it would add a megabyte to
 * the APK for something a Canvas draws in a few hundred bytes.
 *
 * All copy comes from `GET /app-ui`, so the owner can change the headline, the
 * CTAs and the featured list without a release. The layout is fixed.
 *
 * v1.7.7 — the page now follows the web section by section:
 *  - hero (same copy),
 *  - «دوره‌های برگزیده» as a horizontal snap rail (same as the web's .snapp-rail),
 *  - «محصولات» as category chips + a product rail (the web's physical_products),
 *  - the instructor card,
 *  - and the guide/pages list moved into a bottom-sheet «منو» — the web has had
 *    that sheet since 1.2.6; the app used to print the pages as a card on the
 *    home page instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: UiState<HomeUiState>,
    isOffline: Boolean,
    onRetry: () -> Unit,
    onOpenCourse: (Int) -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenGuide: (String) -> Unit,
    onOpenProduct: (Int) -> Unit,
    onBrowseCourses: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenPlans: () -> Unit,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    var showMenu by remember { mutableStateOf(false) }
    val home = (state as? UiState.Success)?.data

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = stringResource(R.string.home_title),
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.home_menu_open),
                        )
                    }
                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_retry),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        AsyncStateView(
            state = state,
            isOffline = isOffline,
            onRetry = onRetry,
            emptyMessage = stringResource(R.string.home_empty),
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
        ) { homeState ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = Spacing.lg),
            ) {
                homeState.hero?.let { hero ->
                    item(key = "hero") {
                        Reveal(entered, index = 0) {
                            HeroCard(
                                hero = hero,
                                onPrimary = onBrowseCourses,
                                onSecondary = onOpenPlans,
                            )
                        }
                    }
                }

                if (homeState.featured.isNotEmpty()) {
                    item(key = "featured-title") {
                        Reveal(entered, index = 1) {
                            SnappSectionHeader(
                                title = homeState.featuredTitle
                                    ?: stringResource(R.string.home_featured_fallback),
                                subtitle = homeState.featuredSubtitle,
                                actionLabel = stringResource(R.string.home_see_all),
                                onAction = onBrowseCourses,
                            )
                        }
                    }
                    item(key = "featured-row") {
                        FeaturedRow(
                            courses = homeState.featured,
                            onOpenCourse = onOpenCourse,
                        )
                    }
                }

                // v1.7.7 — «محصولات»: the web's physical_products section. The
                // category chips filter the rail by the product's categories,
                // exactly as the web derives them from featured × categories.
                val shop = homeState.shop
                if (homeState.shopEnabled && shop != null && shop.featured.isNotEmpty()) {
                    item(key = "shop-title") {
                        Reveal(entered, index = 2) {
                            SnappSectionHeader(
                                title = homeState.shopTitle
                                    ?: stringResource(R.string.home_shop_fallback),
                                subtitle = homeState.shopSubtitle,
                                actionLabel = stringResource(R.string.home_see_all),
                                onAction = onOpenShop,
                            )
                        }
                    }
                    item(key = "shop-row") {
                        ShopRail(shop = shop, onOpenProduct = onOpenProduct)
                    }
                }

                // v1.7.5: the instructor card the web has had since 1.5.7.
                homeState.instructor?.let { instructor ->
                    item(key = "instructor") {
                        Reveal(entered, index = 3) {
                            InstructorCard(instructor)
                        }
                    }
                }
            }
        }
    }

    // v1.7.7 — the «منو» sheet: guides (about us, membership guide, FAQ, plans)
    // and the site's pages, the same two lists the web's MenuSheet shows.
    if (showMenu) {
        HomeMenuSheet(
            guides = home?.guides.orEmpty(),
            pages = home?.pages.orEmpty(),
            onDismiss = { showMenu = false },
            onOpenGuide = { key ->
                showMenu = false
                onOpenGuide(key)
            },
            onOpenPage = { pageId ->
                showMenu = false
                onOpenPage(pageId)
            },
        )
    }
}

// ── Menu sheet ──────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeMenuSheet(
    guides: List<AppGuide>,
    pages: List<AppPage>,
    onDismiss: () -> Unit,
    onOpenGuide: (String) -> Unit,
    onOpenPage: (String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.home_menu_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = Spacing.xs),
            )

            if (guides.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.home_menu_guides),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                guides.forEach { guide ->
                    MenuRow(
                        icon = guideIcon(guide.key),
                        label = guide.label,
                        badge = null,
                        onClick = { onOpenGuide(guide.key) },
                    )
                }
            }

            if (pages.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.home_menu_pages),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
                pages.forEach { page ->
                    MenuRow(
                        icon = Icons.Filled.List,
                        label = page.title,
                        badge = if (page.access == "members") {
                            stringResource(R.string.home_menu_members_badge)
                        } else {
                            null
                        },
                        onClick = { onOpenPage(page.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    badge: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.sm, vertical = Spacing.sm + Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f))
                    .padding(horizontal = Spacing.sm, vertical = 2.dp),
            )
        }
    }
}

private fun guideIcon(key: String): ImageVector = when (key) {
    "membership" -> Icons.Filled.Star
    "guide-membership" -> Icons.Filled.Lock
    "faq" -> Icons.Filled.List
    else -> Icons.Filled.Info
}

// ── Featured courses rail ───────────────────────────────────────────────────

@Composable
private fun FeaturedRow(courses: List<Course>, onOpenCourse: (Int) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // Positional keys: the panel's curated id list can repeat a course, and
        // a duplicate key is a crash.
        itemsIndexed(items = courses) { _, course ->
            FeaturedCourseCard(
                course = course,
                onClick = course.productId?.let { id -> { onOpenCourse(id) } },
            )
        }
    }
}

@Composable
private fun FeaturedCourseCard(course: Course, onClick: (() -> Unit)?) {
    SnappCard(
        modifier = Modifier.width(236.dp),
        onClick = onClick,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                course.imageUrl?.let { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(Spacing.sm + Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        course.owned -> stringResource(R.string.catalogue_owned)
                        course.priceToman == 0L -> stringResource(R.string.catalogue_free)
                        else -> PersianFormat.formatToman(course.priceToman)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ── Shop rail (the web's physical_products section) ─────────────────────────

@Composable
private fun ShopRail(shop: ShopCatalog, onOpenProduct: (Int) -> Unit) {
    val featuredIds = remember(shop.featured) { shop.featured.map { it.id }.toSet() }
    val categoryNames = remember(shop, featuredIds) {
        shop.categories
            .filter { category -> category.products.any { it.id in featuredIds } }
            .map { it.name }
            .distinct()
    }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val visible = remember(shop.featured, selectedCategory) {
        val selected = selectedCategory
        if (selected == null) {
            shop.featured
        } else {
            shop.featured.filter { product ->
                shop.categories.any { category ->
                    category.name == selected && category.products.any { it.id == product.id }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (categoryNames.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                item(key = "all") {
                    SnappChip(
                        text = stringResource(R.string.shop_all_chip),
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                    )
                }
                items(items = categoryNames, key = { it }) { name ->
                    SnappChip(
                        text = name,
                        selected = selectedCategory == name,
                        onClick = { selectedCategory = name },
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            Text(
                text = stringResource(R.string.shop_cat_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                itemsIndexed(items = visible, key = { _, product -> product.id }) { _, product ->
                    ShopProductCard(
                        product = product,
                        onClick = { onOpenProduct(product.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShopProductCard(product: ShopProduct, onClick: () -> Unit) {
    SnappCard(
        modifier = Modifier.width(148.dp),
        onClick = onClick,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                val image = product.imageUrl
                if (image != null) {
                    AsyncImage(
                        model = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = product.title.take(1),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            Column(
                modifier = Modifier.padding(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = product.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = PersianFormat.formatToman(product.priceToman),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

// ── Instructor ──────────────────────────────────────────────────────────────

/**
 * The teacher, as the panel describes them.
 *
 * Photo is optional on purpose: the panel may only have a name, and an empty
 * grey circle reads as a broken image — the initial letter is the honest
 * fallback.
 */
@Composable
private fun InstructorCard(instructor: Instructor) {
    SnappCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val photo = instructor.photoUrl
            if (!photo.isNullOrBlank()) {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = instructor.name.take(1),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = instructor.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (instructor.bio.isNotEmpty()) {
                    Text(
                        text = instructor.bio,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun Reveal(visible: Boolean, index: Int, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 300, delayMillis = index * 70)) +
            slideInVertically(tween(durationMillis = 380, delayMillis = index * 70)) { it / 12 },
    ) {
        content()
    }
}

// ── Hero ────────────────────────────────────────────────────────────────────

@Composable
private fun HeroCard(
    hero: Hero,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
            .clip(RoundedCornerShape(28.dp))
            .background(BrandGradient),
    ) {
        // Texture, then depth. Both are drawn behind the content and neither
        // animates, so the hero costs one frame.
        KilimPattern(modifier = Modifier.matchParentSize(), alpha = 0.13f)

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.14f),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (hero.badgeText.isNotBlank()) {
                Text(
                    text = hero.badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .padding(horizontal = Spacing.sm, vertical = 4.dp),
                )
            }

            Text(
                text = hero.headline,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                lineHeight = 38.sp,
            )

            if (hero.subheadline.isNotBlank()) {
                Text(
                    text = hero.subheadline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    lineHeight = 22.sp,
                )
            }

            Spacer(Modifier.height(Spacing.xs))

            // Stacked, full width: side by side, a long Persian CTA collapses
            // into a one-letter-per-line sliver.
            Button(
                onClick = onPrimary,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = LocalBrand.current.primary,
                ),
            ) {
                Text(
                    text = hero.ctaPrimaryText.ifBlank {
                        stringResource(R.string.home_cta_courses)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (hero.ctaSecondaryText.isNotBlank()) {
                OutlinedButton(
                    onClick = onSecondary,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) {
                    Text(
                        text = hero.ctaSecondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (hero.stats.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    hero.stats.forEachIndexed { index, stat ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(30.dp)
                                    .background(Color.White.copy(alpha = 0.18f)),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = Spacing.sm),
                        ) {
                            Text(
                                text = PersianFormat.toPersianDigits(stat.value),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stat.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
