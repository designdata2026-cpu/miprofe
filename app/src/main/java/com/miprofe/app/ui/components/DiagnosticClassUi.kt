package com.miprofe.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.DiagnosticClass
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeRaised

val DiagnosticClass.label: String
    get() = if (precioCop == 0) "Clase diagnóstica gratis de $duracionMin min"
    else "Clase diagnóstica de $duracionMin min por ${formatCopShort(precioCop)}"

/** La clase diagnóstica, solo de lectura. */
@Composable
fun DiagnosticChip(offer: DiagnosticClass) {
    Surface(color = MiProfeRaised, contentColor = MiProfeInk, shape = RoundedCornerShape(8.dp)) {
        Text(
            offer.label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/** Gratis o con precio; después la duración y, si cobra, el precio. */
@Composable
fun DiagnosticEditor(
    paid: Boolean?,
    onPaid: (Boolean) -> Unit,
    minutes: Int?,
    onMinutes: (Int) -> Unit,
    price: String,
    onPrice: (String) -> Unit
) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionCard("Gratis", null, paid == false, Modifier.weight(1f)) { onPaid(false) }
        OptionCard("Con precio", null, paid == true, Modifier.weight(1f)) { onPaid(true) }
    }
    if (paid != null) {
        FieldTitle("¿Cuánto dura?")
        ChipFlow(DiagnosticClass.DURATIONS, { "$it min" }, { it == minutes }) { onMinutes(it) }
    }
    if (paid == true) {
        PriceStepper(value = price, onChange = onPrice, error = null, attempt = 0, start = 20_000)
    }
}
