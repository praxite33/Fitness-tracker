package com.ironfrog.tracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.ironfrog.tracker.data.Repository
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodayScreen(
    repo: Repository, hs: HealthState, data: AppData,
    onStart: (String) -> Unit, onProfile: () -> Unit, onConnect: () -> Unit,
) {
    val today = LocalDate.now()
    val week = repo.planWeek(today, data)
    val plan = repo.dayPlan(today, data)
    val routine = repo.routine(plan.routineId, data)
    val active = data.workouts.firstOrNull { it.id == data.activeWorkoutId && it.finishedAt == null }
    val doneToday = data.workouts.filter { it.date == today.toString() && it.finishedAt != null }
    var picking by remember { mutableStateOf(false) }

    val weekText = when {
        week == 0 -> "Starts " + repo.planStart(data).format(DateTimeFormatter.ofPattern("EEE, MMM d"))
        else -> "Week $week"
    }

    ScreenList {
        item {
            Header("IRON FROG", weekText + " · " + today.format(DateTimeFormatter.ofPattern("EEE, MMM d"))) {
                IconButton(onClick = onProfile) { Icon(Icons.Filled.Person, "Baseline and profile", tint = Frog.Orange) }
            }
            VSpace(14)
            // One segment per day of this week: trained days fill in orange.
            val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                (0..6).forEach { i ->
                    val day = weekStart.plusDays(i.toLong())
                    val trained = data.workouts.any { it.date == day.toString() && it.finishedAt != null }
                    Box(
                        Modifier.weight(1f).height(8.dp).background(
                            when {
                                trained -> androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Frog.OrangeHot, Frog.OrangeDeep))
                                day == today -> androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Frog.Orange, Frog.Blue))
                                else -> androidx.compose.ui.graphics.SolidColor(Frog.Surface2)
                            },
                            RoundedCornerShape(4.dp),
                        )
                    )
                }
            }
        }

        if (data.profile.startWeight.isBlank()) item {
            FrogCard {
                SectionLabel("Baseline")
                Text("Add your starting numbers so you can see how far you've come.", color = Frog.Text)
                VSpace()
                SoftButton("Add baseline", Modifier.fillMaxWidth(), onClick = onProfile)
            }
        }

        item {
            HeroCard {
                Text("TODAY", color = Frog.OrangeHot, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 2.sp)
                Text(plan.label, style = androidx.compose.material3.MaterialTheme.typography.displayMedium, color = androidx.compose.ui.graphics.Color.White)
                when {
                    active != null -> {
                        Text("Workout in progress: ${active.routineName}", color = Frog.BlueLight)
                        VSpace()
                        BigButton("Resume workout") { onStart(active.id) }
                    }
                    routine != null -> {
                        Text("${routine.items.size} exercises · about ${routine.items.size * 9} min", color = Frog.BlueLight, fontWeight = FontWeight.SemiBold)
                        if (doneToday.isNotEmpty()) Text("Done today ✓", color = Frog.Good, fontWeight = FontWeight.Bold)
                        VSpace()
                        BigButton(if (doneToday.isEmpty()) "Start workout" else "Start again") {
                            onStart(repo.startWorkout(routine.id, routine.name))
                        }
                    }
                    plan.label.startsWith("Cardio") -> {
                        Text("Record it on your Galaxy Watch. It shows up in the Watch tab once Samsung Health syncs.", color = Frog.Muted)
                    }
                    else -> Text("Recovery day. Sleep, walk, eat well.", color = Frog.Muted)
                }
                VSpace(8)
                SoftButton(if (picking) "Hide routines" else "Do a different workout", Modifier.fillMaxWidth()) { picking = !picking }
                if (picking) {
                    data.routines.forEach { r ->
                        Text(
                            r.name, color = Frog.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().clickable { picking = false; onStart(repo.startWorkout(r.id, r.name)) }.padding(vertical = 14.dp),
                        )
                    }
                    Text(
                        "Empty workout (add exercises as you go)", color = Frog.BlueLight, fontSize = 17.sp,
                        modifier = Modifier.fillMaxWidth().clickable { picking = false; onStart(repo.startWorkout(null, "Free workout")) }.padding(vertical = 14.dp),
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val rhr = hs.summary.restingHr.lastOrNull()?.value
                val sleep = hs.summary.sleepHours.lastOrNull()?.value
                val steps = hs.summary.steps.lastOrNull { it.date == today }?.value
                Stat("Resting HR", rhr?.let { "${it.toInt()}" } ?: "–", Modifier.weight(1f), unit = rhr?.let { "bpm" })
                Stat("Sleep", sleep?.let { "%d:%02d".format(it.toInt(), ((it % 1) * 60).toInt()) } ?: "–", Modifier.weight(1f), unit = sleep?.let { "h" })
                Stat("Steps", steps?.let { "%,d".format(it.toLong()) } ?: "–", Modifier.weight(1f))
            }
            if (hs.available && !hs.canRead) {
                VSpace(8)
                SoftButton("Connect Samsung Health", Modifier.fillMaxWidth(), onClick = onConnect)
            }
        }

        item {
            FrogCard {
                SectionLabel("This week")
                val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
                (0..6).forEach { i ->
                    val day = monday.plusDays(i.toLong())
                    val p = repo.dayPlan(day, data)
                    val done = data.workouts.any { it.date == day.toString() && it.finishedAt != null }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp)
                            .background(if (day == today) Frog.Surface2 else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(), color = if (day == today) Frog.Orange else Frog.Muted, fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 1.sp, modifier = Modifier.padding(end = 14.dp).width(40.dp))
                        Text(p.label, color = Frog.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (done) Box { Icon(Icons.Filled.Check, "Done", tint = Frog.Good) }
                    }
                }
                Text("Change the weekly schedule in Routines.", color = Frog.Muted, fontSize = 13.sp)
            }
        }
    }
}
