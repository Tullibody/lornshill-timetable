package com.example.simplebutton.widget

import com.example.simplebutton.model.PeriodState
import com.example.simplebutton.model.SchoolSchedule
import com.example.simplebutton.model.TimetablePeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime

class TimetableWidgetLogicTest {

    @Test
    fun testCountdownStatusFormatting() {
        val period = TimetablePeriod(
            id = "MONDAY_P1",
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 1,
            subject = "Mathematics",
            teacher = "Mrs Young",
            room = "Room 10",
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(9, 55)
        )

        // 1. Period in progress
        val activeTime = LocalTime.of(9, 20)
        val inProgressRemaining = Duration.between(activeTime, period.endTime).toMinutes().coerceAtLeast(1)
        assertEquals(35L, inProgressRemaining)

        // 2. Upcoming: 15 minutes before
        val upcoming15 = LocalTime.of(8, 45)
        val minsUntil15 = Duration.between(upcoming15, period.startTime).toMinutes()
        assertEquals(15L, minsUntil15)
        val badge15 = "Starts in ${minsUntil15}m"
        assertEquals("Starts in 15m", badge15)

        // 3. Imminent: 1 minute before
        val upcoming1 = LocalTime.of(8, 59)
        val minsUntil1 = Duration.between(upcoming1, period.startTime).toMinutes()
        val badge1 = if (minsUntil1 == 1L) "Starts in 1m" else "Starts in ${minsUntil1}m"
        assertEquals("Starts in 1m", badge1)

        // 4. Starting now
        val nowTime = LocalTime.of(9, 0)
        val minsUntil0 = Duration.between(nowTime, period.startTime).toMinutes()
        val badge0 = if (minsUntil0 <= 0) "Starting now" else "Starts in ${minsUntil0}m"
        assertEquals("Starting now", badge0)

        // 5. Long upcoming: 75 minutes before
        val earlyTime = LocalTime.of(7, 45)
        val minsUntil75 = Duration.between(earlyTime, period.startTime).toMinutes()
        val h = minsUntil75 / 60
        val m = minsUntil75 % 60
        val badge75 = if (m == 0L) "Starts in ${h}h" else "Starts in ${h}h ${m}m"
        assertEquals("Starts in 1h 15m", badge75)
    }

    @Test
    fun testWidgetBellScheduleCountdownCalculation() {
        val p1 = TimetablePeriod(
            id = "MONDAY_P1",
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 1,
            subject = "Mathematics",
            teacher = "Mrs Young",
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(9, 55)
        )

        // UI regular time displays
        assertEquals("09:00", p1.formattedStartTime)
        assertEquals("09:55", p1.formattedEndTime)
        assertEquals("09:00 — 09:55", p1.formattedTime)

        // Bell countdown time is 08:58
        assertEquals(LocalTime.of(8, 58), p1.bellStartTime)

        // At 08:45: 13 minutes to bell time (08:58)
        val minsUntil13 = Duration.between(LocalTime.of(8, 45), p1.bellStartTime).toMinutes()
        assertEquals(13L, minsUntil13)

        // Period 6
        val p6 = TimetablePeriod(
            id = "MONDAY_P6",
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 6,
            subject = "Art",
            startTime = LocalTime.of(14, 5),
            endTime = LocalTime.of(14, 55)
        )
        // UI regular time displays
        assertEquals("14:05", p6.formattedStartTime)
        // Bell countdown time is 14:04 ("at 04 not 05")
        assertEquals(LocalTime.of(14, 4), p6.bellStartTime)

        val minsUntilP6 = Duration.between(LocalTime.of(14, 3), p6.bellStartTime).toMinutes()
        assertEquals(1L, minsUntilP6)
    }

    @Test
    fun testUpNextPreviewStringBuilder() {
        val nextPeriodWithTeacher = TimetablePeriod(
            id = "MONDAY_P2",
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 2,
            subject = "English",
            teacher = "Miss Tait",
            room = "Room 15",
            startTime = LocalTime.of(9, 55),
            endTime = LocalTime.of(10, 45)
        )

        val strWithTeacher = buildString {
            append(nextPeriodWithTeacher.subject)
            append(" · ")
            append(nextPeriodWithTeacher.formattedStartTime)
            if (nextPeriodWithTeacher.teacher.isNotBlank()) {
                append(" (")
                append(nextPeriodWithTeacher.teacher)
                append(")")
            }
        }
        assertEquals("English · 09:55 (Miss Tait)", strWithTeacher)

        val nextPeriodWithoutTeacher = nextPeriodWithTeacher.copy(teacher = "")
        val strWithoutTeacher = buildString {
            append(nextPeriodWithoutTeacher.subject)
            append(" · ")
            append(nextPeriodWithoutTeacher.formattedStartTime)
            if (nextPeriodWithoutTeacher.teacher.isNotBlank()) {
                append(" (")
                append(nextPeriodWithoutTeacher.teacher)
                append(")")
            }
        }
        assertEquals("English · 09:55", strWithoutTeacher)
    }

    @Test
    fun testSchoolDaysAndWeekendDetection() {
        // Weekdays have periods
        assertTrue(SchoolSchedule.getPeriodCountForDay(DayOfWeek.MONDAY) > 0)
        assertTrue(SchoolSchedule.getPeriodCountForDay(DayOfWeek.TUESDAY) > 0)
        assertTrue(SchoolSchedule.getPeriodCountForDay(DayOfWeek.WEDNESDAY) > 0)
        assertTrue(SchoolSchedule.getPeriodCountForDay(DayOfWeek.THURSDAY) > 0)
        assertTrue(SchoolSchedule.getPeriodCountForDay(DayOfWeek.FRIDAY) > 0)

        // Weekend days have 0 periods
        assertEquals(0, SchoolSchedule.getPeriodCountForDay(DayOfWeek.SATURDAY))
        assertEquals(0, SchoolSchedule.getPeriodCountForDay(DayOfWeek.SUNDAY))
    }

    @Test
    fun testAllPeriodsCompletedDetection() {
        val periods = listOf(
            TimetablePeriod(
                id = "MONDAY_P1",
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "Mathematics",
                teacher = "Mrs Young",
                room = "Room 10",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            ),
            TimetablePeriod(
                id = "MONDAY_P2",
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 2,
                subject = "English",
                teacher = "Miss Tait",
                room = "Room 15",
                startTime = LocalTime.of(9, 55),
                endTime = LocalTime.of(10, 45)
            )
        )

        val lastEnd = periods.maxOfOrNull { it.endTime }
        assertNotNull(lastEnd)
        assertEquals(LocalTime.of(10, 45), lastEnd)

        // Time during school day (e.g. 10:15)
        val duringDay = LocalTime.of(10, 15)
        assertFalse(duringDay.isAfter(lastEnd!!))

        // Time after school ended (e.g. 16:00)
        val afterSchool = LocalTime.of(16, 0)
        assertTrue(afterSchool.isAfter(lastEnd))
    }

    @Test
    fun testChronometerCountdownTimingCalculation() {
        val now = LocalTime.of(9, 40)
        val periodEnd = LocalTime.of(9, 55)
        val remainingMillis = Duration.between(now, periodEnd).toMillis()

        assertEquals(15 * 60 * 1000L, remainingMillis)
        assertTrue(remainingMillis in 1..(60 * 60 * 1000L))

        val elapsedRealtimeMock = 500_000L
        val baseTime = elapsedRealtimeMock + remainingMillis
        assertEquals(500_000L + 900_000L, baseTime)
    }

    @Test
    fun testBreakAndLunchIntervalDetection() {
        // Monday Interval: 10:45 - 11:00
        val mondayInterval = SchoolSchedule.getIntervalTimes(DayOfWeek.MONDAY)
        val mondayBreakTime = LocalTime.of(10, 50)
        val isMondayBreak = !mondayBreakTime.isBefore(mondayInterval.first) && mondayBreakTime.isBefore(mondayInterval.second)
        assertTrue(isMondayBreak)

        // Monday Lunch: 12:40 - 13:15
        val mondayLunch = SchoolSchedule.getLunchTimes(DayOfWeek.MONDAY)
        val mondayLunchTime = LocalTime.of(13, 0)
        val isMondayLunch = !mondayLunchTime.isBefore(mondayLunch.first) && mondayLunchTime.isBefore(mondayLunch.second)
        assertTrue(isMondayLunch)

        // Wednesday Interval: 10:35 - 10:50
        val wedInterval = SchoolSchedule.getIntervalTimes(DayOfWeek.WEDNESDAY)
        assertEquals(LocalTime.of(10, 35), wedInterval.first)
        assertEquals(LocalTime.of(10, 50), wedInterval.second)
        val wedBreakTime = LocalTime.of(10, 40)
        val isWedBreak = !wedBreakTime.isBefore(wedInterval.first) && wedBreakTime.isBefore(wedInterval.second)
        assertTrue(isWedBreak)

        // Wednesday Lunch: 12:30 - 13:00
        val wedLunch = SchoolSchedule.getLunchTimes(DayOfWeek.WEDNESDAY)
        assertEquals(LocalTime.of(12, 30), wedLunch.first)
        assertEquals(LocalTime.of(13, 0), wedLunch.second)
    }

    @Test
    fun testTeacherFallbackDisplay() {
        val periodWithoutTeacher = TimetablePeriod(
            id = "MONDAY_P3",
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 3,
            subject = "Mathematics",
            teacher = "",
            room = "Room 10",
            startTime = LocalTime.of(11, 0),
            endTime = LocalTime.of(11, 50)
        )

        val fallbackTeacher = "Mrs Young"
        val resolvedTeacher = periodWithoutTeacher.teacher.ifBlank { fallbackTeacher }
        assertEquals("Mrs Young", resolvedTeacher)
    }
}
