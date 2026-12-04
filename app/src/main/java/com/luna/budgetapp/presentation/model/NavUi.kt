package com.luna.budgetapp.presentation.model

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.ui.graphics.vector.ImageVector
import com.luna.budgetapp.R

enum class NavOptions(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    @StringRes val labelRes: Int
) {
    HOME(Icons.Filled.Home, Icons.Outlined.Home, R.string.nav_home),
    BUDGET(Icons.Filled.Wallet, Icons.Outlined.Wallet, R.string.nav_budget),
    LIST(
        Icons.AutoMirrored.Filled.FormatListBulleted,
        Icons.AutoMirrored.Outlined.FormatListBulleted,
        R.string.nav_expenses
    ),
    ANALYSIS(Icons.Filled.BarChart, Icons.Outlined.BarChart, R.string.nav_analysis),
}
