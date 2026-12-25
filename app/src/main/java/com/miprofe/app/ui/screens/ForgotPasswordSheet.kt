package com.miprofe.app.ui.screens

import android.net.ConnectivityManager
import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.launch

/** Pide el enlace de Firebase sin salir de la pantalla y sin decir si la cuenta existe. */
@Composable
fun ForgotPasswordSheet(
    initialEmail: String,
    figure: AvatarStyle,
    onSend: suspend (String) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val network = LocalContext.current.getSystemService(ConnectivityManager::class.java)
    var email by rememberSaveable { mutableStateOf(initialEmail) }
    var attempt by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var offline by remember { mutableStateOf(false) }
    var sent by rememberSaveable { mutableStateOf(false) }
    val emailOk = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    val send: () -> Unit = send@{
        // Sin red Firebase no siempre lanza FirebaseNetworkException: se mira también el celular.
        offline = emailOk && network?.activeNetwork == null
        if (!emailOk) attempt++
        if (!emailOk || busy || offline) return@send
        busy = true
        scope.launch {
            onSend(email).fold({ sent = true }, { offline = true })
            busy = false
        }
    }

    MiProfeSheet(onDismissRequest = onDismiss) { close ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (sent) {
                AvatarFigure(figure, Stance.SALUDA, Modifier.align(Alignment.CenterHorizontally).size(120.dp, 150.dp).rise(from = 40.dp, durationMs = 380))
                Text("Revisa tu correo", style = MaterialTheme.typography.titleLarge, color = MiProfeInk, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text(
                    "Si hay una cuenta con ese correo, el enlace llega en un momento. Mira también en no deseados.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiProfeTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                MiProfeSecondaryButton(text = "Volver a entrar", height = 52.dp, modifier = Modifier.fillMaxWidth(), onClick = { close(onDismiss) })
            } else {
                Text("Te mandamos un enlace", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
                Text("Con él escoges una contraseña nueva.", style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted)
                ErrorTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Correo",
                    error = if (attempt > 0 && !emailOk) "Escribe un correo válido" else null,
                    attempt = attempt,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() })
                )
                if (offline) Text("Sin conexión. Revisa tu internet e inténtalo de nuevo", style = MaterialTheme.typography.bodySmall, color = MiProfeErrorFg)
                MiProfePrimaryButton(text = "Enviar enlace", loading = busy, height = 52.dp, modifier = Modifier.fillMaxWidth(), onClick = send)
            }
        }
    }
}
