package com.ironfrog.tracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironfrog.tracker.data.AppData
import com.ironfrog.tracker.data.DayPlan
import com.ironfrog.tracker.data.Repository
import com.ironfrog.tracker.data.Routine
import com.ironfrog.tracker.data.RoutineItem
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun RoutinesScreen(repo: Repository, data: AppData, onEdit: (String) -> Unit) {
    var dayEditing by remember { mutableStateOf<Int?>(null) }
    ScreenList {
        item { Header("Routines", "Build your own, then put them on your week") }
        item {
            BigButton("New routine") {
                val r = Routine(repo.newId(), "New routine")
                repo.update { it.copy(routines = it.routines + r) }
                onEdit(r.id)
            }
        }
        data.routines.forEach { r ->
            item(key = r.id) {
                FrogCard(Modifier.clickable { onEdit(r.id) }) {
                    Text(r.name, style = MaterialTheme.typography.titleLarge, color = Frog.Text)
                    Text(
                        r.items.mapNotNull { repo.exercise(it.exerciseId, data)?.name }.joinToString(" · ").ifBlank { "No exercises yet" },
                        color = Frog.Muted, fontSize = 14.sp,
                    )
                }
            }
        }
        item {
            FrogCard {
                SectionLabel("Weekly schedule")
                Text("Tap a day to change what's on it.", color = Frog.Muted, fontSize = 14.sp)
                DayOfWeek.entries.forEach { d ->
                    val p = data.week[d.value] ?: DayPlan()
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .background(Frog.Surface2, RoundedCornerShape(12.dp))
                            .clickable { dayEditing = d.value }
                            .padding(14.dp),
                    ) {
                        Text(d.getDisplayName(TextStyle.FULL, Locale.getDefault()), color = Frog.Muted, modifier = Modifier.weight(1f))
                        Text(p.label, color = Frog.Text, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    dayEditing?.let { day ->
        var custom by remember(day) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dayEditing = null },
            title = { Text(DayOfWeek.of(day).getDisplayName(TextStyle.FULL, Locale.getDefault())) },
            text = {
                Column {
                    fun set(p: DayPlan) { repo.update { it.copy(week = it.week + (day to p)) }; dayEditing = null }
                    data.routines.forEach { r ->
                        Text(r.name, color = Frog.Text, fontSize = 18.sp, modifier = Modifier.fillMaxWidth().clickable { set(DayPlan(r.id, r.name)) }.padding(vertical = 12.dp))
                    }
                    listOf("Cardio: intervals", "Cardio: easy zone 2", "Cardio: long run", "Rest").forEach { l ->
                        Text(l, color = Frog.BlueLight, fontSize = 18.sp, modifier = Modifier.fillMaxWidth().clickable { set(DayPlan(null, l)) }.padding(vertical = 12.dp))
                    }
                    OutlinedTextField(custom, { custom = it }, label = { Text("Or type your own") }, singleLine = true)
                    if (custom.isNotBlank()) TextButton(onClick = { set(DayPlan(null, custom.trim())) }) { Text("Use \"${custom.trim()}\"", color = Frog.Orange) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { dayEditing = null }) { Text("Cancel") } },
        )
    }
}

@Composable
fun RoutineEditor(repo: Repository, routineId: String, onClose: () -> Unit) {
    val data by repo.data.collectAsState()
    val r = data.routines.firstOrNull { it.id == routineId }
    if (r == null) { LaunchedEffect(Unit) { onClose() }; return }
    var name by remember(routineId) { mutableStateOf(r.name) }
    var adding by remember { mutableStateOf(false) }
    var swapAt by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save(change: (Routine) -> Routine) = repo.update { d ->
        val updated = d.routines.map { if (it.id == routineId) change(it) else it }
        val newName = updated.first { it.id == routineId }.name
        d.copy(
            routines = updated,
            week = d.week.mapValues { (_, p) -> if (p.routineId == routineId) p.copy(label = newName) else p },
        )
    }
    fun editItem(i: Int, change: (RoutineItem) -> RoutineItem) = save { it.copy(items = it.items.mapIndexed { j, x -> if (j == i) change(x) else x }) }

    Box(Modifier.fillMaxSize().background(Frog.Bg), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Done", tint = Frog.Muted) }
                Text("Edit routine", style = MaterialTheme.typography.headlineMedium, color = Frog.Text, modifier = Modifier.weight(1f))
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete routine", tint = Frog.Muted) }
            }
            ScreenList {
                item {
                    OutlinedTextField(name, { name = it; save { r2 -> r2.copy(name = it.ifBlank { "Routine" }) } }, label = { Text("Routine name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                r.items.forEachIndexed { i, it ->
                    item(key = "$i-${it.exerciseId}") {
                        FrogCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(repo.exercise(it.exerciseId, data)?.name ?: "?", style = MaterialTheme.typography.titleMedium, color = Frog.Text, modifier = Modifier.weight(1f))
                                IconButton(onClick = { if (i > 0) save { r2 -> r2.copy(items = r2.items.toMutableList().apply { add(i - 1, removeAt(i)) }) } }) { Icon(Icons.Filled.KeyboardArrowUp, "Move up", tint = Frog.Muted) }
                                IconButton(onClick = { if (i < r.items.size - 1) save { r2 -> r2.copy(items = r2.items.toMutableList().apply { add(i + 1, removeAt(i)) }) } }) { Icon(Icons.Filled.KeyboardArrowDown, "Move down", tint = Frog.Muted) }
                                IconButton(onClick = { save { r2 -> r2.copy(items = r2.items.filterIndexed { j, _ -> j != i }) } }) { Icon(Icons.Filled.Delete, "Remove", tint = Frog.Muted) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NumberField("Sets", it.sets.toString(), Modifier.weight(1f), decimal = false) { v -> editItem(i) { x -> x.copy(sets = v.toIntOrNull()?.coerceIn(1, 12) ?: x.sets) } }
                                OutlinedTextField(it.reps, { v -> editItem(i) { x -> x.copy(reps = v) } }, label = { Text("Reps") }, singleLine = true, modifier = Modifier.weight(1.3f))
                                NumberField("Rest s", it.restSec.toString(), Modifier.weight(1f), decimal = false) { v -> editItem(i) { x -> x.copy(restSec = v.toIntOrNull()?.coerceIn(0, 600) ?: x.restSec) } }
                            }
                            TextButton(onClick = { swapAt = i }) { Text("Change exercise", color = Frog.BlueLight) }
                        }
                    }
                }
                item { BigButton("Add exercise") { adding = true } }
            }
        }
    }

    if (adding) ExercisePicker(repo, data, "Add exercise", onDismiss = { adding = false }) { ex ->
        adding = false
        save { it.copy(items = it.items + RoutineItem(ex.id)) }
    }
    swapAt?.let { i ->
        ExercisePicker(repo, data, "Change exercise", onDismiss = { swapAt = null }) { ex ->
            swapAt = null
            editItem(i) { it.copy(exerciseId = ex.id) }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete ${r.name}?") },
        text = { Text("Days that use it will be set to Rest. Past workouts stay in your history.") },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                repo.update { d ->
                    d.copy(
                        routines = d.routines.filterNot { it.id == routineId },
                        week = d.week.mapValues { (_, p) -> if (p.routineId == routineId) DayPlan(null, "Rest") else p },
                    )
                }
                onClose()
            }) { Text("Delete", color = Frog.Bad) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}
