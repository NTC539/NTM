package com.example.ntm.data

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector

data class HomeCategory(
    @StringRes val titleResId: Int,
    val icon: ImageVector
)