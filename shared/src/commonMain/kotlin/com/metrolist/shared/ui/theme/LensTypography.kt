package com.metrolist.shared.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.design.lens.usesLensTvLook

/** Lens sets its small text without the extra space between letters that Material adds. */
@Composable
fun Typography.appLook(): Typography {
    if (!usesLensLook() && !usesLensTvLook()) return this
    return remember(this) {
        fun TextStyle.tight() = copy(letterSpacing = 0.sp)
        copy(
            titleMedium = titleMedium.tight(),
            titleSmall = titleSmall.tight(),
            bodyLarge = bodyLarge.tight(),
            bodyMedium = bodyMedium.tight(),
            bodySmall = bodySmall.tight(),
            labelLarge = labelLarge.tight(),
            labelMedium = labelMedium.tight(),
            labelSmall = labelSmall.tight(),
        )
    }
}
