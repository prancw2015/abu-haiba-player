package com.abuhaiba.player.data

object ArtistUtils {
    private val splitRegex = Regex(
        pattern = """\s*(?:&|,|/|;|\bfeat\.?\b|\bft\.?\b|\bwith\b|\bx\b|\s+مع\s+|\s+و\s+)\s*""",
        option = RegexOption.IGNORE_CASE
    )

    fun splitArtists(rawArtist: String): List<String> {
        val trimmed = rawArtist.trim()
        if (trimmed.isBlank()) return listOf("فنان غير معروف")
        val parts = trimmed.split(splitRegex)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        return if (parts.isEmpty()) listOf(trimmed) else parts
    }
}
