package com.miprofe.app.ui.screens.onboarding

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.components.AvatarFigure
import com.miprofe.app.ui.components.DeleteAccountDialog
import com.miprofe.app.ui.components.LimeField
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.MiProfePrimaryButton
import com.miprofe.app.ui.components.MiProfeSecondaryButton
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSurface
import java.time.Year

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgeScreen(
    onAdult: (birthYear: Int) -> Unit,
    onUnderage: () -> Unit,
    intro: String? = null,
    /** Personaje del rol elegido en la bienvenida: saluda sobre el campo lima. */
    figure: AvatarStyle? = null,
    onSignOut: (() -> Unit)? = null
) {
    var year by rememberSaveable { mutableStateOf("") }
    var askBirthday by rememberSaveable { mutableStateOf(false) }
    var invalid by rememberSaveable { mutableStateOf(false) }

    fun answer(hadBirthday: Boolean? = null) {
        when (checkAge(year, Year.now().value, hadBirthday)) {
            AgeResult.INVALID -> invalid = true
            AgeResult.ASK_BIRTHDAY -> askBirthday = true
            AgeResult.ADULT -> onAdult(year.toInt())
            AgeResult.UNDERAGE -> onUnderage()
        }
    }

    OnboardingColumn(
        header = figure?.let { style ->
            {
                LimeField(height = if (WindowInsets.isImeVisible) 140.dp else 250.dp) {
                    AvatarFigure(style, Stance.SALUDA, Modifier.align(Alignment.BottomCenter).fillMaxSize())
                }
            }
        }
    ) {
        Title("¿En qué año naciste?")
        intro?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk, textAlign = TextAlign.Center) }
        OutlinedTextField(
            value = year,
            onValueChange = {
                year = it.filter(Char::isDigit).take(4)
                invalid = false
                askBirthday = false
            },
            label = { Text("Año") },
            isError = invalid,
            supportingText = if (invalid) {
                { Text("Escribe un año válido, con 4 cifras", color = MiProfeErrorFg) }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        if (askBirthday) {
            Title("¿Ya los cumpliste?")
            MiProfePrimaryButton(
                text = "Sí",
                height = 52.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { answer(hadBirthday = true) }
            )
            MiProfeSecondaryButton(
                text = "Todavía no",
                height = 52.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { answer(hadBirthday = false) }
            )
        } else {
            MiProfePrimaryButton(
                text = "Seguir",
                height = 52.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { answer() }
            )
        }
        onSignOut?.let { TextButton(onClick = it) { Text("Cerrar sesión") } }
    }
}

/** Cierre para menores. Si ya tenía cuenta, además puede eliminarla. */
@Composable
fun UnderageScreen(onDelete: (suspend (password: String) -> Result<Unit>)? = null) {
    val activity = LocalContext.current as? Activity
    var deleting by rememberSaveable { mutableStateOf(false) }
    OnboardingColumn {
        Title("Por ahora MiProfe es para mayores de 18. Gracias por tu interés, te esperamos más adelante.")
        MiProfePrimaryButton(
            text = "Salir",
            height = 52.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = { activity?.finishAndRemoveTask() }
        )
        if (onDelete != null) {
            TextButton(onClick = { deleting = true }) { Text("Eliminar mi cuenta", color = MiProfeErrorFg) }
        }
    }
    if (deleting && onDelete != null) DeleteAccountDialog(onDismiss = { deleting = false }, onDelete = onDelete)
}

@Composable
private fun Title(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = MiProfeInk,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun OnboardingColumn(header: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .then(if (header == null) Modifier.statusBarsPadding() else Modifier)
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        header?.invoke()
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (header == null) 32.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            content = content
        )
    }
}
