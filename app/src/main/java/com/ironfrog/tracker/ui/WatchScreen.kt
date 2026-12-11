package com.ironfrog.tracker.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun WatchScreen(hs: HealthState, onConnect: () -> Unit, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    val s = hs.summary
    ScreenList {
        item { Header("Watch", "From Samsung Health, last 30 days") }

        when {
            !hs.available -> item {
                FrogCard {
                    SectionLabel("Health Connect needed")
                    Text(
                        if (hs.manager.sdkStatus() == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED)
                            "Health Connect needs an update on this phone." else "Health Connect isn't available on this phone.",
                        color = Frog.Text,
                    )
                    VSpace()
                    SoftButton("Open Play Store", Modifier.fillMaxWidth()) {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata")))
                    }
                }
            }
            !hs.canRead -> item {
                FrogCard {
                    SectionLabel("Connect Samsung Health")
                    Text("1. In Samsung Health, open Settings, then Health Connect, and let it share your data.", color = Frog.Text)
                    Text("2. Tap the button below and allow Iron Frog to read and write.", color = Frog.Text)
                    VSpace()
                    BigButton("Connect", onClick = onConnect)
                }
            }
            else -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Stat("Resting HR", s.restingHr.lastOrNull()?.let { "${it.value.toInt()} bpm" } ?: "–", Modifier.weight(1f))
                        Stat("Avg sleep", s.sleepHours.takeLast(7).takeIf { it.isNotEmpty() }?.let { "%.1f h".format(it.map { d -> d.value }.average()) } ?: "–", Modifier.weight(1f))
                        Stat("Avg steps", s.steps.takeLast(7).takeIf { it.isNotEmpty() }?.let { "%,d".format(it.map { d -> d.value }.average().toLong()) } ?: "–", Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SoftButton(if (hs.loading) "Refreshing…" else "Refresh", Modifier.weight(1f), onClick = onRefresh)
                        SoftButton("Permissions", Modifier.weight(1f), onClick = onConnect)
                    }
                    hs.error?.let { Text("Couldn't read: $it", color = Frog.Bad, fontSize = 13.sp) }
                }
                item {
                    FrogCard {
                        SectionLabel("Sleep (hours)")
                        LineChart(s.sleepHours.map { it.value }, color = Frog.Blue)
                    }
                }
                item { SectionLabel("Workouts") }
                if (s.sessions.isEmpty()) item { Text("No workouts from your watch yet.", color = Frog.Muted) }
                s.sessions.forEach { c ->
                    item(key = c.id) {
                        FrogCard {
                            Text(c.title, style = MaterialTheme.typography.titleMedium, color = Frog.Text)
                            Text(c.start.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a")) + " · ${c.minutes} min", color = Frog.Muted, fontSize = 14.sp)
                            val parts = listOfNotNull(
                                c.miles?.takeIf { it > 0.05 }?.let { "%.2f mi".format(it) },
                                c.paceMinPerMile?.takeIf { c.isRunLike }?.let { fmtPace(it) },
                                c.avgHr?.let { "avg $it bpm" },
                                c.maxHr?.let { "max $it bpm" },
                            )
                            if (parts.isNotEmpty()) Text(parts.joinToString(" · "), color = Frog.Text)
                        }
                    }
                }
            }
        }
    }
}
