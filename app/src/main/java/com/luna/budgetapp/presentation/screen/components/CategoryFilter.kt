package com.luna.budgetapp.presentation.screen.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.luna.budgetapp.R
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.presentation.model.color
import com.luna.budgetapp.presentation.model.icon
import com.luna.budgetapp.ui.theme.MaterialBlue

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryFilterDialog(
    modifier: Modifier = Modifier,
    selectedCategoryMap: Map<Category, Boolean>,
    selectedProfile: String,
    profileList: List<String>,
    onDismiss: () -> Unit,
    onApply: (String, Map<Category, Boolean>) -> Unit,
    onSave: (String, Map<Category, Boolean>) -> Unit,
    onUpdate: (String, Map<Category, Boolean>) -> Unit,
    onDelete: (String) -> Unit,
    onSelectedChange: (String) -> Unit
) {

    val applySaveText = stringResource(R.string.btn_save)
    val cancelText = stringResource(R.string.btn_cancel)
    val applyText = stringResource(R.string.btn_apply)
    val customText = stringResource(R.string.title_custom)
    val updateText = stringResource(R.string.btn_update)
    val saveAsNewText = stringResource(R.string.btn_save_as_new)

    var tempMap by remember(selectedCategoryMap) { mutableStateOf(selectedCategoryMap) }
    var profileTitle by remember(selectedProfile, selectedCategoryMap) { mutableStateOf(selectedProfile) }
    var isSaveMode by remember { mutableStateOf(false) }
    var profileNameInput by remember { mutableStateOf("") }

    val savedProfile = isSavedProfile(selectedProfile)
    val edited = isEdited(selectedCategoryMap, tempMap)
    val canApply = anyCategoryTicked(tempMap)
    val nameError = profileNameError(profileNameInput, profileList)

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier
    ) {
        Surface(
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(16.dp)
            ) {

                if (!isSaveMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                    CategoryProfileSelectorDropdown(
                        selectedProfile = profileTitle,
                        profileList = profileList,
                        onSelectedChange = { name ->
                            if (name == selectedProfile) {
                                // Same profile as shown: state won't change, so reset local edits here.
                                tempMap = selectedCategoryMap
                                profileTitle = name
                            } else {
                                onSelectedChange(name)
                            }
                        }
                    )
                    if (savedProfile) {
                        IconButton(onClick = { onDelete(selectedProfile) }) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.cd_delete_profile)
                            )
                        }
                    }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 10.dp
                        ),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )

                    CategoryFilterGrid(
                        selectedCategoryMap = tempMap,
                        onCheckedChange = { category, isChecked ->
                            tempMap = tempMap + (category to isChecked)
                            if (!savedProfile) profileTitle = customText
                        }
                    )

                    Spacer(Modifier.height(16.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = cancelText,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        TextButton(
                            enabled = canApply,
                            onClick = {
                                val name = if (savedProfile && edited) customText else profileTitle
                                onApply(name, tempMap)
                            }
                        ) {
                            Text(
                                text = applyText,
                                color = if (canApply) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                        }

                        if (savedProfile && edited) {
                            TextButton(
                                enabled = canApply,
                                onClick = { onUpdate(selectedProfile, tempMap) }
                            ) {
                                Text(
                                    text = updateText,
                                    color = if (canApply) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                )
                            }
                        }

                        if (profileTitle == customText || (savedProfile && edited)) {
                            Button(
                                onClick = { isSaveMode = true }
                            ) {
                                Text(text = saveAsNewText)
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = profileNameInput,
                        onValueChange = { profileNameInput = it },
                        label = { Text(stringResource(R.string.profile_name)) },
                        isError = nameError == ProfileNameError.TAKEN,
                        supportingText = if (nameError == ProfileNameError.TAKEN) {
                            { Text(stringResource(R.string.error_profile_name_taken)) }
                        } else null,
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { isSaveMode = false }
                        ) {
                            Text(stringResource(R.string.btn_cancel))
                        }

                        TextButton(
                            enabled = nameError == null,
                            onClick = {
                                onSave(profileNameInput.trim(), tempMap)
                                isSaveMode = false
                            }
                        ) {
                            Text(stringResource(R.string.btn_save))
                        }
                    }
                } 
            }
        }
    }
}

@Composable
private fun CategoryFilterGrid(
    selectedCategoryMap: Map<Category, Boolean>,
    onCheckedChange: (Category, Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Category.entries.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth()) {
                pair.forEach { category ->
                    val isChecked = selectedCategoryMap[category] ?: true
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .toggleable(
                                value = isChecked,
                                role = Role.Checkbox,
                                onValueChange = { onCheckedChange(category, it) }
                            )
                            .padding(horizontal = 6.dp)
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.primary,
                                checkmarkColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                        Icon(
                            imageVector = category.icon(),
                            contentDescription = null,
                            tint = if (isChecked) category.color()
                            else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = category.getDisplayName(),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun CategoryFilter(
    selectedCategoryMap: Map<Category, Boolean>,
    onCheckedChange: (Category, Boolean) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.Center
    ) {
        items(Category.entries) { item ->

            val isChecked =
                selectedCategoryMap[item] ?: true

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable {
                    onCheckedChange(item, !isChecked)                    
                }
            ) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = { checked ->
                        onCheckedChange(item, checked)
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialBlue
                    )
                )

                Text(text = item.getDisplayName())
            }
        }
    }
}

@Composable
fun CategoryProfileSelectorDropdown(
    modifier: Modifier = Modifier,
    selectedProfile: String,
    profileList: List<String>,
    onSelectedChange: (String) -> Unit,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge
) {
    val interactionSource = remember { MutableInteractionSource() }
    var expanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.wrapContentSize()
    ) {
        Surface(
            color = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                expanded = true
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedProfile,
                    style = textStyle
                )
                Spacer(Modifier.width(4.dp))

                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(x = (-38).dp, y = 0.dp),
            modifier = Modifier.wrapContentSize()
        ) {
            profileList.forEach { profile ->
                DropdownMenuItem(
                    text = {
                        Box(
                            contentAlignment = Alignment.CenterEnd,
                            modifier = Modifier.fillMaxWidth()
                                .padding(end = 12.dp)
                        ) {
                            Text(profile)
                        }
                    },
                    onClick = {
                        onSelectedChange(profile)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Preview
@Composable
fun CategoryFilterPreview() {

    val selectedCategoryMap = mapOf(
        Category.FOOD to true,
        Category.BEVERAGE to true,
        Category.DATE to false,
        Category.HOUSE to false,
        Category.COMMUTE to true,
        Category.BILLS to false,
        Category.GROCERY to false,
        Category.OTHERS to true,
        Category.FITNESS to false,
        Category.PERSONAL to true,
    )

    Surface(
        color = Color.White
    ) {
        CategoryFilterDialog(
            selectedCategoryMap = selectedCategoryMap,
            selectedProfile = "Default",
            onDismiss = {},
            onApply = { _, _ -> },
            onSelectedChange = {},
            profileList = listOf("Default", "Profile 1"),
            onSave = { _, _ -> },
            onUpdate = { _, _ -> },
            onDelete = {}
        )
    }
}
