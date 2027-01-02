package com.dipti.ariwall.data.sync

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * Wallpapers downloaded ahead of time, so a scheduled change needs neither network nor waiting.
 * Lives outside the cache directory, which Android may empty at any moment.
 *
 * Entries belong to a [key] describing the chosen rotation source; changing it discards them.
 */
class RotationQueue(private val directory: File) {

    data class Entry(val wallpaperId: String, val file: File)

    private val indexFile = File(directory, "queue.json")

    @Synchronized
    fun peek(key: String): Entry? = read(key).firstOrNull()

    @Synchronized
    fun entries(key: String): List<Entry> = read(key)

    @Synchronized
    fun add(key: String, wallpaperId: String, source: File) {
        directory.mkdirs()
        val entries = read(key)
        if (entries.any { it.wallpaperId == wallpaperId }) return
        val target = File(directory, "${System.nanoTime()}.${source.extension.ifBlank { "jpg" }}")
        val partial = File(directory, "${target.name}.part")
        try {
            source.copyTo(partial, overwrite = true)
            if (!partial.renameTo(target)) throw IOException("Could not store queued wallpaper.")
        } finally {
            partial.delete()
        }
        write(key, entries + Entry(wallpaperId, target))
    }

    @Synchronized
    fun remove(key: String, wallpaperId: String) {
        write(key, read(key).filterNot { it.wallpaperId == wallpaperId })
    }

    @Synchronized
    fun clear() {
        directory.listFiles()?.forEach { it.delete() }
    }

    private fun read(key: String): List<Entry> {
        val index = runCatching { JSONObject(indexFile.readText()) }.getOrNull() ?: return emptyList()
        if (index.optString("key") != key) return emptyList()
        val items = index.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { i ->
            val item = items.optJSONObject(i) ?: return@mapNotNull null
            Entry(item.optString("id"), File(directory, item.optString("file")))
                .takeIf { it.wallpaperId.isNotEmpty() && it.file.isFile && it.file.length() > 0L }
        }
    }

    private fun write(key: String, entries: List<Entry>) {
        directory.mkdirs()
        val items = JSONArray()
        entries.forEach { items.put(JSONObject().put("id", it.wallpaperId).put("file", it.file.name)) }
        indexFile.writeText(JSONObject().put("key", key).put("items", items).toString())

        val keep = entries.mapTo(HashSet()) { it.file.name } + indexFile.name
        directory.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
    }
}
