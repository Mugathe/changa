package app.collections.host

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Sora = FontFamily(Font(R.font.sora_regular, FontWeight.Normal), Font(R.font.sora_semibold, FontWeight.SemiBold), Font(R.font.sora_bold, FontWeight.Bold))
val SerifIt = FontFamily(Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic))

class Pal(
    val dark: Boolean, val page: Color, val card: Color, val ink: Color, val mute: Color, val line: Color, val field: Color, val ib: Color,
    val solid: Color, val solidInk: Color, val pos: Color, val warn: Color, val warnInk: Color, val err: Color,
    val tint1: Color, val tint2: Color, val deep: Color, val fill: Color, val fill2: Color, val bg: List<Color> = listOf(Color(0xFFF4F7F6), Color(0xFFE5ECE9)),
)
val LightPal = Pal(false, Color(0xFFEEF3F1), Color(0xFFFFFFFF), Color(0xFF10302D), Color(0xFF4B5F5B), Color(0x1A10302D), Color(0xFFF1F5F4), Color(0xFF6C807B),
    Color(0xFF0D5C54), Color(0xFFFFFFFF), Color(0xFF0A6B4A), Color(0xFFFFE7B3), Color(0xFF4A2F00), Color(0xFFB3261E),
    Color(0xFFDFF2EC), Color(0xFFA9DCCD), Color(0xFF0B3B36), Color(0x0D10302D), Color(0x1A10302D))
val Palettes = mapOf(
    "paper" to LightPal,
    "crimson" to Pal(true, Color(0xFF7D0C1D), Color(0x17FFFFFF), Color.White, Color(0xDBFFFFFF), Color(0x29FFFFFF), Color(0x33000000), Color(0x99FFFFFF),
    Color.White, Color(0xFF4A0713), Color(0xFFC4FFE0), Color(0xFFFFE49A), Color(0xFF2A1A00), Color(0xFFFFD0D0),
    Color(0xFFFFE9EC), Color(0xFFFFB8C2), Color(0xFF4A0713), Color(0x12FFFFFF), Color(0x29FFFFFF), listOf(Color(0xFFA60D26), Color(0xFF7D0C1D), Color(0xFF2B050C))),
    "forest" to Pal(true, Color(0xFF075A3D), Color(0x17FFFFFF), Color.White, Color(0xDBFFFFFF), Color(0x29FFFFFF), Color(0x33000000), Color(0x99FFFFFF),
    Color.White, Color(0xFF05301F), Color(0xFFC4FFE0), Color(0xFFFFE49A), Color(0xFF2A1A00), Color(0xFFFFD0D0),
    Color(0xFFE5FAEF), Color(0xFFA6E8C7), Color(0xFF05301F), Color(0x12FFFFFF), Color(0x29FFFFFF), listOf(Color(0xFF0B6646), Color(0xFF075A3D), Color(0xFF021F15))),
    "indigo" to Pal(true, Color(0xFF2D1D8A), Color(0x17FFFFFF), Color.White, Color(0xDBFFFFFF), Color(0x29FFFFFF), Color(0x33000000), Color(0x99FFFFFF),
    Color.White, Color(0xFF1A0F55), Color(0xFFC4FFE0), Color(0xFFFFE49A), Color(0xFF2A1A00), Color(0xFFFFD0D0),
    Color(0xFFECE8FF), Color(0xFFBCB0FF), Color(0xFF1A0F55), Color(0x12FFFFFF), Color(0x29FFFFFF), listOf(Color(0xFF5338DD), Color(0xFF2D1D8A), Color(0xFF0E0833))),
)
val LocalPal = staticCompositionLocalOf { LightPal }
@Composable fun pal(): Pal = LocalPal.current

@Composable fun AppTheme(theme: String, content: @Composable () -> Unit) {
    val p = Palettes[theme] ?: LightPal
    val scheme = if (p.dark) darkColorScheme(primary = p.solid, background = p.page, surface = p.card) else lightColorScheme(primary = p.solid, background = p.page, surface = p.card)
    CompositionLocalProvider(LocalPal provides p) { MaterialTheme(colorScheme = scheme, content = content) }
}

@Composable fun Txt(
    t: String, size: Int = 14, w: FontWeight = FontWeight.Normal, color: Color = pal().ink, modifier: Modifier = Modifier,
    align: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, ls: Double = 0.0, lh: TextUnit = TextUnit.Unspecified, serif: Boolean = false,
) {
    Text(text = t, modifier = modifier, color = color, fontSize = size.sp, fontWeight = w, fontFamily = if (serif) SerifIt else Sora,
        textAlign = align, maxLines = maxLines, overflow = TextOverflow.Ellipsis, letterSpacing = ls.sp, lineHeight = lh)
}

@Composable fun CardBox(modifier: Modifier = Modifier, pad: Dp = 16.dp, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = pal()
    val shape = RoundedCornerShape(24.dp)
    var m = modifier.fillMaxWidth().clip(shape).background(p.card).border(1.dp, p.line, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(pad), content = content)
}

@Composable fun PBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    val p = pal()
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(99.dp)).background(if (enabled) p.solid else p.fill2)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = p.solidInk, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Txt(text, 14, FontWeight.SemiBold, if (enabled) p.solidInk else p.mute)
    }
}

@Composable fun SBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, danger: Boolean = false) {
    val p = pal()
    val shape = RoundedCornerShape(99.dp)
    Row(
        modifier.heightIn(min = 48.dp).clip(shape).background(p.card).border(1.dp, p.ib, shape).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (danger) p.err else p.ink, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Txt(text, 14, FontWeight.SemiBold, if (danger) p.err else p.ink)
    }
}

@Composable fun IconBtn(icon: ImageVector, desc: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = pal()
    Box(modifier.size(46.dp).clip(CircleShape).background(p.card).border(1.dp, p.line, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = p.ink, modifier = Modifier.size(22.dp))
    }
}

@Composable fun Field(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, minLines: Int = 1, label: String? = null,
) {
    val p = pal()
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.fillMaxWidth()) {
        if (label != null) { Txt(label, 12, color = p.mute); Spacer(Modifier.size(5.dp)) }
        BasicTextField(
            value = value, onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(p.field).border(1.dp, p.ib, shape).padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { contentDescription = hint },
            singleLine = singleLine, minLines = if (singleLine) 1 else minLines,
            textStyle = TextStyle(fontFamily = Sora, fontSize = 15.sp, color = p.ink), cursorBrush = SolidColor(p.solid),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            decorationBox = { inner -> Box { if (value.isEmpty()) Txt(hint, 15, color = p.mute); inner() } },
        )
    }
}

@Composable fun Av(name: String, size: Dp = 44.dp) {
    val hue = (name.sumOf { it.code } % 360).toFloat()
    val ini = name.trim().split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "?" }
    Box(Modifier.size(size).clip(CircleShape).background(Color.hsl(hue, 0.45f, 0.86f)), contentAlignment = Alignment.Center) {
        Txt(ini, (size.value * 0.32).toInt(), FontWeight.SemiBold, Color.hsl(hue, 0.55f, 0.24f))
    }
}

/** A row of choices where one is selected, like the tabs on the web. */
@Composable fun Seg(options: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    val p = pal()
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(99.dp)).background(p.fill2).horizontalScroll(rememberScrollState()).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (k, label) ->
            val on = k == selected
            Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (on) p.solid else Color.Transparent).clickable { onSelect(k) }.heightIn(min = 40.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Txt(label, 13, FontWeight.SemiBold, if (on) p.solidInk else p.mute, maxLines = 1)
            }
        }
    }
}

@Composable fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val p = pal()
    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (on) p.solid else p.card).border(1.dp, if (on) p.solid else p.line, RoundedCornerShape(99.dp)).clickable(onClick = onClick).heightIn(min = 40.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        Txt(text, 13, FontWeight.SemiBold, if (on) p.solidInk else p.ink, maxLines = 1)
    }
}

@Composable fun Section(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(title, 15, FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) Txt(action, 13, FontWeight.SemiBold, pal().mute, modifier = Modifier.clickable(onClick = onAction).padding(8.dp))
    }
}

@Composable fun Line() { Box(Modifier.fillMaxWidth().height(1.dp).background(pal().line)) }
