package com.myfeed.app

data class FollowUp(val text: String, val createdAt: Long)

data class Post(
    val id: String,
    val text: String,
    val createdAt: Long,
    val followUps: List<FollowUp> = emptyList(),
) {
    /** Tags are whatever #hashtags appear in the post or its follow-ups. */
    val tags: Set<String>
        get() = (listOf(text) + followUps.map { it.text })
            .flatMap { TAG_PATTERN.findAll(it).map { match -> match.value.lowercase() }.toList() }
            .toSet()

    fun matches(query: String): Boolean =
        text.contains(query, ignoreCase = true) ||
            followUps.any { it.text.contains(query, ignoreCase = true) }

    private companion object {
        val TAG_PATTERN = Regex("#[\\p{L}\\p{N}_]+")
    }
}
