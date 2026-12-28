package com.personal.notes.sync

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

sealed interface ReminderScheduleParseResult {
    data class Valid(val epochMs: Long) : ReminderScheduleParseResult
    data class Invalid(val message: String) : ReminderScheduleParseResult
}

/**
 * Shared reminder schedule formatting, parsing, and validation used by both
 * Linux Desktop and Android so date/time input behaves identically across platforms.
 */
object ReminderScheduleParser {
    const val INPUT_LABEL: String = "YYYY-MM-DD HH:mm"
    private val formatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun defaultInputText(
        nowDeviceEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        clockSkewMs: Long = ServerClockSync.clockSkewMs,
    ): String {
        val defaultTrueUtc = ServerClockSync.nowTrueUtcMs(nowDeviceEpochMs, clockSkewMs) + 60 * 60_000L
        return formatForInput(defaultTrueUtc, zoneId, clockSkewMs)
    }

    fun formatForInput(
        storedTrueUtcEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        clockSkewMs: Long = ServerClockSync.clockSkewMs,
    ): String {
        val displayRtcMs = ServerClockSync.trueUtcToDeviceRtcMs(storedTrueUtcEpochMs, clockSkewMs)
        return Instant.ofEpochMilli(displayRtcMs).atZone(zoneId).toLocalDateTime().format(formatter)
    }

    fun parseLocalDateTime(
        raw: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
        clockSkewMs: Long = ServerClockSync.clockSkewMs,
    ): Long? = runCatching {
        val deviceRtcMs = LocalDateTime.parse(raw.trim(), formatter)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
        ServerClockSync.deviceRtcToTrueUtcMs(deviceRtcMs, clockSkewMs)
    }.getOrNull()

    fun parseAndValidateFuture(
        raw: String,
        nowDeviceEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        clockSkewMs: Long = ServerClockSync.clockSkewMs,
    ): ReminderScheduleParseResult {
        val trueUtcEpochMs = parseLocalDateTime(raw, zoneId, clockSkewMs)
            ?: return ReminderScheduleParseResult.Invalid("Use format $INPUT_LABEL")
        val trueNowMs = ServerClockSync.nowTrueUtcMs(nowDeviceEpochMs, clockSkewMs)
        if (trueUtcEpochMs <= trueNowMs) {
            return ReminderScheduleParseResult.Invalid("Please pick a future date and time.")
        }
        return ReminderScheduleParseResult.Valid(trueUtcEpochMs)
    }
}
