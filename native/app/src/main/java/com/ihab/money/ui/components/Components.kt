package com.ihab.money.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.ihab.money.domain.Calc
import com.ihab.money.ui.theme.P

/* Spacing scale (8pt grid) */
object Sp { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp }
val CardShape = RoundedCornerShape(22.dp)

@Composable fun AppCard(modifier: Modifier = Modifier, accent: Boolean = false, pad: Dp = Sp.l, brush: Brush? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = P
    Column(modifier.fillMaxWidth().clip(CardShape)
        .then(if (brush != null) Modifier.background(brush) else Modifier.background(p.card))
        .border(1.dp, if (accent) p.acc.copy(.45f) else p.line, CardShape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(pad), content = content)
}

@Composable fun SectionHead(title: String, modifier: Modifier = Modifier, action: String? = null, extra: (@Composable RowScope.() -> Unit)? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = Sp.xl, bottom = Sp.s), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = P.txt, modifier = Modifier.weight(1f))
        extra?.invoke(this)
        if (action != null) SmallAction(action) { onAction?.invoke() }
    }
}

@Composable fun SmallAction(text: String, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = P.acc, modifier = Modifier.clip(CircleShape).background(P.acc.copy(.12f)).clickable(onClick = onClick).heightIn(min = 40.dp).wrapContentHeight().padding(horizontal = 12.dp, vertical = 6.dp))
}

@Composable fun Pill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = P
    Box(modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (selected) p.acc.copy(.18f) else p.fg.copy(.06f))
        .border(1.dp, if (selected) p.acc else p.line, CircleShape).clickable(onClick = onClick).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) p.acc else p.txt, maxLines = 1)
    }
}

@Composable fun GradButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val p = P; val h = LocalHapticFeedback.current
    Box(modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp)).background(if (enabled) p.grad else Brush.linearGradient(listOf(p.line, p.line)))
        .clickable(enabled = enabled) { h.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }, contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = p.onAcc, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = P.mut, onClick: () -> Unit) {
    Box(modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(P.fg.copy(.06f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable fun Seg(options: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier, tint: ((String) -> Color)? = null, onSelect: (String) -> Unit) {
    val p = P
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.fg.copy(.05f)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (k, label) -> val on = k == selected; val c = tint?.invoke(k) ?: p.acc
            Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(12.dp)).background(if (on) c.copy(.2f) else Color.Transparent).clickable { onSelect(k) }, contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) c else p.mut)
            }
        }
    }
}

@Composable fun Ring(progress: Float, color: Color, size: Dp = 140.dp, stroke: Dp = 14.dp, content: @Composable BoxScope.() -> Unit) {
    val a by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1100, easing = FastOutSlowInEasing), label = "ring")
    val track = P.fg.copy(.08f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx(); val r = Size(this.size.width - sw, this.size.height - sw); val tl = Offset(sw / 2, sw / 2)
            drawArc(track, 0f, 360f, false, tl, r, style = Stroke(sw))
            drawArc(Brush.sweepGradient(listOf(color.copy(.55f), color, color)), -90f, 360f * a, false, tl, r, style = Stroke(sw, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable fun Donut(parts: List<Pair<Color, Double>>, size: Dp = 140.dp, content: @Composable BoxScope.() -> Unit) {
    val total = parts.sumOf { it.second }.takeIf { it > 0 } ?: 1.0
    val anim by animateFloatAsState(1f, tween(900), label = "donut"); var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    val k by animateFloatAsState(if (start) 1f else 0f, tween(900, easing = FastOutSlowInEasing), label = "dk")
    val track = P.fg.copy(.08f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 20.dp.toPx(); val r = Size(this.size.width - sw, this.size.height - sw); val tl = Offset(sw / 2, sw / 2)
            drawArc(track, 0f, 360f, false, tl, r, style = Stroke(sw)); var ang = -90f
            parts.forEach { (c, v) -> val sweep = (v / total * 360f).toFloat() * k * anim; drawArc(c, ang, sweep, false, tl, r, style = Stroke(sw)); ang += sweep }
        }
        content()
    }
}

@Composable fun ProgressBar(frac: Float, brush: Brush, modifier: Modifier = Modifier, height: Dp = 9.dp) {
    var go by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { go = true }
    val a by animateFloatAsState(if (go) frac.coerceIn(0f, 1f) else 0f, tween(900, easing = FastOutSlowInEasing), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(P.fg.copy(.07f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(a).clip(CircleShape).background(brush))
    }
}
@Composable fun barBrush(frac: Double, hasLimit: Boolean = true): Brush = when {
    !hasLimit -> SolidColor(Color(0xFF64748B)); frac >= 1 -> SolidColor(Color(0xFFEF4444)); frac >= .8 -> SolidColor(Color(0xFFFBBF24)); else -> P.grad }

/** Money number: always LTR so digits never flip in Arabic text. */
@Composable fun Num(text: String, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium, color: Color = P.txt, modifier: Modifier = Modifier) {
    Text(text, style = style.copy(textDirection = TextDirection.Ltr), color = color, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
@Composable fun AnimNum(value: Double, suffix: String, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleLarge, color: Color = P.txt) {
    val v by animateFloatAsState(value.toFloat(), tween(750, easing = FastOutSlowInEasing), label = "num")
    Num(Calc.fmt(v.toDouble()) + " " + suffix, style, color)
}

/** Value cell (3 per row): emoji, small label, big value. */
@Composable fun Cell(emoji: String, label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = P.acc, onClick: (() -> Unit)? = null) {
    val p = P
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(p.fg.copy(.04f)).border(1.dp, p.line, RoundedCornerShape(16.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 22.sp); Text(label, style = MaterialTheme.typography.labelSmall, color = p.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Num(value, MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center), valueColor)
    }
}

@Composable fun SwitchRow(text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(P.fg.copy(.04f)).clickable { onChange(!on) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = P.txt, modifier = Modifier.weight(1f))
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = P.acc, checkedThumbColor = P.onAcc))
    }
}

@Composable fun Insight(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = P.txt, modifier = modifier.fillMaxWidth().padding(top = Sp.s).clip(RoundedCornerShape(14.dp)).background(P.fg.copy(.05f)).padding(12.dp))
}

@Composable fun Empty(emoji: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val inf = rememberInfiniteTransition(label = "e"); val y by inf.animateFloat(0f, -6f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "y")
        Text(emoji, fontSize = 44.sp, modifier = Modifier.offset(y = y.dp)); Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = P.mut, textAlign = TextAlign.Center)
    }
}

/** Compact one-hand keypad: 4 columns × 3 rows. */
@Composable fun Keypad(hand: String, onKey: (String) -> Unit) {
    val p = P; val h = LocalHapticFeedback.current
    val keys = listOf("1", "2", "3", "⌫", "4", "5", "6", ".", "7", "8", "9", "0")
    val narrow = hand != "both"
    Box(Modifier.fillMaxWidth(), contentAlignment = if (hand == "left") Alignment.CenterEnd else Alignment.CenterStart) {
        // In RTL: Start = right side (right thumb)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(Modifier.fillMaxWidth(if (narrow) .74f else 1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                keys.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { k ->
                            Box(Modifier.weight(1f).height(if (narrow) 50.dp else 46.dp).clip(RoundedCornerShape(13.dp)).background(p.fg.copy(.05f)).border(1.dp, p.line, RoundedCornerShape(13.dp))
                                .clickable { h.performHapticFeedback(HapticFeedbackType.TextHandleMove); onKey(k) }, contentAlignment = Alignment.Center) {
                                Text(k, style = MaterialTheme.typography.titleLarge, color = if (k == "⌫") p.outC else p.txt)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun applyKey(cur: String, k: String): String {
    var a = cur
    when (k) {
        "⌫" -> a = if (a.length > 1) a.dropLast(1) else "0"
        "." -> if (!a.contains('.')) a += "."
        else -> { if (a.contains('.') && a.substringAfter('.').length >= 2) return a; a = if (a == "0") k else a + k; if (a.replace(".", "").length > 9) return cur }
    }
    return a
}

@Composable fun Dot(color: Color, pulse: Boolean = false) {
    val inf = rememberInfiniteTransition(label = "d"); val s = inf.animateFloat(1f, if (pulse) 1.6f else 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "s")
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        if (pulse) Box(Modifier.size(9.dp).graphicsLayer { scaleX = s.value; scaleY = s.value }.clip(CircleShape).background(color.copy(.3f)))
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
    }
}

/** "a / b cur" that reads right in Arabic: numbers stay LTR, currency on the left. */
@Composable fun PairNum(a: String, b: String, cur: String, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelLarge, color: Color = P.txt) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Num(a, style, color); Text(" / ", style = style, color = P.mut); Num(b, style, color)
        if (cur.isNotBlank()) Text(" $cur", style = MaterialTheme.typography.labelSmall, color = P.mut)
    }
}
