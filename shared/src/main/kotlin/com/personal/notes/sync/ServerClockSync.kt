package com.personal.notes.sync

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.zone.ZoneRulesProvider
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Tracks the dynamic offset (`serverUtcMs - deviceUtcMs`) measured from Supabase HTTP `Date`
 * response headers.
 *
 * Why this exists: if a device has outdated OS tzdata (e.g., Android tzdata 2026b still
 * applying +01:00 to Africa/Casablanca after Morocco's 20 Sep 2026 return to UTC+0) and the
 * user manually adjusted the device clock so the status bar shows the correct local wall time,
 * `System.currentTimeMillis()` is shifted from true UTC. Measuring `serverUtcMs - deviceUtcMs`
 * dynamically (never hardcoding an offset) keeps stored UTC instants, displayed wall times,
 * and alarm firing moments aligned across devices, and automatically returns to 0 once the
 * device's OS tzdata and automatic clock are up to date.
 */
object ServerClockSync {
    private const val SKEW_THRESHOLD_MS = 60_000L

    private val skewMsRef = AtomicLong(0L)

    @Volatile
    var onSkewChanged: ((Long) -> Unit)? = null

    val clockSkewMs: Long
        get() = skewMsRef.get()

    fun setPersistedSkewMs(skewMs: Long) {
        skewMsRef.set(normalizeSkew(skewMs))
    }

    fun updateFromHttpDateHeader(
        dateHeader: String?,
        deviceNowMs: Long = System.currentTimeMillis(),
    ): Long {
        if (dateHeader.isNullOrBlank()) return clockSkewMs
        val serverUtcMs = runCatching {
            ZonedDateTime.parse(dateHeader.trim(), DateTimeFormatter.RFC_1123_DATE_TIME)
                .toInstant()
                .toEpochMilli()
        }.getOrNull() ?: return clockSkewMs

        val normalized = normalizeSkew(serverUtcMs - deviceNowMs)
        val prev = skewMsRef.getAndSet(normalized)
        if (prev != normalized) {
            onSkewChanged?.invoke(normalized)
        }
        return normalized
    }

    fun nowTrueUtcMs(deviceNowMs: Long = System.currentTimeMillis(), skewMs: Long = clockSkewMs): Long =
        deviceNowMs + skewMs

    fun trueUtcToDeviceRtcMs(trueUtcMs: Long, skewMs: Long = clockSkewMs): Long =
        trueUtcMs - skewMs

    fun deviceRtcToTrueUtcMs(deviceRtcMs: Long, skewMs: Long = clockSkewMs): Long =
        deviceRtcMs + skewMs

    fun tzdataVersions(zoneId: ZoneId = ZoneId.systemDefault()): String =
        runCatching { ZoneRulesProvider.getVersions(zoneId.id).keys.joinToString(",") }
            .getOrElse { "unknown" }

    fun formatDiagnostic(
        source: String,
        reminderId: String,
        storedTrueUtcMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        skewMs: Long = clockSkewMs,
    ): String {
        val storedInstant = Instant.ofEpochMilli(storedTrueUtcMs)
        val deviceRtcInstant = Instant.ofEpochMilli(trueUtcToDeviceRtcMs(storedTrueUtcMs, skewMs))
        val offset = zoneId.rules.getOffset(deviceRtcInstant)
        val displayedLocal = ReminderScheduleParser.formatForInput(storedTrueUtcMs, zoneId, skewMs)
        return "[$source] reminder=$reminderId storedUtc=$storedInstant (epochMs=$storedTrueUtcMs) " +
            "zone=${zoneId.id} offset=$offset tzdata=${tzdataVersions(zoneId)} " +
            "clockSkewMs=$skewMs displayedLocal=$displayedLocal"
    }

    private fun normalizeSkew(rawSkewMs: Long): Long {
        if (abs(rawSkewMs) < SKEW_THRESHOLD_MS) return 0L
        // Round to nearest minute so minor network latency jitter does not shift display minutes
        val minuteMs = 60_000L
        return Math.round(rawSkewMs.toDouble() / minuteMs) * minuteMs
    }
}
