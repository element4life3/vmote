package com.mkonieczki.valerionremote.net

import java.net.URLDecoder
import java.net.URLEncoder

// Each format's picture modes as this projector names them, learned from %3PICL the first time
// that format plays, so the scene editor can offer them (spec "Picture mode names"). A built-in
// app's list lacks the game modes an HDMI list has, so a later list adds its new names in its own
// order rather than replacing. Per projector: cleared with the game sightings in forgetModel.

fun encodeLearnedLists(lists: Map<PictureGroup, List<String>>): String =
    PictureGroup.entries.mapNotNull { g -> lists[g]?.let { g.name + "=" + URLEncoder.encode(it.joinToString(","), "UTF-8") } }
        .joinToString("\n")

fun decodeLearnedLists(text: String?): Map<PictureGroup, List<String>> =
    text.orEmpty().split("\n").mapNotNull { line ->
        val i = line.indexOf('=')
        if (i <= 0) return@mapNotNull null
        val group = PictureGroup.entries.firstOrNull { it.name == line.substring(0, i) } ?: return@mapNotNull null
        val names = parsePictureList(runCatching { URLDecoder.decode(line.substring(i + 1), "UTF-8") }.getOrNull()) ?: return@mapNotNull null
        group to names
    }.toMap()

/** [lists] with the current %3PICL reading merged in; the same instance when nothing is new. */
fun recordLearnedList(lists: Map<PictureGroup, List<String>>, readings: Map<String, String>): Map<PictureGroup, List<String>> {
    val names = parsePictureList(readings[PICTURE_LIST_READING]) ?: return lists
    val group = pictureListGroup(names)
    val known = lists[group].orEmpty()
    if (names.all { it in known }) return lists
    // Each new name goes in after the name that precedes it in the new list, keeping menu order.
    val merged = known.toMutableList()
    names.forEachIndexed { i, name ->
        if (name in merged) return@forEachIndexed
        val before = names.subList(0, i).lastOrNull { it in merged }
        merged.add(if (before == null) 0 else merged.indexOf(before) + 1, name)
    }
    return lists + (group to merged)
}

fun editorModes(group: PictureGroup, lists: Map<PictureGroup, List<String>>): List<String> =
    lists[group] ?: group.modes.map { it.parameter }

/** Scenes with [group]'s saved name moved to this projector's equivalent where the list lacks it. */
fun rewriteScenesForList(scenes: List<Scene>, group: PictureGroup, list: List<String>): List<Scene> =
    scenes.map { scene ->
        val saved = scene.modes[group] ?: return@map scene
        if (saved in list) return@map scene
        val match = matchPictureMode(saved, list) ?: return@map scene
        scene.copy(modes = scene.modes + (group to match))
    }
