package com.ironfrog.tracker.bag

import com.ironfrog.tracker.data.BagPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class Phase { Idle, Prep, Round, Rest, Done }

data class BagState(
    val preset: BagPreset? = null,
    val phase: Phase = Phase.Idle,
    /** Current round, 1-based. During rest it is the round just finished. */
    val round: Int = 0,
    val leftMs: Long = 0,
    val phaseMs: Long = 1,
    val paused: Boolean = false,
    val roundsDone: Int = 0,
    val elapsedMs: Long = 0,
    val saved: Boolean = false,
)

/** One stretch of the timer: get-ready, a round, or a rest. */
data class Segment(val phase: Phase, val round: Int, val ms: Long)

fun schedule(p: BagPreset): List<Segment> = buildList {
    if (p.prepSec > 0) add(Segment(Phase.Prep, 1, p.prepSec * 1000L))
    for (r in 1..p.rounds) {
        add(Segment(Phase.Round, r, p.roundSec * 1000L))
        if (r < p.rounds && p.restSec > 0) add(Segment(Phase.Rest, r, p.restSec * 1000L))
    }
}

fun totalSec(p: BagPreset): Int = p.rounds * p.roundSec + (p.rounds - 1).coerceAtLeast(0) * p.restSec

fun mmss(sec: Long): String = "%d:%02d".format(sec / 60, sec % 60)

/** Shared between the timer service and the screen. */
object BagTimer {
    internal val mutable = MutableStateFlow(BagState())
    val state: StateFlow<BagState> = mutable
    fun reset() { if (mutable.value.phase == Phase.Done) mutable.value = BagState() }
}
