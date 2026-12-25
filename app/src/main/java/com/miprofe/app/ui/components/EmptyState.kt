package com.miprofe.app.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.miprofe.app.ui.theme.MiProfeTextMuted
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk

/** La silueta de las tarjetas mientras llega el primer dato. */
@Composable
fun CardSkeletons() {
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Cargando" },
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(3) {
            Surface(Modifier.fillMaxWidth(), color = MiProfeCard, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MiProfeBorder)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(46.dp).background(MiProfeBorder, CircleShape))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.fillMaxWidth(.55f).height(14.dp).background(MiProfeBorder, RoundedCornerShape(7.dp)))
                        Box(Modifier.fillMaxWidth(.85f).height(11.dp).background(MiProfeBorder, RoundedCornerShape(6.dp)))
                    }
                }
            }
        }
    }
}

/** Lista vacía: el personaje de la persona dice qué pasa y, si hay algo que hacer, ofrece el botón. */
@Composable
fun CharacterEmptyState(
    avatar: AvatarStyle?,
    stance: Stance,
    speech: String,
    detail: String? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                color = MiProfeCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MiProfeBorder)
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(speech, style = MaterialTheme.typography.titleMedium, color = MiProfeInk, textAlign = TextAlign.Center)
                    if (detail != null) {
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted, textAlign = TextAlign.Center)
                    }
                }
            }
            // Pico del globo: tapa el borde de abajo y lo continúa hacia el personaje.
            val fill = MiProfeCard
            val edge = MiProfeBorder
            Canvas(Modifier.size(18.dp, 9.dp).offset(y = (-1).dp)) {
                val tail = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width / 2f, size.height)
                    lineTo(size.width, 0f)
                }
                drawPath(tail, fill)
                drawPath(tail, edge, style = Stroke(1.dp.toPx()))
            }
        }
        AvatarFigure(avatar ?: AvatarStyle(), stance, Modifier.fillMaxWidth().height(190.dp))
        if (actionLabel != null) {
            MiProfePrimaryButton(text = actionLabel, onClick = onAction, height = 44.dp)
        }
    }
}
