package com.ironfrog.tracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ironfrog.tracker.data.Profile
import com.ironfrog.tracker.data.Repository

@Composable
fun ProfileScreen(repo: Repository, onClose: () -> Unit) {
    val data by repo.data.collectAsState()
    val p = data.profile
    fun set(change: (Profile) -> Profile) = repo.update { it.copy(profile = change(it.profile)) }

    Box(Modifier.fillMaxSize().background(Frog.Bg), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Done", tint = Frog.Muted) }
                Text("Baseline", style = MaterialTheme.typography.headlineMedium, color = Frog.Text)
            }
            ScreenList {
                item {
                    FrogCard {
                        SectionLabel("You")
                        TextFieldRow("Age", p.age) { v -> set { it.copy(age = v) } }
                        TextFieldRow("Height (e.g. 5'11\")", p.height) { v -> set { it.copy(height = v) } }
                        TextFieldRow("Starting weight (lb)", p.startWeight) { v -> set { it.copy(startWeight = v) } }
                    }
                }
                item {
                    FrogCard {
                        SectionLabel("Strength baseline (best weight × reps)")
                        TextFieldRow("Bench press", p.benchBest) { v -> set { it.copy(benchBest = v) } }
                        TextFieldRow("Squat", p.squatBest) { v -> set { it.copy(squatBest = v) } }
                        TextFieldRow("Deadlift", p.deadliftBest) { v -> set { it.copy(deadliftBest = v) } }
                        TextFieldRow("Overhead press", p.pressBest) { v -> set { it.copy(pressBest = v) } }
                        TextFieldRow("Max pull-ups", p.pullUpsMax) { v -> set { it.copy(pullUpsMax = v) } }
                    }
                }
                item {
                    FrogCard {
                        SectionLabel("Cardio baseline")
                        TextFieldRow("1-mile run time", p.mileTime) { v -> set { it.copy(mileTime = v) } }
                        TextFieldRow("Resting heart rate", p.restingHr) { v -> set { it.copy(restingHr = v) } }
                    }
                }
                item {
                    FrogCard {
                        SectionLabel("Plan")
                        TextFieldRow("Days and times you can train", p.schedule) { v -> set { it.copy(schedule = v) } }
                        TextFieldRow("Injuries or limits", p.injuries) { v -> set { it.copy(injuries = v) } }
                        TextFieldRow("Notes", p.notes) { v -> set { it.copy(notes = v) } }
                        var start by remember { mutableStateOf(data.planStart) }
                        TextFieldRow("Plan start (yyyy-mm-dd)", start) { v ->
                            start = v
                            if (runCatching { java.time.LocalDate.parse(v) }.isSuccess) repo.update { it.copy(planStart = v) }
                        }
                    }
                }
            }
        }
    }
}
