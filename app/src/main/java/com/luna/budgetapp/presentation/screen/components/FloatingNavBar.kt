package com.luna.budgetapp.presentation.screen.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luna.budgetapp.presentation.model.NavOptions
import com.luna.budgetapp.ui.theme.LazyWalletTheme

object FloatingNavDefaults {
    val BarHeight: Dp = 64.dp
    val BottomGap: Dp = 20.dp
    val SideMargin: Dp = 24.dp

    /** Bottom clearance for content under the capsule: bar + gap + 16dp breathing room. */
    val ContentPadding: Dp = BarHeight + BottomGap + 16.dp
}

/** Opaque capsule colour: primary at 12% composited over the screen background. */
fun floatingNavContainerColor(primary: Color, background: Color): Color =
    primary.copy(alpha = 0.12f).compositeOver(background)

private const val NAV_ANIMATION_MS = 250

/**
 * The floating pill navigation capsule. It does not position itself: the caller applies
 * [FloatingNavDefaults.SideMargin] and [FloatingNavDefaults.BottomGap].
 */
@Composable
fun FloatingNavBar(
    selectedItem: NavOptions,
    onSelect: (NavOptions) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(FloatingNavDefaults.BarHeight)
            .shadow(elevation = 12.dp, shape = CircleShape)
            .background(floatingNavContainerColor(scheme.primary, scheme.background), CircleShape)
            .border(1.dp, scheme.onSurface.copy(alpha = 0.08f), CircleShape)
            .selectableGroup()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavOptions.entries
            .filter { it != NavOptions.ANALYSIS }
            .forEach { option ->
                FloatingNavItem(
                    option = option,
                    selected = option == selectedItem,
                    onClick = { onSelect(option) }
                )
            }
    }
}

@Composable
private fun FloatingNavItem(
    option: NavOptions,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(option.labelRes)
    val pillColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = tween(NAV_ANIMATION_MS, easing = FastOutSlowInEasing),
        label = "navPill"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = tween(NAV_ANIMATION_MS, easing = FastOutSlowInEasing),
        label = "navContent"
    )
    val horizontalPadding by animateDpAsState(
        targetValue = if (selected) 16.dp else 12.dp,
        animationSpec = tween(NAV_ANIMATION_MS, easing = FastOutSlowInEasing),
        label = "navPillPadding"
    )

    // selectable first, then clearAndSetSemantics: it only wipes what sits after it (the
    // icon and label), so the role and selected state stay and TalkBack reads the name once.
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .animateContentSize(tween(NAV_ANIMATION_MS, easing = FastOutSlowInEasing))
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(pillColor)
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (selected) option.selectedIcon else option.unselectedIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            AnimatedVisibility(
                visible = selected,
                enter = expandHorizontally(tween(NAV_ANIMATION_MS, easing = FastOutSlowInEasing)) +
                    fadeIn(tween(NAV_ANIMATION_MS)),
                exit = shrinkHorizontally(tween(NAV_ANIMATION_MS, easing = FastOutSlowInEasing)) +
                    fadeOut(tween(NAV_ANIMATION_MS))
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF282828)
@Composable
private fun FloatingNavBarHomePreview() {
    LazyWalletTheme(darkTheme = true) {
        FloatingNavBar(selectedItem = NavOptions.HOME, onSelect = {}, modifier = Modifier.padding(24.dp))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF282828)
@Composable
private fun FloatingNavBarExpensesPreview() {
    LazyWalletTheme(darkTheme = true) {
        FloatingNavBar(selectedItem = NavOptions.LIST, onSelect = {}, modifier = Modifier.padding(24.dp))
    }
}
