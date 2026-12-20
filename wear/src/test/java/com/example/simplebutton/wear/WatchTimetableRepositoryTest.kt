package com.example.simplebutton.wear

import com.example.simplebutton.model.PeriodState
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.model.UserProfile
import com.example.simplebutton.sync.TimetableSyncContract
import com.example.simplebutton.wear.data.WatchTimetableRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class WatchTimetableRepositoryTest {

    private lateinit var repository: WatchTimetableRepository

    @Before
    fun setUp() {
        repository = WatchTimetableRepository(null)
    }

    @Test
    fun testInitialState() {
        assertEquals(31, repository.periods.size)
        assertFalse(repository.hasTimetable)
    }

    @Test
    fun testLoadS1Preset() {
        repository.loadPreset("S1")
        assertTrue(repository.hasTimetable)
        assertEquals(31, repository.periods.size)

        val monPeriods = repository.getPeriodsForDay(DayOfWeek.MONDAY)
        assertEquals(7, monPeriods.size)
        assertEquals("Physical Education", monPeriods[0].subject)
        assertEquals("Mr Manuel", monPeriods[0].teacher)
        assertEquals("", monPeriods[0].room)

        val wedPeriods = repository.getPeriodsForDay(DayOfWeek.WEDNESDAY)
        assertEquals(6, wedPeriods.size)
        assertEquals(LocalTime.of(8, 55), wedPeriods[0].startTime)
        assertEquals(LocalTime.of(9, 45), wedPeriods[0].endTime)
    }

    @Test
    fun testLoadJaydenPreset() {
        repository.loadPreset("Jayden")
        assertTrue(repository.hasTimetable)

        val monPeriods = repository.getPeriodsForDay(DayOfWeek.MONDAY)
        assertEquals(7, monPeriods.size)
        assertEquals("Graphic Comm", monPeriods[0].subject)
        assertEquals("Mr Imlay", monPeriods[0].teacher)
        assertEquals("", monPeriods[0].room)
    }

    @Test
    fun testCurrentAndNextPeriodDuringClass() {
        repository.loadPreset("S1")

        // Monday 09:20 is during Period 1 (09:00 - 09:55)
        val (curr, next) = repository.getCurrentAndNextPeriod(
            currentTime = LocalTime.of(9, 20),
            currentDay = DayOfWeek.MONDAY
        )
        assertNotNull(curr)
        assertEquals("Physical Education", curr?.subject)
        assertEquals(1, curr?.periodIndex)

        assertNotNull(next)
        assertEquals("Art", next?.subject)
        assertEquals(2, next?.periodIndex)

        // Verify countdown status
        val countdown = repository.getCountdownStatus(curr!!, LocalTime.of(9, 20))
        assertEquals(PeriodState.IN_PROGRESS, countdown.state)
        assertEquals(35L, countdown.minutesDiff)
        assertEquals("35m left", countdown.badgeText)
    }

    @Test
    fun testUpcomingPeriodBeforeSchool() {
        repository.loadPreset("S1")

        // Monday 08:45 is 13 minutes before Period 1 bell rings at 08:58 (regular start 09:00)
        val (curr, next) = repository.getCurrentAndNextPeriod(
            currentTime = LocalTime.of(8, 45),
            currentDay = DayOfWeek.MONDAY
        )
        assertNull(curr)
        assertNotNull(next)
        assertEquals(1, next?.periodIndex)

        // UI displays regular time:
        assertEquals(LocalTime.of(9, 0), next?.startTime)
        assertEquals("09:00", next?.formattedStartTime)
        // Dynamic countdown targets bell time:
        assertEquals(LocalTime.of(8, 58), next?.bellStartTime)

        val countdown = repository.getCountdownStatus(next!!, LocalTime.of(8, 45))
        assertEquals(PeriodState.UPCOMING, countdown.state)
        assertEquals(13L, countdown.minutesDiff)
        assertEquals("In 13m", countdown.badgeText)
    }

    @Test
    fun testNormalDayPeriod6BellTimeCountdown() {
        repository.loadPreset("S1")

        val monPeriods = repository.getPeriodsForDay(DayOfWeek.MONDAY)
        val p6 = monPeriods.first { it.periodIndex == 6 }

        // Regular scheduled times displayed on UI
        assertEquals(LocalTime.of(14, 5), p6.startTime)
        assertEquals("14:05", p6.formattedStartTime)
        assertEquals(LocalTime.of(14, 55), p6.endTime)

        // Dynamic bell time for countdown is 14:04 (at 04 not 05)
        assertEquals(LocalTime.of(14, 4), p6.bellStartTime)

        // 1. At 13:50 (14 minutes before 14:04)
        val countdown14m = repository.getCountdownStatus(p6, LocalTime.of(13, 50))
        assertEquals(PeriodState.UPCOMING, countdown14m.state)
        assertEquals(14L, countdown14m.minutesDiff)
        assertEquals("In 14m", countdown14m.badgeText)

        // 2. At 14:03 (1 minute before 14:04)
        val countdown1m = repository.getCountdownStatus(p6, LocalTime.of(14, 3))
        assertEquals(PeriodState.UPCOMING, countdown1m.state)
        assertEquals(1L, countdown1m.minutesDiff)
        assertEquals("In 1m", countdown1m.badgeText)

        // 3. At 14:04 (bell rings - class starts now)
        val countdownNow = repository.getCountdownStatus(p6, LocalTime.of(14, 4))
        assertEquals(PeriodState.IN_PROGRESS, countdownNow.state)

        // 4. Precise countdown at 14:03:30 (30 seconds before bell)
        val preciseCountdown = repository.getPreciseCountdownStatus(p6, LocalTime.of(14, 3, 30))
        assertEquals(PeriodState.STARTING_NOW, preciseCountdown.state)
        assertEquals(30L, preciseCountdown.totalSecondsDiff)
        assertEquals("Now", preciseCountdown.badgeText)
        assertEquals("Starts in 00:30", preciseCountdown.badgeTextWithSeconds)
    }

    @Test
    fun testWeekendPeriodsDoNotShiftBellTimesInWatch() {
        val satP1 = TimetablePeriod(
            dayOfWeek = DayOfWeek.SATURDAY,
            periodIndex = 1,
            subject = "Saturday Sports",
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(10, 0)
        )
        assertEquals(LocalTime.of(9, 0), satP1.bellStartTime)
        assertEquals(LocalTime.of(10, 0), satP1.bellEndTime)

        val sunP6 = TimetablePeriod(
            dayOfWeek = DayOfWeek.SUNDAY,
            periodIndex = 6,
            subject = "Sunday Study",
            startTime = LocalTime.of(14, 5),
            endTime = LocalTime.of(15, 0)
        )
        assertEquals(LocalTime.of(14, 5), sunP6.bellStartTime)
        assertEquals(LocalTime.of(15, 0), sunP6.bellEndTime)
    }

    @Test
    fun testPeriod5BellEndTimeCountdown() {
        repository.loadPreset("S1")

        val monPeriods = repository.getPeriodsForDay(DayOfWeek.MONDAY)
        val p5 = monPeriods.first { it.periodIndex == 5 }

        // Regular schedule on UI
        assertEquals(LocalTime.of(13, 15), p5.startTime)
        assertEquals(LocalTime.of(14, 5), p5.endTime)
        assertEquals("13:15 — 14:05", p5.formattedTime)

        // Bell end time is 14:04 (when P6 bell rings)
        assertEquals(LocalTime.of(14, 4), p5.bellEndTime)

        // At 14:00: 4 minutes left in Period 5
        val countdown = repository.getCountdownStatus(p5, LocalTime.of(14, 0))
        assertEquals(PeriodState.IN_PROGRESS, countdown.state)
        assertEquals(4L, countdown.minutesDiff)
        assertEquals("4m left", countdown.badgeText)

        // At 14:04: Period 5 is completed (passed)
        val countdownPassed = repository.getCountdownStatus(p5, LocalTime.of(14, 4))
        assertEquals(PeriodState.PASSED, countdownPassed.state)
    }

    @Test
    fun testWednesdayBellTimesUnaffected() {
        repository.loadPreset("S1")

        val wedPeriods = repository.getPeriodsForDay(DayOfWeek.WEDNESDAY)
        val p1 = wedPeriods.first { it.periodIndex == 1 }
        val p6 = wedPeriods.first { it.periodIndex == 6 }

        // Wednesday Period 1 starts at 08:55
        assertEquals(LocalTime.of(8, 55), p1.startTime)
        assertEquals(LocalTime.of(8, 55), p1.bellStartTime)

        // Countdown at 08:45 to Wednesday P1 (08:55) is 10 minutes
        val countdownP1 = repository.getCountdownStatus(p1, LocalTime.of(8, 45))
        assertEquals(PeriodState.UPCOMING, countdownP1.state)
        assertEquals(10L, countdownP1.minutesDiff)
        assertEquals("In 10m", countdownP1.badgeText)

        // Wednesday Period 6 starts at 13:50
        assertEquals(LocalTime.of(13, 50), p6.startTime)
        assertEquals(LocalTime.of(13, 50), p6.bellStartTime)
    }

    @Test
    fun testSaveFromJsonContract() {
        val samplePeriods = listOf(
            TimetablePeriod(
                id = "MONDAY_P1",
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "Computing Science",
                teacher = "Miss MacDonald",
                room = "IT Suite 1",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            )
        )
        val timetableJson = TimetableSyncContract.periodsToJson(samplePeriods)
        val profileJson = TimetableSyncContract.profileToJson(
            UserProfile(name = "Test Student", year = "S4", house = "Grange", className = "4G1")
        )

        repository.saveFromJson(timetableJson, profileJson, 123456789L)

        assertEquals("Test Student", repository.userProfile.value.name)
        assertEquals("S4", repository.userProfile.value.year)
        assertEquals("Grange", repository.userProfile.value.house)
        assertEquals("4G1", repository.userProfile.value.className)
        assertEquals(123456789L, repository.lastSyncTime.value)

        val loadedMon = repository.getPeriodsForDay(DayOfWeek.MONDAY)
        val p1 = loadedMon.firstOrNull { it.periodIndex == 1 }
        assertNotNull(p1)
        assertEquals("Computing Science", p1?.subject)
        assertEquals("", p1?.room)
    }

    @Test
    fun testOffSchoolModeStateAndUpdates() {
        assertFalse(repository.isOffSchoolMode.value)
        repository.setOffSchoolMode(true)
        assertTrue(repository.isOffSchoolMode.value)
        repository.setOffSchoolMode(false)
        assertFalse(repository.isOffSchoolMode.value)
    }

    @Test
    fun testVicinityCheckEnabledStateAndUpdates() {
        assertFalse(repository.isVicinityCheckEnabled.value)
        repository.setVicinityCheckEnabled(true)
        assertTrue(repository.isVicinityCheckEnabled.value)
        repository.setVicinityCheckEnabled(false)
        assertFalse(repository.isVicinityCheckEnabled.value)
    }
}
