package com.miprofe.app.ui.components

import com.miprofe.app.ui.theme.MiProfeOnLime
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.core.view.WindowCompat
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeOnInk
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted

private val Hairstyles = listOf(
    "corto" to "Corto", "degradado" to "Degradado", "lado" to "De lado", "copete" to "Copete", "rapado" to "Rapado",
    "calvo" to "Calvo", "crespo" to "Crespo", "afro" to "Afro", "trenzas" to "Trenzas", "medio" to "Medio",
    "pixie" to "Pixie", "flequillo" to "Flequillo", "melena" to "Melena", "largo" to "Largo", "rizado" to "Rizado",
    "cola" to "Cola", "trenza" to "Trenza", "recogido" to "Moño"
)
private val Beards = listOf(
    "ninguna" to "Sin barba", "sombra" to "De tres días", "corta" to "Corta", "candado" to "Candado",
    "bigote" to "Bigote", "tupida" to "Tupida", "larga" to "Larga"
)
private val Tops = listOf(
    "camiseta" to "Camiseta", "sinmangas" to "Sin mangas", "mangalarga" to "Manga larga", "sudadera" to "Buzo",
    "chaqueta" to "Chaqueta", "vestido" to "Vestido"
)
private val Designs = listOf("lisa" to "Lisa", "franja" to "Franja", "costados" to "Costados", "mangas" to "Mangas")
private val Bottoms = listOf(
    "short" to "Pantaloneta", "corta" to "Corta", "jogger" to "Sudadera", "licra" to "Licra",
    "falda" to "Falda", "faldalarga" to "Falda larga"
)
private val Extras = listOf(
    "gafas" to "Gafas", "sol" to "De sol", "gorra" to "Gorra", "atras" to "Gorra atrás", "gorro" to "Gorro",
    "cinta" to "Cinta", "audifonos" to "Audífonos", "aretes" to "Aretes", "toalla" to "Toalla", "guantes" to "Guantes"
)
private val Figures = listOf("masculino" to "Hombre", "femenino" to "Mujer", "neutro" to "Neutro")

private enum class EditorTab(val label: String) { PIEL("Piel"), PELO("Pelo"), BARBA("Barba"), ROPA("Ropa"), EXTRAS("Extras") }

// Recortes del cuadro de la figura para mostrar la prenda.
private fun crop(left: Float, top: Float, side: Float) = Rect(Offset(left, top), Size(side, side))
private val TorsoCrop = crop(58f, 74f, 124f)
private val LegsCrop = crop(56f, 148f, 128f)
private val GlovesCrop = crop(30f, 60f, 180f)
private val TowelCrop = crop(58f, 60f, 124f)
private val FigureCrop = crop(45f, 40f, 150f)

private fun randomLook(style: AvatarStyle): AvatarStyle {
    fun List<Pair<String, String>>.any() = random().first
    return style.copy(
        pelo = Hairstyles.any(),
        colorPelo = HairColors.random().key,
        barba = if (style.figura == "femenino" || listOf(true, false).random()) "ninguna" else Beards.any(),
        prenda = Tops.any(),
        ropa = ShirtColors.random().key,
        diseno = Designs.any(),
        inferior = Bottoms.any(),
        inferiorColor = (PantsColors.map { it.key } + "juego").random(),
        tenis = ShoeColors.random().key,
        extras = if ((1..100).random() <= 35) emptyList() else listOf(Extras.any())
    )
}

/** Opciones del personaje. Nada de aquí depende del peso ni de la estatura. */
@Composable
fun AvatarEditor(
    style: AvatarStyle,
    figuraFija: Boolean,
    onStyle: (AvatarStyle) -> Unit,
    onFiguraFija: (Boolean) -> Unit,
    preview: @Composable (Modifier) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    SectionCard(title = "Tu personaje", subtitle = "Todo es opcional") {
        MiProfeSecondaryButton(text = "Armar mi personaje", onClick = { open = true }, modifier = Modifier.fillMaxWidth())
    }
    if (open) AvatarEditorDialog(style, figuraFija, onStyle, onFiguraFija, { open = false }, preview)
}

/** El editor a pantalla completa, para abrirlo desde donde haga falta. */
@Composable
fun AvatarEditorDialog(
    style: AvatarStyle,
    figuraFija: Boolean,
    onStyle: (AvatarStyle) -> Unit,
    onFiguraFija: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    preview: @Composable (Modifier) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        FullScreenDialogWindow()
        // Arriba va la lima, con iconos oscuros; abajo manda el tema.
        val view = LocalView.current
        val lightTheme = MiProfeSurface.luminance() > .5f
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).run {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = lightTheme
            }
        }
        var tab by rememberSaveable { mutableStateOf(EditorTab.PIEL) }
        val stage: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier.background(MiProfeLime).statusBarsPadding()) {
                preview(Modifier.fillMaxSize().padding(8.dp))
                // Sobre la lima el texto va oscuro también en tema oscuro.
                OutlinedButton(
                    onClick = { onStyle(randomLook(style)) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MiProfeOnLime),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MiProfeOnLime)
                ) { Text("Al azar", fontWeight = FontWeight.SemiBold) }
            }
        }
        val panel: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                Tabs(tab) { tab = it }
                // Cada pestaña empieza arriba.
                key(tab) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(76.dp),
                        state = rememberLazyGridState(),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        options(tab, style, figuraFija, onStyle, onFiguraFija)
                    }
                }
                MiProfePrimaryButton(
                    text = "Listo",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize().background(MiProfeSurface).navigationBarsPadding()) {
            if (maxWidth > maxHeight) {
                Row {
                    stage(Modifier.weight(.8f).fillMaxHeight())
                    panel(Modifier.weight(1.2f).fillMaxHeight().statusBarsPadding())
                }
            } else {
                Column {
                    stage(Modifier.weight(.75f).fillMaxWidth())
                    panel(Modifier.weight(1.25f).fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Tabs(selected: EditorTab, onPick: (EditorTab) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
        EditorTab.entries.forEach { tab ->
            val on = tab == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) MiProfeInk else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { onPick(tab) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) MiProfeOnInk else MiProfeTextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

private fun LazyGridScope.options(
    tab: EditorTab,
    style: AvatarStyle,
    figuraFija: Boolean,
    onStyle: (AvatarStyle) -> Unit,
    onFiguraFija: (Boolean) -> Unit
) {
    fun tiles(group: String, options: List<Pair<String, String>>, selected: String, crop: Rect, with: (String) -> AvatarStyle) {
        items(options, key = { "$group-${it.first}" }) { (key, label) ->
            Tile(group, label, with(key), crop, key == selected) { onStyle(with(key)) }
        }
    }

    fun swatches(group: String, colors: List<Triple<String, String, Color>>, selected: String, onPick: (String) -> Unit) {
        full("$group-colores") {
            Swatches(group, colors, selected, onPick)
        }
    }

    when (tab) {
        EditorTab.PIEL -> {
            title("Tono de piel")
            swatches("Piel", SkinTones.map { Triple(it.key, it.label, it.base) }, style.piel) { onStyle(style.copy(piel = it)) }
            title("Figura")
            tiles("Figura", Figures, style.figura, FigureCrop) { style.copy(figura = it) }
            title("Complexión")
            tiles("Complexión", listOf("estandar" to "Estándar", "atletico" to "Atlético"), if (style.atletico) "atletico" else "estandar", FigureCrop) {
                style.copy(atletico = it == "atletico")
            }
            full("figura-fija") { FixedFigureRow(figuraFija, onFiguraFija) }
        }
        EditorTab.PELO -> {
            title("Color")
            swatches("Color de pelo", HairColors.map { Triple(it.key, it.label, it.color) }, style.colorPelo) {
                onStyle(style.copy(colorPelo = it))
            }
            title("Peinado")
            tiles("Peinado", Hairstyles, style.pelo, HeadCrop) { style.copy(pelo = it) }
        }
        EditorTab.BARBA -> tiles("Barba", Beards, style.barba, HeadCrop) { style.copy(barba = it) }
        EditorTab.ROPA -> {
            title("Arriba")
            tiles("Arriba", Tops, style.prenda, TorsoCrop) { style.copy(prenda = it) }
            title("Color de arriba")
            swatches("Color de arriba", ShirtColors.map { Triple(it.key, it.label, it.base) }, style.ropa) {
                onStyle(style.copy(ropa = it))
            }
            // El vestido ya trae lo de abajo.
            if (style.prenda != "vestido") {
                title("Abajo")
                tiles("Abajo", Bottoms, style.inferior, LegsCrop) { style.copy(inferior = it) }
                title("Color de abajo")
                val top = ShirtColors.firstOrNull { it.key == style.ropa } ?: ShirtColors[0]
                swatches(
                    "Color de abajo",
                    PantsColors.map { Triple(it.key, it.label, it.base) } + Triple("juego", "A juego con la de arriba", top.base),
                    style.inferiorColor
                ) { onStyle(style.copy(inferiorColor = it)) }
            }
            title("Diseño")
            tiles("Diseño", Designs, style.diseno, TorsoCrop) { style.copy(diseno = it) }
            title("Tenis")
            swatches("Tenis", ShoeColors.map { Triple(it.key, it.label, it.color) }, style.tenis) { onStyle(style.copy(tenis = it)) }
        }
        EditorTab.EXTRAS -> {
            full("aviso") {
                Text(
                    "Los extras se suman. Una gorra reemplaza a la otra.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            }
            items(Extras, key = { "extra-${it.first}" }) { (key, label) ->
                val on = key in style.extras
                val crop = when (key) {
                    "guantes" -> GlovesCrop
                    "toalla" -> TowelCrop
                    else -> HeadCrop
                }
                Tile("Extra", label, if (on) style else style.toggleExtra(key), crop, on, many = true) {
                    onStyle(style.toggleExtra(key))
                }
            }
        }
    }
}

private fun LazyGridScope.full(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

private fun LazyGridScope.title(text: String) = full("titulo-$text") {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MiProfeInk,
        modifier = Modifier.semantics { heading() }
    )
}

/** El propio personaje con ese cambio. */
@Composable
private fun Tile(
    group: String,
    label: String,
    look: AvatarStyle,
    crop: Rect,
    on: Boolean,
    many: Boolean = false,
    onPick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (many) Modifier.toggleable(value = on, role = Role.Checkbox) { onPick() }
                else Modifier.selectable(selected = on, role = Role.RadioButton, onClick = onPick)
            )
            .semantics(mergeDescendants = true) { contentDescription = "$group $label" }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(68.dp)
                .border(2.dp, if (on) MiProfeInk else Color.Transparent, shape)
                .padding(3.dp)
                .clip(shape)
                .background(Color(0xFFF0F0F2))
        ) {
            AvatarStill(look, crop, Modifier.fillMaxSize())
        }
        // Dos palabras pueden ir en dos líneas; una sola encoge para no partirse.
        if (' ' in label) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (on) FontWeight.Bold else null,
                color = if (on) MiProfeInk else MiProfeTextMuted,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        } else {
            FitText(
                label,
                MaterialTheme.typography.labelSmall,
                if (on) MiProfeInk else MiProfeTextMuted,
                fontWeight = if (on) FontWeight.Bold else null
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(group: String, colors: List<Triple<String, String, Color>>, selected: String, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        colors.forEach { (key, label, color) ->
            val on = key == selected
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .selectable(selected = on, role = Role.RadioButton) { onPick(key) }
                    .semantics { contentDescription = "$group $label" }
                    .border(3.dp, if (on) MiProfeInk else Color.Transparent, CircleShape)
                    .padding(6.dp)
                    .background(color, CircleShape)
                    .border(1.dp, MiProfeBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (key == "juego") Text("=", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FixedFigureRow(figuraFija: Boolean, onFiguraFija: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = figuraFija, onValueChange = onFiguraFija, role = Role.Switch),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text("Figura fija", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
            Text(
                "El dibujo no cambia con tu peso ni tu estatura. Esta preferencia solo la ves tú.",
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeTextMuted
            )
        }
        Switch(
            checked = figuraFija,
            onCheckedChange = null,
            // Apagado, los colores por defecto casi no se ven en tema oscuro.
            colors = SwitchDefaults.colors(uncheckedThumbColor = MiProfeTextMuted, uncheckedBorderColor = MiProfeTextMuted)
        )
    }
}
