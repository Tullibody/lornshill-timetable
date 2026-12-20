package com.example.simplebutton.remote

import android.content.Context
import com.example.simplebutton.model.FacultyDatabase
import com.example.simplebutton.model.SchoolSchedule
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.model.TimetableRepository
import com.example.simplebutton.model.UserProfile
import com.example.simplebutton.notifications.TimetableNotificationScheduler
import com.example.simplebutton.wear.MobileWearableSyncManager
import com.example.simplebutton.widget.TimetableWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class CodeStrength { WEAK, GOOD, STRONG }

data class SyncCodeValidationResult(
    val valid: Boolean,
    val normalized: String,
    val reason: String? = null,
    val strength: CodeStrength = CodeStrength.WEAK
)

data class CloudLessonSlot(
    val subject: String,
    val teacher: String = "",
    val room: String = ""
)

data class CloudTimetableEntry(
    val code: String,
    val displayCode: String,
    val createdAt: Long,
    val updatedAt: Long,
    val expiresAt: Long,
    val name: String,
    val year: String,
    val house: String,
    val className: String,
    val avatar: String = "",
    val avatarType: String = "initials",
    val avatarColor: String = "",
    val lessons: Map<String, CloudLessonSlot> = emptyMap(),
    val fromPreset: Boolean = false,
    val source: String = "web"
) {
    val assignedLessonsCount: Int
        get() = lessons.values.count { it.subject.isNotBlank() }
}

data class ActiveCloudSyncMeta(
    val code: String,
    val expiresAt: Long,
    val uploadedAt: Long,
    val pulledFromCode: Boolean
)

data class PrunedEntriesResult(
    val prunedObj: JSONObject,
    val removedCount: Int
)

sealed class CloudFetchResult {
    data class Success(val entry: CloudTimetableEntry) : CloudFetchResult()
    data class Error(val message: String) : CloudFetchResult()
}

sealed class CloudUploadResult {
    data class Success(val entry: CloudTimetableEntry) : CloudUploadResult()
    data class Error(val message: String) : CloudUploadResult()
}

object TimetableCloudSyncManager {

    const val NPOINT_SYNC_URL = "https://api.npoint.io/3a22143f3a9381944241"

    private const val PREFS_NAME = "lornshill_timetable_prefs"
    private const val KEY_SYNC_CODE = "cloud_sync_code"
    private const val KEY_SYNC_EXPIRES_AT = "cloud_sync_expires_at"
    private const val KEY_SYNC_UPDATED_AT = "cloud_sync_updated_at"
    private const val KEY_SYNC_PULLED_FROM_CODE = "cloud_sync_pulled_from_code"

    private const val MAX_INLINE_AVATAR_LENGTH = 16000
    private val VALID_HOUSES = setOf("Devon", "Forebraes", "Grange", "Ochil")
    private val VALID_YEARS = setOf("S1", "S2", "S3", "S4", "S5", "S6")
    private val CODE_PATTERN = Regex("^[A-Z0-9]+(-[A-Z0-9]+)*$")
    private val NON_ALNUM_REGEX = Regex("[^A-Z0-9]")

    private val WEAK_CODE_BLOCKLIST = setOf(
        "0000", "1111", "2222", "3333", "4444", "5555", "6666", "7777", "8888", "9999",
        "1234", "4321", "0123", "1212", "1122", "2580", "0852", "1357", "2468", "1004",
        "2000", "2024", "2025", "2026", "6969", "4200", "ABCD", "DCBA", "QWERTY", "ASDF",
        "ZXCV", "PASS", "PASSWORD", "PASSCODE", "ADMIN", "LORNSHILL", "TIMETABLE", "STUDENT",
        "SCHOOL", "DEVON", "FOREBRAES", "GRANGE", "OCHIL", "TEST", "GUEST", "USER", "HELLO",
        "WELCOME", "SECRET", "CODE", "PIN1", "SYNC"
    )

    private val SUGGESTION_WORDS = listOf(
        "STAR", "HAWK", "PINE", "LYNX", "GLEN", "PEAK", "WAVE", "FERN", "NOVA", "DAWN"
    )

    private val DAY_KEY_PREFIXES = listOf(
        DayOfWeek.MONDAY to "Monday",
        DayOfWeek.TUESDAY to "Tuesday",
        DayOfWeek.WEDNESDAY to "Wednesday",
        DayOfWeek.THURSDAY to "Thursday",
        DayOfWeek.FRIDAY to "Friday"
    )

    private val secureRandom = SecureRandom()

    fun normalizeSyncCode(raw: String): String {
        return raw.trim()
            .replace(Regex("\\s+"), "-")
            .replace(Regex("-+"), "-")
            .uppercase(Locale.ENGLISH)
    }

    private fun isSequentialString(alnum: String): Boolean {
        if (alnum.length < 4) return false
        var asc = true
        var desc = true
        for (i in 1 until alnum.length) {
            val diff = alnum[i].code - alnum[i - 1].code
            if (diff != 1) asc = false
            if (diff != -1) desc = false
        }
        return asc || desc
    }

    private fun isRepeatingTwoCharPattern(alnum: String): Boolean {
        if (alnum.length < 4) return false
        val a = alnum[0]
        val b = alnum[1]
        for (i in alnum.indices) {
            if (alnum[i] != (if (i % 2 == 0) a else b)) return false
        }
        return true
    }

    fun validateSyncCode(raw: String): SyncCodeValidationResult {
        val normalized = normalizeSyncCode(raw)
        val alnum = normalized.replace("-", "")

        if (normalized.isEmpty() || alnum.length < 4) {
            return SyncCodeValidationResult(
                valid = false,
                normalized = normalized,
                reason = "Use at least 4 letters or numbers (e.g. OCHIL-482 or 7391).",
                strength = CodeStrength.WEAK
            )
        }

        if (normalized.length > 16) {
            return SyncCodeValidationResult(
                valid = false,
                normalized = normalized,
                reason = "Keep your code to 16 characters or fewer.",
                strength = CodeStrength.WEAK
            )
        }

        if (!CODE_PATTERN.matches(normalized)) {
            return SyncCodeValidationResult(
                valid = false,
                normalized = normalized,
                reason = "Only letters, numbers, and dashes (-) are allowed.",
                strength = CodeStrength.WEAK
            )
        }

        val uniqueChars = alnum.toSet().size
        if (uniqueChars <= 1) {
            return SyncCodeValidationResult(
                valid = false,
                normalized = normalized,
                reason = "Too easy to guess — avoid repeating the same character.",
                strength = CodeStrength.WEAK
            )
        }

        if (isRepeatingTwoCharPattern(alnum)) {
            return SyncCodeValidationResult(
                valid = false,
                normalized = normalized,
                reason = "Too easy to guess — avoid simple repeating patterns like 1212.",
                strength = CodeStrength.WEAK
            )
        }

        if (isSequentialString(alnum)) {
            return SyncCodeValidationResult(
                valid = false,
                normalized = normalized,
                reason = "Too easy to guess — avoid sequences like 1234 or ABCD.",
                strength = CodeStrength.WEAK
            )
        }

        if (WEAK_CODE_BLOCKLIST.contains(normalized) || WEAK_CODE_BLOCKLIST.contains(alnum)) {
            return SyncCodeValidationResult(
                valid = false,
                normalized = normalized,
                reason = "That code is too common — mix a word and numbers (e.g. OCHIL-482 or 7391).",
                strength = CodeStrength.WEAK
            )
        }

        val hasLetters = alnum.any { it in 'A'..'Z' }
        val hasDigits = alnum.any { it in '0'..'9' }
        val strength = if (alnum.length >= 6 && (if (hasLetters && hasDigits) uniqueChars >= 4 else uniqueChars >= 5)) {
            CodeStrength.STRONG
        } else {
            CodeStrength.GOOD
        }

        return SyncCodeValidationResult(
            valid = true,
            normalized = normalized,
            reason = null,
            strength = strength
        )
    }

    private fun randomDigits(count: Int): String {
        val digits = "23456789"
        return buildString(count) {
            repeat(count) {
                append(digits[secureRandom.nextInt(digits.length)])
            }
        }
    }

    fun generateMemorableSyncCode(house: String = ""): String {
        val houseWord = VALID_HOUSES.firstOrNull { it.equals(house.trim(), ignoreCase = true) }
            ?.uppercase(Locale.ENGLISH)
        val word = houseWord ?: SUGGESTION_WORDS[secureRandom.nextInt(SUGGESTION_WORDS.size)]
        repeat(8) {
            val candidate = "$word-${randomDigits(3)}"
            if (validateSyncCode(candidate).valid) return candidate
        }
        return "LORN-${randomDigits(4)}"
    }

    /**
     * End-of-school-week expiry timestamp: next Friday 23:59:59.999 local time.
     * If created on Friday afternoon (15:00+) after school ends, extends to the following Friday.
     */
    fun getNextFridayExpiryMs(
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val zdt = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val targetDate = if (zdt.dayOfWeek == DayOfWeek.FRIDAY && zdt.hour >= 15) {
            zdt.toLocalDate().plusWeeks(1)
        } else {
            zdt.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY))
        }
        return targetDate
            .atTime(23, 59, 59, 999_000_000)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    fun formatExpirySummary(
        expiresAt: Long,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val diffMs = (expiresAt - nowMs).coerceAtLeast(0L)
        val days = diffMs / (24L * 60L * 60L * 1000L)
        val hours = (diffMs % (24L * 60L * 60L * 1000L)) / (60L * 60L * 1000L)
        val formatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
        val dateStr = Instant.ofEpochMilli(expiresAt).atZone(zoneId).format(formatter)
        return if (days >= 1L) {
            "Auto-deletes $dateStr (${days}d ${hours}h left)"
        } else {
            "Auto-deletes $dateStr (${hours.coerceAtLeast(1L)}h left)"
        }
    }

    fun pruneExpiredEntries(
        rawSynced: JSONObject?,
        nowMs: Long = System.currentTimeMillis()
    ): PrunedEntriesResult {
        val prunedObj = JSONObject()
        if (rawSynced == null) return PrunedEntriesResult(prunedObj, 0)

        var removedCount = 0
        val keys = rawSynced.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val entryObj = rawSynced.optJSONObject(key)
            if (entryObj == null) {
                removedCount++
                continue
            }
            val expiresAt = entryObj.optLong("expiresAt", -1L)
            if (expiresAt <= nowMs) {
                removedCount++
                continue
            }
            val normalizedKey = normalizeSyncCode(entryObj.optString("code", key))
            if (normalizedKey.isEmpty()) {
                removedCount++
                continue
            }
            entryObj.put("code", normalizedKey)
            if (entryObj.optString("displayCode", "").isBlank()) {
                entryObj.put("displayCode", normalizedKey)
            }
            prunedObj.put(normalizedKey, entryObj)
        }
        return PrunedEntriesResult(prunedObj, removedCount)
    }

    fun parseCloudEntry(
        codeKey: String,
        obj: JSONObject,
        nowMs: Long = System.currentTimeMillis()
    ): CloudTimetableEntry? {
        val expiresAt = obj.optLong("expiresAt", -1L)
        if (expiresAt <= nowMs) return null

        val profileObj = obj.optJSONObject("profile") ?: JSONObject()
        val rawHouse = profileObj.optString("house", "Devon").trim()
        val validHouse = VALID_HOUSES.firstOrNull { it.equals(rawHouse, ignoreCase = true) } ?: "Devon"
        val rawYear = profileObj.optString("year", "S1").trim().uppercase(Locale.ENGLISH)
        val validYear = if (VALID_YEARS.contains(rawYear)) rawYear else "S1"

        val lessonsMap = linkedMapOf<String, CloudLessonSlot>()
        val lessonsObj = obj.optJSONObject("lessons")
        if (lessonsObj != null) {
            val lKeys = lessonsObj.keys()
            while (lKeys.hasNext()) {
                val slotKey = lKeys.next()
                val slotObj = lessonsObj.optJSONObject(slotKey) ?: continue
                val subject = slotObj.optString("subject", "").trim()
                val teacher = slotObj.optString("teacher", "").trim()
                if (subject.isNotEmpty() || teacher.isNotEmpty()) {
                    lessonsMap[slotKey] = CloudLessonSlot(
                        subject = FacultyDatabase.normalizeSubjectName(subject),
                        teacher = FacultyDatabase.normalizeTeacherName(teacher),
                        room = ""
                    )
                }
            }
        }

        val normalizedCode = normalizeSyncCode(obj.optString("code", codeKey))
        return CloudTimetableEntry(
            code = normalizedCode,
            displayCode = obj.optString("displayCode", normalizedCode).ifBlank { normalizedCode },
            createdAt = obj.optLong("createdAt", nowMs),
            updatedAt = obj.optLong("updatedAt", nowMs),
            expiresAt = expiresAt,
            name = profileObj.optString("name", "").trim(),
            year = validYear,
            house = validHouse,
            className = profileObj.optString("className", "").trim(),
            avatar = profileObj.optString("avatar", ""),
            avatarType = profileObj.optString("avatarType", "initials").ifBlank { "initials" },
            avatarColor = profileObj.optString("avatarColor", ""),
            lessons = lessonsMap,
            fromPreset = obj.optBoolean("fromPreset", false),
            source = obj.optString("source", "web")
        )
    }

    fun periodsToLessonsJson(periods: List<TimetablePeriod>): JSONObject {
        val lessonsObj = JSONObject()
        for (period in periods) {
            val dayLabel = DAY_KEY_PREFIXES.firstOrNull { it.first == period.dayOfWeek }?.second ?: continue
            if (period.periodIndex <= 0 || period.isBreakOrLunch) continue
            val cleanSubject = FacultyDatabase.normalizeSubjectName(period.subject)
            val cleanTeacher = FacultyDatabase.normalizeTeacherName(period.teacher)
            if (cleanSubject.isBlank() && cleanTeacher.isBlank()) continue

            val slotObj = JSONObject().apply {
                put("subject", cleanSubject)
                if (cleanTeacher.isNotBlank()) put("teacher", cleanTeacher)
            }
            lessonsObj.put("$dayLabel-${period.periodIndex}", slotObj)
        }
        return lessonsObj
    }

    fun lessonsJsonToPeriods(lessons: Map<String, CloudLessonSlot>): List<TimetablePeriod> {
        val result = mutableListOf<TimetablePeriod>()
        for ((day, dayPrefix) in DAY_KEY_PREFIXES) {
            val maxPeriods = SchoolSchedule.getPeriodCountForDay(day)
            for (pIdx in 1..maxPeriods) {
                val times = SchoolSchedule.getStandardSlotTimes(day, pIdx) ?: continue
                val keyVariants = listOf(
                    "$dayPrefix-$pIdx",
                    "${dayPrefix.lowercase(Locale.ENGLISH)}-$pIdx",
                    "${day.name}_P$pIdx"
                )
                val matchedSlot = keyVariants.firstNotNullOfOrNull { lessons[it] }
                result.add(
                    TimetablePeriod(
                        id = "${day.name}_P$pIdx",
                        dayOfWeek = day,
                        periodIndex = pIdx,
                        subject = matchedSlot?.subject ?: "",
                        teacher = matchedSlot?.teacher ?: "",
                        room = "",
                        startTime = times.first,
                        endTime = times.second
                    )
                )
            }
        }
        return result
    }

    fun buildCloudEntryJson(
        code: String,
        profile: UserProfile,
        periods: List<TimetablePeriod>,
        nowMs: Long = System.currentTimeMillis(),
        expiresAt: Long = getNextFridayExpiryMs(nowMs)
    ): JSONObject {
        val normalizedCode = normalizeSyncCode(code)
        val validHouse = VALID_HOUSES.firstOrNull { it.equals(profile.house.trim(), ignoreCase = true) } ?: "Devon"
        val validYear = if (VALID_YEARS.contains(profile.year.trim().uppercase(Locale.ENGLISH))) {
            profile.year.trim().uppercase(Locale.ENGLISH)
        } else {
            "S1"
        }

        val resolvedAvatarType = when (profile.avatarType) {
            "custom" -> if (profile.avatarDataUrl.isNotBlank() && profile.avatarDataUrl.length <= MAX_INLINE_AVATAR_LENGTH) "custom" else "initials"
            "emoji" -> if (profile.avatarEmoji.isNotBlank()) "emoji" else "initials"
            "house" -> "house"
            else -> "initials"
        }
        val resolvedAvatar = when (resolvedAvatarType) {
            "custom" -> profile.avatarDataUrl
            "emoji" -> profile.avatarEmoji
            else -> ""
        }

        val profileObj = JSONObject().apply {
            put("name", profile.name.trim())
            put("year", validYear)
            put("house", validHouse)
            put("className", profile.className.trim())
            put("avatarType", resolvedAvatarType)
            if (resolvedAvatar.isNotBlank()) put("avatar", resolvedAvatar)
            if (profile.avatarColor.isNotBlank()) put("avatarColor", profile.avatarColor)
        }

        return JSONObject().apply {
            put("code", normalizedCode)
            put("displayCode", normalizedCode)
            put("createdAt", nowMs)
            put("updatedAt", nowMs)
            put("expiresAt", expiresAt)
            put("profile", profileObj)
            put("lessons", periodsToLessonsJson(periods))
            put("fromPreset", false)
            put("source", "android")
        }
    }

    fun loadActiveMeta(context: Context): ActiveCloudSyncMeta? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val code = prefs.getString(KEY_SYNC_CODE, null)?.trim().orEmpty()
        val expiresAt = prefs.getLong(KEY_SYNC_EXPIRES_AT, -1L)
        if (code.isEmpty() || expiresAt <= System.currentTimeMillis()) {
            if (code.isNotEmpty()) clearActiveMeta(context)
            return null
        }
        return ActiveCloudSyncMeta(
            code = code,
            expiresAt = expiresAt,
            uploadedAt = prefs.getLong(KEY_SYNC_UPDATED_AT, System.currentTimeMillis()),
            pulledFromCode = prefs.getBoolean(KEY_SYNC_PULLED_FROM_CODE, false)
        )
    }

    fun saveActiveMeta(context: Context, meta: ActiveCloudSyncMeta?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (meta == null) {
            clearActiveMeta(context)
        } else {
            prefs.edit()
                .putString(KEY_SYNC_CODE, meta.code)
                .putLong(KEY_SYNC_EXPIRES_AT, meta.expiresAt)
                .putLong(KEY_SYNC_UPDATED_AT, meta.uploadedAt)
                .putBoolean(KEY_SYNC_PULLED_FROM_CODE, meta.pulledFromCode)
                .apply()
        }
    }

    fun clearActiveMeta(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_SYNC_CODE)
            .remove(KEY_SYNC_EXPIRES_AT)
            .remove(KEY_SYNC_UPDATED_AT)
            .remove(KEY_SYNC_PULLED_FROM_CODE)
            .apply()
    }

    private fun httpGetJson(): Pair<Int, JSONObject?> {
        val conn = (URL(NPOINT_SYNC_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }
        return try {
            val code = conn.responseCode
            if (code in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use {
                    it.readText()
                }
                val parsed = if (body.isBlank()) JSONObject() else JSONObject(body)
                code to parsed
            } else {
                code to null
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun httpPostJson(doc: JSONObject): Int {
        val conn = (URL(NPOINT_SYNC_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 9000
            readTimeout = 9000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(doc.toString())
                writer.flush()
            }
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchTimetableFromCloud(rawCode: String): CloudFetchResult = withContext(Dispatchers.IO) {
        val normalized = normalizeSyncCode(rawCode)
        val alnum = normalized.replace("-", "")
        if (normalized.isEmpty() || alnum.length < 4) {
            return@withContext CloudFetchResult.Error("Enter a sync code with at least 4 letters or numbers.")
        }

        try {
            val (status, rootDoc) = httpGetJson()
            if (rootDoc == null) {
                return@withContext CloudFetchResult.Error("Could not reach lornshill.com sync service (HTTP $status).")
            }

            val nowMs = System.currentTimeMillis()
            val rawSynced = rootDoc.optJSONObject("syncedTimetables")
            val (prunedObj, removedCount) = pruneExpiredEntries(rawSynced, nowMs)

            // Auto-delete expired weekly timetables on the remote provider when detected
            if (removedCount > 0) {
                try {
                    rootDoc.put("syncedTimetables", prunedObj)
                    httpPostJson(rootDoc)
                } catch (_: Exception) {
                    // Best-effort cleanup
                }
            }

            val entryObj = prunedObj.optJSONObject(normalized)
                ?: return@withContext CloudFetchResult.Error(
                    "No active timetable found for \"$normalized\". Check your code or create a new one if last week's expired on Friday."
                )

            val entry = parseCloudEntry(normalized, entryObj, nowMs)
                ?: return@withContext CloudFetchResult.Error(
                    "That code expired after Friday and was removed."
                )

            CloudFetchResult.Success(entry)
        } catch (e: Exception) {
            CloudFetchResult.Error(
                "Could not connect right now (${e.localizedMessage ?: "network error"}). Check your internet connection."
            )
        }
    }

    suspend fun uploadTimetableToCloud(
        context: Context,
        repository: TimetableRepository,
        rawCode: String
    ): CloudUploadResult = withContext(Dispatchers.IO) {
        val validation = validateSyncCode(rawCode)
        if (!validation.valid) {
            return@withContext CloudUploadResult.Error(validation.reason ?: "Invalid sync code.")
        }

        try {
            val (getStatus, rootDoc) = httpGetJson()
            if (rootDoc == null) {
                return@withContext CloudUploadResult.Error("Could not reach lornshill.com sync service (HTTP $getStatus).")
            }

            val nowMs = System.currentTimeMillis()
            val expiresAt = getNextFridayExpiryMs(nowMs)
            val (prunedObj, _) = pruneExpiredEntries(rootDoc.optJSONObject("syncedTimetables"), nowMs)

            val profile = repository.userProfile.value
            val entryJson = buildCloudEntryJson(
                code = validation.normalized,
                profile = profile,
                periods = repository.periods.toList(),
                nowMs = nowMs,
                expiresAt = expiresAt
            )
            prunedObj.put(validation.normalized, entryJson)
            rootDoc.put("syncedTimetables", prunedObj)

            val postStatus = httpPostJson(rootDoc)
            if (postStatus !in 200..299) {
                return@withContext CloudUploadResult.Error("Failed to upload timetable (HTTP $postStatus).")
            }

            saveActiveMeta(
                context = context,
                meta = ActiveCloudSyncMeta(
                    code = validation.normalized,
                    expiresAt = expiresAt,
                    uploadedAt = nowMs,
                    pulledFromCode = false
                )
            )

            val entry = parseCloudEntry(validation.normalized, entryJson, nowMs)
                ?: return@withContext CloudUploadResult.Error("Failed to read back uploaded entry.")

            CloudUploadResult.Success(entry)
        } catch (e: Exception) {
            CloudUploadResult.Error(
                "Network error while uploading (${e.localizedMessage ?: "offline"}). Please try again."
            )
        }
    }

    suspend fun deleteTimetableFromCloud(
        context: Context,
        rawCode: String
    ): Boolean = withContext(Dispatchers.IO) {
        val normalized = normalizeSyncCode(rawCode)
        if (normalized.isEmpty()) return@withContext false
        try {
            val (_, rootDoc) = httpGetJson()
            if (rootDoc == null) return@withContext false

            val nowMs = System.currentTimeMillis()
            val (prunedObj, _) = pruneExpiredEntries(rootDoc.optJSONObject("syncedTimetables"), nowMs)
            prunedObj.remove(normalized)
            rootDoc.put("syncedTimetables", prunedObj)

            val postStatus = httpPostJson(rootDoc)
            if (postStatus in 200..299) {
                val active = loadActiveMeta(context)
                if (active != null && active.code == normalized) {
                    clearActiveMeta(context)
                }
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Imports a fetched cloud entry into TimetableRepository, saves profile & avatar metadata,
     * reschedules alarms, updates widgets, and triggers Wear OS watch synchronization.
     */
    fun applyCloudEntryToRepository(
        context: Context,
        repository: TimetableRepository,
        entry: CloudTimetableEntry,
        markOnboardingComplete: Boolean = true
    ): Int {
        val ctx = context.applicationContext
        val current = repository.userProfile.value

        val updatedProfile = UserProfile(
            name = entry.name.ifBlank { current.name },
            year = entry.year.ifBlank { current.year },
            house = entry.house.ifBlank { current.house },
            className = entry.className.ifBlank { current.className },
            completedOnboarding = if (markOnboardingComplete) true else current.completedOnboarding,
            avatarEmoji = if (entry.avatarType == "emoji") entry.avatar else current.avatarEmoji.takeIf { entry.avatarType != "initials" } ?: "",
            avatarType = entry.avatarType.ifBlank { "initials" },
            avatarColor = entry.avatarColor,
            avatarDataUrl = if (entry.avatarType == "custom" && entry.avatar.startsWith("data:image")) entry.avatar else ""
        )
        repository.saveUserProfile(updatedProfile)

        val mappedPeriods = lessonsJsonToPeriods(entry.lessons)
        repository.replaceAllPeriods(mappedPeriods)

        saveActiveMeta(
            context = ctx,
            meta = ActiveCloudSyncMeta(
                code = entry.code,
                expiresAt = entry.expiresAt,
                uploadedAt = entry.updatedAt,
                pulledFromCode = true
            )
        )

        try {
            TimetableNotificationScheduler.scheduleAll(ctx, repository)
        } catch (_: Exception) {
        }
        try {
            MobileWearableSyncManager.syncAsync(ctx, repository)
        } catch (_: Exception) {
        }
        try {
            TimetableWidgetProvider.updateAllWidgets(ctx)
        } catch (_: Exception) {
        }

        return mappedPeriods.count { it.isAssigned }
    }
}
