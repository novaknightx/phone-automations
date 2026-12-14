package com.example.phoneautomations.sos

/** Pure JVM helper for SOS SMS body formatting and 60-second confirmation timeout checks. */
object SosMessageBuilder {
    const val CONFIRMATION_TIMEOUT_MS = 60_000L
    const val MAX_CONTACTS = 5

    fun buildMessage(
        userText: String,
        latitude: Double?,
        longitude: Double?,
    ): String {
        val base = userText.trim().ifEmpty { "I need help. Please check on me." }
        return if (latitude != null && longitude != null) {
            "$base\nLocation: https://maps.google.com/?q=$latitude,$longitude"
        } else {
            base
        }
    }

    fun isConfirmationActive(
        createdAtMillis: Long,
        nowMillis: Long,
        timeoutMillis: Long = CONFIRMATION_TIMEOUT_MS,
    ): Boolean {
        if (createdAtMillis <= 0L) return false
        val elapsed = nowMillis - createdAtMillis
        return elapsed in 0 until timeoutMillis
    }

    fun sanitizeContacts(raw: List<String>): List<String> =
        raw.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_CONTACTS)

    /** Picks the freshest non-null location sample by timestamp without requesting new GPS fixes. */
    fun pickFreshestLocation(
        candidates: List<Triple<Double, Double, Long>>,
    ): Pair<Double, Double>? {
        val freshest = candidates.maxByOrNull { it.third } ?: return null
        return freshest.first to freshest.second
    }
}
