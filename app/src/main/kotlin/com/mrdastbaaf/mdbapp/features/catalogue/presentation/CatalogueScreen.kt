package com.mrdastbaaf.mdbapp.features.catalogue.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mrdastbaaf.mdbapp.R
import com.mrdastbaaf.mdbapp.core.ui.component.AsyncStateView
import com.mrdastbaaf.mdbapp.core.ui.component.BrandTopAppBar
import com.mrdastbaaf.mdbapp.core.ui.component.SnappCard
import com.mrdastbaaf.mdbapp.core.ui.component.SnappChip
import com.mrdastbaaf.mdbapp.core.ui.state.UiState
import com.mrdastbaaf.mdbapp.core.ui.theme.MdbTheme
import com.mrdastbaaf.mdbapp.core.ui.theme.Spacing
import com.mrdastbaaf.mdbapp.core.util.PersianFormat
import com.mrdastbaaf.mdbapp.features.catalogue.domain.model.Course

/** The levels the bridge reports; anything else falls under «همه سطوح». */
private val LEVELS = listOf("مقدماتی", "متوسط", "پیشرفته")

/**
 * The course list.
 *
 * A segmented control rather than two chips: the choice is binary and permanent,
 * and a segmented control says "one of these two" without the extra chrome two
 * separate chips carry.
 *
 * v1.7.7 — the web's catalogue also has a search box and a level chip row, and
 * its cards are the same row cards this screen draws (thumbnail, title, meta,
 * price, chevron). Both clients now show the same three things in the same
 * order: search, level chips, results.
 */
@Composable
fun CatalogueScreen(
    state: CatalogueUiState,
    isOffline: Boolean,
    onModeSelected: (CatalogueMode) -> Unit,
    onQueryChange: (String) -> Unit,
    onLevelSelected: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    onOpenCourse: (Int) -> Unit,
) {
    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = stringResource(R.string.catalogue_title),
                actions = {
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
        ) {
            ModeSelector(
                selected = state.mode,
                onSelect = onModeSelected,
            )

            SearchAndFilter(
                query = state.query,
                level = state.level,
                onQueryChange = onQueryChange,
                onLevelSelected = onLevelSelected,
            )

            AsyncStateView(
                state = state.courses,
                // Without the weight the Box inside AsyncStateView is measured
                // with an unbounded height inside this Column and collapses.
                modifier = Modifier.weight(1f),
                isOffline = isOffline,
                onRetry = onRetry,
                emptyMessage = when (state.mode) {
                    CatalogueMode.ALL -> stringResource(R.string.catalogue_empty_all)
                    CatalogueMode.MINE -> stringResource(R.string.catalogue_empty_mine)
                },
            ) { courses ->
                if (courses.isEmpty()) {
                    EmptyResult(
                        mode = state.mode,
                        filtered = state.query.isNotBlank() || state.level != null,
                        onClearFilters = onClearFilters,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = Spacing.md,
                            end = Spacing.md,
                            top = Spacing.sm,
                            bottom = Spacing.lg,
                        ),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        item(key = "count") {
                            Text(
                                text = stringResource(
                                    R.string.catalogue_results_count,
                                    PersianFormat.formatNumber(courses.size.toLong()),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(items = courses, key = { it.id }) { course ->
                            CourseCard(
                                course = course,
                                // No product id means the detail route cannot be
                                // built; better a card that does not respond than a
                                // tap that lands on a 404.
                                onClick = course.productId?.let { id -> { onOpenCourse(id) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSelector(
    selected: CatalogueMode,
    onSelect: (CatalogueMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
    ) {
        Segment(
            label = stringResource(R.string.catalogue_tab_all),
            selected = selected == CatalogueMode.ALL,
            onClick = { onSelect(CatalogueMode.ALL) },
        )
        Segment(
            label = stringResource(R.string.catalogue_tab_mine),
            selected = selected == CatalogueMode.MINE,
            onClick = { onSelect(CatalogueMode.MINE) },
        )
    }
}

@Composable
private fun RowScope.Segment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "segment-bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 220),
        label = "segment-fg",
    )

    Box(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** The search box and level chips — the same two controls the web catalogue has. */
@Composable
private fun SearchAndFilter(
    query: String,
    level: String?,
    onQueryChange: (String) -> Unit,
    onLevelSelected: (String?) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = {
                Text(
                    text = stringResource(R.string.catalogue_search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.catalogue_search_clear),
                        )
                    }
                }
            } else {
                null
            },
            textStyle = MaterialTheme.typography.bodyMedium,
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            item(key = "all") {
                SnappChip(
                    text = stringResource(R.string.catalogue_level_all),
                    selected = level == null,
                    onClick = { onLevelSelected(null) },
                )
            }
            items(items = LEVELS, key = { it }) { lvl ->
                SnappChip(
                    text = lvl,
                    selected = level == lvl,
                    onClick = { onLevelSelected(lvl) },
                )
            }
        }
    }
}

@Composable
private fun EmptyResult(
    mode: CatalogueMode,
    filtered: Boolean,
    onClearFilters: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.md),
        contentAlignment = Alignment.TopCenter,
    ) {
        SnappCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = if (filtered) {
                        stringResource(R.string.catalogue_empty_filter)
                    } else {
                        when (mode) {
                            CatalogueMode.ALL -> stringResource(R.string.catalogue_empty_all)
                            CatalogueMode.MINE -> stringResource(R.string.catalogue_empty_mine)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (filtered) {
                    Text(
                        text = stringResource(R.string.catalogue_clear_filters),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onClearFilters)
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseCard(course: Course, onClick: (() -> Unit)?) {
    SnappCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.sm + Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm + Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CourseThumbnail(course)

            Column(
                modifier = Modifier.weight(1f),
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

                val meta = courseMeta(course)
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PriceLabel(course)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stringResource(
                            R.string.catalogue_lessons_count,
                            PersianFormat.formatNumber(course.lessonsCount.toLong()),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun CourseThumbnail(course: Course) {
    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val imageUrl = course.imageUrl
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = stringResource(R.string.catalogue_placeholder),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // One badge, in priority order: owned beats free-preview, because a
        // bought course is the more useful fact about it.
        val badge = when {
            course.owned -> stringResource(R.string.catalogue_owned) to MaterialTheme.colorScheme.primary
            course.freePreviewCount > 0 -> stringResource(
                R.string.catalogue_free_preview_badge,
                PersianFormat.formatNumber(course.freePreviewCount.toLong()),
            ) to MaterialTheme.colorScheme.tertiary
            else -> null
        }

        badge?.let { (text, color) ->
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun PriceLabel(course: Course) {
    val text: String
    val color = when {
        course.owned -> {
            text = stringResource(R.string.catalogue_owned)
            MaterialTheme.colorScheme.primary
        }

        course.priceToman == 0L -> {
            text = stringResource(R.string.catalogue_free)
            MaterialTheme.colorScheme.tertiary
        }

        else -> {
            text = PersianFormat.formatToman(course.priceToman)
            MaterialTheme.colorScheme.onSurface
        }
    }

    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = color,
        fontWeight = FontWeight.Bold,
    )
}

/** `مقدماتی • ۸ ساعت` — whichever parts the server actually supplied. */
private fun courseMeta(course: Course): String = buildList {
    course.level?.let(::add)
    course.category?.let(::add)
    if (course.durationMinutes > 0) {
        add(PersianFormat.formatDurationMinutes(course.durationMinutes))
    }
}.joinToString(separator = " • ")

// ── Previews ────────────────────────────────────────────────────────────────

private val PreviewCourses = listOf(
    Course(
        id = "gelim-bafi",
        productId = 123,
        title = "گلیم‌بافی مقدماتی — از نخ تا نقشه",
        description = "دورهٔ آغازین گلیم‌بافی",
        imageUrl = null,
        category = "دوره‌های آموزشی",
        level = "مقدماتی",
        lessonsCount = 24,
        durationMinutes = 480,
        priceToman = 1_850_000,
        freePreviewCount = 3,
        owned = false,
    ),
    Course(
        id = "serme-bafi",
        productId = 124,
        title = "سرمه‌بافی پیشرفته",
        description = "دورهٔ پیشرفته",
        imageUrl = null,
        category = "دوره‌های آموزشی",
        level = "پیشرفته",
        lessonsCount = 18,
        durationMinutes = 360,
        priceToman = 0,
        freePreviewCount = 2,
        owned = true,
    ),
)

@Preview(name = "کاتالوگ", showBackground = true, locale = "fa")
@Composable
private fun CataloguePreview() {
    MdbTheme {
        CatalogueScreen(
            state = CatalogueUiState(
                mode = CatalogueMode.ALL,
                courses = UiState.Success(PreviewCourses),
            ),
            isOffline = false,
            onModeSelected = {},
            onQueryChange = {},
            onLevelSelected = {},
            onClearFilters = {},
            onRetry = {},
            onOpenCourse = {},
        )
    }
}
