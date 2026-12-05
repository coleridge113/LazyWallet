package com.luna.budgetapp.presentation.screen.budgetdetails.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luna.budgetapp.R
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.presentation.model.color
import com.luna.budgetapp.presentation.model.icon
import com.luna.budgetapp.presentation.screen.budgetdetails.model.CategorySpend
import com.luna.budgetapp.presentation.screen.budgetdetails.model.Hero
import com.luna.budgetapp.presentation.screen.budgetdetails.model.barGeometry
import com.luna.budgetapp.presentation.screen.budgetdetails.model.hero
import com.luna.budgetapp.presentation.screen.budgetdetails.model.toWholePeso
import com.luna.budgetapp.presentation.screen.budgetdetails.model.visibleIcons
import com.luna.budgetapp.ui.theme.LazyWalletTheme
import kotlin.math.roundToInt

private val BarHeight = 28.dp
private val MarkerHeight = 36.dp
private val MarkerWidth = 2.dp
private val SegmentGap = 2.dp
private val IconSize = 18.dp
private val MinIconSegment = 20.dp
private const val AnimMillis = 300

/**
 * Budget details summary: the hero line ("₱68 left of ₱500"), a stacked bar of spend per category,
 * the category icons under their segments, and a "now" tick (current period) or a "limit" marker (overspent).
 */
@Composable
fun BudgetSummaryBar(
    limit: Long,
    spent: Long,
    categorySpend: List<CategorySpend>,
    paceFraction: Float?,
    modifier: Modifier = Modifier,
) {
    val hero = hero(limit, spent)
    val geometry = barGeometry(limit, spent, categorySpend, paceFraction)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        HeroLine(hero)
        Spacer(Modifier.height(20.dp))
        StackedBar(
            spend = categorySpend,
            segments = geometry.segments,
            tick = geometry.tick,
            limitMarker = geometry.limitMarker
        )
    }
}

@Composable
private fun HeroLine(hero: Hero) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Bottom) {
        AnimatedContent(
            targetState = hero,
            transitionSpec = { fadeIn(tween(AnimMillis)) togetherWith fadeOut(tween(AnimMillis)) },
            label = "hero",
            modifier = Modifier.alignByBaseline()
        ) { h ->
            Text(
                text = if (h.over) stringResource(R.string.budget_summary_over, h.amountPesos.toWholePeso())
                else h.amountPesos.toWholePeso(),
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = if (h.over) colors.error else colors.onSurface
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (hero.over) stringResource(R.string.budget_summary_limit_of, hero.limitPesos.toWholePeso())
            else stringResource(R.string.budget_summary_left_of, hero.limitPesos.toWholePeso()),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.alignByBaseline()
        )
    }
}

@Composable
private fun StackedBar(
    spend: List<CategorySpend>,
    segments: List<Float>,
    tick: Float?,
    limitMarker: Float?,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // Animate each category's fraction, keyed by category so a changing set doesn't mix them up.
    val animated = spend.mapIndexed { i, s ->
        key(s.category) {
            val f by animateFloatAsState(segments[i], tween(AnimMillis), label = "segment")
            f
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val barWidthPx = with(density) { maxWidth.toPx() }
        val gapPx = with(density) { SegmentGap.toPx() }
        // Segments share the width left after the gaps between them.
        val usable = (barWidthPx - gapPx * (animated.size - 1).coerceAtLeast(0)).coerceAtLeast(0f)
        val widths = animated.map { it * usable }
        val starts = widths.runningFold(0f) { x, w -> x + w + gapPx }.dropLast(1)
        val centers = starts.zip(widths) { s, w -> s + w / 2 }
        val shownIcons = with(density) {
            visibleIcons(centers, widths, MinIconSegment.toPx(), IconSize.toPx())
        }
        val marker: Pair<Float, Boolean>? = when {
            limitMarker != null -> limitMarker * barWidthPx to true
            tick != null -> tick * barWidthPx to false
            else -> null
        }

        Column {
            // Label above the marker ("now" or "limit"); the row keeps its height so the bar doesn't jump.
            Box(Modifier.fillMaxWidth().height(18.dp)) {
                if (marker != null) {
                    val (x, isLimit) = marker
                    Text(
                        text = stringResource(if (isLimit) R.string.budget_summary_limit else R.string.budget_summary_now),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLimit) colors.error else colors.onSurfaceVariant,
                        modifier = Modifier.centeredAt(x, barWidthPx)
                    )
                }
            }
            val track = colors.onSurface.copy(alpha = 0.15f)
            val markerColor = if (marker?.second == true) colors.error else colors.onSurface
            val segmentColors = spend.map { it.category.color() }
            Canvas(Modifier.fillMaxWidth().height(MarkerHeight)) {
                val barTop = (size.height - BarHeight.toPx()) / 2
                val radius = BarHeight.toPx() / 2
                val barPath = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = 0f, top = barTop, right = size.width, bottom = barTop + BarHeight.toPx(),
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    )
                }
                clipPath(barPath) {
                    drawRect(track, topLeft = Offset(0f, barTop), size = Size(size.width, BarHeight.toPx()))
                    widths.forEachIndexed { i, w ->
                        if (w > 0f) {
                            drawRect(
                                segmentColors[i],
                                topLeft = Offset(starts[i], barTop),
                                size = Size(w, BarHeight.toPx())
                            )
                        }
                    }
                }
                if (marker != null) {
                    val w = MarkerWidth.toPx()
                    val x = marker.first.coerceIn(w / 2, size.width - w / 2)
                    drawRect(markerColor, topLeft = Offset(x - w / 2, 0f), size = Size(w, size.height))
                }
            }
            if (spend.isNotEmpty()) {
                Spacer(Modifier.height(6.dp - (MarkerHeight - BarHeight) / 2))
                Box(Modifier.fillMaxWidth().height(IconSize)) {
                    spend.forEachIndexed { i, s ->
                        if (i in shownIcons) {
                            Icon(
                                imageVector = s.category.icon(),
                                contentDescription = null,
                                tint = s.category.color(),
                                modifier = Modifier
                                    .size(IconSize)
                                    .centeredAt(centers[i], barWidthPx)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Places this element horizontally centred on [x] (px), kept inside [0, maxX]. */
private fun Modifier.centeredAt(x: Float, maxX: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    val left = (x - placeable.width / 2f).coerceIn(0f, (maxX - placeable.width).coerceAtLeast(0f))
    layout(placeable.width, placeable.height) { placeable.place(left.roundToInt(), 0) }
}

@Composable
private fun SummaryPreview(content: @Composable () -> Unit) {
    LazyWalletTheme { Surface(color = MaterialTheme.colorScheme.surface) { content() } }
}

private val PreviewSpend = listOf(
    CategorySpend(Category.FOOD, 25000),
    CategorySpend(Category.BEVERAGE, 14000),
    CategorySpend(Category.COMMUTE, 4200),
)

@Preview
@Composable
private fun BudgetSummaryTodayPreview() = SummaryPreview {
    BudgetSummaryBar(limit = 50000, spent = 43200, categorySpend = PreviewSpend, paceFraction = 0.75f)
}

@Preview
@Composable
private fun BudgetSummaryOverspentPreview() = SummaryPreview {
    BudgetSummaryBar(
        limit = 50000,
        spent = 62000,
        categorySpend = listOf(
            CategorySpend(Category.FOOD, 38000),
            CategorySpend(Category.BEVERAGE, 14000),
            CategorySpend(Category.COMMUTE, 10000),
        ),
        paceFraction = 0.5f
    )
}

@Preview
@Composable
private fun BudgetSummaryPastPreview() = SummaryPreview {
    BudgetSummaryBar(limit = 50000, spent = 43200, categorySpend = PreviewSpend, paceFraction = null)
}
