package it.bollettometro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.bollettometro.Screen
import it.bollettometro.domain.BillType

/**
 * Schermata: intestazione arancione, contenuto, eventuale barra in basso.
 * [bottom] resta ancorato in fondo quando c'è spazio, altrimenti scorre con il resto.
 */
@Composable
fun Page(
    title: String,
    overline: String? = null,
    tab: Screen? = null,
    onTab: (Screen) -> Unit = {},
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Background).imePadding()) {
        val status = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
        Column(
            Modifier.fillMaxWidth()
                .background(Orange, RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .padding(start = 24.dp, end = 24.dp, top = maxOf(36.dp, status + 8.dp), bottom = 22.dp)
        ) {
            if (overline != null) Text(overline, style = style(18, 700, Color.White))
            Text(title, style = style(32, 900, Color.White).copy(lineHeight = 37.sp))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val height = maxHeight
            Column(
                Modifier.verticalScroll(rememberScrollState())
                    .heightIn(min = height).fillMaxWidth()
                    .then(if (tab == null) Modifier.navigationBarsPadding() else Modifier)
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
                if (bottom != null) {
                    Column(
                        Modifier.padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp), content = bottom
                    )
                }
            }
        }
        if (tab != null) NavBar(tab, onTab)
    }
}

@Composable
private fun NavBar(current: Screen, onTab: (Screen) -> Unit) {
    val items = listOf(
        Triple(Screen.Home, "Casa", Icons.Home),
        Triple(Screen.History, "Bollette", Icons.List),
        Triple(Screen.Apartments, "Alloggi", Icons.Door),
        Triple(Screen.Contacts(), "Rubrica", Icons.People),
        Triple(Screen.Calendar, "Calendario", Icons.Calendar),
    )
    Column(Modifier.background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(NavBorder))
        Row(Modifier.navigationBarsPadding().padding(top = 8.dp, bottom = 12.dp)) {
            items.forEach { (screen, label, image) ->
                val on = screen == current
                val color = if (on) Orange else Muted
                Column(
                    Modifier.weight(1f).heightIn(min = 56.dp)
                        .selectable(on, role = Role.Tab) { onTab(screen) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(image, null, Modifier.size(28.dp), tint = color)
                    Spacer(Modifier.height(2.dp))
                    Text(label, style = style(13, if (on) 900 else 700, color), maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    height: Dp = 64.dp,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val fg = if (filled) Color.White else Orange
    Row(
        modifier.fillMaxWidth().heightIn(min = height).clip(CircleShape)
            .background(if (filled) Orange else Color.White)
            .border(3.dp, Orange, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(28.dp), tint = fg)
        Text(text, style = style(25, 900, fg), textAlign = TextAlign.Center)
    }
}

@Composable
fun TextLink(text: String, onClick: () -> Unit, color: Color = Orange, size: Int = 20, weight: Int = 700) {
    Text(
        text,
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(10.dp),
        style = style(size, weight, color), textAlign = TextAlign.Center,
    )
}

/** Scheda bianca con angoli di 22 px. */
fun Modifier.card(color: Color = Color.White): Modifier = this
    .fillMaxWidth()
    .shadow(6.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x66783209), spotColor = Color(0x66783209))
    .background(color, RoundedCornerShape(22.dp))

@Composable
fun Badge(image: ImageVector, bg: Color = PeachBg, fg: Color = OrangeDark) {
    Box(Modifier.size(52.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
        Icon(image, null, Modifier.size(28.dp), tint = fg)
    }
}

@Composable
fun TypeBadge(type: BillType) =
    if (type == BillType.LUCE) Badge(Icons.Bolt, LightBg, LightFg) else Badge(Icons.Drop, WaterBg, WaterFg)

/** Riga-scheda: icona, titolo e sottotitolo, qualcosa a destra. */
@Composable
fun ItemCard(
    badge: @Composable () -> Unit,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    titleSize: Int = 19,
    end: String = "",
    action: String = "",
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier.card().clip(RoundedCornerShape(22.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        badge()
        Column(Modifier.weight(1f)) {
            Text(title, style = style(titleSize, 900, Ink))
            Text(subtitle, style = style(16, 500, Muted))
        }
        if (end.isNotEmpty()) Text(end, style = style(20, 900, Ink), maxLines = 1)
        if (action.isNotEmpty()) Text(action, style = style(15, 900, Orange))
    }
}

@Composable
fun SectionTitle(text: String, size: Int = 21) = Text(text, style = style(size, 900, Ink))

@Composable
fun ErrorText(text: String) = Text(text, style = style(18, 900, Delete))

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    height: Dp = 58.dp,
    textSize: Int = 22,
    strong: Boolean = false,
    hint: String? = null,
    description: String? = label,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (label != null) Text(label, style = style(19, 900, Ink))
        BasicTextField(
            value, onChange,
            Modifier.fillMaxWidth().semantics { if (description != null) contentDescription = description },
            singleLine = true,
            textStyle = style(textSize, 900, Ink),
            cursorBrush = SolidColor(Orange),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            decorationBox = { inner ->
                Box(
                    Modifier.heightIn(min = height)
                        .background(Color.White, RoundedCornerShape(18.dp))
                        .border(if (strong) 3.dp else 2.dp, if (strong) Orange else FieldBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { inner() }
            },
        )
        if (hint != null) Text(hint, style = style(15, 500, Muted))
    }
}

/** Riga con casella o pallino, come nel mock. */
@Composable
fun Choice(
    text: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    radio: Boolean = false,
) {
    Row(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
            .then(
                if (radio) Modifier.selectable(checked, role = Role.RadioButton, onClick = onClick)
                else Modifier.toggleable(checked, role = Role.Checkbox) { onClick() }
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (radio) RadioButton(checked, null, colors = RadioButtonDefaults.colors(selectedColor = Orange))
        else Checkbox(checked, null, colors = CheckboxDefaults.colors(checkedColor = Orange))
        Text(text, style = style(21, 900, Ink))
    }
}

/** Pulsante piccolo selezionabile (filtri, luce/acqua). */
@Composable
fun FilterPill(text: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (on) Orange else Color.White)
            .border(2.dp, Orange, CircleShape).selectable(on, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = style(19, 900, if (on) Color.White else Orange)) }
}
