package com.personal.notes.data.reminders

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Timezone-safe conversion helpers for Material 3 DatePicker (which emits UTC midnight millis)
 * and TimePicker (which emits local hour/minute), ensuring phone and PC store and display
 * the exact same UTC epoch instant.
 */
object ReminderTimeUtils {

    fun combineUtcDateAndLocalTime(
        selectedUtcDateMillis: Long,
        hourOfDay: Int,
        minute: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val localDate = Instant.ofEpochMilli(selectedUtcDateMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
        return localDate
            .atTime(LocalTime.of(hourOfDay, minute))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    fun localEpochToUtcDateMidnightMillis(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val localDate = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    fun extractLocalHourAndMinute(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<Int, Int> {
        val localTime = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime()
        return localTime.hour to localTime.minute
    }

    fun validateFutureTrigger(
        triggerAtEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): String? {
        return if (triggerAtEpochMs <= nowEpochMs) {
            "Please pick a future date and time."
        } else {
            null
        }
    }
}
