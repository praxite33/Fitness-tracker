package com.ironfrog.tracker.data

import kotlinx.serialization.Serializable

@Serializable
data class Exercise(
    val id: String,
    val name: String,
    val muscle: String,
    /** Key for the Health Connect segment type, used when the workout is sent to Samsung Health. */
    val hcKey: String = "",
)

@Serializable
data class RoutineItem(
    val exerciseId: String,
    val sets: Int = 3,
    val reps: String = "8-10",
    val restSec: Int = 90,
)

@Serializable
data class Routine(
    val id: String,
    val name: String,
    val items: List<RoutineItem> = emptyList(),
)

/** What a weekday holds in the weekly plan: a routine, a cardio session, or rest. */
@Serializable
data class DayPlan(
    val routineId: String? = null,
    val label: String = "Rest",
)

@Serializable
data class SetLog(
    val weight: Double = 0.0,
    val reps: Int = 0,
    val done: Boolean = false,
    val doneAt: Long? = null,
)

@Serializable
data class ExerciseLog(
    val exerciseId: String,
    val name: String,
    val restSec: Int = 90,
    val targetReps: String = "",
    val sets: List<SetLog> = emptyList(),
    /** Set when this exercise was swapped in for today only. */
    val swappedFrom: String? = null,
)

@Serializable
data class WorkoutLog(
    val id: String,
    val date: String, // ISO yyyy-MM-dd
    val routineId: String? = null,
    val routineName: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val exercises: List<ExerciseLog> = emptyList(),
    val notes: String = "",
    val sentToHealth: Boolean = false,
    /** False until he taps Start; the clock runs from then. */
    val started: Boolean = true,
    val pausedAt: Long? = null,
    val pausedMs: Long = 0,
    /** The exercise shown in the one-at-a-time view. */
    val current: Int = 0,
    val restEndAt: Long? = null,
    val restTotalMs: Long = 0,
    /** Rest time left, kept while the workout is paused. */
    val restLeftMs: Long? = null,
)

@Serializable
data class BodyEntry(
    val date: String,
    val weightLb: Double? = null,
    val waistIn: Double? = null,
    val sentToHealth: Boolean = false,
)

@Serializable
data class PhotoEntry(
    val date: String,
    val fileName: String,
    val pose: String = "Front",
)

@Serializable
data class Profile(
    val age: String = "",
    val height: String = "",
    val startWeight: String = "",
    val restingHr: String = "",
    val mileTime: String = "",
    val benchBest: String = "",
    val squatBest: String = "",
    val deadliftBest: String = "",
    val pressBest: String = "",
    val pullUpsMax: String = "",
    val schedule: String = "",
    val injuries: String = "",
    val notes: String = "",
)

@Serializable
data class AppData(
    val version: Int = 1,
    val planStart: String = "2026-12-14",
    val planWeeks: Int = 8,
    val exercises: List<Exercise> = emptyList(),
    val routines: List<Routine> = emptyList(),
    /** Keyed by ISO day of week, 1 = Monday ... 7 = Sunday. */
    val week: Map<Int, DayPlan> = emptyMap(),
    val workouts: List<WorkoutLog> = emptyList(),
    val activeWorkoutId: String? = null,
    val body: List<BodyEntry> = emptyList(),
    val photos: List<PhotoEntry> = emptyList(),
    val profile: Profile = Profile(),
    val seeded: Boolean = false,
    val bagPresets: List<BagPreset> = DefaultBagPresets,
    val bagSessions: List<BagSession> = emptyList(),
    val lastBagPresetId: String? = null,
)

/** A saved heavy bag timer: rounds of work with rest between. */
@Serializable
data class BagPreset(
    val id: String,
    val name: String,
    val rounds: Int,
    val roundSec: Int,
    val restSec: Int,
    val warnSec: Int = 10,
    val prepSec: Int = 10,
)

val DefaultBagPresets = listOf(
    BagPreset("bag-builder", "Bag builder", 6, 120, 60),
    BagPreset("boxing", "Boxing", 6, 180, 60),
    BagPreset("mma", "MMA", 5, 300, 60),
    BagPreset("sprint", "Sprint", 8, 30, 30, warnSec = 5),
)

@Serializable
data class BagSession(
    val id: String,
    val date: String,
    val presetName: String,
    val roundsDone: Int,
    val roundsPlanned: Int,
    val roundSec: Int,
    val restSec: Int,
    val startedAt: Long,
    val finishedAt: Long,
    val sentToHealth: Boolean = false,
)
