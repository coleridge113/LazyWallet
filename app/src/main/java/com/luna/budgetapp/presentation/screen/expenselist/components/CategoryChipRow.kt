package com.luna.budgetapp.presentation.screen.expenselist.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luna.budgetapp.R
import com.luna.budgetapp.common.Constants
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.presentation.model.color
import com.luna.budgetapp.presentation.screen.expenselist.model.CategoryChip
import com.luna.budgetapp.presentation.screen.utils.toWholePeso
import com.luna.budgetapp.ui.theme.LazyWalletTheme

@Composable
fun CategoryChipRow(
    profileName: String,
    chips: List<CategoryChip>,
    onOpenProfile: () -> Unit,
    onToggle: (Category) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "profile", contentType = "profile") {
            ProfileChip(name = profileName.ifEmpty { Constants.ALL }, onClick = onOpenProfile)
        }
        items(chips, key = { it.category.name }, contentType = { "chip" }) { chip ->
            CategoryTotalChip(chip = chip, onToggle = { onToggle(chip.category) })
        }
    }
}

@Composable
private fun ProfileChip(name: String, onClick: () -> Unit) {
    val description = stringResource(R.string.cd_category_profile, name)
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(start = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = name, style = MaterialTheme.typography.labelLarge)
        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun CategoryTotalChip(chip: CategoryChip, onToggle: () -> Unit) {
    val color = chip.category.color()
    val shape = RoundedCornerShape(18.dp)
    val name = chip.category.getDisplayName()
    val total = chip.total.toWholePeso()
    val borderColor = if (chip.selected) color else MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(shape)
            .background(if (chip.selected) color.copy(alpha = 0.20f) else androidx.compose.ui.graphics.Color.Transparent)
            .border(BorderStroke(1.dp, borderColor), shape)
            .toggleable(value = chip.selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .clearAndSetSemantics {
                contentDescription = "$name, $total"
                role = Role.Checkbox
                toggleableState = if (chip.selected) ToggleableState.On else ToggleableState.Off
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Spacer(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = name, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = total,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CategoryChipRowPreview() {
    LazyWalletTheme {
        Surface {
            CategoryChipRow(
                profileName = "All",
                chips = listOf(
                    CategoryChip(Category.FOOD, 112_000, true),
                    CategoryChip(Category.COMMUTE, 36_000, false),
                    CategoryChip(Category.LEISURE, 85_000, false)
                ),
                onOpenProfile = {},
                onToggle = {}
            )
        }
    }
}
