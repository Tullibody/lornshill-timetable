package com.example.simplebutton

import com.example.simplebutton.model.DailyBriefManager
import com.example.simplebutton.model.FacultyDatabase
import com.example.simplebutton.model.GoogleSheetsFacultyReader
import com.example.simplebutton.model.PeriodState
import com.example.simplebutton.model.SchoolSchedule
import com.example.simplebutton.model.SubjectDepartmentHelper
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.model.TimetableRepository
import com.example.simplebutton.model.UserProfile
import com.example.simplebutton.notifications.AppLifecycleTracker
import com.example.simplebutton.notifications.SchoolVicinityChecker
import com.example.simplebutton.notifications.TimetableNotificationScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class TimetableAppTest {

    // ==========================================
    // 1. SchoolSchedule Tests (31 Periods)
    // ==========================================

    @Test
    fun testTotalPeriodsInWeeklySchedule() {
        val slots = SchoolSchedule.createAllWeeklySlots()
        // Monday (7) + Tue (6) + Wed (6) + Thu (6) + Fri (6) = 31 periods
        assertEquals(31, slots.size)
    }

    @Test
    fun testDayPeriodCounts() {
        assertEquals(7, SchoolSchedule.getPeriodCountForDay(DayOfWeek.MONDAY))
        assertEquals(6, SchoolSchedule.getPeriodCountForDay(DayOfWeek.TUESDAY))
        assertEquals(6, SchoolSchedule.getPeriodCountForDay(DayOfWeek.WEDNESDAY))
        assertEquals(6, SchoolSchedule.getPeriodCountForDay(DayOfWeek.THURSDAY))
        assertEquals(6, SchoolSchedule.getPeriodCountForDay(DayOfWeek.FRIDAY))
        assertEquals(0, SchoolSchedule.getPeriodCountForDay(DayOfWeek.SATURDAY))
        assertEquals(0, SchoolSchedule.getPeriodCountForDay(DayOfWeek.SUNDAY))
    }

    @Test
    fun testWednesdayScheduleTimings() {
        // Wednesday starts at 08:55
        val p1 = SchoolSchedule.getStandardSlotTimes(DayOfWeek.WEDNESDAY, 1)
        assertNotNull(p1)
        assertEquals(LocalTime.of(8, 55), p1!!.first)
        assertEquals(LocalTime.of(9, 45), p1.second)

        // Wednesday Interval: 10:35 - 10:50
        val interval = SchoolSchedule.getIntervalTimes(DayOfWeek.WEDNESDAY)
        assertEquals(LocalTime.of(10, 35), interval.first)
        assertEquals(LocalTime.of(10, 50), interval.second)

        // Wednesday Lunch: 12:30 - 13:00 (30 minutes)
        val lunch = SchoolSchedule.getLunchTimes(DayOfWeek.WEDNESDAY)
        assertEquals(LocalTime.of(12, 30), lunch.first)
        assertEquals(LocalTime.of(13, 0), lunch.second)

        // Wednesday Period 6 ends at 14:40
        val p6 = SchoolSchedule.getStandardSlotTimes(DayOfWeek.WEDNESDAY, 6)
        assertNotNull(p6)
        assertEquals(LocalTime.of(13, 50), p6!!.first)
        assertEquals(LocalTime.of(14, 40), p6.second)
    }

    @Test
    fun testStandardDayScheduleTimings() {
        // Tuesday starts at 09:00
        val p1 = SchoolSchedule.getStandardSlotTimes(DayOfWeek.TUESDAY, 1)
        assertNotNull(p1)
        assertEquals(LocalTime.of(9, 0), p1!!.first)
        assertEquals(LocalTime.of(9, 55), p1.second)

        // Tuesday Interval: 10:45 - 11:00
        val interval = SchoolSchedule.getIntervalTimes(DayOfWeek.TUESDAY)
        assertEquals(LocalTime.of(10, 45), interval.first)
        assertEquals(LocalTime.of(11, 0), interval.second)

        // Tuesday Lunch: 12:40 - 13:15
        val lunch = SchoolSchedule.getLunchTimes(DayOfWeek.TUESDAY)
        assertEquals(LocalTime.of(12, 40), lunch.first)
        assertEquals(LocalTime.of(13, 15), lunch.second)

        // Tuesday ends at 14:55
        val p6 = SchoolSchedule.getStandardSlotTimes(DayOfWeek.TUESDAY, 6)
        assertNotNull(p6)
        assertEquals(LocalTime.of(14, 5), p6!!.first)
        assertEquals(LocalTime.of(14, 55), p6.second)
    }

    @Test
    fun testBellScheduleTimingsOnNormalDays() {
        val normalDays = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

        for (day in normalDays) {
            // Period 1 bell time is 08:58 instead of 09:00 on the dot
            val p1Bell = SchoolSchedule.getBellSlotTimes(day, 1)
            assertNotNull(p1Bell)
            assertEquals(LocalTime.of(8, 58), p1Bell!!.first)
            assertEquals(LocalTime.of(9, 55), p1Bell.second)

            // Regular time remains 09:00 for UI display
            val p1Std = SchoolSchedule.getStandardSlotTimes(day, 1)
            assertEquals(LocalTime.of(9, 0), p1Std!!.first)

            // Period 5 bell end time is 14:04 (when Period 6 bell rings)
            val p5Bell = SchoolSchedule.getBellSlotTimes(day, 5)
            assertNotNull(p5Bell)
            assertEquals(LocalTime.of(13, 15), p5Bell!!.first)
            assertEquals(LocalTime.of(14, 4), p5Bell.second)

            // Period 6 starts at 14:04 ("at 04 not 05")
            val p6Bell = SchoolSchedule.getBellSlotTimes(day, 6)
            assertNotNull(p6Bell)
            assertEquals(LocalTime.of(14, 4), p6Bell!!.first)

            // Regular time remains 14:05 for UI display
            val p6Std = SchoolSchedule.getStandardSlotTimes(day, 6)
            assertEquals(LocalTime.of(14, 5), p6Std!!.first)
        }
    }

    @Test
    fun testBellScheduleTimingsOnWednesday() {
        // Wednesday Period 1 starts at 08:55 (bell time matches standard time)
        val p1Bell = SchoolSchedule.getBellSlotTimes(DayOfWeek.WEDNESDAY, 1)
        assertNotNull(p1Bell)
        assertEquals(LocalTime.of(8, 55), p1Bell!!.first)
        assertEquals(LocalTime.of(9, 45), p1Bell.second)

        // Wednesday Period 6 starts at 13:50 (unchanged)
        val p6Bell = SchoolSchedule.getBellSlotTimes(DayOfWeek.WEDNESDAY, 6)
        assertNotNull(p6Bell)
        assertEquals(LocalTime.of(13, 50), p6Bell!!.first)
        assertEquals(LocalTime.of(14, 40), p6Bell.second)
    }

    @Test
    fun testPeriodBellTimePropertiesAndCountdownInRepository() {
        val repo = TimetableRepository(null)

        val p1 = TimetablePeriod(
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 1,
            subject = "English",
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(9, 55)
        )
        // Regular time on UI
        assertEquals(LocalTime.of(9, 0), p1.startTime)
        assertEquals("09:00", p1.formattedStartTime)
        assertEquals("09:00 — 09:55", p1.formattedTime)
        // Bell time for countdown
        assertEquals(LocalTime.of(8, 58), p1.bellStartTime)

        // At 08:45: countdown to 08:58 is 13 minutes ("Starts in 13 minutes")
        val countdown13 = repo.getCountdownStatus(p1, LocalTime.of(8, 45))
        assertEquals(PeriodState.UPCOMING, countdown13.state)
        assertEquals(13L, countdown13.minutesDiff)
        assertEquals("Starts in 13 minutes", countdown13.badgeText)

        // At 08:57: countdown to 08:58 is 1 minute ("Starts in 1 minute")
        val countdown1 = repo.getCountdownStatus(p1, LocalTime.of(8, 57))
        assertEquals(PeriodState.UPCOMING, countdown1.state)
        assertEquals(1L, countdown1.minutesDiff)
        assertEquals("Starts in 1 minute", countdown1.badgeText)

        // At 08:58: bell rings -> in progress
        val countdownNow = repo.getCountdownStatus(p1, LocalTime.of(8, 58))
        assertEquals(PeriodState.IN_PROGRESS, countdownNow.state)

        // Period 6 on normal day
        val p6 = TimetablePeriod(
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 6,
            subject = "Science",
            startTime = LocalTime.of(14, 5),
            endTime = LocalTime.of(14, 55)
        )
        // Regular time on UI
        assertEquals(LocalTime.of(14, 5), p6.startTime)
        assertEquals("14:05", p6.formattedStartTime)
        // Bell time is 14:04 ("at 04 not 05")
        assertEquals(LocalTime.of(14, 4), p6.bellStartTime)

        // At 14:03: 1 minute until Period 6 bell
        val countdownP6 = repo.getCountdownStatus(p6, LocalTime.of(14, 3))
        assertEquals(PeriodState.UPCOMING, countdownP6.state)
        assertEquals(1L, countdownP6.minutesDiff)
        assertEquals("Starts in 1 minute", countdownP6.badgeText)

        // At 14:04: Period 6 begins
        val countdownP6Start = repo.getCountdownStatus(p6, LocalTime.of(14, 4))
        assertEquals(PeriodState.IN_PROGRESS, countdownP6Start.state)
    }

    @Test
    fun testWeekendPeriodsDoNotShiftBellTimes() {
        val satP1 = TimetablePeriod(
            dayOfWeek = DayOfWeek.SATURDAY,
            periodIndex = 1,
            subject = "Weekend Club",
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(10, 0)
        )
        // Saturday has no school bell schedule; bell times match regular start/end times
        assertEquals(LocalTime.of(9, 0), satP1.bellStartTime)
        assertEquals(LocalTime.of(10, 0), satP1.bellEndTime)

        val sunP6 = TimetablePeriod(
            dayOfWeek = DayOfWeek.SUNDAY,
            periodIndex = 6,
            subject = "Weekend Study",
            startTime = LocalTime.of(14, 5),
            endTime = LocalTime.of(15, 0)
        )
        assertEquals(LocalTime.of(14, 5), sunP6.bellStartTime)
        assertEquals(LocalTime.of(15, 0), sunP6.bellEndTime)
    }

    @Test
    fun testPeriodNotificationLeadTimeMatchesBellTime() {
        val monP1 = TimetablePeriod(
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 1,
            subject = "Biology",
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(9, 55)
        )
        // 5-minute pre-alert should calculate from bellStartTime (08:58), triggering at 08:53
        val testNow = java.time.LocalDateTime.of(2026, 11, 2, 7, 0) // Monday morning
        val (targetLesson, preAlert) = com.example.simplebutton.notifications.TimetableNotificationScheduler.calculateNextOccurrence(
            targetDay = monP1.dayOfWeek,
            targetTime = monP1.bellStartTime,
            now = testNow,
            leadMinutes = 5
        )
        assertEquals(LocalTime.of(8, 58), targetLesson.toLocalTime())
        assertEquals(LocalTime.of(8, 53), preAlert.toLocalTime())

        val monP6 = TimetablePeriod(
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 6,
            subject = "French",
            startTime = LocalTime.of(14, 5),
            endTime = LocalTime.of(14, 55)
        )
        // 5-minute pre-alert should calculate from bellStartTime (14:04), triggering at 13:59
        val (targetLessonP6, preAlertP6) = com.example.simplebutton.notifications.TimetableNotificationScheduler.calculateNextOccurrence(
            targetDay = monP6.dayOfWeek,
            targetTime = monP6.bellStartTime,
            now = testNow,
            leadMinutes = 5
        )
        assertEquals(LocalTime.of(14, 4), targetLessonP6.toLocalTime())
        assertEquals(LocalTime.of(13, 59), preAlertP6.toLocalTime())
    }

    // ==========================================
    // 2. DailyBriefManager Tests
    // ==========================================

    @Test
    fun testEmptyTimetableProducesNoLessonsBrief() {
        // Unassigned slots or Study Period
        val emptySlots = listOf(
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 2,
                subject = "Study Period",
                startTime = LocalTime.of(9, 55),
                endTime = LocalTime.of(10, 45)
            )
        )
        val brief = DailyBriefManager.generateBrief(emptySlots)
        assertFalse(brief.hasLessons)
        assertEquals(0, brief.totalLessonsCount)
        assertTrue(brief.headline.contains("No classes scheduled today"))
        assertTrue(brief.peDetail.contains("No P.E. today"))
    }

    @Test
    fun testPEDetectionExcludesPSE() {
        val pseLesson = listOf(
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "Personal & Social Education",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            )
        )
        val brief = DailyBriefManager.generateBrief(pseLesson)
        assertTrue(brief.hasLessons)
        assertFalse("PSE should not trigger P.E. kit reminder", brief.needsPeKit)
        assertTrue(brief.peDetail.contains("No P.E. today"))
    }

    @Test
    fun testPEDetectionMatchesActualPE() {
        val peLessons = listOf("Physical Education", "P.E", "PE", "Games", "Swimming")
        for (peSubject in peLessons) {
            val lessons = listOf(
                TimetablePeriod(
                    dayOfWeek = DayOfWeek.MONDAY,
                    periodIndex = 1,
                    subject = peSubject,
                    startTime = LocalTime.of(9, 0),
                    endTime = LocalTime.of(9, 55)
                )
            )
            val brief = DailyBriefManager.generateBrief(lessons)
            assertTrue("Expected needsPeKit to be true for subject '$peSubject'", brief.needsPeKit)
            assertTrue(brief.peDetail.contains("Bring your P.E. kit"))
        }
    }

    @Test
    fun testPeCoreRecognizedAsCoreSubject() {
        val peCoreVariants = listOf("PE Core", "Core P.E", "Core PE", "P.E Core", "Core Physical Education", "Physical Education (Core)")
        for (variant in peCoreVariants) {
            val lessons = listOf(
                TimetablePeriod(
                    dayOfWeek = DayOfWeek.MONDAY,
                    periodIndex = 1,
                    subject = variant,
                    teacher = "Mr Hillis",
                    startTime = LocalTime.of(9, 0),
                    endTime = LocalTime.of(9, 55)
                )
            )
            val brief = DailyBriefManager.generateBrief(lessons)
            assertTrue("Expected hasPeCore to be true for '$variant'", brief.hasPeCore)
            assertTrue("Expected hasCore to be true for '$variant'", brief.hasCore)
            assertTrue("Expected needsPeKit to also be true for '$variant'", brief.needsPeKit)
            assertNotNull(brief.peCoreDetail)
            assertTrue(brief.peCoreDetail!!.contains("PE Core (P1 with Mr Hillis)"))
            assertTrue(brief.bulletPoints.any { it.contains("PE Core (P1 with Mr Hillis)") })
        }
    }

    @Test
    fun testRegularPeIsNotCoreSubject() {
        val nonCorePe = listOf("Physical Education", "Swimming", "Games", "Dance")
        for (variant in nonCorePe) {
            val lessons = listOf(
                TimetablePeriod(
                    dayOfWeek = DayOfWeek.MONDAY,
                    periodIndex = 1,
                    subject = variant,
                    startTime = LocalTime.of(9, 0),
                    endTime = LocalTime.of(9, 55)
                )
            )
            val brief = DailyBriefManager.generateBrief(lessons)
            assertFalse("Expected hasPeCore to be false for non-core '$variant'", brief.hasPeCore)
            assertFalse("Expected hasCore to be false for non-core '$variant'", brief.hasCore)
            assertTrue("Expected needsPeKit to be true for '$variant'", brief.needsPeKit)
        }
    }

    @Test
    fun testMultipleCoreSubjectsBullets() {
        val fullCoreLessons = listOf(
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "Mathematics",
                teacher = "Mrs Young",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 2,
                subject = "English",
                teacher = "Mr Ryder",
                startTime = LocalTime.of(9, 55),
                endTime = LocalTime.of(10, 45)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 3,
                subject = "PE Core",
                teacher = "Mr Green",
                startTime = LocalTime.of(11, 0),
                endTime = LocalTime.of(11, 50)
            )
        )
        val brief = DailyBriefManager.generateBrief(fullCoreLessons)
        assertTrue(brief.hasMaths)
        assertTrue(brief.hasEnglish)
        assertTrue(brief.hasPeCore)
        assertTrue(brief.hasCore)
        assertTrue(brief.bulletPoints.any { it.contains("Mathematics") && it.contains("English") && it.contains("PE Core") })

        val peCoreAndMaths = listOf(
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "Mathematics",
                teacher = "Mrs Young",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 4,
                subject = "PE Core",
                teacher = "Mr Green",
                startTime = LocalTime.of(12, 0),
                endTime = LocalTime.of(12, 50)
            )
        )
        val briefTwo = DailyBriefManager.generateBrief(peCoreAndMaths)
        assertTrue(briefTwo.hasMaths)
        assertFalse(briefTwo.hasEnglish)
        assertTrue(briefTwo.hasPeCore)
        assertTrue(briefTwo.bulletPoints.any { it.contains("both Mathematics") && it.contains("and PE Core") })
    }

    @Test
    fun testConsecutiveDoublePeriodDetection() {
        val lessons = listOf(
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "English",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 2,
                subject = "English",
                startTime = LocalTime.of(9, 55),
                endTime = LocalTime.of(10, 45)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 3,
                subject = "Mathematics",
                startTime = LocalTime.of(11, 0),
                endTime = LocalTime.of(11, 50)
            )
        )
        val brief = DailyBriefManager.generateBrief(lessons)
        assertEquals(1, brief.doubles.size)
        assertEquals("Double English (P1 & P2)", brief.doubles.first())
        assertEquals(3, brief.totalLessonsCount)
        assertTrue(brief.headline.contains("Double English (P1 & P2)"))
    }

    @Test
    fun testNonConsecutiveSameSubjectIsNotDoublePeriod() {
        val lessons = listOf(
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "English",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 2,
                subject = "Science",
                startTime = LocalTime.of(9, 55),
                endTime = LocalTime.of(10, 45)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 3,
                subject = "English",
                startTime = LocalTime.of(11, 0),
                endTime = LocalTime.of(11, 50)
            )
        )
        val brief = DailyBriefManager.generateBrief(lessons)
        assertTrue("Non-consecutive periods should not be marked as a double", brief.doubles.isEmpty())
    }

    @Test
    fun testLessonCountPluralization() {
        val singleLesson = listOf(
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "Art",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            )
        )
        val brief = DailyBriefManager.generateBrief(singleLesson)
        assertEquals(1, brief.totalLessonsCount)
        assertTrue(brief.bulletPoints.any { it.contains("1 lesson total") })

        val multiLessons = listOf(
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "Art",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            ),
            TimetablePeriod(
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 2,
                subject = "Music",
                startTime = LocalTime.of(9, 55),
                endTime = LocalTime.of(10, 45)
            )
        )
        val briefMulti = DailyBriefManager.generateBrief(multiLessons)
        assertEquals(2, briefMulti.totalLessonsCount)
        assertTrue(briefMulti.bulletPoints.any { it.contains("2 lessons total") })
    }

    // ==========================================
    // 3. GoogleSheetsFacultyReader Tests
    // ==========================================

    @Test
    fun testNormalizeToCsvUrlStandard() {
        val input = "https://docs.google.com/spreadsheets/d/1dBgqJ2Ug9eg1KDIaFmQjhiJ1-Cjnx-_p_n4XJozrk0I/edit?usp=sharing"
        val normalized = GoogleSheetsFacultyReader.normalizeToCsvUrl(input)
        assertEquals("https://docs.google.com/spreadsheets/d/1dBgqJ2Ug9eg1KDIaFmQjhiJ1-Cjnx-_p_n4XJozrk0I/export?format=csv", normalized)
    }

    @Test
    fun testNormalizeToCsvUrlWithGid() {
        val input = "https://docs.google.com/spreadsheets/d/1dBgqJ2Ug9eg1KDIaFmQjhiJ1-Cjnx-_p_n4XJozrk0I/edit#gid=123456789"
        val normalized = GoogleSheetsFacultyReader.normalizeToCsvUrl(input)
        assertEquals("https://docs.google.com/spreadsheets/d/1dBgqJ2Ug9eg1KDIaFmQjhiJ1-Cjnx-_p_n4XJozrk0I/export?format=csv&gid=123456789", normalized)
    }

    @Test
    fun testNormalizeToCsvUrlPubHtml() {
        val input = "https://docs.google.com/spreadsheets/d/e/2PACX-1vT_SamplePubId1234567890/pubhtml"
        val normalized = GoogleSheetsFacultyReader.normalizeToCsvUrl(input)
        assertEquals("https://docs.google.com/spreadsheets/d/e/2PACX-1vT_SamplePubId1234567890/pub?output=csv", normalized)
    }

    @Test
    fun testNormalizeToCsvUrlRawId() {
        val input = "1dBgqJ2Ug9eg1KDIaFmQjhiJ1-Cjnx-_p_n4XJozrk0I"
        val normalized = GoogleSheetsFacultyReader.normalizeToCsvUrl(input)
        assertEquals("https://docs.google.com/spreadsheets/d/1dBgqJ2Ug9eg1KDIaFmQjhiJ1-Cjnx-_p_n4XJozrk0I/export?format=csv", normalized)
    }

    @Test
    fun testParseCsvSampleContent() {
        val csv = """,Teacher Name,Department
,C Watson,Creative Arts
,C Milne,Creative Arts
,S Steel,Design & Technology
,G Nisbet,Maths
,L Labus,Science"""

        val faculties = GoogleSheetsFacultyReader.parseCsv(csv)
        assertEquals(4, faculties.size)

        val creativeArts = faculties.find { it.name.contains("Creative Arts", ignoreCase = true) }
        assertNotNull(creativeArts)
        assertEquals(2, creativeArts!!.teachers.size)
        assertTrue(creativeArts.teachers.contains("C Watson"))
        assertTrue(creativeArts.teachers.contains("C Milne"))
    }

    // ==========================================
    // 4. FacultyDatabase Tests
    // ==========================================

    @Test
    fun testStageCategorisation() {
        assertEquals("S1", FacultyDatabase.getStageCategory("S1"))
        assertEquals("S1", FacultyDatabase.getStageCategory("s1"))
        assertEquals("S2", FacultyDatabase.getStageCategory("S2"))
        assertEquals("S3+", FacultyDatabase.getStageCategory("S3"))
        assertEquals("S3+", FacultyDatabase.getStageCategory("S4"))
        assertEquals("S3+", FacultyDatabase.getStageCategory("S5"))
        assertEquals("S3+", FacultyDatabase.getStageCategory("S6"))
    }

    @Test
    fun testFacultySubjectLookup() {
        val mathsFaculty = FacultyDatabase.getFacultyForSubject("Mathematics")
        assertNotNull(mathsFaculty)
        assertTrue(mathsFaculty!!.name.contains("Math", ignoreCase = true))

        val peFaculty = FacultyDatabase.getFacultyForSubject("Physical Education")
        assertNotNull(peFaculty)
        assertTrue(peFaculty!!.name.contains("P.E", ignoreCase = true) || peFaculty.name.contains("PE", ignoreCase = true))

        val room = FacultyDatabase.suggestRoomForSubject("Mathematics")
        assertTrue(room.isNotBlank())
    }

    @Test
    fun testCafePeriodAndMiscCategory() {
        // Verify FacultyDatabase lookup across stages
        val miscFaculty = FacultyDatabase.getFacultyForSubject("Cafe")
        assertNotNull(miscFaculty)
        assertEquals("Misc", miscFaculty!!.name)
        assertEquals("☕", miscFaculty.emoji)
        assertTrue(miscFaculty.subjects.contains("Cafe"))
        assertTrue("Misc category should have no teachers", miscFaculty.teachers.isEmpty())

        // Verify teachers for Cafe is empty
        val teachers = FacultyDatabase.getTeachersForSubject("Cafe")
        assertTrue("Cafe period should not have any teachers", teachers.isEmpty())

        // Verify coffee emoji mapping in SubjectDepartmentHelper and FacultyDatabase
        assertEquals("☕", SubjectDepartmentHelper.getDepartmentEmoji("Cafe"))
        assertEquals("☕", FacultyDatabase.getDepartmentEmojiForSubject("Cafe"))

        // Verify suggested room for Cafe
        val cafeRoom = FacultyDatabase.suggestRoomForSubject("Cafe")
        assertEquals("Cafe", cafeRoom)
    }

    // ==========================================
    // 5. Notification Lifecycle & Scheduling Tests
    // ==========================================

    @Test
    fun testCalculateNextOccurrenceBeforePeriodStartsToday() {
        // Today is Monday at 08:30. Lesson is Monday at 09:00.
        val nowMonday = LocalDateTime.of(2026, 9, 14, 8, 30) // 2026-09-14 is Monday
        val (eventTime, alertTime) = TimetableNotificationScheduler.calculateNextOccurrence(
            targetDay = DayOfWeek.MONDAY,
            targetTime = LocalTime.of(9, 0),
            now = nowMonday,
            leadMinutes = 5
        )

        // Event should be today (Monday) at 09:00, alert at 08:55
        assertEquals(DayOfWeek.MONDAY, eventTime.dayOfWeek)
        assertEquals(LocalTime.of(9, 0), eventTime.toLocalTime())
        assertEquals(LocalTime.of(8, 55), alertTime.toLocalTime())
        assertTrue("Alert must be strictly after now", alertTime.isAfter(nowMonday))
    }

    @Test
    fun testCalculateNextOccurrenceAfterAlertTimeElapsedToday() {
        // Today is Monday at 08:56. Lesson is Monday at 09:00 (5m alert was at 08:55).
        // Since 08:55 has already elapsed, it MUST schedule for NEXT Monday.
        val nowMonday = LocalDateTime.of(2026, 9, 14, 8, 56)
        val (eventTime, alertTime) = TimetableNotificationScheduler.calculateNextOccurrence(
            targetDay = DayOfWeek.MONDAY,
            targetTime = LocalTime.of(9, 0),
            now = nowMonday,
            leadMinutes = 5
        )

        assertEquals(DayOfWeek.MONDAY, eventTime.dayOfWeek)
        assertEquals(21, eventTime.dayOfMonth) // Next Monday is Sept 21
        assertEquals(LocalTime.of(9, 0), eventTime.toLocalTime())
        assertEquals(LocalTime.of(8, 55), alertTime.toLocalTime())
        assertTrue("Alert must be strictly after now (next week)", alertTime.isAfter(nowMonday))
    }

    @Test
    fun testCalculateNextOccurrenceExactlyAtAlertTimeAdvancesToNextWeek() {
        // Exactly at 08:55:00.000. Alert should never schedule for the past/now, so it advances to next week.
        val nowMonday = LocalDateTime.of(2026, 9, 14, 8, 55, 0)
        val (eventTime, alertTime) = TimetableNotificationScheduler.calculateNextOccurrence(
            targetDay = DayOfWeek.MONDAY,
            targetTime = LocalTime.of(9, 0),
            now = nowMonday,
            leadMinutes = 5
        )

        assertEquals(21, eventTime.dayOfMonth) // Next week
        assertTrue("Alert must be strictly after now", alertTime.isAfter(nowMonday))
    }

    @Test
    fun testDailyBriefOccurrenceStrictlyInFuture() {
        // Today is Monday at 07:31. Brief is at 07:30. Must advance to next week.
        val nowMonday = LocalDateTime.of(2026, 9, 14, 7, 31)
        val (_, briefTime) = TimetableNotificationScheduler.calculateNextOccurrence(
            targetDay = DayOfWeek.MONDAY,
            targetTime = LocalTime.of(7, 30),
            now = nowMonday,
            leadMinutes = 0
        )

        assertEquals(21, briefTime.dayOfMonth)
        assertTrue(briefTime.isAfter(nowMonday))
    }

    @Test
    fun testAppLifecycleTrackerState() {
        AppLifecycleTracker.isAppInForeground = false
        assertFalse(AppLifecycleTracker.isAppInForeground)

        AppLifecycleTracker.isAppInForeground = true
        assertTrue(AppLifecycleTracker.isAppInForeground)

        AppLifecycleTracker.isAppInForeground = false
        assertFalse(AppLifecycleTracker.isAppInForeground)
    }

    @Test
    fun testPeriodTransitionsToPassedAfterEndTime() {
        val period = TimetablePeriod(
            dayOfWeek = DayOfWeek.MONDAY,
            periodIndex = 1,
            subject = "Mathematics",
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(9, 55)
        )

        // 1. Before class: 08:45 -> UPCOMING, not passed
        val before = if (LocalTime.of(8, 45).isBefore(period.startTime)) PeriodState.UPCOMING else PeriodState.PASSED
        assertEquals(PeriodState.UPCOMING, before)

        // 2. In class: 09:20 -> IN_PROGRESS, not passed
        val inClassTime = LocalTime.of(9, 20)
        val inClass = !period.startTime.isAfter(inClassTime) && inClassTime.isBefore(period.endTime)
        assertTrue(inClass)

        // 3. Exactly at or after end time: 09:55 and 10:00 -> PASSED
        val atEnd = !LocalTime.of(9, 55).isBefore(period.endTime)
        assertTrue(atEnd)

        val afterEnd = !LocalTime.of(10, 0).isBefore(period.endTime)
        assertTrue(afterEnd)
    }

    @Test
    fun testBreakElapseEvaluation() {
        val intervalTimes = SchoolSchedule.getIntervalTimes(DayOfWeek.MONDAY) // 10:45 - 11:00
        val lunchTimes = SchoolSchedule.getLunchTimes(DayOfWeek.MONDAY) // 12:40 - 13:15

        // At 10:30 (before interval): interval not passed
        assertFalse(!LocalTime.of(10, 30).isBefore(intervalTimes.second))

        // At 11:05 (after interval): interval is passed
        assertTrue(!LocalTime.of(11, 5).isBefore(intervalTimes.second))

        // At 12:00 (before lunch): lunch not passed
        assertFalse(!LocalTime.of(12, 0).isBefore(lunchTimes.second))

        // At 13:20 (after lunch): lunch is passed
        assertTrue(!LocalTime.of(13, 20).isBefore(lunchTimes.second))
    }

    // ==========================================
    // 6. Off School Mode & Vicinity Checker Tests
    // ==========================================

    @Test
    fun testHaversineDistanceCalculationAccuracy() {
        val schoolLat = SchoolVicinityChecker.SCHOOL_LATITUDE
        val schoolLng = SchoolVicinityChecker.SCHOOL_LONGITUDE

        // 1. Distance from school to school is 0m
        val zeroDist = SchoolVicinityChecker.calculateDistanceMeters(schoolLat, schoolLng, schoolLat, schoolLng)
        assertEquals(0.0, zeroDist, 0.001)

        // 2. Point ~200m away north
        val northLat = schoolLat + 0.0018
        val dist200m = SchoolVicinityChecker.calculateDistanceMeters(schoolLat, schoolLng, northLat, schoolLng)
        assertTrue("Distance should be approximately 200m, was: $dist200m", dist200m in 180.0..220.0)

        // 3. Point in Stirling (~7.8km away)
        val stirlingLat = 56.1165
        val stirlingLng = -3.9369
        val distStirling = SchoolVicinityChecker.calculateDistanceMeters(schoolLat, schoolLng, stirlingLat, stirlingLng)
        assertTrue("Stirling should be ~7-9km away, was: $distStirling", distStirling in 7000.0..9500.0)
    }

    @Test
    fun testIsWithinSchoolVicinityBoundaries() {
        val schoolLat = SchoolVicinityChecker.SCHOOL_LATITUDE
        val schoolLng = SchoolVicinityChecker.SCHOOL_LONGITUDE

        // Exactly at school
        assertTrue(SchoolVicinityChecker.isWithinSchoolVicinity(schoolLat, schoolLng))

        // On school campus / Tullibody Rd (approx 200m away)
        assertTrue(SchoolVicinityChecker.isWithinSchoolVicinity(schoolLat + 0.0015, schoolLng))

        // On school campus / playing fields (approx 400m away, inside 500m default vicinity)
        val nearEdgeLat = schoolLat + 0.0036 // ~400m
        assertTrue(SchoolVicinityChecker.isWithinSchoolVicinity(nearEdgeLat, schoolLng))

        // 650m away (nearby residential street in Alloa/Tullibody, outside 500m default vicinity)
        val residentialLat = schoolLat + 0.0058 // ~645m
        assertFalse(SchoolVicinityChecker.isWithinSchoolVicinity(residentialLat, schoolLng))

        // 1.5km away (outside school vicinity)
        val outsideLat = schoolLat + 0.015
        assertFalse(SchoolVicinityChecker.isWithinSchoolVicinity(outsideLat, schoolLng))

        // Stirling (far outside)
        assertFalse(SchoolVicinityChecker.isWithinSchoolVicinity(56.1165, -3.9369))

        // Edinburgh (far outside)
        assertFalse(SchoolVicinityChecker.isWithinSchoolVicinity(55.9533, -3.1883))

        // Custom radius test
        assertTrue(SchoolVicinityChecker.isWithinSchoolVicinity(outsideLat, schoolLng, radiusMeters = 2000.0))
        assertFalse(SchoolVicinityChecker.isWithinSchoolVicinity(outsideLat, schoolLng, radiusMeters = 500.0))
    }

    @Test
    fun testRepositoryOffSchoolModeStateAndPersistence() {
        val repo = TimetableRepository(null)

        // Initial default: Off School Mode is false
        assertFalse(repo.offSchoolModeEnabled.value)
        assertFalse(repo.isEffectiveOffSchoolMode)

        // Enable Off School Mode
        repo.setOffSchoolModeEnabled(true)
        assertTrue(repo.offSchoolModeEnabled.value)
        assertTrue(repo.isEffectiveOffSchoolMode)

        // Disable Off School Mode
        repo.setOffSchoolModeEnabled(false)
        assertFalse(repo.offSchoolModeEnabled.value)
        assertFalse(repo.isEffectiveOffSchoolMode)
    }

    @Test
    fun testManualTurnOffClearsManualAndAutoOffSchoolMode() {
        val repo = TimetableRepository(null)

        // Case 1: Manual mode enabled
        repo.setOffSchoolModeEnabled(true)
        assertTrue(repo.isEffectiveOffSchoolMode)

        // User turns it off manually via turnOffOffSchoolMode
        repo.turnOffOffSchoolMode(null)
        assertFalse(repo.isEffectiveOffSchoolMode)
        assertFalse(repo.offSchoolModeEnabled.value)
        assertFalse(repo.autoOffSchoolActive.value)

        // Case 2: Vicinity checker active and device outside school grounds
        repo.setSchoolVicinityCheckEnabled(true)
        repo.recordVicinityCheckResult(atSchool = false, distanceMeters = 800f)
        assertTrue(repo.isEffectiveOffSchoolMode)
        assertTrue(repo.autoOffSchoolActive.value)

        // User manually turns off the mode from the UI element
        repo.turnOffOffSchoolMode(null)
        assertFalse(repo.isEffectiveOffSchoolMode)
        assertFalse(repo.autoOffSchoolActive.value)
        assertFalse(repo.offSchoolModeEnabled.value)

        // Case 3: Calling setOffSchoolModeEnabled(false) directly also clears autoOffSchoolActive
        repo.setSchoolVicinityCheckEnabled(true)
        repo.setAutoOffSchoolActive(true)
        assertTrue(repo.isEffectiveOffSchoolMode)

        repo.setOffSchoolModeEnabled(false)
        assertFalse(repo.isEffectiveOffSchoolMode)
        assertFalse(repo.autoOffSchoolActive.value)
    }

    @Test
    fun testRepositorySchoolVicinityCheckerState() {
        val repo = TimetableRepository(null)

        // Initial default: vicinity checker is false
        assertFalse(repo.schoolVicinityCheckEnabled.value)
        assertFalse(repo.autoOffSchoolActive.value)
        assertFalse(repo.isEffectiveOffSchoolMode)

        // Enable vicinity checker
        repo.setSchoolVicinityCheckEnabled(true)
        assertTrue(repo.schoolVicinityCheckEnabled.value)
        assertFalse("Auto off-school is false until a check detects outside", repo.autoOffSchoolActive.value)
        assertFalse(repo.isEffectiveOffSchoolMode)

        // Record outside vicinity check result
        repo.recordVicinityCheckResult(atSchool = false, distanceMeters = 1200f)
        assertFalse(repo.lastVicinityCheckAtSchool.value)
        assertEquals(1200f, repo.lastVicinityCheckDistance.value, 0.1f)
        assertTrue(repo.autoOffSchoolActive.value)
        assertTrue("When vicinity checker is enabled and device is outside, effective off school mode is true", repo.isEffectiveOffSchoolMode)

        // Record inside vicinity check result (arrived at school)
        repo.recordVicinityCheckResult(atSchool = true, distanceMeters = 50f)
        assertTrue(repo.lastVicinityCheckAtSchool.value)
        assertEquals(50f, repo.lastVicinityCheckDistance.value, 0.1f)
        assertFalse(repo.autoOffSchoolActive.value)
        assertFalse("Back at school, effective off school mode returns to false", repo.isEffectiveOffSchoolMode)

        // If vicinity checker is disabled, autoOffSchoolActive should not make effective mode true
        repo.setAutoOffSchoolActive(true)
        repo.setSchoolVicinityCheckEnabled(false)
        assertFalse("Effective off school mode is false when vicinity checker is disabled", repo.isEffectiveOffSchoolMode)
    }

    @Test
    fun testRepositoryLocationSimulation() {
        val repo = TimetableRepository(null)
        assertEquals(null, repo.simulatedLocation.value)

        repo.setSimulatedLocation(56.1324, -3.8160)
        assertNotNull(repo.simulatedLocation.value)
        assertEquals(56.1324, repo.simulatedLocation.value!!.first, 0.0001)
        assertEquals(-3.8160, repo.simulatedLocation.value!!.second, 0.0001)

        repo.resetSimulation()
        assertEquals(null, repo.simulatedLocation.value)
    }

    @Test
    fun testVicinityExactBoundaryEdgeCases() {
        val schoolLat = SchoolVicinityChecker.SCHOOL_LATITUDE
        val schoolLng = SchoolVicinityChecker.SCHOOL_LONGITUDE

        // Exactly at boundary
        assertTrue(SchoolVicinityChecker.isWithinSchoolVicinity(schoolLat, schoolLng, radiusMeters = 0.0))

        // Coordinates that correspond to just inside 800m vs just outside 800m
        // 1 degree latitude ~ 111,139 meters. 800m is ~ 0.007198 degrees lat.
        val deltaJustInside = 0.00715 // ~ 795 meters
        val deltaJustOutside = 0.00730 // ~ 811 meters

        assertTrue(SchoolVicinityChecker.isWithinSchoolVicinity(schoolLat + deltaJustInside, schoolLng, radiusMeters = 800.0))
        assertFalse(SchoolVicinityChecker.isWithinSchoolVicinity(schoolLat + deltaJustOutside, schoolLng, radiusMeters = 800.0))
    }

    @Test
    fun testDeleteAllDataResetsOffSchoolAndVicinitySettings() {
        val repo = TimetableRepository(null)
        repo.setOffSchoolModeEnabled(true)
        repo.setSchoolVicinityCheckEnabled(true)
        repo.setAutoOffSchoolActive(true)
        repo.setSimulatedLocation(56.1324, -3.8160)

        assertTrue(repo.offSchoolModeEnabled.value)
        assertTrue(repo.schoolVicinityCheckEnabled.value)
        assertTrue(repo.autoOffSchoolActive.value)

        repo.deleteAllData(null)

        assertFalse(repo.offSchoolModeEnabled.value)
        assertFalse(repo.schoolVicinityCheckEnabled.value)
        assertFalse(repo.autoOffSchoolActive.value)
        assertEquals(null, repo.simulatedLocation.value)
        assertEquals(0L, repo.lastVicinityCheckTime.value)
        assertEquals(-1f, repo.lastVicinityCheckDistance.value, 0.01f)
        assertEquals("", repo.lastVicinityCheckSource.value)
        assertEquals(0L, repo.lastGeofenceTransitionTime.value)
    }

    @Test
    fun testEvaluateVicinityWithAccuracyHandlesCoarseReadingsSafely() {
        // Precise reading inside 500m -> WITHIN_VICINITY
        assertEquals(
            SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY,
            SchoolVicinityChecker.evaluateVicinityWithAccuracy(distanceMeters = 180.0, accuracyMeters = 25f)
        )

        // Precise reading outside 500m -> OUTSIDE_VICINITY
        assertEquals(
            SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
            SchoolVicinityChecker.evaluateVicinityWithAccuracy(distanceMeters = 620.0, accuracyMeters = 30f)
        )

        // Very coarse 2000m cell tower near school (uncertain overlap) -> LOCATION_UNAVAILABLE
        assertEquals(
            SchoolVicinityChecker.VicinityResult.LOCATION_UNAVAILABLE,
            SchoolVicinityChecker.evaluateVicinityWithAccuracy(distanceMeters = 400.0, accuracyMeters = 2000f)
        )

        // Very coarse 1500m cell tower far outside school (even inner edge > 500m) -> OUTSIDE_VICINITY
        assertEquals(
            SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
            SchoolVicinityChecker.evaluateVicinityWithAccuracy(distanceMeters = 4000.0, accuracyMeters = 1500f)
        )

        // Coarse indoor drift (600m accuracy, 580m distance, uncertainty covers school) -> LOCATION_UNAVAILABLE
        assertEquals(
            SchoolVicinityChecker.VicinityResult.LOCATION_UNAVAILABLE,
            SchoolVicinityChecker.evaluateVicinityWithAccuracy(distanceMeters = 580.0, accuracyMeters = 600f)
        )

        // Medium fix completely inside campus (150m + 300m <= 500m) -> WITHIN_VICINITY
        assertEquals(
            SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY,
            SchoolVicinityChecker.evaluateVicinityWithAccuracy(distanceMeters = 150.0, accuracyMeters = 300f)
        )

        // Borderline drift (530m - 150m <= 500m with >100m accuracy) -> LOCATION_UNAVAILABLE
        assertEquals(
            SchoolVicinityChecker.VicinityResult.LOCATION_UNAVAILABLE,
            SchoolVicinityChecker.evaluateVicinityWithAccuracy(distanceMeters = 530.0, accuracyMeters = 150f)
        )
    }

    @Test
    fun testShouldAllowNotificationOnUnavailableSafetyPolicy() {
        val now = 1_700_000_000_000L

        // Already auto-off-school -> NEVER allow notification
        assertFalse(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = true,
                lastCheckAtSchool = true,
                lastCheckTimeMs = now - 5 * 60_000L,
                nowMs = now,
                source = "Timeout"
            )
        )

        // Last check was away from school -> NEVER allow
        assertFalse(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = false,
                lastCheckAtSchool = false,
                lastCheckTimeMs = now - 5 * 60_000L,
                nowMs = now,
                source = "Timeout"
            )
        )

        // Missing background permission or disabled location -> NEVER fail open
        assertFalse(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = false,
                lastCheckAtSchool = true,
                lastCheckTimeMs = now - 5 * 60_000L,
                nowMs = now,
                source = "NoBackgroundPermission"
            )
        )
        assertFalse(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = false,
                lastCheckAtSchool = true,
                lastCheckTimeMs = now - 5 * 60_000L,
                nowMs = now,
                source = "LocationDisabled"
            )
        )

        // Never verified before -> NEVER fail open
        assertFalse(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = false,
                lastCheckAtSchool = true,
                lastCheckTimeMs = 0L,
                nowMs = now,
                source = "Timeout"
            )
        )

        // Verified yesterday (> 60 min ago) -> stale, NEVER fail open
        assertFalse(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = false,
                lastCheckAtSchool = true,
                lastCheckTimeMs = now - 120 * 60_000L,
                nowMs = now,
                source = "Timeout"
            )
        )

        // Verified at school 65 minutes ago (across Interval P2->P3) -> ALLOW
        assertTrue(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = false,
                lastCheckAtSchool = true,
                lastCheckTimeMs = now - 65 * 60_000L,
                nowMs = now,
                source = "Timeout"
            )
        )

        // Verified at school 85 minutes ago (across Lunch P4->P5) -> ALLOW
        assertTrue(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = false,
                lastCheckAtSchool = true,
                lastCheckTimeMs = now - 85 * 60_000L,
                nowMs = now,
                source = "Timeout"
            )
        )

        // Verified at school 35 minutes ago (same school morning, transient indoor timeout) -> ALLOW
        assertTrue(
            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                autoOffSchoolActive = false,
                lastCheckAtSchool = true,
                lastCheckTimeMs = now - 35 * 60_000L,
                nowMs = now,
                source = "Timeout"
            )
        )
    }

    @Test
    fun testGeofenceTransitionAndUnavailableTracking() {
        val repo = TimetableRepository(null)
        repo.setSchoolVicinityCheckEnabled(true)

        // Geofence exit (passive default) records telemetry & transition timestamp without prematurely toggling auto off-school
        repo.recordGeofenceTransition(atSchool = false, distanceMeters = 550f, timestamp = 1000L, source = "GeofenceExit")
        assertFalse(repo.autoOffSchoolActive.value)
        assertFalse(repo.lastVicinityCheckAtSchool.value)
        assertEquals("GeofenceExit", repo.lastVicinityCheckSource.value)
        assertEquals(1000L, repo.lastGeofenceTransitionTime.value)

        // Explicit auto off-school exit sets autoOffSchoolActive = true
        repo.recordGeofenceTransition(
            atSchool = false,
            distanceMeters = 550f,
            timestamp = 1500L,
            source = "GeofenceExit",
            updateAutoOffSchool = true
        )
        assertTrue(repo.autoOffSchoolActive.value)
        assertTrue(repo.isEffectiveOffSchoolMode)
        assertEquals(1500L, repo.lastGeofenceTransitionTime.value)

        // Geofence enter clears autoOffSchoolActive
        repo.recordGeofenceTransition(atSchool = true, distanceMeters = 120f, timestamp = 2000L, source = "GeofenceEnter")
        assertFalse(repo.autoOffSchoolActive.value)
        assertFalse(repo.isEffectiveOffSchoolMode)
        assertTrue(repo.lastVicinityCheckAtSchool.value)
        assertEquals("GeofenceEnter", repo.lastVicinityCheckSource.value)
        assertEquals(2000L, repo.lastGeofenceTransitionTime.value)

        // Unavailable check preserves last verified check timestamp while recording diagnostic source
        repo.recordVicinityUnavailable(source = "NoBackgroundPermission", timestamp = 3000L)
        assertEquals("NoBackgroundPermission", repo.lastVicinityCheckSource.value)
        assertEquals(2000L, repo.lastVicinityCheckTime.value)
    }

    @Test
    fun testPrecheckTransitionStateMachine() {
        val day1 = "2026-12-21"
        val day2 = "2026-12-22"
        val day3 = "2026-12-23"

        // Day 1 P1 away -> prompt attendance
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.PROMPT_ATTENDANCE_P1,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
                periodIndex = 1,
                todayIso = day1,
                manualOffSchoolMode = false,
                autoOffSchoolActive = false,
                autoOffSchoolDate = "",
                attendancePromptSentDate = "",
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 1 P1 away after already prompted today -> NONE
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.NONE,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
                periodIndex = 1,
                todayIso = day1,
                manualOffSchoolMode = false,
                autoOffSchoolActive = false,
                autoOffSchoolDate = "",
                attendancePromptSentDate = day1,
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 1 P1 away after user confirmed Yes today -> NONE
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.NONE,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
                periodIndex = 1,
                todayIso = day1,
                manualOffSchoolMode = false,
                autoOffSchoolActive = false,
                autoOffSchoolDate = "",
                attendancePromptSentDate = "",
                attendanceConfirmedYesDate = day1
            )
        )

        // Day 1 P1 at school -> RETURNED_TO_SCHOOL
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.RETURNED_TO_SCHOOL,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY,
                periodIndex = 1,
                todayIso = day1,
                manualOffSchoolMode = false,
                autoOffSchoolActive = false,
                autoOffSchoolDate = "",
                attendancePromptSentDate = day1,
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 1 P2 away -> ENTER_AUTO_OUT_OF_SCHOOL
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.ENTER_AUTO_OUT_OF_SCHOOL,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
                periodIndex = 2,
                todayIso = day1,
                manualOffSchoolMode = false,
                autoOffSchoolActive = false,
                autoOffSchoolDate = "",
                attendancePromptSentDate = day1,
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 1 P3 away while already auto off-school today -> STAY_SILENT_OUT_OF_SCHOOL
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.STAY_SILENT_OUT_OF_SCHOOL,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
                periodIndex = 3,
                todayIso = day1,
                manualOffSchoolMode = false,
                autoOffSchoolActive = true,
                autoOffSchoolDate = day1,
                attendancePromptSentDate = "",
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 1 P4 back at school -> RETURNED_TO_SCHOOL
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.RETURNED_TO_SCHOOL,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY,
                periodIndex = 4,
                todayIso = day1,
                manualOffSchoolMode = false,
                autoOffSchoolActive = true,
                autoOffSchoolDate = day1,
                attendancePromptSentDate = "",
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 2 P1 away (auto off-school from Day 1) -> STAY_SILENT_OUT_OF_SCHOOL
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.STAY_SILENT_OUT_OF_SCHOOL,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
                periodIndex = 1,
                todayIso = day2,
                manualOffSchoolMode = false,
                autoOffSchoolActive = true,
                autoOffSchoolDate = day1,
                attendancePromptSentDate = "",
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 2 P1 at school (auto off-school from Day 1) -> RETURNED_TO_SCHOOL
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.RETURNED_TO_SCHOOL,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY,
                periodIndex = 1,
                todayIso = day2,
                manualOffSchoolMode = false,
                autoOffSchoolActive = true,
                autoOffSchoolDate = day1,
                attendancePromptSentDate = "",
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 2 P2 away (auto off-school from Day 1) -> ESCALATE_PERMANENT_OFF_SCHOOL
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.ESCALATE_PERMANENT_OFF_SCHOOL,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
                periodIndex = 2,
                todayIso = day2,
                manualOffSchoolMode = false,
                autoOffSchoolActive = true,
                autoOffSchoolDate = day1,
                attendancePromptSentDate = "",
                attendanceConfirmedYesDate = ""
            )
        )

        // Day 3 locked manual Off School Mode -> NONE even when WITHIN_VICINITY
        assertEquals(
            SchoolVicinityChecker.PrecheckAction.NONE,
            SchoolVicinityChecker.evaluatePrecheckTransition(
                result = SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY,
                periodIndex = 2,
                todayIso = day3,
                manualOffSchoolMode = true,
                autoOffSchoolActive = false,
                autoOffSchoolDate = "",
                attendancePromptSentDate = "",
                attendanceConfirmedYesDate = ""
            )
        )
    }

    @Test
    fun testComputeNextWeekTriggerMillisIsDstSafeForLondon() {
        val london = ZoneId.of("Europe/London")
        // 2026-03-23 is GMT; UK springs forward to BST on 2026-03-29
        val beforeDst = LocalDateTime.of(2026, 3, 23, 8, 53).atZone(london)
        val beforeMillis = beforeDst.toInstant().toEpochMilli()

        val nextWeekMillis = TimetableNotificationScheduler.computeNextWeekTriggerMillis(
            previousTriggerMillis = beforeMillis,
            currentMillis = beforeMillis,
            zoneId = london
        )
        val nextWeekZdt = java.time.ZonedDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(nextWeekMillis),
            london
        )

        assertEquals(30, nextWeekZdt.dayOfMonth)
        assertEquals(8, nextWeekZdt.hour)
        assertEquals(53, nextWeekZdt.minute)
    }

    @Test
    fun testRepositoryAttendancePromptAndDay1Day2Lifecycle() {
        val repo = TimetableRepository(null)
        repo.setSchoolVicinityCheckEnabled(true)
        val day1 = "2026-12-21"

        // 1. Trigger P1 attendance prompt
        repo.triggerAttendancePrompt(todayIso = day1)
        assertTrue(repo.isAttendancePromptActiveToday(todayIso = day1))

        // 2. Arriving at school clears prompt automatically
        repo.recordVicinityObservation(atSchool = true, distanceMeters = 80f, source = "FreshFix")
        assertFalse(repo.pendingAttendancePrompt.value)
        assertFalse(repo.isAttendancePromptActiveToday(todayIso = day1))

        // 3. Re-trigger prompt and tap Yes
        repo.triggerAttendancePrompt(todayIso = day1)
        repo.confirmGoingToSchoolToday(todayIso = day1)
        assertFalse(repo.pendingAttendancePrompt.value)
        assertEquals(day1, repo.attendanceConfirmedYesDate.value)
        assertFalse(repo.autoOffSchoolActive.value)

        // 4. Re-trigger prompt and tap No -> enters Day 1 auto off-school
        repo.triggerAttendancePrompt(todayIso = day1)
        repo.confirmNotGoingToSchoolToday(todayIso = day1)
        assertFalse(repo.pendingAttendancePrompt.value)
        assertTrue(repo.autoOffSchoolActive.value)
        assertEquals(day1, repo.autoOffSchoolDate.value)
        assertTrue(repo.isEffectiveOffSchoolMode)

        // 5. Passive away observation does NOT alter state; passive at-school clears Day-1 auto off-school
        repo.recordVicinityObservation(atSchool = true, distanceMeters = 40f, source = "GeofenceEnter")
        assertFalse(repo.autoOffSchoolActive.value)
        assertEquals("", repo.autoOffSchoolDate.value)

        // 6. Enter Day 1 auto off-school, then escalate Day 2 -> locked manual Off School Mode
        repo.enterAutoOutOfSchoolMode(todayIso = day1)
        assertTrue(repo.autoOffSchoolActive.value)
        repo.escalateToManualOffSchoolMode()
        assertTrue(repo.offSchoolModeEnabled.value)
        assertFalse(repo.autoOffSchoolActive.value)
        assertEquals("", repo.autoOffSchoolDate.value)
        assertTrue(repo.isEffectiveOffSchoolMode)

        // 7. Even returning to school does NOT clear locked manual Off School Mode
        repo.recordVicinityObservation(atSchool = true, distanceMeters = 10f, source = "FreshFix")
        assertTrue(repo.offSchoolModeEnabled.value)
        assertTrue(repo.isEffectiveOffSchoolMode)

        // 8. Only manual turn-off clears it
        repo.turnOffOffSchoolMode(null)
        assertFalse(repo.offSchoolModeEnabled.value)
        assertFalse(repo.autoOffSchoolActive.value)
        assertFalse(repo.isEffectiveOffSchoolMode)
    }

    @Test
    fun testUserProfileClassNamePlaceholderForS1AndS2() {
        assertEquals("e.g. 1O2, 1D1", UserProfile.getClassNamePlaceholder("S1"))
        assertEquals("e.g. 2O2, 2D1", UserProfile.getClassNamePlaceholder("S2"))
        assertEquals("e.g. 1O2, 1D1", UserProfile.getClassNamePlaceholder("S3"))
        assertEquals("e.g. 1O2, 1D1", UserProfile.getClassNamePlaceholder(""))
    }
}

