package com.luna.budgetapp.presentation.screen.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.presentation.model.color
import com.luna.budgetapp.presentation.model.icon
import com.luna.budgetapp.ui.theme.LazyWalletTheme

@Composable
fun CategoryIconCircle(
    category: Category,
    size: Dp,
    modifier: Modifier = Modifier,
    iconSize: Dp = size * 0.5f
) {
    val color = category.color()
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = category.icon(),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CategoryIconCirclePreview() {
    LazyWalletTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Category.entries.forEach { CategoryIconCircle(it, size = 28.dp) }
        }
    }
}
