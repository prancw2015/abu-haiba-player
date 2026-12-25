package com.abuhaiba.player.audio

import com.abuhaiba.player.data.LrcLine
import java.io.File

object LrcParser {

    private val timeRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")

    fun parse(content: String): List<LrcLine> {
        val lines = mutableListOf<LrcLine>()
        content.lineSequence().forEach { raw ->
            val matches = timeRegex.findAll(raw).toList()
            if (matches.isEmpty()) return@forEach
            val text = raw.replace(timeRegex, "").trim()
            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = m.groupValues[3]
                val ms = when (fracStr.length) {
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    3 -> fracStr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val totalMs = (min * 60L + sec) * 1000L + ms
                lines.add(LrcLine(timeMs = totalMs, text = text.ifBlank { "♪" }))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    fun findSidecarLyrics(audioPath: String): List<LrcLine> {
        if (audioPath.isBlank()) return emptyList()
        val f = File(audioPath)
        val lrcFile = File(f.parentFile ?: return emptyList(), "${f.nameWithoutExtension}.lrc")
        if (!lrcFile.exists() || !lrcFile.canRead()) return emptyList()
        return runCatching { parse(lrcFile.readText()) }.getOrDefault(emptyList())
    }

    fun activeLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) idx = i else break
        }
        return idx
    }
}
