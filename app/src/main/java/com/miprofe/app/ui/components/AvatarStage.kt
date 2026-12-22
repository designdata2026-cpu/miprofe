package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** Sombra en el suelo; se ensancha con la cintura y la cadera. */
internal fun DrawScope.drawAvatarShadow(p: AvatarPose) = with(p) {
    oval(
        Offset(centerX + u(0.01f), groundY + u(0.004f)),
        u(maxOf(hipF, waistF) * 1.35f + 0.05f),
        u(0.022f),
        Color.Black.copy(alpha = 0.38f)
    )
}
