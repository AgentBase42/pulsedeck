package com.pulsedeck.app.session

/** What the engine tells us about one installed voice. */
data class VoiceInfo(val name: String, val country: String, val needsInternet: Boolean, val highQuality: Boolean)

/** A voice as the Settings list shows it. [name] is what gets saved. */
data class VoiceOption(val name: String, val label: String, val detail: String)

/**
 * Engine voice names ("en-us-x-tpf-local") mean nothing to people, so voices are grouped by country
 * and numbered: "United States · Voice 2". Offline voices come first because cues must work in a gym
 * basement with no signal.
 */
object VoiceLabels {
    fun label(voices: List<VoiceInfo>): List<VoiceOption> =
        voices
            .distinctBy { it.name }
            .sortedWith(compareBy<VoiceInfo>({ it.country }, { it.needsInternet }, { it.name }))
            .groupBy { it.country }
            .flatMap { (country, group) ->
                group.mapIndexed { i, v ->
                    val place = country.ifBlank { "Voice" }
                    VoiceOption(
                        name = v.name,
                        label = if (country.isBlank()) "Voice ${i + 1}" else "$place · Voice ${i + 1}",
                        detail = listOfNotNull(
                            if (v.highQuality) "High quality" else null,
                            if (v.needsInternet) "Needs internet" else "Works offline",
                        ).joinToString(" · "),
                    )
                }
            }
}
