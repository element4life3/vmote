package com.mkonieczki.valerionremote.net

// What tapping a scene sends for what's playing right now, in order, and what it skips and why
// (spec "Applying a scene"). Picture mode first: switching mode loads that mode's own laser,
// color temperature, black level, motion and gamma (measured on the Max 2026-10-12), so anything
// sent before it would be undone. Gamma and tone mapping belong to the SDR and HDR rows, so
// outside their format they're left out without a word; aspect ratio and picture mode skips are
// reported.

const val SKIP_ASPECT = "Skipped aspect ratio (HDMI only)."
const val SKIP_GAME = "Picture mode skipped: game modes need an HDMI source."

private val HDMI = setOf("31", "32", "33")

// AWOL (2026-10-09): regional names for the same mode.
private val EQUIVALENT_LABELS = mapOf("Vivid" to "Dynamic", "Dynamic" to "Vivid", "Theater" to "Cinema", "Cinema" to "Theater")

data class ScenePlan(val commands: List<AwolCommand>, val skips: List<String>)

fun skipMissingMode(group: PictureGroup, saved: String): String {
    val label = pictureModeLabel(saved)
    val name = if (group == PictureGroup.SDR) label else "${group.label} $label"
    return "Picture mode skipped: this projector has no $name. Edit the scene to pick another."
}

/** [saved] as this projector lists it: itself, or its regional equivalent in the same format; null if neither. */
fun matchPictureMode(saved: String, list: List<String>): String? {
    if (saved in list) return saved
    val label = pictureModeLabel(saved)
    if (!saved.endsWith(label)) return null // FILMMAKER MODE has no equivalent
    val prefix = saved.removeSuffix(label)
    return EQUIVALENT_LABELS[label]?.let { prefix + it }?.takeIf { it in list }
}

fun planScene(scene: Scene, readings: Map<String, String>, usesCinema: Boolean): ScenePlan {
    val commands = mutableListOf<AwolCommand>()
    val skips = mutableListOf<String>()
    val input = readings["INPT"]?.trim()
    val signal = readings["SINF"]
    val list = parsePictureList(readings[PICTURE_LIST_READING])
    val group = list?.let(::pictureListGroup) ?: pictureGroupOf(readings["PICT"], signal)

    val saved = group?.let { scene.modes[it] }
    if (group != null && saved != null) {
        val offHdmi = input != null && input !in HDMI
        when {
            list != null -> {
                val match = matchPictureMode(saved, list)
                when {
                    match != null -> commands += pictureModeCommand(match)
                    isGameMode(saved) && offHdmi -> skips += SKIP_GAME
                    else -> skips += skipMissingMode(group, saved)
                }
            }
            isGameMode(saved) && offHdmi -> skips += SKIP_GAME
            else -> commands += withPictureModeName(AwolCommand("%3PICT $saved", pictureModeLabel(saved)), usesCinema)
        }
    }

    for (key in SCENE_SETTING_ORDER) {
        val value = scene.settings[key] ?: continue
        when (key) {
            "GAMA" -> if (lockReason(LockableSetting.Gamma, signal) != null) continue
            "DYTM" -> if (lockReason(LockableSetting.ToneMapping, signal) != null) continue
            "ASPR" -> if (aspectRatioLocked(input, signal)) { skips += SKIP_ASPECT; continue }
        }
        commands += AwolCommand("%3$key $value", key)
    }
    return ScenePlan(commands, skips)
}
