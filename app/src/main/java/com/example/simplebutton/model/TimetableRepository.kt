package com.example.simplebutton.model

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationManagerCompat
import com.example.simplebutton.notifications.SchoolGeofenceManager
import com.example.simplebutton.notifications.TimetableNotificationScheduler
import com.example.simplebutton.widget.TimetableWidgetProvider
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class TimetableRepository(context: Context? = null) {

    private val appContext = context?.applicationContext
    private val prefs = context?.getSharedPreferences("lornshill_timetable_prefs", Context.MODE_PRIVATE)

    // Observable periods list
    val periods = mutableStateListOf<TimetablePeriod>()

    // Simulation overrides for testing
    val simulatedTime = mutableStateOf<LocalTime?>(null)
    val simulatedDay = mutableStateOf<DayOfWeek?>(null)

    // User Profile state
    val userProfile = mutableStateOf(
        UserProfile(
            name = prefs?.getString("student_name", "") ?: "",
            year = prefs?.getString("student_year", "S1") ?: "S1",
            house = prefs?.getString("student_house", "Devon") ?: "Devon",
            className = prefs?.getString("student_class", "") ?: "",
            completedOnboarding = prefs?.getBoolean("completed_onboarding", false) ?: false,
            avatarEmoji = prefs?.getString("student_avatar_emoji", "") ?: "",
            avatarType = prefs?.getString("student_avatar_type", "initials") ?: "initials",
            avatarColor = prefs?.getString("student_avatar_color", "") ?: "",
            avatarDataUrl = prefs?.getString("student_avatar_data_url", "") ?: ""
        )
    )

    // Notification Settings
    val notificationsEnabled = mutableStateOf(prefs?.getBoolean("notifications_enabled", true) ?: true)

    fun setNotificationsEnabled(enabled: Boolean) {
        notificationsEnabled.value = enabled
        prefs?.edit()?.putBoolean("notifications_enabled", enabled)?.apply()
    }

    // Off School Mode: temporarily disables period and daily brief alerts
    val offSchoolModeEnabled = mutableStateOf(prefs?.getBoolean("off_school_mode_enabled", false) ?: false)

    fun setOffSchoolModeEnabled(enabled: Boolean) {
        offSchoolModeEnabled.value = enabled
        if (!enabled) {
            autoOffSchoolActive.value = false
            autoOffSchoolDate.value = ""
            pendingAttendancePrompt.value = false
        } else {
            pendingAttendancePrompt.value = false
        }
        prefs?.edit()?.apply {
            putBoolean("off_school_mode_enabled", enabled)
            putBoolean("pending_attendance_prompt", false)
            if (!enabled) {
                putBoolean("auto_off_school_active", false)
                putString("auto_off_school_date", "")
            }
            apply()
        }
        if (enabled && appContext != null) {
            try {
                val nm = NotificationManagerCompat.from(appContext)
                nm.cancel(1001) // NOTIFICATION_ID_PERIOD
                nm.cancel(1002) // NOTIFICATION_ID_BRIEF
                nm.cancel(1003) // NOTIFICATION_ID_VICINITY_STATUS
            } catch (_: Exception) {}
        }
    }

    /**
     * Completely turns off Off School Mode (clearing both manual and vicinity auto-active states)
     * and ensures scheduled notification alarms are restored if notifications are enabled.
     */
    fun turnOffOffSchoolMode(context: Context? = null) {
        offSchoolModeEnabled.value = false
        autoOffSchoolActive.value = false
        autoOffSchoolDate.value = ""
        pendingAttendancePrompt.value = false
        attendancePromptSentDate.value = ""
        attendanceConfirmedYesDate.value = ""
        prefs?.edit()?.apply {
            putBoolean("off_school_mode_enabled", false)
            putBoolean("auto_off_school_active", false)
            putString("auto_off_school_date", "")
            putBoolean("pending_attendance_prompt", false)
            putString("attendance_prompt_sent_date", "")
            putString("attendance_confirmed_yes_date", "")
            apply()
        }
        val targetContext = context ?: appContext
        if (targetContext != null) {
            try {
                NotificationManagerCompat.from(targetContext).cancel(1003) // NOTIFICATION_ID_VICINITY_STATUS
            } catch (_: Exception) {}
        }
        if (notificationsEnabled.value && targetContext != null) {
            try {
                TimetableNotificationScheduler.scheduleAll(targetContext, this)
            } catch (_: Exception) {}
        }
    }

    // School Vicinity Checker: smart location check before each period
    val schoolVicinityCheckEnabled = mutableStateOf(prefs?.getBoolean("school_vicinity_check_enabled", false) ?: false)

    fun setSchoolVicinityCheckEnabled(enabled: Boolean) {
        schoolVicinityCheckEnabled.value = enabled
        prefs?.edit()?.putBoolean("school_vicinity_check_enabled", enabled)?.apply()
    }

    // Auto-disabled state from vicinity check (device was detected outside school grounds)
    val autoOffSchoolActive = mutableStateOf(prefs?.getBoolean("auto_off_school_active", false) ?: false)
    val autoOffSchoolDate = mutableStateOf(prefs?.getString("auto_off_school_date", "") ?: "")

    // Period 1 "Are you going to school?" prompt state
    val pendingAttendancePrompt = mutableStateOf(prefs?.getBoolean("pending_attendance_prompt", false) ?: false)
    val attendancePromptSentDate = mutableStateOf(prefs?.getString("attendance_prompt_sent_date", "") ?: "")
    val attendanceConfirmedYesDate = mutableStateOf(prefs?.getString("attendance_confirmed_yes_date", "") ?: "")

    fun setAutoOffSchoolActive(active: Boolean) {
        autoOffSchoolActive.value = active
        if (!active) {
            autoOffSchoolDate.value = ""
        }
        prefs?.edit()?.apply {
            putBoolean("auto_off_school_active", active)
            if (!active) {
                putString("auto_off_school_date", "")
            }
            apply()
        }
    }

    fun isAttendancePromptActiveToday(todayIso: String = LocalDate.now().toString()): Boolean {
        return pendingAttendancePrompt.value &&
            attendancePromptSentDate.value == todayIso &&
            !offSchoolModeEnabled.value &&
            !autoOffSchoolActive.value
    }

    val isEffectiveOffSchoolMode: Boolean
        get() = offSchoolModeEnabled.value || (schoolVicinityCheckEnabled.value && autoOffSchoolActive.value)

    // Last vicinity check timestamp, distance, and diagnostic source info
    val lastVicinityCheckTime = mutableStateOf(prefs?.getLong("last_vicinity_check_time", 0L) ?: 0L)
    val lastVicinityUnavailableTime = mutableStateOf(prefs?.getLong("last_vicinity_unavailable_time", 0L) ?: 0L)
    val lastVicinityCheckDistance = mutableStateOf(prefs?.getFloat("last_vicinity_check_distance", -1f) ?: -1f)
    val lastVicinityCheckAtSchool = mutableStateOf(prefs?.getBoolean("last_vicinity_check_at_school", true) ?: true)
    val lastVicinityCheckSource = mutableStateOf(prefs?.getString("last_vicinity_check_source", "") ?: "")
    val lastGeofenceTransitionTime = mutableStateOf(prefs?.getLong("last_geofence_transition_time", 0L) ?: 0L)

    /**
     * Records a passive vicinity observation (e.g. from onResume, boot, Settings Check Now, or pre-check).
     * If at school, clears any pending P1 attendance prompt and Day-1 auto off-school mode (never manual lock).
     * If away, updates telemetry only without prematurely activating Day-1 Out Of School mode.
     */
    fun recordVicinityObservation(
        atSchool: Boolean,
        distanceMeters: Float,
        timestamp: Long = System.currentTimeMillis(),
        source: String = ""
    ) {
        recordVicinityCheckResult(
            atSchool = atSchool,
            distanceMeters = distanceMeters,
            timestamp = timestamp,
            source = source,
            updateAutoOffSchool = false
        )
    }

    fun triggerAttendancePrompt(todayIso: String = LocalDate.now().toString()) {
        pendingAttendancePrompt.value = true
        attendancePromptSentDate.value = todayIso
        prefs?.edit()?.apply {
            putBoolean("pending_attendance_prompt", true)
            putString("attendance_prompt_sent_date", todayIso)
            apply()
        }
    }

    fun confirmGoingToSchoolToday(todayIso: String = LocalDate.now().toString()) {
        pendingAttendancePrompt.value = false
        attendanceConfirmedYesDate.value = todayIso
        prefs?.edit()?.apply {
            putBoolean("pending_attendance_prompt", false)
            putString("attendance_confirmed_yes_date", todayIso)
            apply()
        }
        if (appContext != null) {
            try {
                NotificationManagerCompat.from(appContext).cancel(1003) // NOTIFICATION_ID_VICINITY_STATUS
            } catch (_: Exception) {}
        }
    }

    fun confirmNotGoingToSchoolToday(todayIso: String = LocalDate.now().toString()) {
        pendingAttendancePrompt.value = false
        autoOffSchoolActive.value = true
        autoOffSchoolDate.value = todayIso
        prefs?.edit()?.apply {
            putBoolean("pending_attendance_prompt", false)
            putBoolean("auto_off_school_active", true)
            putString("auto_off_school_date", todayIso)
            apply()
        }
        if (appContext != null) {
            try {
                val nm = NotificationManagerCompat.from(appContext)
                nm.cancel(1001) // NOTIFICATION_ID_PERIOD
                nm.cancel(1003) // NOTIFICATION_ID_VICINITY_STATUS
            } catch (_: Exception) {}
        }
    }

    fun enterAutoOutOfSchoolMode(todayIso: String = LocalDate.now().toString()) {
        pendingAttendancePrompt.value = false
        autoOffSchoolActive.value = true
        autoOffSchoolDate.value = todayIso
        prefs?.edit()?.apply {
            putBoolean("pending_attendance_prompt", false)
            putBoolean("auto_off_school_active", true)
            putString("auto_off_school_date", todayIso)
            apply()
        }
        if (appContext != null) {
            try {
                NotificationManagerCompat.from(appContext).cancel(1001) // NOTIFICATION_ID_PERIOD
            } catch (_: Exception) {}
        }
    }

    /**
     * Escalates Day-2+ Out Of School into locked manual Off School Mode.
     * Does NOT cancel notification ID 1003 so the caller can post the final Day-2 notice on 1003.
     */
    fun escalateToManualOffSchoolMode() {
        offSchoolModeEnabled.value = true
        autoOffSchoolActive.value = false
        autoOffSchoolDate.value = ""
        pendingAttendancePrompt.value = false
        prefs?.edit()?.apply {
            putBoolean("off_school_mode_enabled", true)
            putBoolean("auto_off_school_active", false)
            putString("auto_off_school_date", "")
            putBoolean("pending_attendance_prompt", false)
            apply()
        }
        if (appContext != null) {
            try {
                val nm = NotificationManagerCompat.from(appContext)
                nm.cancel(1001) // NOTIFICATION_ID_PERIOD
                nm.cancel(1002) // NOTIFICATION_ID_BRIEF
            } catch (_: Exception) {}
        }
    }

    fun recordVicinityCheckResult(
        atSchool: Boolean,
        distanceMeters: Float,
        timestamp: Long = System.currentTimeMillis(),
        source: String = "",
        updateAutoOffSchool: Boolean = true
    ) {
        lastVicinityCheckAtSchool.value = atSchool
        lastVicinityCheckDistance.value = distanceMeters
        lastVicinityCheckTime.value = timestamp
        if (source.isNotBlank()) {
            lastVicinityCheckSource.value = source
        }

        val editor = prefs?.edit()
        editor?.putBoolean("last_vicinity_check_at_school", atSchool)
        editor?.putFloat("last_vicinity_check_distance", distanceMeters)
        editor?.putLong("last_vicinity_check_time", timestamp)
        if (source.isNotBlank()) {
            editor?.putString("last_vicinity_check_source", source)
        }

        if (atSchool) {
            pendingAttendancePrompt.value = false
            editor?.putBoolean("pending_attendance_prompt", false)
            if (appContext != null) {
                try {
                    NotificationManagerCompat.from(appContext).cancel(1003) // NOTIFICATION_ID_VICINITY_STATUS
                } catch (_: Exception) {}
            }
            if (!offSchoolModeEnabled.value) {
                autoOffSchoolActive.value = false
                autoOffSchoolDate.value = ""
                editor?.putBoolean("auto_off_school_active", false)
                editor?.putString("auto_off_school_date", "")
            }
        } else if (updateAutoOffSchool) {
            autoOffSchoolActive.value = true
            if (autoOffSchoolDate.value.isBlank()) {
                val todayIso = LocalDate.now().toString()
                autoOffSchoolDate.value = todayIso
                editor?.putString("auto_off_school_date", todayIso)
            }
            editor?.putBoolean("auto_off_school_active", true)
            if (appContext != null) {
                try {
                    val nm = NotificationManagerCompat.from(appContext)
                    nm.cancel(1001) // NOTIFICATION_ID_PERIOD
                } catch (_: Exception) {}
            }
        }

        editor?.apply()
    }

    fun recordVicinityUnavailable(source: String, timestamp: Long = System.currentTimeMillis()) {
        lastVicinityCheckSource.value = source
        lastVicinityUnavailableTime.value = timestamp
        lastVicinityCheckTime.value = lastVicinityCheckTime.value // Preserve last verified check timestamp
        prefs?.edit()?.apply {
            putString("last_vicinity_check_source", source)
            putLong("last_vicinity_unavailable_time", timestamp)
            apply()
        }
    }

    fun recordGeofenceTransition(
        atSchool: Boolean,
        distanceMeters: Float,
        timestamp: Long = System.currentTimeMillis(),
        source: String,
        updateAutoOffSchool: Boolean = false
    ) {
        lastGeofenceTransitionTime.value = timestamp
        prefs?.edit()?.putLong("last_geofence_transition_time", timestamp)?.apply()
        recordVicinityCheckResult(
            atSchool = atSchool,
            distanceMeters = distanceMeters,
            timestamp = timestamp,
            source = source,
            updateAutoOffSchool = updateAutoOffSchool
        )
    }

    fun refreshOffSchoolAndVicinityState() {
        val p = prefs ?: return
        offSchoolModeEnabled.value = p.getBoolean("off_school_mode_enabled", false)
        schoolVicinityCheckEnabled.value = p.getBoolean("school_vicinity_check_enabled", false)
        autoOffSchoolActive.value = p.getBoolean("auto_off_school_active", false)
        autoOffSchoolDate.value = p.getString("auto_off_school_date", "") ?: ""
        pendingAttendancePrompt.value = p.getBoolean("pending_attendance_prompt", false)
        attendancePromptSentDate.value = p.getString("attendance_prompt_sent_date", "") ?: ""
        attendanceConfirmedYesDate.value = p.getString("attendance_confirmed_yes_date", "") ?: ""
        lastVicinityCheckTime.value = p.getLong("last_vicinity_check_time", 0L)
        lastVicinityUnavailableTime.value = p.getLong("last_vicinity_unavailable_time", 0L)
        lastVicinityCheckDistance.value = p.getFloat("last_vicinity_check_distance", -1f)
        lastVicinityCheckAtSchool.value = p.getBoolean("last_vicinity_check_at_school", true)
        lastVicinityCheckSource.value = p.getString("last_vicinity_check_source", "") ?: ""
        lastGeofenceTransitionTime.value = p.getLong("last_geofence_transition_time", 0L)
        simulatedLocation.value = loadSimulatedLocation(p)
    }

    private fun loadSimulatedLocation(p: SharedPreferences?): Pair<Double, Double>? {
        if (p == null || !p.getBoolean("sim_loc_enabled", false)) return null
        val latBits = p.getLong("sim_loc_lat_bits", 0L)
        val lngBits = p.getLong("sim_loc_lng_bits", 0L)
        return Pair(Double.fromBits(latBits), Double.fromBits(lngBits))
    }

    // Keep strong reference because SharedPreferences holds listeners weakly
    private val prefsChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == "off_school_mode_enabled" ||
            key == "school_vicinity_check_enabled" ||
            key == "auto_off_school_active" ||
            key == "auto_off_school_date" ||
            key == "pending_attendance_prompt" ||
            key == "attendance_prompt_sent_date" ||
            key == "attendance_confirmed_yes_date" ||
            key == "last_vicinity_check_time" ||
            key == "last_vicinity_unavailable_time" ||
            key == "last_vicinity_check_distance" ||
            key == "last_vicinity_check_at_school" ||
            key == "last_vicinity_check_source" ||
            key == "last_geofence_transition_time" ||
            key == "sim_loc_enabled" ||
            key == "sim_loc_lat_bits" ||
            key == "sim_loc_lng_bits"
        ) {
            Handler(Looper.getMainLooper()).post {
                refreshOffSchoolAndVicinityState()
            }
        }
    }

    // Location Simulation override for testing/QA (latitude to longitude), persisted for background receivers
    val simulatedLocation = mutableStateOf<Pair<Double, Double>?>(loadSimulatedLocation(prefs))

    fun setSimulatedLocation(lat: Double?, lng: Double?) {
        if (lat != null && lng != null) {
            simulatedLocation.value = Pair(lat, lng)
            prefs?.edit()?.apply {
                putBoolean("sim_loc_enabled", true)
                putLong("sim_loc_lat_bits", lat.toRawBits())
                putLong("sim_loc_lng_bits", lng.toRawBits())
                apply()
            }
        } else {
            simulatedLocation.value = null
            prefs?.edit()?.apply {
                putBoolean("sim_loc_enabled", false)
                remove("sim_loc_lat_bits")
                remove("sim_loc_lng_bits")
                apply()
            }
        }
    }

    // Daily Brief Settings
    val dailyBriefEnabled = mutableStateOf(prefs?.getBoolean("daily_brief_enabled", true) ?: true)
    val dailyBriefStartHour = mutableStateOf(prefs?.getInt("daily_brief_start_hour", 7) ?: 7)
    val dailyBriefStartMin = mutableStateOf(prefs?.getInt("daily_brief_start_min", 30) ?: 30)
    val dailyBriefEndHour = mutableStateOf(prefs?.getInt("daily_brief_end_hour", 8) ?: 8)
    val dailyBriefEndMin = mutableStateOf(prefs?.getInt("daily_brief_end_min", 55) ?: 55)
    val forceDailyBriefPreview = mutableStateOf(false)

    // Theme Mode: "system", "light", "dark"
    val themeMode = mutableStateOf(prefs?.getString("theme_mode", "system") ?: "system")

    fun setThemeMode(mode: String) {
        themeMode.value = mode
        prefs?.edit()?.putString("theme_mode", mode)?.apply()
    }

    val hasTimetable: Boolean
        get() = periods.any { it.isAssigned }

    init {
        loadSavedPeriods()
        FacultyDatabase.init(context)
        prefs?.registerOnSharedPreferenceChangeListener(prefsChangeListener)
    }

    fun saveUserProfile(profile: UserProfile) {
        userProfile.value = profile
        prefs?.edit()?.apply {
            putString("student_name", profile.name)
            putString("student_year", profile.year)
            putString("student_house", profile.house)
            putString("student_class", profile.className)
            putBoolean("completed_onboarding", profile.completedOnboarding)
            putString("student_avatar_emoji", profile.avatarEmoji)
            putString("student_avatar_type", profile.avatarType)
            putString("student_avatar_color", profile.avatarColor)
            putString("student_avatar_data_url", profile.avatarDataUrl)
            apply()
        }
    }

    fun resetOnboarding() {
        val current = userProfile.value
        saveUserProfile(current.copy(completedOnboarding = false))
    }

    fun deleteAllData(context: Context? = null) {
        val ctx = context ?: appContext
        if (ctx != null) {
            try {
                TimetableNotificationScheduler.cancelAll(ctx, this)
                SchoolGeofenceManager.removeGeofence(ctx)
                NotificationManagerCompat.from(ctx).cancelAll()
            } catch (_: Exception) {
                // Ignore if notification manager or permission issue
            }
            FacultyDatabase.resetToDefaults(ctx)
        }

        // Wipe all SharedPreferences for timetable and student profile
        prefs?.edit()?.clear()?.apply()

        // Reset user profile to blank initial state (onboarding incomplete)
        userProfile.value = UserProfile(
            name = "",
            year = "S1",
            house = "Devon",
            className = "",
            completedOnboarding = false
        )

        // Clear timetable back to empty unassigned standard slots
        val clearedSlots = SchoolSchedule.createAllWeeklySlots()
        periods.clear()
        periods.addAll(clearedSlots)

        // Reset Daily Brief settings to defaults
        dailyBriefEnabled.value = true
        notificationsEnabled.value = true
        dailyBriefStartHour.value = 7
        dailyBriefStartMin.value = 30
        dailyBriefEndHour.value = 8
        dailyBriefEndMin.value = 55
        forceDailyBriefPreview.value = false

        // Reset Theme mode to system
        themeMode.value = "system"

        // Reset Off School Mode and Vicinity Checker settings
        offSchoolModeEnabled.value = false
        schoolVicinityCheckEnabled.value = false
        autoOffSchoolActive.value = false
        autoOffSchoolDate.value = ""
        pendingAttendancePrompt.value = false
        attendancePromptSentDate.value = ""
        attendanceConfirmedYesDate.value = ""
        lastVicinityCheckTime.value = 0L
        lastVicinityUnavailableTime.value = 0L
        lastVicinityCheckDistance.value = -1f
        lastVicinityCheckAtSchool.value = true
        lastVicinityCheckSource.value = ""
        lastGeofenceTransitionTime.value = 0L

        // Reset Simulation overrides
        simulatedTime.value = null
        simulatedDay.value = null
        simulatedLocation.value = null

        appContext?.let { TimetableWidgetProvider.updateAllWidgets(it) }
    }


    fun updateDailyBriefSettings(enabled: Boolean, sHour: Int, sMin: Int, eHour: Int, eMin: Int) {
        dailyBriefEnabled.value = enabled
        dailyBriefStartHour.value = sHour
        dailyBriefStartMin.value = sMin
        dailyBriefEndHour.value = eHour
        dailyBriefEndMin.value = eMin

        prefs?.edit()?.apply {
            putBoolean("daily_brief_enabled", enabled)
            putInt("daily_brief_start_hour", sHour)
            putInt("daily_brief_start_min", sMin)
            putInt("daily_brief_end_hour", eHour)
            putInt("daily_brief_end_min", eMin)
            apply()
        }
    }

    fun getDailyBriefStartTime(): LocalTime {
        return LocalTime.of(dailyBriefStartHour.value, dailyBriefStartMin.value)
    }

    fun getDailyBriefEndTime(): LocalTime {
        return LocalTime.of(dailyBriefEndHour.value, dailyBriefEndMin.value)
    }

    fun isDailyBriefActive(): Boolean {
        if (forceDailyBriefPreview.value) return true
        if (!dailyBriefEnabled.value) return false
        val curr = getEffectiveTime()
        return !curr.isBefore(getDailyBriefStartTime()) && curr.isBefore(getDailyBriefEndTime())
    }

    private fun loadSavedPeriods() {
        val standardSlots = SchoolSchedule.createAllWeeklySlots()
            .associateBy { "${it.dayOfWeek.name}_P${it.periodIndex}" }
            .toMutableMap()

        val savedRaw = prefs?.getString("saved_periods_data", null)
        val hasSavedData = !savedRaw.isNullOrBlank()

        if (hasSavedData) {
            try {
                savedRaw!!.split(";;;").forEach { entry ->
                    if (entry.isNotBlank()) {
                        val parts = entry.split("|||")
                        if (parts.size >= 6) {
                            val day = DayOfWeek.valueOf(parts[1])
                            val pIdx = parts[2].toIntOrNull() ?: 1
                            val key = "${day.name}_P$pIdx"
                            val stdTimes = SchoolSchedule.getStandardSlotTimes(day, pIdx)
                            if (stdTimes != null) {
                                standardSlots[key] = TimetablePeriod(
                                    id = key,
                                    dayOfWeek = day,
                                    periodIndex = pIdx,
                                    subject = parts[3],
                                    teacher = parts.getOrNull(4) ?: "",
                                    room = "",
                                    startTime = stdTimes.first,
                                    endTime = stdTimes.second
                                )
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Ignore parse errors, fallback to standard slots
            }
        } else {
            // First run: Never use a preset timetable. Keep all slots unassigned.
            // standardSlots already initialized with blank slots via createAllWeeklySlots()
        }

        periods.clear()
        periods.addAll(standardSlots.values.sortedWith(compareBy({ it.dayOfWeek }, { it.periodIndex })))
    }

    private fun persistPeriods() {
        val raw = periods.joinToString(";;;") { p ->
            "${p.id}|||${p.dayOfWeek.name}|||${p.periodIndex}|||${p.subject}|||${p.teacher}|||${p.room}|||${p.startTime}|||${p.endTime}|||${p.isBreakOrLunch}"
        }
        prefs?.edit()?.putString("saved_periods_data", raw)?.apply()
        appContext?.let { TimetableWidgetProvider.updateAllWidgets(it) }
    }

    fun getEffectiveTime(): LocalTime {
        return simulatedTime.value ?: LocalTime.now()
    }

    fun getEffectiveDay(): DayOfWeek {
        return simulatedDay.value ?: LocalDate.now().dayOfWeek
    }

    fun setSimulatedTime(time: LocalTime?, day: DayOfWeek? = null) {
        simulatedTime.value = time
        simulatedDay.value = day
        appContext?.let { TimetableWidgetProvider.updateAllWidgets(it) }
    }

    fun resetSimulation() {
        simulatedTime.value = null
        simulatedDay.value = null
        setSimulatedLocation(null, null)
        appContext?.let { TimetableWidgetProvider.updateAllWidgets(it) }
    }

    fun clearTimetable() {
        // Reset all 31 standard periods to blank unassigned slots (preserving fixed time slots)
        val clearedSlots = SchoolSchedule.createAllWeeklySlots()
        periods.clear()
        periods.addAll(clearedSlots)
        prefs?.edit()?.putBoolean("has_loaded_timetable", false)?.remove("saved_periods_data")?.apply()
        appContext?.let { TimetableWidgetProvider.updateAllWidgets(it) }
    }

    /**
     * Replaces the entire weekly timetable using the provided list of periods while keeping all
     * 31 canonical Lornshill bell slots intact and persisting immediately.
     */
    fun replaceAllPeriods(newPeriods: List<TimetablePeriod>) {
        val standardSlots = SchoolSchedule.createAllWeeklySlots()
            .associateBy { "${it.dayOfWeek.name}_P${it.periodIndex}" }
            .toMutableMap()

        for (period in newPeriods) {
            val stdTimes = SchoolSchedule.getStandardSlotTimes(period.dayOfWeek, period.periodIndex)
                ?: continue
            val key = "${period.dayOfWeek.name}_P${period.periodIndex}"
            standardSlots[key] = period.copy(
                id = key,
                startTime = stdTimes.first,
                endTime = stdTimes.second
            )
        }

        periods.clear()
        periods.addAll(
            standardSlots.values.sortedWith(compareBy({ it.dayOfWeek }, { it.periodIndex }))
        )
        prefs?.edit()?.putBoolean("has_loaded_timetable", true)?.apply()
        persistPeriods()
    }

    fun loadPresetTimetable(savePref: Boolean = true, stageYear: String? = null) {
        val targetStage = stageYear ?: userProfile.value.year
        val presetList = when (FacultyDatabase.getStageCategory(targetStage)) {
            "S1" -> createS1PresetTimetable()
            "S2" -> createS2PresetTimetable()
            else -> createS3PlusPresetTimetable()
        }
        periods.clear()
        periods.addAll(presetList)
        persistPeriods()
        if (savePref) {
            prefs?.edit()?.putBoolean("has_loaded_timetable", true)?.apply()
        }
    }

    fun loadS1Preset(savePref: Boolean = true) = loadPresetTimetable(savePref, "S1")
    fun loadS2Preset(savePref: Boolean = true) = loadPresetTimetable(savePref, "S2")
    fun loadS3PlusPreset(savePref: Boolean = true) = loadPresetTimetable(savePref, "S3+")

    fun loadJaydenPreset(savePref: Boolean = true) {
        val presetList = createJaydenPresetTimetable()
        periods.clear()
        periods.addAll(presetList)
        persistPeriods()
        saveUserProfile(
            UserProfile(
                name = "Jayden Martin Tully",
                year = "S3",
                house = "Ochil",
                className = "3chil",
                completedOnboarding = true
            )
        )
        if (savePref) {
            prefs?.edit()?.putBoolean("has_loaded_timetable", true)?.apply()
        }
    }

    /**
     * Looks up any teacher already assigned to the given subject anywhere else in the timetable.
     * Searches exact matches first, then normalized/abbreviated matches (e.g. Admin <-> Administration).
     */
    fun findDefaultTeacherForSubject(subjectName: String, excludePeriodId: String? = null): String? {
        val clean = subjectName.trim()
        if (clean.isBlank()) return null

        val searchPeriods = periods.filter {
            it.isAssigned &&
            it.teacher.isNotBlank() &&
            (excludePeriodId == null || it.id != excludePeriodId)
        }

        // 1. Exact case-insensitive match
        val exactMatch = searchPeriods.firstOrNull {
            it.subject.trim().equals(clean, ignoreCase = true)
        }
        if (exactMatch != null) return exactMatch.teacher

        // Helper to normalize subject strings for fuzzy/abbreviation matching
        fun normalize(s: String): String = s.lowercase()
            .replace("&", "and")
            .replace(".", "")
            .replace("-", "")
            .replace(" ", "")

        val normTarget = normalize(clean)
        if (normTarget.isBlank()) return null

        // 2. Normalized match or common abbreviations
        val normalizedMatch = searchPeriods.firstOrNull {
            val normExisting = normalize(it.subject)
            normExisting == normTarget ||
            (normTarget.length >= 3 && normExisting.startsWith(normTarget)) ||
            (normExisting.length >= 3 && normTarget.startsWith(normExisting)) ||
            (normTarget.contains("admin") && normExisting.contains("admin")) ||
            (normTarget.contains("math") && normExisting.contains("math")) ||
            (normTarget.contains("graphic") && normExisting.contains("graphic")) ||
            (normTarget.contains("woodwork") && normExisting.contains("woodwork")) ||
            (normTarget.contains("physic") && normExisting.contains("physic")) ||
            (normTarget.contains("geograph") && normExisting.contains("geograph")) ||
            (normTarget.contains("english") && normExisting.contains("english")) ||
            ((normTarget == "pe" || normTarget == "corepe") && (normExisting == "pe" || normExisting == "corepe" || normExisting.contains("physical"))) ||
            ((normTarget == "pse" || normTarget.contains("personalsocial")) && (normExisting == "pse" || normExisting.contains("personalsocial")))
        }

        return normalizedMatch?.teacher
    }

    fun addOrUpdatePeriod(updatedPeriod: TimetablePeriod) {
        val index = periods.indexOfFirst {
            it.id == updatedPeriod.id || (it.dayOfWeek == updatedPeriod.dayOfWeek && it.periodIndex == updatedPeriod.periodIndex)
        }
        val stdTimes = SchoolSchedule.getStandardSlotTimes(updatedPeriod.dayOfWeek, updatedPeriod.periodIndex)
            ?: (updatedPeriod.startTime to updatedPeriod.endTime)

        val standardized = updatedPeriod.copy(
            id = "${updatedPeriod.dayOfWeek.name}_P${updatedPeriod.periodIndex}",
            room = "",
            startTime = stdTimes.first,
            endTime = stdTimes.second
        )

        if (index >= 0) {
            periods[index] = standardized
        } else {
            periods.add(standardized)
        }
        persistPeriods()
    }

    fun deletePeriod(periodId: String) {
        // In standardized locked mode, clearing a period sets its subject/teacher/room empty
        val index = periods.indexOfFirst { it.id == periodId }
        if (index >= 0) {
            val old = periods[index]
            periods[index] = old.copy(subject = "", teacher = "", room = "")
            persistPeriods()
        }
    }

    fun getPeriodsForDay(day: DayOfWeek): List<TimetablePeriod> {
        val count = SchoolSchedule.getPeriodCountForDay(day)
        val dayPeriods = periods.filter { it.dayOfWeek == day }

        // If for any reason periods are missing for this day, ensure all slots exist
        if (dayPeriods.size < count) {
            val standardSlots = SchoolSchedule.createDefaultSlotsForDay(day).toMutableList()
            for (p in dayPeriods) {
                val idx = standardSlots.indexOfFirst { it.periodIndex == p.periodIndex }
                if (idx >= 0) standardSlots[idx] = p
            }
            return standardSlots.sortedBy { it.periodIndex }
        }

        return dayPeriods.sortedBy { it.periodIndex }
    }

    fun getCurrentAndNextPeriod(
        currentTime: LocalTime = getEffectiveTime(),
        currentDay: DayOfWeek = getEffectiveDay()
    ): Pair<TimetablePeriod?, TimetablePeriod?> {
        val todayPeriods = getPeriodsForDay(currentDay).filter { it.isAssigned }
        if (todayPeriods.isEmpty()) return Pair(null, null)

        // Check for period in progress
        val current = todayPeriods.firstOrNull {
            !it.bellStartTime.isAfter(currentTime) && currentTime.isBefore(it.bellEndTime)
        }

        // Find next period
        val next = if (current != null) {
            todayPeriods.firstOrNull { it.bellStartTime.isAfter(current.bellStartTime) && !it.bellStartTime.isBefore(currentTime) }
        } else {
            todayPeriods.firstOrNull { it.bellStartTime.isAfter(currentTime) }
        }

        return Pair(current, next)
    }

    fun getCountdownStatus(period: TimetablePeriod, currentTime: LocalTime = getEffectiveTime()): PeriodCountdownStatus {
        if (!period.bellStartTime.isAfter(currentTime) && currentTime.isBefore(period.bellEndTime)) {
            val remaining = Duration.between(currentTime, period.bellEndTime).toMinutes().coerceAtLeast(1)
            return PeriodCountdownStatus(
                state = PeriodState.IN_PROGRESS,
                minutesDiff = remaining,
                badgeText = "In progress · ${remaining}m left"
            )
        }

        if (currentTime.isBefore(period.bellStartTime)) {
            val minutesUntil = Duration.between(currentTime, period.bellStartTime).toMinutes()
            return when {
                minutesUntil <= 0 -> PeriodCountdownStatus(PeriodState.STARTING_NOW, 0, "Starting now")
                minutesUntil == 1L -> PeriodCountdownStatus(PeriodState.UPCOMING, 1, "Starts in 1 minute")
                minutesUntil < 60 -> PeriodCountdownStatus(PeriodState.UPCOMING, minutesUntil, "Starts in $minutesUntil minutes")
                else -> {
                    val hours = minutesUntil / 60
                    val mins = minutesUntil % 60
                    val text = if (mins == 0L) "Starts in ${hours}h" else "Starts in ${hours}h ${mins}m"
                    PeriodCountdownStatus(PeriodState.UPCOMING, minutesUntil, text)
                }
            }
        }

        return PeriodCountdownStatus(PeriodState.PASSED, 0, "Completed")
    }

    companion object {
        fun createRealisticPresetTimetable(): List<TimetablePeriod> = createS1PresetTimetable()

        fun createS1PresetTimetable(): List<TimetablePeriod> {
            val list = mutableListOf<TimetablePeriod>()
            val days = listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
            )

            for (day in days) {
                val subjects = when (day) {
                    DayOfWeek.MONDAY -> listOf(
                        Triple("Physical Education", "Mr Manuel", "Games Hall"),
                        Triple("Art", "Mrs Hilson", "Art Studio 1"),
                        Triple("English", "Miss Risk", "Room 15"),
                        Triple("Mathematics", "Mr. Blackhall", "Room 10"),
                        Triple("Social Subjects", "Mrs Lawrence", "Room 8"),
                        Triple("French", "Mrs Roy", "Room 4"),
                        Triple("Science", "Mrs Imrie-Paterson", "Lab 1")
                    )
                    DayOfWeek.TUESDAY -> listOf(
                        Triple("Digital Technologies", "Miss MacDonald", "IT Suite 1"),
                        Triple("Mathematics", "Mr. Blackhall", "Room 10"),
                        Triple("English", "Miss Tait", "Room 15"),
                        Triple("Home Economics", "Miss Smith", "HE Kitchen 1"),
                        Triple("Social Subjects", "Mrs Lawrence", "Room 8"),
                        Triple("Personal & Social Education", "Mrs Dixon", "Guidance Base")
                    )
                    DayOfWeek.WEDNESDAY -> listOf(
                        Triple("English", "Miss Tait", "Room 15"),
                        Triple("Mathematics", "Mr. Blackhall", "Room 10"),
                        Triple("Science", "Mrs Imrie-Paterson", "Lab 1"),
                        Triple("Design & Technology", "Mr Mercer", "Tech Workshop 1"),
                        Triple("Social Subjects", "Mrs O'Donnell", "Room 14"),
                        Triple("Physical Education", "Mr Manuel", "Games Hall")
                    )
                    DayOfWeek.THURSDAY -> listOf(
                        Triple("Mathematics", "Mr. Blackhall", "Room 10"),
                        Triple("Music", "C Bennett", "Music Room 1"),
                        Triple("Social Subjects", "Mrs O'Donnell", "Room 14"),
                        Triple("English", "Miss Risk", "Room 15"),
                        Triple("French", "Mrs Roy", "Room 5"),
                        Triple("Digital Technologies", "Miss MacDonald", "IT Suite 1")
                    )
                    DayOfWeek.FRIDAY -> listOf(
                        Triple("Creative", "Mrs Watson", "Art Studio 1"),
                        Triple("English", "Miss Tait", "Room 15"),
                        Triple("Science", "Mrs Imrie-Paterson", "Lab 1"),
                        Triple("Social Subjects", "Mrs O'Donnell", "Room 14"),
                        Triple("Mathematics", "Mr. Blackhall", "Room 10"),
                        Triple("Physical Education", "Mr Manuel", "Games Hall")
                    )
                    else -> emptyList()
                }

                subjects.forEachIndexed { idx, (sub, teach, rm) ->
                    val times = SchoolSchedule.getStandardSlotTimes(day, idx + 1) ?: return@forEachIndexed
                    list.add(
                        TimetablePeriod(
                            id = "${day.name}_P${idx + 1}",
                            dayOfWeek = day,
                            periodIndex = idx + 1,
                            subject = sub,
                            teacher = teach,
                            room = "",
                            startTime = times.first,
                            endTime = times.second
                        )
                    )
                }
            }
            return list
        }

        fun createS2PresetTimetable(): List<TimetablePeriod> {
            val list = mutableListOf<TimetablePeriod>()
            val days = listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
            )

            for (day in days) {
                val subjects = when (day) {
                    DayOfWeek.MONDAY -> listOf(
                        Triple("Digital Technologies", "Ms McCulloch", "IT Suite 1"),
                        Triple("Home Economics", "Miss Francis", "HE Kitchen 1"),
                        Triple("Social Subjects", "Mrs Lawrence", "Room 8"),
                        Triple("English", "Mr Ryder", "Room 15"),
                        Triple("Mathematics", "Mr Edgar", "Room 10"),
                        Triple("Physical Education", "Mr Harvey", "Games Hall"),
                        Triple("Design & Technology", "Mr Steel", "Tech Workshop 1")
                    )
                    DayOfWeek.TUESDAY -> listOf(
                        Triple("Science", "Mrs Whitecross", "Lab 1"),
                        Triple("Design & Technology", "Mr Steel", "Tech Workshop 1"),
                        Triple("English", "Mr Ryder", "Room 15"),
                        Triple("Mathematics", "Mr Edgar", "Room 10"),
                        Triple("Social Subjects", "Mr Simpson", "Room 18"),
                        Triple("French", "Mrs Roy", "Room 5")
                    )
                    DayOfWeek.WEDNESDAY -> listOf(
                        Triple("English", "Mr Ryder", "Room 15"),
                        Triple("Personal & Social Education", "Mr Rennie", "Guidance Base"),
                        Triple("Mathematics", "Mr Edgar", "Room 10"),
                        Triple("Social Subjects", "Mr Simpson", "Room 18"),
                        Triple("Art", "Mrs Hilson", "Art Studio 1"),
                        Triple("Science", "Mrs Whitecross", "Lab 1")
                    )
                    DayOfWeek.THURSDAY -> listOf(
                        Triple("Social Subjects", "Mrs Lawrence", "Room 8"),
                        Triple("Music", "C Bennett", "Music Room 1"),
                        Triple("Digital Technologies", "Ms McCulloch", "IT Suite 1"),
                        Triple("Mathematics", "Mr Edgar", "Room 10"),
                        Triple("English", "Mr Ryder", "Room 15"),
                        Triple("Physical Education", "Mr Hillis", "Games Hall")
                    )
                    DayOfWeek.FRIDAY -> listOf(
                        Triple("Science", "Mr Thomas", "Lab 2"),
                        Triple("English", "Mr Ryder", "Room 15"),
                        Triple("French", "Mrs Roy", "Room 4"),
                        Triple("Social Subjects", "Mr Simpson", "Room 18"),
                        Triple("Mathematics", "Mr Edgar", "Room 10"),
                        Triple("Physical Education", "Mr Hillis", "Games Hall")
                    )
                    else -> emptyList()
                }

                subjects.forEachIndexed { idx, (sub, teach, rm) ->
                    val times = SchoolSchedule.getStandardSlotTimes(day, idx + 1) ?: return@forEachIndexed
                    list.add(
                        TimetablePeriod(
                            id = "${day.name}_P${idx + 1}",
                            dayOfWeek = day,
                            periodIndex = idx + 1,
                            subject = sub,
                            teacher = teach,
                            room = "",
                            startTime = times.first,
                            endTime = times.second
                        )
                    )
                }
            }
            return list
        }

        fun createS3PlusPresetTimetable(): List<TimetablePeriod> {
            val list = mutableListOf<TimetablePeriod>()
            val days = listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
            )

            for (day in days) {
                val subjects = when (day) {
                    DayOfWeek.MONDAY -> listOf(
                        Triple("Mathematics", "A Wright", "Room 10"),
                        Triple("English", "Miss Risk", "Room 15"),
                        Triple("Biology", "Mrs Imrie-Paterson", "Lab 1"),
                        Triple("Design & Manufacture", "Mr Steel", "Tech Workshop 1"),
                        Triple("History", "D Scruton", "Room 14"),
                        Triple("Core P.E", "Mr Manuel", "Games Hall"),
                        Triple("Art & Design", "Mrs Hilson", "Art Studio 1")
                    )
                    DayOfWeek.TUESDAY -> listOf(
                        Triple("English", "Miss Risk", "Room 15"),
                        Triple("Chemistry", "R Richards", "Lab 2"),
                        Triple("Computing Science", "Miss MacDonald", "IT Suite 1"),
                        Triple("Mathematics", "A Wright", "Room 10"),
                        Triple("Modern Studies", "Mrs Lawrence", "Room 8"),
                        Triple("Spanish", "Mrs Roy", "Room 5")
                    )
                    DayOfWeek.WEDNESDAY -> listOf(
                        Triple("Graphic Communication", "Mr Mercer", "Graphic Studio"),
                        Triple("Mathematics", "A Wright", "Room 10"),
                        Triple("Physics", "Z Thomas", "Lab 3"),
                        Triple("Criminology", "Mr Simpson", "Room 18"),
                        Triple("Core P.E", "Mr Harvey", "Games Hall"),
                        Triple("Practical Cookery", "Miss Francis", "HE Kitchen 1")
                    )
                    DayOfWeek.THURSDAY -> listOf(
                        Triple("Biology", "Mrs Imrie-Paterson", "Lab 1"),
                        Triple("Music", "C Bennett", "Music Room 1"),
                        Triple("Geography", "G Lawrence", "Room 8"),
                        Triple("Mathematics", "A Wright", "Room 10"),
                        Triple("English", "Miss Risk", "Room 15"),
                        Triple("Cyber Security", "Ms McCulloch", "IT Suite 2")
                    )
                    DayOfWeek.FRIDAY -> listOf(
                        Triple("French", "Mrs Roy", "Room 4"),
                        Triple("Personal & Social Education", "Mr Rennie", "Guidance Base"),
                        Triple("Mathematics", "A Wright", "Room 10"),
                        Triple("Chemistry", "R Richards", "Lab 2"),
                        Triple("English", "Miss Risk", "Room 15"),
                        Triple("Team Sports", "Mr Hillis", "Games Hall")
                    )
                    else -> emptyList()
                }

                subjects.forEachIndexed { idx, (sub, teach, rm) ->
                    val times = SchoolSchedule.getStandardSlotTimes(day, idx + 1) ?: return@forEachIndexed
                    list.add(
                        TimetablePeriod(
                            id = "${day.name}_P${idx + 1}",
                            dayOfWeek = day,
                            periodIndex = idx + 1,
                            subject = sub,
                            teacher = teach,
                            room = "",
                            startTime = times.first,
                            endTime = times.second
                        )
                    )
                }
            }
            return list
        }

        fun createJaydenPresetTimetable(): List<TimetablePeriod> {
            val list = mutableListOf<TimetablePeriod>()
            val days = listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
            )

            for (day in days) {
                val subjects = when (day) {
                    DayOfWeek.MONDAY -> listOf(
                        Triple("Graphic Communication", "Mr Imlay", "Graphic Studio"),
                        Triple("Chemistry", "Mr Thomas", ""),
                        Triple("Mathematics", "Mrs Young", "Room 10"),
                        Triple("Core P.E", "Mr. Green", "Games Hall"),
                        Triple("Physics", "Mr Munro-Faure", "Lab 1"),
                        Triple("English", "Mr Ryder", "Room 15"),
                        Triple("Geography", "Mrs Lawrence", "Room 8")
                    )
                    DayOfWeek.TUESDAY -> listOf(
                        Triple("Administration & IT", "Ms McCulloch", "IT Suite 1"),
                        Triple("Mathematics", "Mrs Young", "Room 10"),
                        Triple("Geography", "Mrs Lawrence", "Room 8"),
                        Triple("Graphic Communication", "Mr Imlay", "Graphic Studio"),
                        Triple("Chemistry", "Mr Thomas", ""),
                        Triple("English", "Mr Ryder", "Room 15")
                    )
                    DayOfWeek.WEDNESDAY -> listOf(
                        Triple("Administration & IT", "Ms McCulloch", "IT Suite 1"),
                        Triple("Administration & IT", "Ms McCulloch", "IT Suite 1"),
                        Triple("Personal & Social Education", "Mrs Dixon", "Guidance Base"),
                        Triple("Geography", "Mr Ross", "Room 8"),
                        Triple("Physics", "Mr Munro-Faure", "Lab 1"),
                        Triple("Physics", "Mr Munro-Faure", "Lab 1")
                    )
                    DayOfWeek.THURSDAY -> listOf(
                        Triple("Administration & IT", "Ms McCulloch", "IT Suite 1"),
                        Triple("Physics", "Mr Munro-Faure", "Lab 1"),
                        Triple("Mathematics", "Mrs Young", "Room 10"),
                        Triple("Graphic Communication", "Mr Imlay", "Graphic Studio"),
                        Triple("Chemistry", "Mr Thomas", ""),
                        Triple("English", "Mr Ryder", "Room 15")
                    )
                    DayOfWeek.FRIDAY -> listOf(
                        Triple("Geography", "Mrs Lawrence", "Room 8"),
                        Triple("Mathematics", "Mrs Young", "Room 10"),
                        Triple("Chemistry", "Mr Thomas", ""),
                        Triple("English", "Mr Ryder", "Room 15"),
                        Triple("Core P.E", "Mr Hillis", "Games Hall"),
                        Triple("Graphics", "Mr Imlay", "Graphic Studio")
                    )
                    else -> emptyList()
                }

                subjects.forEachIndexed { idx, (sub, teach, rm) ->
                    val times = SchoolSchedule.getStandardSlotTimes(day, idx + 1) ?: return@forEachIndexed
                    list.add(
                        TimetablePeriod(
                            id = "${day.name}_P${idx + 1}",
                            dayOfWeek = day,
                            periodIndex = idx + 1,
                            subject = sub,
                            teacher = teach,
                            room = "",
                            startTime = times.first,
                            endTime = times.second
                        )
                    )
                }
            }
            return list
        }
    }
}
