package com.ironfrog.tracker.data

object Seed {
    val exercises = listOf(
        Exercise("bench", "Bench Press", "Chest", "BENCH_PRESS"),
        Exercise("incline_db", "Incline Dumbbell Press", "Chest", "BENCH_PRESS"),
        Exercise("db_bench", "Dumbbell Bench Press", "Chest", "BENCH_PRESS"),
        Exercise("pushup", "Push-up", "Chest", "WEIGHTLIFTING"),
        Exercise("dip", "Dip", "Chest", "WEIGHTLIFTING"),
        Exercise("ohp", "Overhead Press", "Shoulders", "BARBELL_SHOULDER_PRESS"),
        Exercise("db_press", "Dumbbell Shoulder Press", "Shoulders", "SHOULDER_PRESS"),
        Exercise("lat_raise", "Lateral Raise", "Shoulders", "LATERAL_RAISE"),
        Exercise("face_pull", "Face Pull", "Shoulders", "WEIGHTLIFTING"),
        Exercise("pullup", "Pull-up", "Back", "PULL_UP"),
        Exercise("chinup", "Chin-up", "Back", "PULL_UP"),
        Exercise("lat_pd", "Lat Pulldown", "Back", "LAT_PULL_DOWN"),
        Exercise("bb_row", "Barbell Row", "Back", "WEIGHTLIFTING"),
        Exercise("db_row", "One-arm Dumbbell Row", "Back", "WEIGHTLIFTING"),
        Exercise("band_row", "Band Row", "Back", "WEIGHTLIFTING"),
        Exercise("squat", "Back Squat", "Legs", "SQUAT"),
        Exercise("front_squat", "Front Squat", "Legs", "SQUAT"),
        Exercise("goblet", "Goblet Squat", "Legs", "SQUAT"),
        Exercise("deadlift", "Deadlift", "Legs", "DEADLIFT"),
        Exercise("rdl", "Romanian Deadlift", "Legs", "DEADLIFT"),
        Exercise("lunge", "Walking Lunge", "Legs", "LUNGE"),
        Exercise("split_squat", "Bulgarian Split Squat", "Legs", "LUNGE"),
        Exercise("hip_thrust", "Hip Thrust", "Legs", "HIP_THRUST"),
        Exercise("leg_press", "Leg Press", "Legs", "LEG_PRESS"),
        Exercise("leg_curl", "Leg Curl", "Legs", "LEG_CURL"),
        Exercise("leg_ext", "Leg Extension", "Legs", "LEG_EXTENSION"),
        Exercise("calf", "Calf Raise", "Legs", "WEIGHTLIFTING"),
        Exercise("curl", "Barbell Curl", "Arms", "ARM_CURL"),
        Exercise("db_curl", "Dumbbell Curl", "Arms", "ARM_CURL"),
        Exercise("hammer", "Hammer Curl", "Arms", "ARM_CURL"),
        Exercise("skull", "Skull Crusher", "Arms", "WEIGHTLIFTING"),
        Exercise("pushdown", "Triceps Pushdown", "Arms", "WEIGHTLIFTING"),
        Exercise("kb_swing", "Kettlebell Swing", "Full body", "KETTLEBELL_SWING"),
        Exercise("plank", "Plank", "Core", "PLANK"),
        Exercise("hang_leg", "Hanging Leg Raise", "Core", "WEIGHTLIFTING"),
        Exercise("crunch", "Cable Crunch", "Core", "CRUNCH"),
        Exercise("bag_rounds", "Heavy Bag Rounds", "Conditioning", "WEIGHTLIFTING"),
    )

    // Starter routines. They're only a starting point: every routine is editable in the app.
    val routines = listOf(
        Routine("upper_a", "Upper A", listOf(
            RoutineItem("bench", 4, "6-8", 150),
            RoutineItem("bb_row", 4, "6-8", 120),
            RoutineItem("ohp", 3, "8-10", 120),
            RoutineItem("pullup", 3, "AMRAP", 120),
            RoutineItem("curl", 3, "10-12", 60),
            RoutineItem("pushdown", 3, "10-12", 60),
        )),
        Routine("lower_a", "Lower A", listOf(
            RoutineItem("squat", 4, "6-8", 180),
            RoutineItem("rdl", 3, "8-10", 120),
            RoutineItem("split_squat", 3, "10 each", 90),
            RoutineItem("leg_curl", 3, "10-12", 60),
            RoutineItem("calf", 3, "12-15", 60),
            RoutineItem("plank", 3, "45 s", 60),
        )),
        Routine("upper_b", "Upper B", listOf(
            RoutineItem("incline_db", 4, "8-10", 120),
            RoutineItem("lat_pd", 4, "8-10", 90),
            RoutineItem("db_press", 3, "10-12", 90),
            RoutineItem("db_row", 3, "10-12", 90),
            RoutineItem("lat_raise", 3, "12-15", 60),
            RoutineItem("hammer", 3, "10-12", 60),
        )),
        Routine("lower_b", "Lower B", listOf(
            RoutineItem("deadlift", 4, "4-6", 180),
            RoutineItem("front_squat", 3, "8-10", 150),
            RoutineItem("hip_thrust", 3, "10-12", 90),
            RoutineItem("lunge", 3, "12 each", 90),
            RoutineItem("hang_leg", 3, "10-15", 60),
        )),
    )

    val week = mapOf(
        1 to DayPlan("upper_a", "Upper A"),
        2 to DayPlan(null, "Cardio: intervals"),
        3 to DayPlan("lower_a", "Lower A"),
        4 to DayPlan(null, "Cardio: easy zone 2"),
        5 to DayPlan("upper_b", "Upper B"),
        6 to DayPlan("lower_b", "Lower B"),
        7 to DayPlan(null, "Rest"),
    )
}
