package com.ba.protector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class DateTimeSelectionTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun leapDayProducesSelectedFutureInstant() {
        assertEquals(1_835_425_800_000L,
            DateTimeSelection.futureEpochOrNull(2028, 1, 29, 8, 30, 1_835_000_000_000L, utc))
    }

    @Test
    fun invalidCalendarDayCannotBeSaved() {
        assertNull(DateTimeSelection.futureEpochOrNull(2027, 1, 29, 8, 30, 0L, utc))
    }

    @Test
    fun invalidHourCannotBeSaved() {
        assertNull(DateTimeSelection.futureEpochOrNull(2028, 1, 29, 24, 0, 0L, utc))
    }

    @Test
    fun selectedInstantMustBeAfterCurrentInstant() {
        assertNull(DateTimeSelection.futureEpochOrNull(2028, 1, 29, 8, 30, 1_835_425_800_000L, utc))
    }
}
