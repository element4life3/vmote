package com.mkonieczki.valerionremote.net

import java.net.URLDecoder
import java.net.URLEncoder

// Scenes: one tap sets a saved group of picture settings (spec 2026-10-12-scenes-design.md).
// A scene holds a picture mode per format (the projector's full name, e.g. "HDR Theater") and
// the other settings as their AWOL Link parameters, keyed by command name. A field that's
// absent is "Don't change". Stored as one line per scene of URL-encoded key=value pairs: the
// JVM tests have no JSON library, and unknown keys are ignored so older builds read newer text.

// At most 12: a folded scene key is ~100dp wide, which fits about 11 characters at full size (user, 2026-10-12).
const val SCENE_NAME_MAX = 12

/** The order a scene's settings are sent in, after its picture mode (which loads that mode's own values). */
val SCENE_SETTING_ORDER = listOf("GAMA", "DYTM", "CLTP", "LASL", "ENBL", "MOTN", "ASPR")

/** Each setting's valid parameters (see AwolCommands). */
val SCENE_SETTING_VALUES: Map<String, List<String>> = mapOf(
    "GAMA" to (0..3).map(Int::toString),
    "DYTM" to (0..2).map(Int::toString),
    "CLTP" to (0..3).map(Int::toString),
    "LASL" to (0..10).map(Int::toString),
    "ENBL" to (0..3).map(Int::toString),
    "MOTN" to (0..5).map(Int::toString),
    "ASPR" to (0..9).map(Int::toString),
)

data class Scene(
    val name: String,
    val modes: Map<PictureGroup, String> = emptyMap(),
    val settings: Map<String, String> = emptyMap(),
)

fun Scene.isEmpty(): Boolean = modes.isEmpty() && settings.isEmpty()

/** Why [scene] can't be saved, or null. [otherNames] are the other scenes' names (not this one's own). */
fun sceneProblem(scene: Scene, otherNames: List<String>): String? {
    val name = scene.name.trim()
    return when {
        name.isEmpty() -> "Give the scene a name."
        otherNames.any { it.trim().equals(name, ignoreCase = true) } -> "There's already a scene called ${otherNames.first { it.trim().equals(name, ignoreCase = true) }.trim()}."
        scene.isEmpty() -> "Pick at least one setting."
        else -> null
    }
}

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")

fun encodeScenes(scenes: List<Scene>): String = scenes.joinToString("\n") { scene ->
    buildList {
        add("name=" + enc(scene.name))
        PictureGroup.entries.forEach { g -> scene.modes[g]?.let { add(g.name + "=" + enc(it)) } }
        SCENE_SETTING_ORDER.forEach { k -> scene.settings[k]?.let { add("$k=" + enc(it)) } }
    }.joinToString("&")
}

fun decodeScenes(text: String?): List<Scene> = text.orEmpty().split("\n").mapNotNull { line ->
    val pairs = line.split("&").mapNotNull { pair ->
        val i = pair.indexOf('=')
        if (i <= 0) null else pair.substring(0, i) to runCatching { dec(pair.substring(i + 1)) }.getOrNull()
    }.filter { it.second != null }.associate { it.first to it.second!! }
    val name = pairs["name"]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
    Scene(
        name = name,
        modes = PictureGroup.entries.mapNotNull { g -> pairs[g.name]?.takeIf { it.isNotBlank() }?.let { g to it } }.toMap(),
        settings = SCENE_SETTING_ORDER.mapNotNull { k -> pairs[k]?.takeIf { it in SCENE_SETTING_VALUES.getValue(k) }?.let { k to it } }.toMap(),
    )
}
