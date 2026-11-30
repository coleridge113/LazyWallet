package com.luna.budgetapp.presentation.screen.components

import com.luna.budgetapp.common.Constants.ALL
import com.luna.budgetapp.common.Constants.CUSTOM
import com.luna.budgetapp.domain.model.Category

enum class ProfileNameError { EMPTY, TAKEN }

fun isSavedProfile(name: String): Boolean = name != ALL && name != CUSTOM

fun profileNameError(input: String, existing: List<String>): ProfileNameError? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ProfileNameError.EMPTY
    val taken = (existing + ALL + CUSTOM).any { it.equals(trimmed, ignoreCase = true) }
    return if (taken) ProfileNameError.TAKEN else null
}

fun isEdited(original: Map<Category, Boolean>, current: Map<Category, Boolean>): Boolean =
    Category.entries.any { (original[it] ?: true) != (current[it] ?: true) }

fun anyCategoryTicked(map: Map<Category, Boolean>): Boolean =
    Category.entries.any { map[it] ?: true }
