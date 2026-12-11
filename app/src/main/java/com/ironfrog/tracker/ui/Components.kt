package com.ironfrog.tracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Fill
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Page background: a soft blue glow at the top fading to near-black. */
fun Modifier.frogBackground(): Modifier = this.background(Brush.verticalGradient(listOf(Frog.BgTop, Frog.Bg, Frog.BgBottom)))

@Composable
fun FrogCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Frog.CardTop, Frog.CardBottom)))
            .border(1.dp, Frog.Edge, shape)
            .padding(20.dp),
        content = content,
    )
}

/** The big blue card for what matters most on a screen. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .shadow(22.dp, shape, ambientColor = Frog.Blue, spotColor = Frog.Blue)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Frog.HeroTop, Frog.HeroBottom)))
    ) {
        // Orange glow in the corner gives the card depth.
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                Brush.radialGradient(listOf(Frog.Orange.copy(alpha = 0.35f), Color.Transparent), center = Offset(size.width, 0f), radius = size.width * 0.7f),
                radius = size.width * 0.7f, center = Offset(size.width, 0f),
            )
        }
        Column(Modifier.border(1.dp, Color(0x33FFFFFF), shape).padding(22.dp), content = content)
    }
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .shadow(if (enabled) 16.dp else 0.dp, shape, ambientColor = Frog.OrangeDeep, spotColor = Frog.OrangeDeep),
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Frog.OnOrange, disabledContainerColor = Frog.Surface2),
    ) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 66.dp)
                .background(if (enabled) Brush.verticalGradient(listOf(Frog.OrangeHot, Frog.OrangeDeep)) else Brush.verticalGradient(listOf(Frog.Surface2, Frog.Surface2))),
            contentAlignment = Alignment.Center,
        ) { Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = if (enabled) Frog.OnOrange else Frog.Muted) }
    }
}

@Composable
fun SoftButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 54.dp).border(1.dp, Frog.Edge, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Frog.Surface2, contentColor = Frog.Orange),
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun SectionLabel(text: String) {
    Text(text.uppercase(), color = Frog.Orange, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp)
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, unit: String? = null) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Frog.CardTop, Frog.CardBottom)))
            .border(1.dp, Frog.Edge, shape)
            .padding(horizontal = 14.dp, vertical = 16.dp)
    ) {
        Text(label.uppercase(), color = Frog.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        VSpace(4)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = Frog.Text, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
            if (unit != null) Text(" $unit", color = Frog.BlueLight, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
fun NumberField(label: String, value: String, modifier: Modifier = Modifier, decimal: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || (decimal && it == '.') }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
fun TextFieldRow(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, modifier = modifier.fillMaxWidth())
}

/** Simple line chart; points are (x index, y). */
@Composable
fun LineChart(values: List<Double>, modifier: Modifier = Modifier, color: Color = Frog.Orange, invert: Boolean = false) {
    if (values.size < 2) {
        Box(modifier.height(120.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("Not enough data yet", color = Frog.Muted)
        }
        return
    }
    val min = values.min(); val max = values.max()
    val span = (max - min).takeIf { it > 0 } ?: 1.0
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtNum(if (invert) min else max), color = Frog.Muted, fontSize = 12.sp)
        }
        Canvas(Modifier.fillMaxWidth().height(140.dp).padding(vertical = 6.dp)) {
            val stepX = size.width / (values.size - 1)
            fun y(v: Double): Float {
                val t = ((v - min) / span).toFloat()
                return if (invert) t * size.height else size.height - t * size.height
            }
            for (i in 0..3) {
                val gy = size.height * i / 3f
                drawLine(Frog.Surface2, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 2f)
            }
            val path = Path()
            values.forEachIndexed { i, v ->
                val p = Offset(i * stepX, y(v))
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            val area = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)), style = Fill)
            drawPath(path, color, style = Stroke(width = 7f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            values.forEachIndexed { i, v -> drawCircle(Frog.Bg, 9f, Offset(i * stepX, y(v))); drawCircle(color, 6f, Offset(i * stepX, y(v))) }
        }
        Text(fmtNum(if (invert) max else min), color = Frog.Muted, fontSize = 12.sp)
    }
}

@Composable
fun BarChart(values: List<Pair<String, Double>>, modifier: Modifier = Modifier, color: Color = Frog.Blue) {
    if (values.isEmpty()) {
        Box(modifier.height(120.dp).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("Not enough data yet", color = Frog.Muted) }
        return
    }
    val max = values.maxOf { it.second }.takeIf { it > 0 } ?: 1.0
    Row(modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        values.forEach { (label, v) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(fmtNum(v / 1000.0) + "k", color = Frog.Muted, fontSize = 10.sp)
                Box(
                    Modifier.fillMaxWidth().height((110 * (v / max)).coerceAtLeast(2.0).dp)
                        .background(Brush.verticalGradient(listOf(Frog.BlueLight, color)), RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                )
                Spacer(Modifier.height(4.dp))
                Text(label, color = Frog.Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun HSpace(w: Int = 10) = Spacer(Modifier.width(w.dp))

@Composable
fun VSpace(h: Int = 12) = Spacer(Modifier.height(h.dp))

fun fmtNum(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else "%.1f".format(d)

fun fmtPace(minPerMile: Double): String {
    val m = minPerMile.toInt(); val s = ((minPerMile - m) * 60).toInt()
    return "%d:%02d /mi".format(m, s)
}

/** Epley estimate of a one-rep max. */
fun e1rm(weight: Double, reps: Int): Double = if (reps <= 0) 0.0 else if (reps == 1) weight else weight * (1 + reps / 30.0)
