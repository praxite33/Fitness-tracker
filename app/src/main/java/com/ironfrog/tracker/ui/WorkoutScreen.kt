package com.ironfrog.tracker.ui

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

    var restEnd by remember { mutableStateOf<Long?>(null) }
    var restTotal by remember { mutableStateOf(90_000L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var swapIndex by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(restEnd) {
        val end = restEnd ?: return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            if (now >= end) { buzz(ctx); restEnd = null; break }
            delay(250)
        }
    }

    fun updateEx(i: Int, change: (ExerciseLog) -> ExerciseLog) = repo.updateWorkout(workoutId) { wl ->
        wl.copy(exercises = wl.exercises.mapIndexed { j, e -> if (j == i) change(e) else e })
    }

    Box(Modifier.fillMaxSize().frogBackground(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = Frog.Muted) }
                Column(Modifier.weight(1f)) {
                    Text(w.routineName, style = MaterialTheme.typography.headlineLarge, color = Frog.Text)
                    val mins = ((now - w.startedAt) / 60000).coerceAtLeast(0)
                    Text(
                        "IN PROGRESS · $mins MIN · ${w.exercises.sumOf { e -> e.sets.count { it.done } }} SETS DONE",
                        color = Frog.BlueLight, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp,
                    )
                }
            }
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(w.exercises.size, key = { i -> "${w.exercises[i].exerciseId}-$i" }) { i ->
                    val e = w.exercises[i]
                    ExerciseCard(
                        e = e,
                        last = repo.lastLog(e.exerciseId, beforeWorkout = workoutId, d = data),
                        onSwap = { swapIndex = i },
                        onSet = { si, s ->
                            updateEx(i) { ex -> ex.copy(sets = ex.sets.mapIndexed { k, old -> if (k == si) s else old }) }
                            if (s.done) { restTotal = e.restSec * 1000L; restEnd = System.currentTimeMillis() + restTotal }
                        },
                        onAddSet = { updateEx(i) { ex -> ex.copy(sets = ex.sets + (ex.sets.lastOrNull()?.copy(done = false, doneAt = null) ?: SetLog())) } },
                        onRemoveSet = { updateEx(i) { ex -> ex.copy(sets = ex.sets.dropLast(1)) } },
                        onRemove = { repo.updateWorkout(workoutId) { wl -> wl.copy(exercises = wl.exercises.filterIndexed { j, _ -> j != i }) } },
                    )
                }
                item { SoftButton("Add exercise", Modifier.fillMaxWidth()) { adding = true } }
                item {
                    BigButton("Finish workout") { confirmFinish = true }
                    VSpace(8)
                    TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Discard workout", color = Frog.Bad)
                    }
                }
            }
            restEnd?.let { end ->
                val leftMs = (end - now).coerceAtLeast(0)
                val left = leftMs / 1000
                HeroCard(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("REST", color = Frog.OrangeHot, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp)
                            Text("%d:%02d".format(left / 60, left % 60), style = MaterialTheme.typography.displayLarge, color = androidx.compose.ui.graphics.Color.White)
                        }
                        RestChip("−15") { restEnd = end - 15_000 }
                        HSpace(8)
                        RestChip("+15") { restEnd = end + 15_000; restTotal += 15_000 }
                        HSpace(8)
                        RestChip("Skip") { restEnd = null }
                    }
                    VSpace(10)
                    Box(Modifier.fillMaxWidth().height(5.dp).background(androidx.compose.ui.graphics.Color(0x33FFFFFF), RoundedCornerShape(3.dp))) {
                        Box(
                            Modifier.fillMaxWidth((leftMs.toFloat() / restTotal.coerceAtLeast(1)).coerceIn(0f, 1f)).height(5.dp)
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
        repo.updateWorkout(workoutId) { wl -> wl.copy(exercises = wl.exercises + repo.buildLog(ex, 3, "8-10", 90, data)) }
    }
    if (confirmFinish) AlertDialog(
        onDismissRequest = { confirmFinish = false },
        title = { Text("Finish workout?") },
        text = { Text(if (hs.canWrite) "It will also be sent to Samsung Health through Health Connect." else "Connect Samsung Health in the Watch tab to send workouts there too.") },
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
    message?.let { m -> AlertDialog(onDismissRequest = { message = null }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } }, text = { Text(m) }) }
}

@Composable
private fun ExerciseCard(
    e: ExerciseLog, last: ExerciseLog?,
    onSwap: () -> Unit, onSet: (Int, SetLog) -> Unit, onAddSet: () -> Unit, onRemoveSet: () -> Unit, onRemove: () -> Unit,
) {
    FrogCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.titleLarge, color = Frog.Text)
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
