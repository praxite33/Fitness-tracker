package com.ironfrog.tracker.ui

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.sp

import androidx.compose.ui.draw.shadow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.draw.drawWithContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.ironfrog.tracker.R
import com.ironfrog.tracker.data.Repository
import com.ironfrog.tracker.health.HealthManager
import com.ironfrog.tracker.health.WatchSummary
import kotlinx.coroutines.launch

enum class Tab(val label: String, val icon: ImageVector) {
    Today("Today", Icons.Filled.Home),
    Routines("Routines", Icons.AutoMirrored.Filled.List),
    Bag("Bag", BagIcon),
    Progress("Progress", Icons.Filled.Star),
    Body("Body", Icons.Filled.Person),
    Watch("Watch", Icons.Filled.Favorite),
}

sealed interface Overlay {
    data class Workout(val id: String) : Overlay
    data class EditRoutine(val id: String) : Overlay
    data object Profile : Overlay
}

/** Health Connect state shared by the screens. */
class HealthState(val manager: HealthManager) {
    var granted by mutableStateOf<Set<String>>(emptySet())
    var summary by mutableStateOf(WatchSummary())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    val available: Boolean get() = manager.available
    val canRead: Boolean get() = granted.any { it in manager.readPermissions }
    val canWrite: Boolean get() = manager.writePermissions.all { it in granted }

    suspend fun refresh() {
        if (!available) return
        loading = true
        error = null
        runCatching {
            granted = manager.granted()
            if (canRead) summary = manager.readSummary()
        }.onFailure { error = it.message }
        loading = false
    }
}

@Composable
fun IronFrogApp(repo: Repository, health: HealthManager, showPrivacy: Boolean) {
    val data by repo.data.collectAsState()
    // Open on the Bag tab when the bag timer is already running.
    var tab by remember {
        mutableStateOf(
            if (com.ironfrog.tracker.bag.BagTimer.state.value.phase in listOf(
                    com.ironfrog.tracker.bag.Phase.Prep, com.ironfrog.tracker.bag.Phase.Round, com.ironfrog.tracker.bag.Phase.Rest,
                )) Tab.Bag else Tab.Today
        )
    }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var privacy by remember { mutableStateOf(showPrivacy) }
    val hs = remember { HealthState(health) }
    val scope = rememberCoroutineScope()

    val permLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        scope.launch { hs.refresh() }
    }
    val askHealth: () -> Unit = { permLauncher.launch(health.allPermissions) }

    LaunchedEffect(Unit) { hs.refresh() }

    BackHandler(enabled = overlay != null) { overlay = null }

    if (privacy) {
        AlertDialog(
            onDismissRequest = { privacy = false },
            confirmButton = { TextButton(onClick = { privacy = false }) { Text("OK") } },
            title = { Text("How Iron Frog uses your health data") },
            text = {
                Text(
                    "Iron Frog reads your workouts, heart rate, resting heart rate, sleep, steps, distance and weight " +
                        "from Health Connect to show your progress. It writes your lifting workouts and bodyweight back " +
                        "so Samsung Health can show them. Everything stays on this phone. Nothing is sent anywhere else."
                )
            },
        )
    }

    when (val o = overlay) {
        is Overlay.Workout -> { WorkoutScreen(repo, hs, o.id, onClose = { overlay = null }); return }
        is Overlay.EditRoutine -> { RoutineEditor(repo, o.id, onClose = { overlay = null }); return }
        Overlay.Profile -> { ProfileScreen(repo, onClose = { overlay = null }); return }
        null -> Unit
    }

    Scaffold(
        modifier = Modifier.frogBackground(),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        bottomBar = {
            FrogTabBar(tab) { tab = it }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            // Keeps the layout readable on the Fold's wide inner screen.
            Box(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                when (tab) {
                    Tab.Today -> TodayScreen(repo, hs, data,
                        onStart = { id -> overlay = Overlay.Workout(id) },
                        onProfile = { overlay = Overlay.Profile },
                        onConnect = askHealth)
                    Tab.Routines -> RoutinesScreen(repo, data, onEdit = { overlay = Overlay.EditRoutine(it) })
                    Tab.Bag -> BagScreen(repo, data)
                    Tab.Progress -> ProgressScreen(repo, hs, data)
                    Tab.Body -> BodyScreen(repo, hs, data, onConnect = askHealth)
                    Tab.Watch -> WatchScreen(hs, onConnect = askHealth, onRefresh = { scope.launch { hs.refresh() } })
                }
            }
        }
    }
}

@Composable
fun ScreenList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun Header(title: String, subtitle: String? = null, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.frog_logo), contentDescription = null,
            modifier = Modifier.size(56.dp)
                .shadow(14.dp, RoundedCornerShape(16.dp), ambientColor = Frog.Orange, spotColor = Frog.Orange)
                .clip(RoundedCornerShape(16.dp)),
        )
        HSpace(14)
        Column(Modifier.weight(1f)) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = Frog.Text)
            if (subtitle != null) Text(subtitle.uppercase(), color = Frog.BlueLight, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        }
        trailing()
    }
}

/** Bottom tabs. Each label stays on one line and shrinks a little if a narrow screen needs it. */
@Composable
private fun FrogTabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxWidth()
            .background(Frog.BgBottom)
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Frog.Edge))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
            Tab.entries.forEach { t ->
                val on = t == selected
                Column(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(t) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(width = 52.dp, height = 30.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (on) Frog.Orange else androidx.compose.ui.graphics.Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(t.icon, contentDescription = t.label, tint = if (on) Frog.OnOrange else Frog.Muted, modifier = Modifier.size(22.dp))
                    }
                    FitText(t.label, if (on) Frog.Orange else Frog.Muted, Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun FitText(text: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    var size by remember(text) { mutableStateOf(12f) }
    var ready by remember(text) { mutableStateOf(false) }
    Text(
        text,
        color = color,
        fontSize = size.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.didOverflowWidth && size > 8f) size -= 0.5f else ready = true
        },
    )
}

private fun Modifier.navigationBarsPadding(): Modifier = this.navigationBarsPadding()
