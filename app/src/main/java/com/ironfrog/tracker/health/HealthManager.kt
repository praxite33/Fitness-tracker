package com.ironfrog.tracker.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import com.ironfrog.tracker.data.AppData
import com.ironfrog.tracker.data.WorkoutLog
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

data class CardioSession(
    val id: String,
    val title: String,
    val type: Int,
    val start: Instant,
    val end: Instant,
    val miles: Double?,
    val avgHr: Long?,
    val maxHr: Long?,
    val source: String,
) {
    val minutes: Long get() = Duration.between(start, end).toMinutes()
    val paceMinPerMile: Double? get() = miles?.takeIf { it > 0.2 }?.let { minutes / it }
    val isRunLike: Boolean get() = type in RUN_TYPES
    companion object {
        val RUN_TYPES = setOf(
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
        )
    }
}

data class DayValue(val date: LocalDate, val value: Double)

data class WatchSummary(
    val sessions: List<CardioSession> = emptyList(),
    val restingHr: List<DayValue> = emptyList(),
    val sleepHours: List<DayValue> = emptyList(),
    val steps: List<DayValue> = emptyList(),
    val weights: List<DayValue> = emptyList(),
)

class HealthManager(private val context: Context) {

    val readPermissions = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
    )
    val writePermissions = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class),
    )
    val allPermissions = readPermissions + writePermissions

    fun sdkStatus(): Int = HealthConnectClient.getSdkStatus(context)
    val available: Boolean get() = sdkStatus() == HealthConnectClient.SDK_AVAILABLE

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun granted(): Set<String> =
        if (available) client.permissionController.getGrantedPermissions() else emptySet()

    private val zone: ZoneId get() = ZoneId.systemDefault()

    suspend fun readSummary(days: Long = 30): WatchSummary {
        val have = granted()
        val end = Instant.now()
        val start = ZonedDateTime.now(zone).toLocalDate().minusDays(days - 1).atStartOfDay(zone).toInstant()
        val range = TimeRangeFilter.between(start, end)

        val sessions = if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in have) {
            client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range)).records
                .filter { it.metadata.dataOrigin.packageName != context.packageName }
                .map { s ->
                    val r = TimeRangeFilter.between(s.startTime, s.endTime)
                    val agg = runCatching {
                        client.aggregate(AggregateRequest(
                            metrics = buildSet {
                                if (HealthPermission.getReadPermission(DistanceRecord::class) in have) add(DistanceRecord.DISTANCE_TOTAL)
                                if (HealthPermission.getReadPermission(HeartRateRecord::class) in have) {
                                    add(HeartRateRecord.BPM_AVG); add(HeartRateRecord.BPM_MAX)
                                }
                            },
                            timeRangeFilter = r,
                        ))
                    }.getOrNull()
                    CardioSession(
                        id = s.metadata.id,
                        title = s.title ?: typeName(s.exerciseType),
                        type = s.exerciseType,
                        start = s.startTime,
                        end = s.endTime,
                        miles = agg?.get(DistanceRecord.DISTANCE_TOTAL)?.inMiles,
                        avgHr = agg?.get(HeartRateRecord.BPM_AVG),
                        maxHr = agg?.get(HeartRateRecord.BPM_MAX),
                        source = s.metadata.dataOrigin.packageName,
                    )
                }.sortedByDescending { it.start }
        } else emptyList()

        val rhr = if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in have) {
            client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, range)).records
                .groupBy { it.time.atZone(zone).toLocalDate() }
                .map { (d, recs) -> DayValue(d, recs.map { it.beatsPerMinute }.average()) }
                .sortedBy { it.date }
        } else emptyList()

        val sleep = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in have) {
            client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range)).records
                .groupBy { it.endTime.atZone(zone).toLocalDate() }
                .map { (d, recs) -> DayValue(d, recs.sumOf { Duration.between(it.startTime, it.endTime).toMinutes() } / 60.0) }
                .sortedBy { it.date }
        } else emptyList()

        val steps = if (HealthPermission.getReadPermission(StepsRecord::class) in have) {
            (0 until days).mapNotNull { i ->
                val day = ZonedDateTime.now(zone).toLocalDate().minusDays(i)
                val s = day.atStartOfDay(zone).toInstant()
                val e = minOf(day.plusDays(1).atStartOfDay(zone).toInstant(), end)
                runCatching {
                    client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(s, e)))[StepsRecord.COUNT_TOTAL]
                }.getOrNull()?.let { DayValue(day, it.toDouble()) }
            }.sortedBy { it.date }
        } else emptyList()

        val weights = if (HealthPermission.getReadPermission(WeightRecord::class) in have) {
            client.readRecords(ReadRecordsRequest(WeightRecord::class, range)).records
                .map { DayValue(it.time.atZone(zone).toLocalDate(), it.weight.inPounds) }
                .sortedBy { it.date }
        } else emptyList()

        return WatchSummary(sessions, rhr, sleep, steps, weights)
    }

    /** Sends a finished lifting workout to Health Connect, where Samsung Health can pick it up. */
    suspend fun writeWorkout(w: WorkoutLog, data: AppData): Result<Unit> = runCatching {
        val start = Instant.ofEpochMilli(w.startedAt)
        val end = Instant.ofEpochMilli(w.finishedAt ?: System.currentTimeMillis())
        val offset = zone.rules.getOffset(start)
        val segments = buildSegments(w, data, start, end)
        fun session(withSegments: Boolean) = ExerciseSessionRecord(
            startTime = start,
            startZoneOffset = offset,
            endTime = end,
            endZoneOffset = zone.rules.getOffset(end),
            metadata = Metadata.manualEntry(clientRecordId = "ironfrog-" + w.id),
            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            title = "Iron Frog: " + w.routineName,
            notes = summary(w),
            segments = if (withSegments) segments else emptyList(),
        )
        try {
            client.insertRecords(listOf(session(true)))
        } catch (e: Exception) {
            // If Health Connect rejects the exercise details, still send the workout itself.
            client.insertRecords(listOf(session(false)))
        }
        Unit
    }

    suspend fun writeBoxing(s: com.ironfrog.tracker.data.BagSession): Result<Unit> = runCatching {
        val start = Instant.ofEpochMilli(s.startedAt)
        val end = Instant.ofEpochMilli(s.finishedAt)
        client.insertRecords(listOf(
            ExerciseSessionRecord(
                startTime = start,
                startZoneOffset = zone.rules.getOffset(start),
                endTime = end,
                endZoneOffset = zone.rules.getOffset(end),
                metadata = Metadata.manualEntry(clientRecordId = "ironfrog-bag-" + s.id),
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_BOXING,
                title = "Iron Frog: heavy bag",
                notes = "${s.presetName}: ${s.roundsDone} of ${s.roundsPlanned} rounds, ${s.roundSec / 60}:%02d work, ${s.restSec}s rest".format(s.roundSec % 60),
            )
        ))
        Unit
    }

    /** True when Iron Frog may write workouts to Health Connect. */
    suspend fun canWrite(): Boolean = runCatching { writePermissions.all { it in granted() } }.getOrDefault(false)

    suspend fun writeWeight(date: LocalDate, pounds: Double): Result<Unit> = runCatching {
        val time = date.atTime(8, 0).atZone(zone).toInstant()
        client.insertRecords(listOf(
            WeightRecord(
                time = time,
                zoneOffset = zone.rules.getOffset(time),
                weight = Mass.pounds(pounds),
                metadata = Metadata.manualEntry(clientRecordId = "ironfrog-weight-$date"),
            )
        ))
        Unit
    }

    private fun summary(w: WorkoutLog): String = w.exercises.joinToString("\n") { e ->
        val done = e.sets.filter { it.done }
        e.name + ": " + done.joinToString(", ") { s -> "${fmt(s.weight)}x${s.reps}" }
    }

    private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(d)

    private fun buildSegments(w: WorkoutLog, data: AppData, start: Instant, end: Instant): List<ExerciseSegment> {
        val out = mutableListOf<ExerciseSegment>()
        var cursor = start
        for (e in w.exercises) {
            val done = e.sets.filter { it.done && it.doneAt != null }
            if (done.isEmpty()) continue
            val last = Instant.ofEpochMilli(done.maxOf { it.doneAt!! }).coerceIn(cursor, end)
            val first = Instant.ofEpochMilli(done.minOf { it.doneAt!! }).minusSeconds(60).coerceIn(cursor, last)
            if (!last.isAfter(first)) continue
            val key = data.exercises.firstOrNull { it.id == e.exerciseId }?.hcKey ?: ""
            out += ExerciseSegment(
                startTime = first,
                endTime = last,
                segmentType = segmentType(key),
                repetitions = done.sumOf { it.reps },
            )
            cursor = last
        }
        return out
    }

    private fun Instant.coerceIn(lo: Instant, hi: Instant): Instant = when {
        isBefore(lo) -> lo
        isAfter(hi) -> hi
        else -> this
    }

    private fun segmentType(key: String): Int = when (key) {
        "BENCH_PRESS" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS
        "BARBELL_SHOULDER_PRESS" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_BARBELL_SHOULDER_PRESS
        "SHOULDER_PRESS" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_SHOULDER_PRESS
        "LATERAL_RAISE" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LATERAL_RAISE
        "PULL_UP" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_PULL_UP
        "LAT_PULL_DOWN" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN
        "SQUAT" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_SQUAT
        "DEADLIFT" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_DEADLIFT
        "LUNGE" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LUNGE
        "HIP_THRUST" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_HIP_THRUST
        "LEG_PRESS" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_PRESS
        "LEG_CURL" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_CURL
        "LEG_EXTENSION" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_EXTENSION
        "ARM_CURL" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_ARM_CURL
        "KETTLEBELL_SWING" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_KETTLEBELL_SWING
        "PLANK" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_PLANK
        "CRUNCH" -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_CRUNCH
        else -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_WEIGHTLIFTING
    }

    companion object {
        fun typeName(type: Int): String = when (type) {
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Run"
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill run"
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walk"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Ride"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Bike"
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Row"
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> "Stair climber"
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
            ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> "Boxing"
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength"
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Weights"
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> "Swim"
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hike"
            else -> "Workout"
        }
    }
}
