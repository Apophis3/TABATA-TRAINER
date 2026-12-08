package com.tuapp.tabatatrainer.ui.components

import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.tuapp.tabatatrainer.ui.theme.TabataColors

/** Spec 022, P6: la opción elegida de los selectores, con fondo naranja y texto blanco. */
@Composable
fun tabataChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = TabataColors.Accent,
    selectedLabelColor = Color.White,
    selectedLeadingIconColor = Color.White,
    disabledSelectedContainerColor = TabataColors.Accent.copy(alpha = 0.35f)
)
