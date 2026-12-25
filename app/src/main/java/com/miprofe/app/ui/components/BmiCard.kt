package com.miprofe.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.miprofe.app.domain.catalog.Bmi
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** No dibuja nada si falta el peso o la estatura. Solo para el perfil propio. */
@Composable
fun BmiCard(pesoKg: Float?, estaturaCm: Int?, anioNacimiento: Int?, objetivo: String) {
    val reading = Bmi.read(pesoKg, estaturaCm, anioNacimiento, objetivo) ?: return
    SectionCard(title = "Tu IMC", subtitle = "Solo lo ves tú") {
        Text(
            text = "%.1f".format(reading.value),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MiProfeMono),
            color = MiProfeInk
        )
        reading.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk) }
        Text(Bmi.NOTE, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
    }
}
