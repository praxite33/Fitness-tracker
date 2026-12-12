package com.ironfrog.tracker.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Keeps everything in one JSON file in the app's private storage. */
class Repository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
    private val file = File(context.filesDir, "ironfrog.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    val photoDir: File get() = File(context.filesDir, "photos").apply { mkdirs() }

    private fun load(): AppData {
        val loaded = runCatching { json.decodeFromString(AppData.serializer(), file.readText()) }.getOrNull()
        return if (loaded == null || !loaded.seeded) {
            AppData(exercises = Seed.exercises, routines = Seed.routines, week = Seed.week, seeded = true)
        } else loaded
    }

    fun update(change: (AppData) -> AppData) {
        val next = change(_data.value)
        _data.value = next
        scope.launch {
            writeLock.withLock {
                val tmp = File(file.parentFile, "ironfrog.json.tmp")
                tmp.writeText(json.encodeToString(AppData.serializer(), _data.value))
                tmp.renameTo(file)
            }
        }
    }

    // ---- plan helpers ----
    fun planStart(d: AppData = _data.value): LocalDate = LocalDate.parse(d.planStart)

    /** 1-based week since the start date, 0 before it. */
    fun planWeek(today: LocalDate = LocalDate.now(), d: AppData = _data.value): Int {
        val days = ChronoUnit.DAYS.between(planStart(d), today)
        return if (days < 0) 0 else (days / 7 + 1).toInt()
    }

    fun dayPlan(date: LocalDate, d: AppData = _data.value): DayPlan =
        d.week[date.dayOfWeek.value] ?: DayPlan(null, "Rest")

    fun exercise(id: String, d: AppData = _data.value): Exercise? = d.exercises.firstOrNull { it.id == id }
    fun routine(id: String?, d: AppData = _data.value): Routine? = d.routines.firstOrNull { it.id == id }

    /** Most recent finished log of this exercise, for "last time" hints. */
    fun lastLog(exerciseId: String, beforeWorkout: String? = null, d: AppData = _data.value): ExerciseLog? =
        d.workouts.asSequence()
            .filter { it.finishedAt != null && it.id != beforeWorkout }
            .sortedByDescending { it.startedAt }
            .flatMap { w -> w.exercises.asSequence() }
            .firstOrNull { it.exerciseId == exerciseId && it.sets.any { s -> s.done } }

    // ---- workouts ----
    fun startWorkout(routineId: String?, name: String): String {
        val d = _data.value
        d.activeWorkoutId?.let { id -> if (d.workouts.any { it.id == id && it.finishedAt == null }) return id }
        val id = UUID.randomUUID().toString()
        val r = routine(routineId, d)
        val logs = r?.items?.mapNotNull { item ->
            val ex = exercise(item.exerciseId, d) ?: return@mapNotNull null
            buildLog(ex, item.sets, item.reps, item.restSec, d)
        } ?: emptyList()
        val w = WorkoutLog(
            id = id, date = LocalDate.now().toString(), routineId = routineId,
            routineName = name, startedAt = System.currentTimeMillis(), exercises = logs, started = false,
        )
        update { it.copy(workouts = it.workouts + w, activeWorkoutId = id) }
        return id
    }

    fun buildLog(ex: Exercise, sets: Int, reps: String, rest: Int, d: AppData = _data.value, swappedFrom: String? = null): ExerciseLog {
        val last = lastLog(ex.id, d = d)
        val lastDone = last?.sets?.filter { it.done }.orEmpty()
        val startSets = (0 until sets.coerceAtLeast(1)).map { i ->
            val ref = lastDone.getOrNull(i) ?: lastDone.lastOrNull()
            SetLog(weight = ref?.weight ?: 0.0, reps = ref?.reps ?: (reps.takeWhile { it.isDigit() }.toIntOrNull() ?: 0))
        }
        return ExerciseLog(ex.id, ex.name, rest, reps, startSets, swappedFrom)
    }

    fun updateWorkout(id: String, change: (WorkoutLog) -> WorkoutLog) = update { d ->
        d.copy(workouts = d.workouts.map { if (it.id == id) change(it) else it })
    }

    /** Start the clock. */
    fun beginWorkout(id: String) = updateWorkout(id) { it.copy(started = true, startedAt = System.currentTimeMillis(), pausedAt = null, pausedMs = 0) }

    /** Freeze the workout clock and any rest timer. */
    fun pauseWorkout(id: String) = updateWorkout(id) { w ->
        if (w.pausedAt != null) w else {
            val now = System.currentTimeMillis()
            w.copy(pausedAt = now, restLeftMs = w.restEndAt?.let { (it - now).coerceAtLeast(0) }, restEndAt = null)
        }
    }

    fun resumeWorkout(id: String) = updateWorkout(id) { w ->
        val p = w.pausedAt ?: return@updateWorkout w
        val now = System.currentTimeMillis()
        w.copy(pausedAt = null, pausedMs = w.pausedMs + (now - p), restEndAt = w.restLeftMs?.let { now + it }, restLeftMs = null)
    }

    fun startRest(id: String, ms: Long) = updateWorkout(id) { w ->
        val now = System.currentTimeMillis()
        w.copy(restEndAt = now + ms, restTotalMs = ms, restLeftMs = null)
    }

    fun adjustRest(id: String, deltaMs: Long) = updateWorkout(id) { w ->
        val end = w.restEndAt ?: return@updateWorkout w
        w.copy(restEndAt = end + deltaMs, restTotalMs = (w.restTotalMs + deltaMs.coerceAtLeast(0)))
    }

    fun clearRest(id: String) = updateWorkout(id) { it.copy(restEndAt = null, restLeftMs = null) }

    fun finishWorkout(id: String) = update { d ->
        d.copy(
            workouts = d.workouts.map { if (it.id == id) it.copy(finishedAt = System.currentTimeMillis(), started = true, pausedAt = null, restEndAt = null, restLeftMs = null) else it },
            activeWorkoutId = null,
        )
    }

    fun discardWorkout(id: String) = update { d ->
        d.copy(workouts = d.workouts.filterNot { it.id == id }, activeWorkoutId = null)
    }

    fun saveBagPreset(p: BagPreset) = update { d ->
        val exists = d.bagPresets.any { it.id == p.id }
        d.copy(bagPresets = if (exists) d.bagPresets.map { if (it.id == p.id) p else it } else d.bagPresets + p)
    }

    fun deleteBagPreset(id: String) = update { d -> d.copy(bagPresets = d.bagPresets.filterNot { it.id == id }) }

    fun selectBagPreset(id: String) = update { it.copy(lastBagPresetId = id) }

    fun addBagSession(s: BagSession) = update { d -> d.copy(bagSessions = d.bagSessions + s) }

    fun markBagSent(id: String) = update { d -> d.copy(bagSessions = d.bagSessions.map { if (it.id == id) it.copy(sentToHealth = true) else it }) }

    fun newId(): String = UUID.randomUUID().toString().take(8)

    companion object {
        val weekdays = DayOfWeek.values().toList()
    }
}
