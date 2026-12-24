package com.miprofe.app.ui.screens.onboarding

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.components.AvatarFigure
import com.miprofe.app.ui.components.DeleteAccountDialog
import com.miprofe.app.ui.components.LimeField
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.MiProfePrimaryButton
import com.miprofe.app.ui.components.MiProfeSecondaryButton
import com.miprofe.app.ui.components.YearWheel
import com.miprofe.app.ui.components.rise
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeSurface
import java.time.Year

private const val DEFAULT_YEAR = 2001

@Composable
fun AgeScreen(
    onAdult: (birthYear: Int) -> Unit,
    onUnderage: () -> Unit,
    intro: String? = null,
    /** Personaje del rol elegido en la bienvenida: saluda sobre el campo lima. */
    figure: AvatarStyle? = null,
    onSignOut: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    var year by rememberSaveable { mutableIntStateOf(DEFAULT_YEAR) }
    var picked by rememberSaveable { mutableStateOf(false) }
    var askBirthday by rememberSaveable { mutableStateOf(false) }

    fun answer(hadBirthday: Boolean? = null) {
        when (checkAge(year.toString(), Year.now().value, hadBirthday)) {
            AgeResult.ASK_BIRTHDAY -> askBirthday = true
            AgeResult.ADULT -> onAdult(year)
            AgeResult.UNDERAGE -> onUnderage()
            AgeResult.INVALID -> Unit // La rueda no ofrece años fuera de rango.
        }
    }

    OnboardingColumn(
        header = figure?.let { style ->
            {
                LimeField(height = 220.dp) {
                    AvatarFigure(style, Stance.SALUDA, Modifier.align(Alignment.BottomCenter).fillMaxSize().rise(120))
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = MiProfeOnLime)
                        }
                    }
                }
            }
        }
    ) {
        Text(
            "¿En qué año naciste?",
            style = MaterialTheme.typography.headlineSmall,
            color = MiProfeInk,
            modifier = Modifier.fillMaxWidth().rise(240)
        )
        intro?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk, modifier = Modifier.fillMaxWidth().rise(280))
        }
        YearWheel(
            year = year,
            onPick = {
                if (it != year) askBirthday = false
                year = it
                picked = true
            },
            spin = !picked,
            modifier = Modifier.rise(320)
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
                text = if (picked) "Seguir" else "Gira hasta tu año",
                enabled = picked,
                height = 52.dp,
                modifier = Modifier.fillMaxWidth().rise(360),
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
