package com.ironfrog.tracker.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironfrog.tracker.bag.BagService
import com.ironfrog.tracker.bag.BagTimer
import com.ironfrog.tracker.bag.Phase
import com.ironfrog.tracker.bag.mmss
import com.ironfrog.tracker.bag.totalSec
import com.ironfrog.tracker.data.AppData
import com.ironfrog.tracker.data.BagPreset
import com.ironfrog.tracker.data.Repository
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A heavy bag hanging from its chain, for the tab bar. */
val BagIcon: ImageVector = ImageVector.Builder("bag", 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(11f, 1f); lineTo(13f, 1f); lineTo(13f, 4f); lineTo(11f, 4f); close()
        moveTo(8f, 5f); lineTo(16f, 5f); quadTo(18f, 5f, 18f, 7f); lineTo(18f, 20f)
        quadTo(18f, 23f, 15f, 23f); lineTo(9f, 23f); quadTo(6f, 23f, 6f, 20f); lineTo(6f, 7f)
        quadTo(6f, 5f, 8f, 5f); close()
    }
}.build()

private fun parseTime(s: String): Int? {
    val t = s.trim()
    if (t.contains(":")) {
        val (m, sec) = t.split(":", limit = 2)
        return (m.toIntOrNull() ?: 0) * 60 + (sec.toIntOrNull() ?: return null)
    }
    return t.toIntOrNull()
}

@Composable
fun BagScreen(repo: Repository, data: AppData) {
    val ctx = LocalContext.current
    val st by BagTimer.state.collectAsState()
    val running = st.phase in listOf(Phase.Prep, Phase.Round, Phase.Rest)
    val selected = data.bagPresets.firstOrNull { it.id == data.lastBagPresetId } ?: data.bagPresets.firstOrNull()
    var editing by remember { mutableStateOf<BagPreset?>(null) }
    var confirmStop by remember { mutableStateOf(false) }

    // Keep the screen awake while the timer is on screen and running.
    val view = LocalView.current
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    var startAfterAsk by remember { mutableStateOf<BagPreset?>(null) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        startAfterAsk?.let { BagService.start(ctx, it) }; startAfterAsk = null
    }
    fun start(p: BagPreset) {
        repo.selectBagPreset(p.id)
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) { startAfterAsk = p; askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) }
        else BagService.start(ctx, p)
    }

    // Send any bag sessions that didn't reach Samsung Health yet.
    androidx.compose.runtime.LaunchedEffect(data.bagSessions.count { !it.sentToHealth }) {
        val hm = com.ironfrog.tracker.health.HealthManager(ctx.applicationContext)
        val unsent = data.bagSessions.filter { !it.sentToHealth }
        if (unsent.isNotEmpty() && !running && hm.canWrite()) unsent.forEach { s -> hm.writeBoxing(s).onSuccess { repo.markBagSent(s.id) } }
    }

    val monday = LocalDate.now().minusDays((LocalDate.now().dayOfWeek.value - 1).toLong())
    val weekSessions = data.bagSessions.filter { !LocalDate.parse(it.date).isBefore(monday) }

    ScreenList {
        item {
            Header("HEAVY BAG", "${weekSessions.size} sessions · ${weekSessions.sumOf { it.roundsDone }} rounds this week")
        }

        if (running || st.phase == Phase.Done) item {
            val p = st.preset
            val work = st.phase == Phase.Round
            val shape = RoundedCornerShape(30.dp)
            val glow = if (work) Frog.OrangeDeep else Frog.Blue
            Column(
                Modifier.fillMaxWidth()
                    .shadow(24.dp, shape, ambientColor = glow, spotColor = glow)
                    .clip(shape)
                    .background(
                        if (work) Brush.linearGradient(listOf(Frog.OrangeHot, Frog.OrangeDeep, Color(0xFFB83E00)))
                        else Brush.linearGradient(listOf(Frog.HeroTop, Frog.HeroBottom))
                    )
                    .border(1.dp, Color(0x33FFFFFF), shape)
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val ink = if (work) Frog.OnOrange else Color.White
                val label = when (st.phase) {
                    Phase.Prep -> "GET READY"
                    Phase.Round -> "ROUND ${st.round} OF ${p?.rounds ?: 0}"
                    Phase.Rest -> "REST · ROUND ${st.round + 1} NEXT"
                    Phase.Done -> "DONE"
                    else -> ""
                } + if (st.paused) " · PAUSED" else ""
                Text(label, color = if (work) Frog.OnOrange else Frog.OrangeHot, fontWeight = FontWeight.Black, fontSize = 15.sp, letterSpacing = 2.sp)
                if (st.phase == Phase.Done) {
                    Text("${st.roundsDone}", color = ink, fontSize = 110.sp, fontWeight = FontWeight.Black, lineHeight = 112.sp)
                    Text(
                        "rounds on the bag" + if (st.saved) ". Saved to your history." else ".",
                        color = Frog.BlueLight, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    )
                    VSpace(14)
                    BigButton("Done") { BagTimer.reset() }
                } else {
                    Text(
                        mmss((st.leftMs + 999) / 1000), color = ink, fontSize = 110.sp, fontWeight = FontWeight.Black,
                        letterSpacing = (-3).sp, lineHeight = 112.sp,
                    )
                    // Round dots: filled for rounds done.
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(p?.rounds ?: 0) { i ->
                            Box(
                                Modifier.height(8.dp).padding(horizontal = 0.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            i < st.roundsDone -> if (work) Frog.OnOrange else Frog.Orange
                                            i == st.roundsDone && st.phase == Phase.Round -> Color(0x99FFFFFF)
                                            else -> Color(0x33FFFFFF)
                                        }
                                    )
                                    .padding(horizontal = 12.dp)
                            )
                        }
                    }
                    VSpace(10)
                    Box(Modifier.fillMaxWidth().height(6.dp).background(Color(0x33FFFFFF), RoundedCornerShape(3.dp))) {
                        Box(
                            Modifier.fillMaxWidth((st.leftMs.toFloat() / st.phaseMs.coerceAtLeast(1)).coerceIn(0f, 1f)).height(6.dp)
                                .background(if (work) Frog.OnOrange else Frog.Orange, RoundedCornerShape(3.dp))
                        )
                    }
                    VSpace(18)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1.4f)) {
                            if (work) {
                                // White button on the orange card so it stands out.
                                Box(
                                    Modifier.fillMaxWidth().height(66.dp).clip(RoundedCornerShape(20.dp)).background(Color.White)
                                        .clickable { if (st.paused) BagService.resume(ctx) else BagService.pause(ctx) },
                                    contentAlignment = Alignment.Center,
                                ) { Text(if (st.paused) "RESUME" else "PAUSE", color = Frog.OnOrange, style = MaterialTheme.typography.labelLarge) }
                            } else BigButton(if (st.paused) "Resume" else "Pause") { if (st.paused) BagService.resume(ctx) else BagService.pause(ctx) }
                        }
                        Box(
                            Modifier.weight(1f).height(66.dp).clip(RoundedCornerShape(20.dp)).background(Color(0x33000000))
                                .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(20.dp))
                                .clickable { confirmStop = true },
                            contentAlignment = Alignment.Center,
                        ) { Text("STOP", color = ink, style = MaterialTheme.typography.labelLarge) }
                    }
                    VSpace(8)
                    Text("Keeps ringing with the screen off.", color = if (work) Frog.OnOrange.copy(alpha = 0.7f) else Frog.BlueLight, fontSize = 13.sp)
                }
            }
        }

        if (!running && st.phase != Phase.Done) {
            item { SectionLabel("Your timers") }
            data.bagPresets.forEach { p ->
                item(key = "preset-" + p.id) {
                    val isSel = p.id == selected?.id
                    val shape = RoundedCornerShape(24.dp)
                    FrogCard(
                        Modifier.then(if (isSel) Modifier.border(2.dp, Frog.Orange, shape) else Modifier).clickable { repo.selectBagPreset(p.id) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleLarge, color = Frog.Text)
                                Text(
                                    "${p.rounds} × ${mmss(p.roundSec.toLong())} · ${mmss(p.restSec.toLong())} rest · ${(totalSec(p) + 59) / 60} min",
                                    color = if (isSel) Frog.BlueLight else Frog.Muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                )
                            }
                            TextButton(onClick = { editing = p }) { Text("Edit", color = Frog.Orange, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
            item {
                if (selected != null) BigButton("Start ${selected.name}") { start(selected) }
                VSpace(10)
                SoftButton("New timer", Modifier.fillMaxWidth()) {
                    editing = BagPreset(id = repo.newId(), name = "My timer", rounds = 5, roundSec = 180, restSec = 60)
                }
            }
        }

        val recent = data.bagSessions.sortedByDescending { it.startedAt }.take(6)
        if (recent.isNotEmpty()) item {
            FrogCard {
                SectionLabel("Recent bag work")
                recent.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(LocalDate.parse(s.date).format(DateTimeFormatter.ofPattern("EEE, MMM d")), color = Frog.Muted, modifier = Modifier.weight(1f))
                        Text("${s.presetName} · ${s.roundsDone}/${s.roundsPlanned} rounds", color = Frog.Text, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    editing?.let { p -> PresetEditor(p, canDelete = data.bagPresets.any { it.id == p.id }, onDismiss = { editing = null },
        onSave = { repo.saveBagPreset(it); repo.selectBagPreset(it.id); editing = null },
        onDelete = { repo.deleteBagPreset(p.id); editing = null }) }

    if (confirmStop) AlertDialog(
        onDismissRequest = { confirmStop = false },
        title = { Text("Stop the timer?") },
        text = { Text("Rounds you've finished are saved.") },
        confirmButton = { TextButton(onClick = { confirmStop = false; BagService.stop(ctx) }) { Text("Stop", color = Frog.Orange, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep going") } },
    )
}

@Composable
private fun PresetEditor(p: BagPreset, canDelete: Boolean, onDismiss: () -> Unit, onSave: (BagPreset) -> Unit, onDelete: () -> Unit) {
    var name by remember { mutableStateOf(p.name) }
    var rounds by remember { mutableStateOf(p.rounds.toString()) }
    var round by remember { mutableStateOf(mmss(p.roundSec.toLong())) }
    var rest by remember { mutableStateOf(mmss(p.restSec.toLong())) }
    var warn by remember { mutableStateOf(p.warnSec.toString()) }
    var prep by remember { mutableStateOf(p.prepSec.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (canDelete) "Edit timer" else "New timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextFieldRow("Name", name) { name = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Rounds", rounds, Modifier.weight(1f), decimal = false) { rounds = it }
                    TextFieldRow("Round (m:ss)", round, Modifier.weight(1f)) { round = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextFieldRow("Rest (m:ss)", rest, Modifier.weight(1f)) { rest = it }
                    NumberField("Warning (s)", warn, Modifier.weight(1f), decimal = false) { warn = it }
                }
                NumberField("Get ready (s)", prep, Modifier.fillMaxWidth(), decimal = false) { prep = it }
                if (canDelete) TextButton(onClick = onDelete) { Text("Delete this timer", color = Frog.Bad) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    p.copy(
                        name = name.ifBlank { p.name },
                        rounds = rounds.toIntOrNull()?.coerceIn(1, 50) ?: p.rounds,
                        roundSec = parseTime(round)?.coerceIn(5, 3600) ?: p.roundSec,
                        restSec = parseTime(rest)?.coerceIn(0, 1800) ?: p.restSec,
                        warnSec = warn.toIntOrNull()?.coerceIn(0, 60) ?: p.warnSec,
                        prepSec = prep.toIntOrNull()?.coerceIn(0, 120) ?: p.prepSec,
                    )
                )
            }) { Text("Save", color = Frog.Orange, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
