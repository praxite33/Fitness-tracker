package com.ironfrog.tracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironfrog.tracker.data.AppData
import com.ironfrog.tracker.data.Repository
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
fun ProgressScreen(repo: Repository, hs: HealthState, data: AppData) {
    val finished = data.workouts.filter { it.finishedAt != null }.sortedBy { it.startedAt }
    val logged = finished.flatMap { w -> w.exercises.filter { e -> e.sets.any { it.done } }.map { it.exerciseId } }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    val mainLifts = listOf("bench", "squat", "deadlift", "ohp").filter { it in logged } + logged.filterNot { it in listOf("bench", "squat", "deadlift", "ohp") }
    var lift by remember { mutableStateOf<String?>(null) }
    val selected = lift ?: mainLifts.firstOrNull()
    var openWorkout by remember { mutableStateOf<String?>(null) }

    ScreenList {
        item { Header("Progress", "${finished.size} workouts logged") }

        item {
            FrogCard {
                SectionLabel("Strength (estimated 1-rep max)")
                if (mainLifts.isEmpty()) Text("Log a workout to see your strength trend.", color = Frog.Muted)
                else {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        mainLifts.forEach { id ->
                            FilterChip(
                                selected = id == selected, onClick = { lift = id },
                                label = { Text(repo.exercise(id, data)?.name ?: id) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Frog.Orange, selectedLabelColor = Frog.OnOrange),
                            )
                        }
                    }
                    val points = finished.mapNotNull { w ->
                        w.exercises.filter { it.exerciseId == selected }.flatMap { it.sets }.filter { it.done }
                            .maxOfOrNull { e1rm(it.weight, it.reps) }
                    }
                    VSpace(8)
                    if (points.isNotEmpty()) {
                        val change = points.last() - points.first()
                        Text("Now ${fmtNum(Math.round(points.last()).toDouble())} lb" + if (points.size > 1) "  (${if (change >= 0) "+" else ""}${fmtNum(Math.round(change).toDouble())} lb)" else "",
                            color = Frog.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    LineChart(points)
                }
            }
        }

        item {
            FrogCard {
                SectionLabel("Weekly lifting volume, last 8 weeks (lb × reps)")
                val start = repo.planStart(data)
                val thisWeek = repo.planWeek(LocalDate.now(), data)
                val weeks = ((thisWeek - 7).coerceAtLeast(1)..thisWeek.coerceAtLeast(1)).map { wk ->
                    val from = start.plusWeeks((wk - 1).toLong()); val to = from.plusWeeks(1)
                    val vol = finished.filter { val d = LocalDate.parse(it.date); !d.isBefore(from) && d.isBefore(to) }
                        .sumOf { w -> w.exercises.sumOf { e -> e.sets.filter { it.done }.sumOf { it.weight * it.reps } } }
                    "W$wk" to vol
                }
                BarChart(weeks.filter { it.second > 0 }.ifEmpty { emptyList() })
            }
        }

        item {
            FrogCard {
                SectionLabel("Resting heart rate")
                val rhr = hs.summary.restingHr
                if (rhr.isNotEmpty()) Text("Latest ${rhr.last().value.toInt()} bpm. Lower is better as your cardio improves.", color = Frog.Muted)
                LineChart(rhr.map { it.value }, color = Frog.Blue, invert = true)
            }
        }

        item {
            FrogCard {
                SectionLabel("Run and walk pace")
                val runs = hs.summary.sessions.filter { it.isRunLike && it.paceMinPerMile != null }.sortedBy { it.start }
                if (runs.isNotEmpty()) Text("Latest ${fmtPace(runs.last().paceMinPerMile!!)}. Lower is faster.", color = Frog.Muted)
                LineChart(runs.map { it.paceMinPerMile!! }, color = Frog.Blue, invert = true)
            }
        }

        item { SectionLabel("History") }
        finished.reversed().forEach { w ->
            item(key = w.id) {
                FrogCard(Modifier.clickable { openWorkout = if (openWorkout == w.id) null else w.id }) {
                    val d = LocalDate.parse(w.date)
                    val mins = ((w.finishedAt!! - w.startedAt) / 60000)
                    Text(w.routineName, style = MaterialTheme.typography.titleMedium, color = Frog.Text)
                    Text(d.format(DateTimeFormatter.ofPattern("EEE, MMM d")) + " · $mins min" + if (w.sentToHealth) " · in Samsung Health" else "", color = Frog.Muted, fontSize = 14.sp)
                    if (openWorkout == w.id) {
                        VSpace(6)
                        w.exercises.forEach { e ->
                            val sets = e.sets.filter { it.done }
                            if (sets.isNotEmpty()) Text("${e.name}: " + sets.joinToString("  ") { "${fmtNum(it.weight)}×${it.reps}" },
                                color = Frog.Text, fontSize = 15.sp, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
        item { VSpace(4); Text("Day ${ChronoUnit.DAYS.between(repo.planStart(data), LocalDate.now()).coerceAtLeast(0) + 1} since you started", color = Frog.Muted, modifier = Modifier.fillMaxWidth()) }
    }
}
