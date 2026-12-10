package com.pulsedeck.app.session

import kotlin.random.Random

/** What the voice says around each phase name. PLAIN keeps the old behaviour: the name only. */
enum class CoachStyle { PLAIN, CALM, HYPE, DRILL, INSPIRATIONAL }

/** Which kind of moment a line is for. */
enum class CueMoment { GET_READY, WARMUP, WORK, LAST_WORK, REST, SET_REST, COOLDOWN, GOAL, FINISH }

/**
 * Original coach lines, short enough to finish well inside a phase. The phase name always comes
 * first, so the cue still works when someone only catches the first word.
 */
object CoachLines {

    /** Below this a phase is too short for anything but its name. */
    const val MIN_TAIL_MS = 8_000L

    fun phase(style: CoachStyle, moment: CueMoment, label: String, durationMs: Long, random: Random = Random.Default): String {
        if (style == CoachStyle.PLAIN || durationMs < MIN_TAIL_MS) return label
        val tail = lines(style, moment).randomOrNull(random) ?: return label
        return "$label. $tail"
    }

    /** Goal reached and workout complete have no phase name; the line stands alone. */
    fun moment(style: CoachStyle, moment: CueMoment, plain: String, random: Random = Random.Default): String =
        if (style == CoachStyle.PLAIN) plain else lines(style, moment).randomOrNull(random) ?: plain

    fun lines(style: CoachStyle, moment: CueMoment): List<String> = when (style) {
        CoachStyle.PLAIN -> emptyList()
        CoachStyle.CALM -> calm(moment)
        CoachStyle.HYPE -> hype(moment)
        CoachStyle.DRILL -> drill(moment)
        CoachStyle.INSPIRATIONAL -> inspirational(moment)
    }

    private fun calm(m: CueMoment) = when (m) {
        CueMoment.GET_READY -> listOf("Settle in. Find your breath.", "Shoulders down. Get ready.")
        CueMoment.WARMUP -> listOf("Ease in. No rush.", "Loosen up and breathe.")
        CueMoment.WORK -> listOf("Steady and strong.", "Smooth effort. Keep breathing.", "Find your rhythm.")
        CueMoment.LAST_WORK -> listOf("Last one. Stay smooth.", "Final round. Easy breaths, strong finish.")
        CueMoment.REST -> listOf("Breathe in slowly.", "Let your heart rate settle.", "Relax your hands.")
        CueMoment.SET_REST -> listOf("Long breath out. Take your time.", "Set done. Recover fully.")
        CueMoment.COOLDOWN -> listOf("Bring it down gently.", "Slow it all down.")
        CueMoment.GOAL -> listOf("Goal reached. Nicely done.")
        CueMoment.FINISH -> listOf("Workout complete. Well done.", "All done. Take a moment.")
    }

    private fun hype(m: CueMoment) = when (m) {
        CueMoment.GET_READY -> listOf("Here we go!", "Let's get loud!")
        CueMoment.WARMUP -> listOf("Wake it up!", "Get that blood moving!")
        CueMoment.WORK -> listOf("Go go go!", "Let's go, all in!", "Bring the energy!", "Turn it up!")
        CueMoment.LAST_WORK -> listOf("Last one, empty the tank!", "Final round, everything you've got!")
        CueMoment.REST -> listOf("Shake it out!", "Quick breather, you're flying!", "Nice work, reset!")
        CueMoment.SET_REST -> listOf("Set crushed! Recharge!", "Huge set! Grab some water!")
        CueMoment.COOLDOWN -> listOf("You did that! Bring it home.", "What a session! Cool it down.")
        CueMoment.GOAL -> listOf("Goal smashed!", "That's the goal! Let's go!")
        CueMoment.FINISH -> listOf("Workout complete! You crushed it!", "Done! What a finish!")
    }

    private fun drill(m: CueMoment) = when (m) {
        CueMoment.GET_READY -> listOf("On your mark. Eyes forward.", "Stand ready.")
        CueMoment.WARMUP -> listOf("Move. Warm up properly.", "Loosen up. No slacking.")
        CueMoment.WORK -> listOf("Move. Now.", "No quitting. Push.", "Hold that pace.", "Work. Don't stop.")
        CueMoment.LAST_WORK -> listOf("Last round. Finish it.", "Final round. Nothing left in reserve.")
        CueMoment.REST -> listOf("Recover. Stay sharp.", "Breathe. Back at it soon.", "Hands off knees.")
        CueMoment.SET_REST -> listOf("Set done. Reset and refocus.", "Water. Then back in line.")
        CueMoment.COOLDOWN -> listOf("Bring it down. Good work.", "Cool down. Earned it.")
        CueMoment.GOAL -> listOf("Goal reached. Mission done.")
        CueMoment.FINISH -> listOf("Workout complete. Dismissed.", "Done. That's how it's done.")
    }

    private fun inspirational(m: CueMoment) = when (m) {
        CueMoment.GET_READY -> listOf("This hour is yours. Claim it.", "You showed up. That's the hardest part.")
        CueMoment.WARMUP -> listOf("Every big day starts small.", "Build the foundation.")
        CueMoment.WORK -> listOf(
            "Discomfort is where you grow.",
            "Prove it to yourself.",
            "The work is the reward.",
            "Nobody can do this rep for you.",
        )
        CueMoment.LAST_WORK -> listOf("Finish what you started.", "This is the round you'll remember.")
        CueMoment.REST -> listOf("Rest, but don't settle.", "Breathe. You're stronger than last week.", "Reset your mind.")
        CueMoment.SET_REST -> listOf("One set closer to who you're becoming.", "Look how far you've come.")
        CueMoment.COOLDOWN -> listOf("Be proud of today.", "You kept your promise to yourself.")
        CueMoment.GOAL -> listOf("Goal reached. Set the next one higher.")
        CueMoment.FINISH -> listOf("Workout complete. You did what you said you would.", "Done. Tomorrow's you says thanks.")
    }
}
