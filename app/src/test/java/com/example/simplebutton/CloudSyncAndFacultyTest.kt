package com.example.simplebutton

import com.example.simplebutton.model.FacultyDatabase
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.remote.CodeStrength
import com.example.simplebutton.remote.TimetableCloudSyncManager
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class CloudSyncAndFacultyTest {

    @Test
    fun validateSyncCode_rejectsWeakAndPredictablePins() {
        val weakCodes = listOf(
            "0000", "1111", "1234", "4321", "abcd", "password", "PASSCODE",
            "1212", "qwerty", "devon", "lornshill", "123", "ab"
        )
        for (weak in weakCodes) {
            val res = TimetableCloudSyncManager.validateSyncCode(weak)
            assertFalse("Expected weak code '$weak' to be rejected", res.valid)
        }
    }

    @Test
    fun validateSyncCode_acceptsMemorableStrongCodes() {
        val good = TimetableCloudSyncManager.validateSyncCode(" 7391 ")
        assertTrue(good.valid)
        assertEquals("7391", good.normalized)
        assertEquals(CodeStrength.GOOD, good.strength)

        val strong = TimetableCloudSyncManager.validateSyncCode("ochil 482")
        assertTrue(strong.valid)
        assertEquals("OCHIL-482", strong.normalized)
        assertEquals(CodeStrength.STRONG, strong.strength)
    }

    @Test
    fun getNextFridayExpiryMs_targetsEndOfFridayAndRollsForwardAfterSchoolEnds() {
        val zone = ZoneId.of("Europe/London")
        // Tuesday 10:00 -> same week's Friday 23:59:59.999
        val tuesday = ZonedDateTime.of(2026, 9, 8, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val expectedThisFriday = ZonedDateTime.of(2026, 9, 11, 23, 59, 59, 999_000_000, zone).toInstant().toEpochMilli()
        assertEquals(expectedThisFriday, TimetableCloudSyncManager.getNextFridayExpiryMs(tuesday, zone))

        // Friday morning 09:00 -> still this Friday 23:59:59.999
        val fridayMorning = ZonedDateTime.of(2026, 9, 11, 9, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedThisFriday, TimetableCloudSyncManager.getNextFridayExpiryMs(fridayMorning, zone))

        // Friday afternoon 15:30 -> rolls forward to next Friday
        val fridayAfternoon = ZonedDateTime.of(2026, 9, 11, 15, 30, 0, 0, zone).toInstant().toEpochMilli()
        val expectedNextFriday = ZonedDateTime.of(2026, 9, 18, 23, 59, 59, 999_000_000, zone).toInstant().toEpochMilli()
        assertEquals(expectedNextFriday, TimetableCloudSyncManager.getNextFridayExpiryMs(fridayAfternoon, zone))
    }

    @Test
    fun pruneExpiredEntries_removesExpiredAndKeepsActive() {
        val nowMs = 1_800_000_000_000L
        val raw = JSONObject().apply {
            put("OLD-123", JSONObject().apply {
                put("code", "OLD-123")
                put("expiresAt", nowMs - 10_000L)
            })
            put("OCHIL-482", JSONObject().apply {
                put("code", "OCHIL-482")
                put("expiresAt", nowMs + 86_400_000L)
                put("profile", JSONObject().apply {
                    put("name", "Jayden")
                    put("year", "S3")
                    put("house", "Ochil")
                })
            })
        }

        val result = TimetableCloudSyncManager.pruneExpiredEntries(raw, nowMs)
        assertEquals(1, result.removedCount)
        assertFalse(result.prunedObj.has("OLD-123"))
        assertTrue(result.prunedObj.has("OCHIL-482"))

        val parsed = TimetableCloudSyncManager.parseCloudEntry("OCHIL-482", result.prunedObj.getJSONObject("OCHIL-482"), nowMs)
        assertNotNull(parsed)
        assertEquals("Jayden", parsed?.name)
        assertEquals("S3", parsed?.year)
        assertEquals("Ochil", parsed?.house)
        assertNull(TimetableCloudSyncManager.parseCloudEntry("OLD-123", raw.getJSONObject("OLD-123"), nowMs))
    }

    @Test
    fun periodsJsonRoundTrip_mapsWebsiteDayPeriodKeysAccurately() {
        val periods = listOf(
            TimetablePeriod(
                id = "MONDAY_P1",
                dayOfWeek = DayOfWeek.MONDAY,
                periodIndex = 1,
                subject = "Mathematics",
                teacher = "Mr Blackhall",
                room = "Room 10",
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(9, 55)
            ),
            TimetablePeriod(
                id = "WEDNESDAY_P3",
                dayOfWeek = DayOfWeek.WEDNESDAY,
                periodIndex = 3,
                subject = "RME",
                teacher = "Mrs Lawrence",
                room = "Room 8",
                startTime = LocalTime.of(10, 50),
                endTime = LocalTime.of(11, 40)
            )
        )
        val lessonsJson = TimetableCloudSyncManager.periodsToLessonsJson(periods)
        assertEquals("Mathematics", lessonsJson.getJSONObject("Monday-1").getString("subject"))
        assertEquals("RME", lessonsJson.getJSONObject("Wednesday-3").getString("subject"))

        val entryObj = JSONObject().apply {
            put("code", "GRANGE-914")
            put("expiresAt", System.currentTimeMillis() + 100_000L)
            put("profile", JSONObject().apply {
                put("name", "Alex")
                put("year", "S3")
                put("house", "Grange")
                put("avatarType", "emoji")
                put("avatar", "🦊")
            })
            put("lessons", lessonsJson)
        }
        val parsed = TimetableCloudSyncManager.parseCloudEntry("GRANGE-914", entryObj)!!
        val restored = TimetableCloudSyncManager.lessonsJsonToPeriods(parsed.lessons)
        val monP1 = restored.first { it.dayOfWeek == DayOfWeek.MONDAY && it.periodIndex == 1 }
        val wedP3 = restored.first { it.dayOfWeek == DayOfWeek.WEDNESDAY && it.periodIndex == 3 }
        assertEquals("Mathematics", monP1.subject)
        assertEquals("Mr Blackhall", monP1.teacher)
        assertEquals("RME", wedP3.subject)
        assertEquals("🦊", parsed.avatar)
    }

    @Test
    fun facultyDatabase_matchesWebsiteAliasesTeachersAndScoring() {
        assertEquals("P.E", FacultyDatabase.normalizeSubjectName("Physical Education"))
        assertEquals("Lab Skills", FacultyDatabase.normalizeSubjectName("Laboratory Science"))
        assertEquals("RME", FacultyDatabase.normalizeSubjectName("RMPS"))
        assertEquals("PSE", FacultyDatabase.normalizeSubjectName("Pastoral Care"))

        assertEquals("Mrs Kilanowska", FacultyDatabase.normalizeTeacherName("P Kilanowska"))
        assertEquals("Mrs Meiklejohn", FacultyDatabase.normalizeTeacherName("K Meiklejohn"))
        assertEquals("Mrs Whitecross", FacultyDatabase.normalizeTeacherName("L Whitecross"))
        assertEquals("Mr Ryder", FacultyDatabase.normalizeTeacherName("D Ryder"))

        val peScore = FacultyDatabase.scoreSubject("Core P.E", "P.E", "pe")
        val rmeScore = FacultyDatabase.scoreSubject("RME", "Social Subjects", "rmps")
        val gcScore = FacultyDatabase.scoreSubject("Graphic Communication", "Design & Technology", "gc")
        assertTrue(peScore >= 900)
        assertTrue(rmeScore >= 900)
        assertTrue(gcScore >= 890)

        assertTrue(FacultyDatabase.OTHER_TEACHERS.contains("Mrs Meiklejohn"))
        assertTrue(FacultyDatabase.DT_TEACHERS.contains("Mrs Kilanowska"))
        assertTrue(FacultyDatabase.DIGITAL_TEACHERS.contains("Mrs Ferguson"))
    }
}
