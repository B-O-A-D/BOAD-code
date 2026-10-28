package com.ba.protector

import java.util.Calendar
import java.util.TimeZone

object DateTimeSelection {
    fun futureEpochOrNull(
        year: Int,
        monthZeroBased: Int,
        day: Int,
        hour: Int,
        minute: Int,
        nowEpochMs: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long? {
        if (monthZeroBased !in 0..11 || day !in 1..31 || hour !in 0..23 || minute !in 0..59) return null
        val calendar = Calendar.getInstance(timeZone).apply {
            isLenient = false
            clear()
            set(year, monthZeroBased, day, hour, minute, 0)
        }
        return runCatching { calendar.timeInMillis }.getOrNull()?.takeIf { it > nowEpochMs }
    }
}
