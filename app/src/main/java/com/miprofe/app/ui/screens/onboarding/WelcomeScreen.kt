package com.miprofe.app.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.AnimatedMiProfeLogo
import com.miprofe.app.ui.components.RoleOptionCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted

@Composable
fun WelcomeScreen(onPickRole: (UserRole) -> Unit, onLogin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnimatedMiProfeLogo(size = 96.dp)
        Text(
            text = "Hola, qué bueno tenerte aquí",
            style = MaterialTheme.typography.headlineSmall,
            color = MiProfeInk,
            textAlign = TextAlign.Center
        )
        Text(
            text = "MiProfe te conecta con entrenadores de tu zona que encajan con tu meta, tu horario y tu bolsillo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MiProfeTextMuted,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        RoleOptionCard(
            title = "Quiero entrenar",
            subtitle = "Encuentra un profe para tu meta",
            onClick = { onPickRole(UserRole.ALUMNO) },
            modifier = Modifier.fillMaxWidth()
        )
        RoleOptionCard(
            title = "Soy entrenador",
            subtitle = "Muestra tu trabajo y recibe alumnos",
            onClick = { onPickRole(UserRole.COACH) },
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = onLogin) {
            Text("Ya tengo cuenta", color = MiProfeInk, fontWeight = FontWeight.SemiBold)
        }
    }
}
