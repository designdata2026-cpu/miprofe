package com.miprofe.app.ui.screens.admin

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.AdminBoard
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.AdminViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeRaised

internal fun LazyListScope.catalogTab(state: MiProfeUiState, coaches: List<User>, viewModel: AdminViewModel) {
    item { TabTitle("Especialidades de la app", "Las que un coach puede escoger") }
    item { Pills(state) }
    item { AddSpecialty(state, viewModel) }

    val taught = state.especialidadesCatalog.map { item ->
        item.label to coaches.count { state.coachProfiles[it.id]?.especialidades?.contains(item.key) == true }
    }.sortedByDescending { it.second }
    if (taught.isNotEmpty()) {
        item {
            BlockTitle("Cuántos coaches la enseñan")
            val max = taught.maxOf { it.second }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                taught.forEach { (label, count) -> CountBar(label, count, max) }
            }
        }
    }
    val nobody = taught.filter { it.second == 0 }.map { it.first.replaceFirstChar { c -> c.lowercase() } }
    if (nobody.isNotEmpty()) {
        item {
            Text(
                "Nadie enseña ${AdminBoard.join(nobody)}.",
                style = MaterialTheme.typography.titleSmall,
                color = MiProfeInk,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MiProfeRaised).padding(12.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pills(state: MiProfeUiState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.especialidadesCatalog.forEach {
            Text(
                it.label,
                style = MaterialTheme.typography.labelLarge,
                color = MiProfeInk,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(MiProfeRaised)
                    .padding(horizontal = 12.dp, vertical = 8.dp).semantics(mergeDescendants = true) {}
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AddSpecialty(state: MiProfeUiState, viewModel: AdminViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    val key = AdminBoard.specialtyKey(name)
    val repeated = key.isNotEmpty() && state.especialidadesCatalog.any {
        it.key == key || AdminBoard.specialtyKey(it.label) == key
    }
    val add = {
        if (key.isNotEmpty() && !repeated) {
            viewModel.addCatalogSpecialty(key, name.trim())
            name = ""
        }
    }
    // Con el teclado abierto, el aviso de repetida queda debajo si no se corre la lista.
    val inView = remember { BringIntoViewRequester() }
    LaunchedEffect(repeated, name) {
        if (repeated) {
            withFrameNanos { }
            inView.bringIntoView()
        }
    }
    Column(Modifier.bringIntoViewRequester(inView), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nueva especialidad") },
            isError = repeated,
            supportingText = if (repeated) {
                { Text("Ya está en la lista") }
            } else null,
            shape = RoundedCornerShape(10.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        MiProfePrimaryButton(
            text = "Agregar",
            enabled = key.isNotEmpty() && !repeated,
            modifier = Modifier.fillMaxWidth(),
            onClick = add
        )
    }
}
