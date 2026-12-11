package com.ironfrog.tracker.ui

import androidx.compose.material.icons.filled.PlayArrow


import androidx.compose.ui.graphics.Color

import androidx.compose.ui.graphics.Brush

import androidx.compose.foundation.layout.height

import androidx.compose.ui.draw.shadow

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.border

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironfrog.tracker.data.AppData
import com.ironfrog.tracker.data.Exercise
import com.ironfrog.tracker.data.ExerciseLog
import com.ironfrog.tracker.data.Repository
import com.ironfrog.tracker.data.SetLog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WorkoutScreen(repo: Repository, hs: HealthState, workoutId: String, onClose: () -> Unit) {
    val data by repo.data.collectAsState()
    val w = data.workouts.firstOrNull { it.id == workoutId }
    if (w == null) { LaunchedEffect(Unit) { onClose() }; return }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var swapIndex by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    var choosingNext by remember { mutableStateOf(false) }
    var editRest by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    val paused = w.pausedAt != null
    // Ticks the workout clock and the rest timer while the workout runs.
    LaunchedEffect(w.started, paused, w.restEndAt) {
        while (w.started && !paused) {
            now = System.currentTimeMillis()
            val end = repo.data.value.workouts.firstOrNull { it.id == workoutId }?.restEndAt
            if (end != null && now >= end) { buzz(ctx); repo.clearRest(workoutId) }
            delay(250)
        }
    }

    fun updateEx(i: Int, change: (ExerciseLog) -> ExerciseLog) = repo.updateWorkout(workoutId) { wl ->
        wl.copy(exercises = wl.exercises.mapIndexed { j, e -> if (j == i) change(e) else e })
    }
    fun goTo(i: Int) { choosingNext = false; repo.updateWorkout(workoutId) { it.copy(current = i) } }

    val cur = w.current.coerceIn(0, (w.exercises.size - 1).coerceAtLeast(0))
    val allDone = w.exercises.isNotEmpty() && w.exercises.all { e -> e.sets.all { it.done } }
    val elapsed = if (!w.started) 0L else ((w.pausedAt ?: now) - w.startedAt - w.pausedMs).coerceAtLeast(0)

    Box(Modifier.fillMaxSize().frogBackground(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            // Top bar: close, name, clock, pause.
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = Frog.Muted) }
                Column(Modifier.weight(1f)) {
                    Text(w.routineName, style = MaterialTheme.typography.headlineLarge, color = Frog.Text)
                    val state = when { !w.started -> "READY"; paused -> "PAUSED"; else -> "IN PROGRESS" }
                    Text(
                        "$state · ${clock(elapsed)} · ${w.exercises.sumOf { e -> e.sets.count { it.done } }} SETS DONE",
                        color = if (paused) Frog.Orange else Frog.BlueLight, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp,
                    )
                }
                if (w.started) {
                    val shape = RoundedCornerShape(18.dp)
                    Box(
                        Modifier.size(56.dp).clip(shape)
                            .background(if (paused) Brush.verticalGradient(listOf(Frog.OrangeHot, Frog.OrangeDeep)) else Brush.verticalGradient(listOf(Frog.Surface2, Frog.Surface2)))
                            .border(1.dp, Frog.Edge, shape)
                            .clickable { if (paused) repo.resumeWorkout(workoutId) else repo.pauseWorkout(workoutId) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (paused) Icon(Icons.Filled.PlayArrow, "Resume", tint = Frog.OnOrange, modifier = Modifier.size(32.dp))
                        else Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Pause symbol: two bars.
                            repeat(2) { Box(Modifier.size(width = 7.dp, height = 24.dp).background(Frog.Orange, RoundedCornerShape(2.dp))) }
                        }
                    }
                }
            }
            // One small bar per exercise: done, current, still to do. Tap to jump.
            if (w.started && w.exercises.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    w.exercises.forEachIndexed { i, e ->
                        val done = e.sets.all { it.done }
                        Box(
                            Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                                .background(
                                    when {
                                        i == cur && !choosingNext -> Brush.horizontalGradient(listOf(Frog.Orange, Frog.Blue))
                                        done -> Brush.horizontalGradient(listOf(Frog.OrangeHot, Frog.OrangeDeep))
                                        else -> Brush.horizontalGradient(listOf(Frog.Surface2, Frog.Surface2))
                                    }
                                )
                                .clickable { goTo(i) }
                        )
                    }
                }
                VSpace(12)
            }

            LazyColumn(
                Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when {
                    !w.started -> {
                        item {
                            HeroCard {
                                Text("TODAY'S LINEUP", color = Frog.OrangeHot, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp)
                                VSpace(6)
                                if (w.exercises.isEmpty()) Text("Empty workout. Add exercises as you go.", color = Frog.BlueLight)
                                w.exercises.forEachIndexed { i, e ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${i + 1}", color = Frog.OrangeHot, fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.widthIn(min = 28.dp))
                                        Text(e.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                                        Text("${e.sets.size} × ${e.targetReps}", color = Frog.BlueLight, fontSize = 14.sp)
                                    }
                                }
                                VSpace(14)
                                BigButton("Start workout") { repo.beginWorkout(workoutId) }
                            }
                        }
                        item { SoftButton("Add exercise", Modifier.fillMaxWidth()) { adding = true } }
                        item {
                            TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.fillMaxWidth()) { Text("Cancel this workout", color = Frog.Muted) }
                        }
                    }
                    paused -> item {
                        HeroCard {
                            Text("PAUSED", color = Frog.OrangeHot, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp)
                            Text(clock(elapsed), style = MaterialTheme.typography.displayLarge, color = Color.White)
                            w.restLeftMs?.let { Text("Rest left: ${clock(it)}", color = Frog.BlueLight, fontWeight = FontWeight.SemiBold) }
                            VSpace(14)
                            BigButton("Resume") { repo.resumeWorkout(workoutId) }
                        }
                    }
                    choosingNext || w.exercises.isEmpty() -> {
                        item {
                            Text(if (allDone) "Every set is done" else "Pick your next exercise", style = MaterialTheme.typography.headlineMedium, color = Frog.Text)
                        }
                        val order = w.exercises.indices.sortedBy { i -> if (w.exercises[i].sets.all { it.done }) 1 else 0 }
                        order.forEach { i ->
                            val e = w.exercises[i]
                            val done = e.sets.all { it.done }
                            item(key = "next-$i") {
                                FrogCard(Modifier.clickable { goTo(i) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(e.name, style = MaterialTheme.typography.titleLarge, color = if (done) Frog.Muted else Frog.Text)
                                            Text(
                                                if (done) "Done · ${e.sets.size} sets" else "${e.sets.count { it.done }} of ${e.sets.size} sets · ${e.targetReps} reps",
                                                color = Frog.Muted, fontSize = 14.sp,
                                            )
                                        }
                                        if (done) Icon(Icons.Filled.Check, "Done", tint = Frog.Good)
                                        else Text("GO", color = Frog.Orange, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                                    }
                                }
                            }
                        }
                        item { SoftButton("Add a different exercise", Modifier.fillMaxWidth()) { adding = true } }
                    }
                    else -> item(key = "focus-$cur") {
                        val e = w.exercises[cur]
                        ExerciseCard(
                            e = e,
                            position = "EXERCISE ${cur + 1} OF ${w.exercises.size}",
                            last = repo.lastLog(e.exerciseId, beforeWorkout = workoutId, d = data),
                            onSwap = { swapIndex = cur },
                            onRest = { editRest = true },
                            onSet = { si, s ->
                                updateEx(cur) { ex -> ex.copy(sets = ex.sets.mapIndexed { k, old -> if (k == si) s else old }) }
                                if (s.done) {
                                    repo.startRest(workoutId, e.restSec * 1000L)
                                    val nowDone = e.sets.mapIndexed { k, old -> if (k == si) s else old }.all { it.done }
                                    if (nowDone) choosingNext = true
                                }
                            },
                            onAddSet = { updateEx(cur) { ex -> ex.copy(sets = ex.sets + (ex.sets.lastOrNull()?.copy(done = false, doneAt = null) ?: SetLog())) } },
                            onRemoveSet = { updateEx(cur) { ex -> ex.copy(sets = ex.sets.dropLast(1)) } },
                            onRemove = {
                                repo.updateWorkout(workoutId) { wl ->
                                    wl.copy(exercises = wl.exercises.filterIndexed { j, _ -> j != cur }, current = (cur - 1).coerceAtLeast(0))
                                }
                                choosingNext = true
                            },
                        )
                        VSpace(10)
                        SoftButton("Choose another exercise", Modifier.fillMaxWidth()) { choosingNext = true }
                    }
                }
                if (w.started && !paused) item {
                    VSpace(6)
                    BigButton(if (allDone) "Finish workout" else "I'm a little bitch") { confirmFinish = true }
                    VSpace(8)
                    TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Discard workout", color = Frog.Bad)
                    }
                }
            }

            // Rest timer: starts by itself when a set is checked off.
            val restEnd = w.restEndAt
            if (w.started && !paused && restEnd != null) {
                val leftMs = (restEnd - now).coerceAtLeast(0)
                HeroCard(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("REST", color = Frog.OrangeHot, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp)
                            Text(clock(leftMs + 999), style = MaterialTheme.typography.displayLarge, color = Color.White)
                        }
                        RestChip("−15") { repo.adjustRest(workoutId, -15_000) }
                        HSpace(8)
                        RestChip("+15") { repo.adjustRest(workoutId, 15_000) }
                        HSpace(8)
                        RestChip("Skip") { repo.clearRest(workoutId) }
                    }
                    VSpace(10)
                    Box(Modifier.fillMaxWidth().height(5.dp).background(Color(0x33FFFFFF), RoundedCornerShape(3.dp))) {
                        Box(
                            Modifier.fillMaxWidth((leftMs.toFloat() / w.restTotalMs.coerceAtLeast(1)).coerceIn(0f, 1f)).height(5.dp)
                                .background(Frog.Orange, RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
    }

    swapIndex?.let { idx ->
        val current = w.exercises.getOrNull(idx)
        ExercisePicker(repo, data, title = "Swap ${current?.name ?: ""} for today", onDismiss = { swapIndex = null }) { ex ->
            swapIndex = null
            if (current != null) updateEx(idx) {
                repo.buildLog(ex, it.sets.size, it.targetReps, it.restSec, data, swappedFrom = it.swappedFrom ?: it.name)
            }
        }
    }
    if (adding) ExercisePicker(repo, data, title = "Add exercise", onDismiss = { adding = false }) { ex ->
        adding = false
        val newIndex = w.exercises.size
        repo.updateWorkout(workoutId) { wl ->
            wl.copy(exercises = wl.exercises + repo.buildLog(ex, 3, "8-10", 90, data), current = if (wl.started) newIndex else wl.current)
        }
        if (w.started) choosingNext = false
    }
    if (editRest) {
        val e = w.exercises.getOrNull(cur)
        var text by remember { mutableStateOf(e?.restSec?.toString() ?: "90") }
        AlertDialog(
            onDismissRequest = { editRest = false },
            title = { Text("Rest for ${e?.name ?: "this exercise"}") },
            text = { NumberField("Seconds", text, decimal = false) { text = it } },
            confirmButton = {
                TextButton(onClick = {
                    editRest = false
                    text.toIntOrNull()?.takeIf { it in 5..900 }?.let { sec -> updateEx(cur) { it.copy(restSec = sec) } }
                }) { Text("Save", color = Frog.Orange, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editRest = false }) { Text("Cancel") } },
        )
    }
    if (confirmFinish) AlertDialog(
        onDismissRequest = { confirmFinish = false },
        title = { Text(if (allDone) "Finish workout?" else "Quit with sets left?") },
        text = {
            val left = w.exercises.sumOf { e -> e.sets.count { !it.done } }
            val health = if (hs.canWrite) "It will also be sent to Samsung Health through Health Connect." else "Connect Samsung Health in the Watch tab to send workouts there too."
            Text((if (allDone) "" else "$left sets aren't checked off. Only the checked sets are saved. ") + health)
        },
        confirmButton = {
            TextButton(onClick = {
                confirmFinish = false
                repo.finishWorkout(workoutId)
                if (hs.canWrite) scope.launch {
                    val done = repo.data.value.workouts.first { it.id == workoutId }
                    hs.manager.writeWorkout(done, repo.data.value)
                        .onSuccess { repo.updateWorkout(workoutId) { it.copy(sentToHealth = true) } }
                }
                onClose()
            }) { Text("Finish", color = Frog.Orange, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Keep going") } },
    )
    if (confirmDiscard) AlertDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text("Discard this workout?") },
        text = { Text("The sets you logged in it will be deleted.") },
        confirmButton = { TextButton(onClick = { confirmDiscard = false; repo.discardWorkout(workoutId); onClose() }) { Text("Discard", color = Frog.Bad) } },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Cancel") } },
    )
}

private fun clock(ms: Long): String {
    val t = ms / 1000
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, (t / 60) % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
}

@Composable
private fun ExerciseCard(
    e: ExerciseLog, position: String, last: ExerciseLog?,
    onSwap: () -> Unit, onRest: () -> Unit, onSet: (Int, SetLog) -> Unit, onAddSet: () -> Unit, onRemoveSet: () -> Unit, onRemove: () -> Unit,
) {
    FrogCard {
        Text(position, color = Frog.Orange, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp)
        VSpace(4)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.headlineMedium, color = Frog.Text)
                val lastDone = last?.sets?.filter { it.done }.orEmpty()
                val hint = if (lastDone.isEmpty()) "First time" else "Last time: " + lastDone.joinToString("  ") { "${fmtNum(it.weight)}×${it.reps}" }
                Text(hint, color = Frog.Muted, fontSize = 14.sp)
                Text("Target ${e.sets.size} × ${e.targetReps}" + (e.swappedFrom?.let { " · swapped from $it" } ?: ""), color = Frog.Muted, fontSize = 13.sp)
            }
            SoftButton("Swap", onClick = onSwap)
        }
        VSpace(8)
        e.sets.forEachIndexed { si, s -> SetRow(si, s) { onSet(si, it) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onAddSet) { Text("+ Set", color = Frog.BlueLight, fontSize = 16.sp) }
            TextButton(onClick = onRest) { Text("Rest " + "%d:%02d".format(e.restSec / 60, e.restSec % 60), color = Frog.BlueLight, fontSize = 16.sp) }
            if (e.sets.size > 1) TextButton(onClick = onRemoveSet) { Text("− Set", color = Frog.Muted, fontSize = 16.sp) }
            Box(Modifier.weight(1f))
            TextButton(onClick = onRemove) { Text("Remove", color = Frog.Muted) }
        }
    }
}

@Composable
private fun RestChip(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 60.dp, height = 48.dp)
            .background(androidx.compose.ui.graphics.Color(0x22FFFFFF), RoundedCornerShape(14.dp))
            .border(1.dp, androidx.compose.ui.graphics.Color(0x44FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

/** A big, bold number box with its unit on the right, like "190 lb". */
@Composable
private fun SetField(value: String, unit: String, decimal: Boolean, modifier: Modifier, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || (decimal && it == '.') }) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(color = Frog.Text, fontSize = 24.sp, fontWeight = FontWeight.Black),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Frog.Orange),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = if (decimal) androidx.compose.ui.text.input.KeyboardType.Decimal else androidx.compose.ui.text.input.KeyboardType.Number,
        ),
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().height(60.dp)
                    .background(Frog.BgBottom.copy(alpha = 0.7f), shape)
                    .border(1.dp, Frog.Muted.copy(alpha = 0.35f), shape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text("–", color = Frog.Muted, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    inner()
                }
                Text(unit, color = Frog.BlueLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun SetRow(index: Int, s: SetLog, onChange: (SetLog) -> Unit) {
    var wText by remember(index, s.done) { mutableStateOf(if (s.weight == 0.0) "" else fmtNum(s.weight)) }
    var rText by remember(index, s.done) { mutableStateOf(if (s.reps == 0) "" else s.reps.toString()) }
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("${index + 1}", color = Frog.Muted, fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.widthIn(min = 22.dp))
        SetField(wText, "lb", true, Modifier.weight(1.2f)) { wText = it; onChange(s.copy(weight = it.toDoubleOrNull() ?: 0.0)) }
        SetField(rText, "reps", false, Modifier.weight(1f)) { rText = it; onChange(s.copy(reps = it.toIntOrNull() ?: 0)) }
        val shape = RoundedCornerShape(18.dp)
        Box(
            Modifier.size(60.dp)
                .then(if (s.done) Modifier.shadow(12.dp, shape, ambientColor = Frog.OrangeDeep, spotColor = Frog.OrangeDeep) else Modifier)
                .clip(shape)
                .then(
                    if (s.done) Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Frog.OrangeHot, Frog.OrangeDeep)))
                    else Modifier.border(2.dp, Frog.Muted.copy(alpha = 0.6f), shape)
                )
                .clickable { onChange(s.copy(done = !s.done, doneAt = if (!s.done) System.currentTimeMillis() else null)) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Check, "Set done", tint = if (s.done) Frog.OnOrange else Frog.Muted.copy(alpha = 0.5f), modifier = Modifier.size(32.dp)) }
    }
}

@Composable
fun ExercisePicker(repo: Repository, data: AppData, title: String, onDismiss: () -> Unit, onPick: (Exercise) -> Unit) {
    var query by remember { mutableStateOf("") }
    var newMuscle by remember { mutableStateOf("") }
    val matches = data.exercises.filter { query.isBlank() || it.name.contains(query, true) || it.muscle.contains(query, true) }
        .sortedWith(compareBy({ it.muscle }, { it.name }))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text("Search or type a new exercise") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                VSpace(8)
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(matches, key = { it.id }) { ex ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(ex) }.padding(vertical = 12.dp)) {
                            Text(ex.name, color = Frog.Text, fontSize = 17.sp, modifier = Modifier.weight(1f))
                            Text(ex.muscle, color = Frog.Muted, fontSize = 14.sp)
                        }
                    }
                    if (query.isNotBlank() && data.exercises.none { it.name.equals(query.trim(), true) }) item {
                        VSpace(8)
                        OutlinedTextField(newMuscle, { newMuscle = it }, label = { Text("Muscle group (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        TextButton(onClick = {
                            val ex = Exercise(repo.newId(), query.trim(), newMuscle.trim().ifBlank { "Other" }, "WEIGHTLIFTING")
                            repo.update { it.copy(exercises = it.exercises + ex) }
                            onPick(ex)
                        }) { Text("Create \"${query.trim()}\"", color = Frog.Orange, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun buzz(ctx: Context) {
    runCatching {
        val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250), -1))
    }
}
