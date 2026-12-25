package com.miprofe.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.miprofe.app.ui.theme.MiProfeErrorFg

/** true si el sistema tiene las animaciones apagadas: entonces solo se funde, sin desplazar nada. */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Campo con su error: el texto va debajo, el borde cambia y el campo se sacude.
 * [attempt] sube en cada envío rechazado para que la sacudida se repita.
 */
@Composable
fun ErrorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    attempt: Int,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val reduceMotion = rememberReduceMotion()
    val shake = remember { Animatable(0f) }
    LaunchedEffect(attempt) {
        if (attempt > 0 && error != null && !reduceMotion) {
            shake.animateTo(0f, keyframes {
                durationMillis = 300
                -6f at 50
                6f at 110
                -4f at 170
                3f at 230
            })
        }
    }
    val below = error ?: supporting
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = if (below != null) {
            { if (error != null) Text(below, color = MiProfeErrorFg) else Text(below) }
        } else null,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        keyboardActions = keyboardActions,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth().graphicsLayer { translationX = shake.value.dp.toPx() },
        singleLine = true
    )
}
