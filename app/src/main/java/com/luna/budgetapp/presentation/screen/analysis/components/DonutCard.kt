package com.luna.budgetapp.presentation.screen.analysis.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luna.budgetapp.R
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.presentation.model.color
import com.luna.budgetapp.presentation.model.icon
import com.luna.budgetapp.presentation.screen.analysis.model.CategorySlice
import com.luna.budgetapp.presentation.screen.analysis.model.DonutState
import com.luna.budgetapp.presentation.screen.components.CategoryIconCircle
import com.luna.budgetapp.presentation.screen.utils.toPeso
import com.luna.budgetapp.presentation.screen.utils.toWholePeso
import com.luna.budgetapp.ui.theme.LazyWalletTheme

private val DonutSize = 200.dp
private val StrokeWidth = 24.dp
private val SelectedStrokeWidth = 30.dp
private const val GapDegrees = 2f
private const val MinSweepDegrees = 1f

@Composable
fun DonutCard(
    state: DonutState,
    periodLabel: String?,
    onToggle: (Category) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Donut(
                state = state,
                onToggle = onToggle,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            if (showLegend(state)) {
                Spacer(Modifier.size(16.dp))
                DonutLegend(state = state, onToggle = onToggle)
            }
        }
        if (periodLabel != null) {
            Text(
                text = periodLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 8.dp)
            )
        }
        if (state.selected != null) {
            TextButton(
                onClick = onClear,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 8.dp, y = (-8).dp)
            ) {
                Text(stringResource(R.string.analysis_donut_clear))
            }
        }
    }
}

/** An empty period with a kept selection still lists that category (₱0, 0%) so it can be cleared. */
internal fun showLegend(state: DonutState): Boolean = state.slices.isNotEmpty()

@Composable
private fun Donut(
    state: DonutState,
    onToggle: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slices = state.slices
    val isEmpty = state.periodTotal <= 0L || slices.none { it.amount > 0 }
    val inspection = LocalInspectionMode.current
    val drawnKey = slices.filter { it.amount > 0 }.map { it.category to it.amount }
    val progress = remember(drawnKey) { Animatable(if (inspection) 1f else 0f) }
    LaunchedEffect(drawnKey) {
        if (!inspection) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
        }
    }

    val emptyRingColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.20f)
    val fractions = slices.map { if (isEmpty) 0f else it.amount.toFloat() / state.periodTotal }
    val currentSlices by rememberUpdatedState(slices)
    val currentOnToggle by rememberUpdatedState(onToggle)
    val selectedStrokeWidthPx = with(LocalDensity.current) {
        SelectedStrokeWidth.toPx()
    }

    Box(modifier = modifier.size(DonutSize), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .size(DonutSize)
                .clearAndSetSemantics { }
                .pointerInput(fractions) {
                    detectTapGestures { offset ->
                        val index = sliceIndexAt(
                            offset.x, offset.y,
                            size.width.toFloat(), size.height.toFloat(),
                            selectedStrokeWidthPx, fractions
                        )
                        if (index != null) currentSlices.getOrNull(index)?.let { currentOnToggle(it.category) }
                    }
                }
        ) {
            val outer = size.minDimension / 2f
            val ringRadius = outer - SelectedStrokeWidth.toPx() / 2f
            val topLeft = Offset(outer - ringRadius, outer - ringRadius)
            val arcSize = Size(ringRadius * 2, ringRadius * 2)

            if (isEmpty) {
                drawArc(
                    color = emptyRingColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.value,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = StrokeWidth.toPx())
                )
                return@Canvas
            }

            val drawnCount = slices.count { it.amount > 0 }
            val gap = if (drawnCount > 1) GapDegrees else 0f
            // Floored slices (raw arc narrower than the floor) are drawn last, centred on their raw
            // arc, so the neighbouring slice cannot cover them where they are hit-tested.
            val floored = mutableListOf<() -> Unit>()
            var startAngle = -90f
            slices.forEachIndexed { index, slice ->
                if (slice.amount <= 0) return@forEachIndexed
                val rawSweep = fractions[index] * 360f * progress.value
                val sweep = if (drawnCount > 1) {
                    // The 1-degree floor only applies once the sweep-in has finished.
                    val gapped = rawSweep - gap
                    if (progress.value >= 1f) gapped.coerceAtLeast(MinSweepDegrees) else gapped.coerceAtLeast(0f)
                } else {
                    rawSweep
                }
                val isSelected = slice.category == state.selected
                val dimmed = state.selected != null && !isSelected
                val rawStart = startAngle
                val isFloored = drawnCount > 1 && sweep > rawSweep - gap
                val drawStart = if (isFloored) rawStart + rawSweep / 2f - sweep / 2f else rawStart + gap / 2f
                val draw = {
                    drawArc(
                        color = slice.category.color().copy(alpha = if (dimmed) 0.45f else 1f),
                        startAngle = drawStart,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = (if (isSelected) SelectedStrokeWidth else StrokeWidth).toPx()
                        )
                    )
                }
                if (isFloored) floored += draw else draw()
                startAngle += rawSweep
            }
            floored.forEach { it() }
        }
        DonutCentre(state)
    }
}

@Composable
private fun DonutCentre(state: DonutState) {
    val selectedSlice = state.slices.firstOrNull { it.category == state.selected }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (selectedSlice != null) {
            Icon(
                imageVector = selectedSlice.category.icon(),
                contentDescription = null,
                tint = selectedSlice.category.color(),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = selectedSlice.amount.toPeso(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(
                    R.string.analysis_donut_centre_caption,
                    selectedSlice.category.getDisplayName(),
                    selectedSlice.percent
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = stringResource(R.string.analysis_donut_total),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = state.periodTotal.toPeso(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DonutLegend(state: DonutState, onToggle: (Category) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        state.slices.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                pair.forEach { slice ->
                    LegendItem(
                        slice = slice,
                        selected = slice.category == state.selected,
                        onToggle = { onToggle(slice.category) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LegendItem(
    slice: CategorySlice,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = slice.category.getDisplayName()
    val amount = slice.amount.toWholePeso()
    val description = stringResource(R.string.cd_donut_legend_item, name, amount, slice.percent)
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) slice.category.color().copy(alpha = 0.20f) else Color.Transparent)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        CategoryIconCircle(category = slice.category, size = 28.dp)
        Column {
            Text(text = name, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = stringResource(R.string.analysis_donut_legend_caption, amount, slice.percent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val previewSlices = listOf(
    CategorySlice(Category.FOOD, 112_000, 44),
    CategorySlice(Category.BEVERAGE, 56_000, 22),
    CategorySlice(Category.DATE, 52_000, 20),
    CategorySlice(Category.COMMUTE, 35_000, 14),
)

@Preview(showBackground = true)
@Composable
private fun DonutCardPreview() {
    LazyWalletTheme {
        DonutCard(DonutState(255_000, previewSlices, null), "This week", {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun DonutCardSelectedPreview() {
    LazyWalletTheme {
        DonutCard(DonutState(255_000, previewSlices, Category.FOOD), "This week", {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun DonutCardEmptyPreview() {
    LazyWalletTheme {
        DonutCard(DonutState(), "This week", {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun DonutCardSingleSlicePreview() {
    LazyWalletTheme {
        DonutCard(
            DonutState(112_000, listOf(CategorySlice(Category.FOOD, 112_000, 100)), null),
            "This week", {}, {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DonutCardZeroSelectedPreview() {
    LazyWalletTheme {
        DonutCard(
            DonutState(255_000, previewSlices + CategorySlice(Category.BILLS, 0, 0), Category.BILLS),
            "This week", {}, {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DonutCardEmptyKeptSelectionPreview() {
    LazyWalletTheme {
        DonutCard(
            DonutState(0, listOf(CategorySlice(Category.FOOD, 0, 0)), Category.FOOD),
            "This week", {}, {}
        )
    }
}
