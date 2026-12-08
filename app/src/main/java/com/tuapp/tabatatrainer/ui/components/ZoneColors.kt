package com.tuapp.tabatatrainer.ui.components

import androidx.compose.ui.graphics.Color
import com.tuapp.tabatatrainer.util.laps.GaitKind
import com.tuapp.tabatatrainer.util.profile.HrZone

/** Color de cada zona de pulso, el de la tabla de Ajustes → Zonas (spec 012, D7 bis; spec 022, P7). */
fun zoneColor(zone: HrZone): Color = when (zone) {
    HrZone.REST -> Color(0xFF78909C)
    HrZone.R0 -> Color(0xFF9E9E9E)
    HrZone.R1 -> Color(0xFF42A5F5)
    HrZone.R2 -> Color(0xFF66BB6A)
    HrZone.R3 -> Color(0xFFFFCA28)
    HrZone.R3_PLUS -> Color(0xFFFFA726)
    HrZone.R4 -> Color(0xFFEF5350)
}

/** El mismo color para una zona de las vueltas por pulso; null si [kind] no es una zona. */
fun zoneColor(kind: GaitKind): Color? = when (kind) {
    GaitKind.REST -> zoneColor(HrZone.REST)
    GaitKind.R0 -> zoneColor(HrZone.R0)
    GaitKind.R1 -> zoneColor(HrZone.R1)
    GaitKind.R2 -> zoneColor(HrZone.R2)
    GaitKind.R3 -> zoneColor(HrZone.R3)
    GaitKind.R3_PLUS -> zoneColor(HrZone.R3_PLUS)
    GaitKind.R4 -> zoneColor(HrZone.R4)
    else -> null
}
