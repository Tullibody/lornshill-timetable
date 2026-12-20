package com.example.simplebutton.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.simplebutton.AppTab
import com.example.simplebutton.MainActivity
import com.example.simplebutton.model.DailyBriefManager
import com.example.simplebutton.model.TimetableRepository
import com.example.simplebutton.remote.AppUpdateInfo
import com.example.simplebutton.remote.RemoteConfigManager
import android.util.Log
import com.example.simplebutton.wear.MobileWearableSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Tracks whether the user is actively viewing the application in the foreground.
 * Used to suppress redundant system notification popups while the app is already open.
 */
object AppLifecycleTracker {
    @Volatile
    var isAppInForeground: Boolean = false
}

class TimetableNotificationReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_PERIOD_ID = "lornshill_timetable_channel"
        const val CHANNEL_BRIEF_ID = "lornshill_brief_channel"
        const val CHANNEL_VICINITY_ID = "lornshill_vicinity_channel"
        const val CHANNEL_UPDATES_ID = "lornshill_updates_channel"

        const val NOTIFICATION_ID_PERIOD = 1001
        const val NOTIFICATION_ID_BRIEF = 1002
        const val NOTIFICATION_ID_VICINITY_STATUS = 1003
        const val NOTIFICATION_ID_UPDATE = 1004

        const val ACTION_TRIGGER_PERIOD = "com.example.simplebutton.ACTION_TRIGGER_PERIOD"
        const val ACTION_VICINITY_PRECHECK = "com.example.simplebutton.ACTION_VICINITY_PRECHECK"
        const val ACTION_DISMISS_PERIOD = "com.example.simplebutton.ACTION_DISMISS_PERIOD"
        const val ACTION_TRIGGER_BRIEF = "com.example.simplebutton.ACTION_TRIGGER_BRIEF"
        const val ACTION_CHECK_APP_UPDATE = "com.example.simplebutton.ACTION_CHECK_APP_UPDATE"

        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_TEACHER = "extra_teacher"
        const val EXTRA_PERIOD_INDEX = "extra_period_index"
        const val EXTRA_DAY_OF_WEEK = "extra_day_of_week"
        const val EXTRA_START_TIME = "extra_start_time"
        const val EXTRA_TRIGGER_TIME_MILLIS = "extra_trigger_time_millis"
        const val EXTRA_IS_TEST = "extra_is_test"

        fun createNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return

                // 1. Period alerts channel
                val periodChannel = NotificationChannel(
                    CHANNEL_PERIOD_ID,
                    "Period Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Reminders 5 minutes before school classes begin"
                    enableVibration(true)
                }

                // 2. Morning daily brief channel
                val briefChannel = NotificationChannel(
                    CHANNEL_BRIEF_ID,
                    "Morning Daily Brief",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Morning summary of today's schedule, kits, and classes"
                    enableVibration(true)
                }

                // 3. School vicinity / Out Of School mode status channel
                val vicinityChannel = NotificationChannel(
                    CHANNEL_VICINITY_ID,
                    "School Vicinity & Out Of School",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when Out Of School mode activates or attendance confirmation is needed"
                    enableVibration(true)
                }

                // 4. App updates channel (low importance — non-intrusive, not top priority)
                val updatesChannel = NotificationChannel(
                    CHANNEL_UPDATES_ID,
                    "App Updates",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Quiet alerts when a new version of Lornshill Timetable is available"
                }

                notificationManager.createNotificationChannel(periodChannel)
                notificationManager.createNotificationChannel(briefChannel)
                notificationManager.createNotificationChannel(vicinityChannel)
                notificationManager.createNotificationChannel(updatesChannel)
            }
        }

        private fun canPostNotification(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        private fun buildHomeTapPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_TARGET_TAB, AppTab.HOME.name)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun postAttendancePromptNotification(context: Context) {
            createNotificationChannels(context)
            if (!canPostNotification(context)) return
            val builder = NotificationCompat.Builder(context, CHANNEL_VICINITY_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Are you going to school?")
                .setContentText("We're not sure if you're in school based on your location. Open the app to tap Yes or No.")
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("We're not sure if you're in school based on your location. Open the app to tap Yes or No.")
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(buildHomeTapPendingIntent(context, NOTIFICATION_ID_VICINITY_STATUS))
                .setAutoCancel(true)
            try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_VICINITY_STATUS, builder.build())
            } catch (_: SecurityException) {}
        }

        fun postOutOfSchoolModeNotification(context: Context) {
            createNotificationChannels(context)
            if (!canPostNotification(context)) return
            val builder = NotificationCompat.Builder(context, CHANNEL_VICINITY_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Out Of School Mode")
                .setContentText("You aren't in the school vicinity. No period notifications will be sent until you're back at school.")
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("You aren't in the school vicinity. No period notifications will be sent until you're back at school.")
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(buildHomeTapPendingIntent(context, NOTIFICATION_ID_VICINITY_STATUS))
                .setAutoCancel(true)
            try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_VICINITY_STATUS, builder.build())
            } catch (_: SecurityException) {}
        }

        fun postPermanentOffSchoolNotification(context: Context) {
            createNotificationChannels(context)
            if (!canPostNotification(context)) return
            val builder = NotificationCompat.Builder(context, CHANNEL_VICINITY_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Out Of School Mode")
                .setContentText("We won't send you notifications when you're off.")
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("We won't send you notifications when you're off. Manually turn off Off School Mode in the app when you want notifications back.")
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(buildHomeTapPendingIntent(context, NOTIFICATION_ID_VICINITY_STATUS))
                .setAutoCancel(true)
            try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_VICINITY_STATUS, builder.build())
            } catch (_: SecurityException) {}
        }

        fun postAppUpdateNotification(context: Context, updateInfo: AppUpdateInfo): Boolean {
            createNotificationChannels(context)
            if (!canPostNotification(context)) return false

            val versionLabel = updateInfo.latestVersionName.ifBlank { updateInfo.latestVersionCode.toString() }
            val summaryText = updateInfo.whatsNew
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() }
                ?.take(140)
                ?: "A new version of Lornshill Timetable is ready to download."

            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_SHOW_UPDATE_DIALOG, true)
                putExtra(MainActivity.EXTRA_UPDATE_VERSION_CODE, updateInfo.latestVersionCode)
                putExtra(MainActivity.EXTRA_UPDATE_VERSION_NAME, updateInfo.latestVersionName)
                putExtra(MainActivity.EXTRA_UPDATE_APK_URL, updateInfo.apkUrl)
                putExtra(MainActivity.EXTRA_UPDATE_WHATS_NEW, updateInfo.whatsNew)
            }
            val tapPendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_UPDATE,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_UPDATES_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Update Available · v$versionLabel")
                .setContentText(summaryText)
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        if (updateInfo.whatsNew.isNotBlank()) {
                            "Version $versionLabel is ready to download.\n\n${updateInfo.whatsNew}"
                        } else {
                            "Version $versionLabel of Lornshill Timetable is ready to download."
                        }
                    )
                )
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(tapPendingIntent)
                .setAutoCancel(true)

            val cleanApkUrl = updateInfo.apkUrl.trim()
            if (cleanApkUrl.isNotBlank()) {
                val downloadIntent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanApkUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val downloadPendingIntent = PendingIntent.getActivity(
                    context,
                    NOTIFICATION_ID_UPDATE + 100,
                    downloadIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.stat_sys_download,
                    "Update Now",
                    downloadPendingIntent
                )
            }

            return try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_UPDATE, builder.build())
                true
            } catch (_: SecurityException) {
                false
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        createNotificationChannels(context)

        when (intent.action) {
            ACTION_VICINITY_PRECHECK -> {
                val pendingResult = goAsync()
                val wakeLock = try {
                    val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lornshill:VicinityPrecheck")?.apply {
                        setReferenceCounted(false)
                        acquire(9500L)
                    }
                } catch (_: Exception) {
                    null
                }
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        handleVicinityPrecheck(context, intent)
                    } catch (e: Exception) {
                        Log.e("TimetableReceiver", "Error processing vicinity pre-check", e)
                    } finally {
                        try {
                            if (wakeLock?.isHeld == true) {
                                wakeLock.release()
                            }
                        } catch (_: Exception) {}
                        pendingResult.finish()
                    }
                }
            }
            ACTION_TRIGGER_PERIOD -> {
                val pendingResult = goAsync()
                val wakeLock = try {
                    val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lornshill:PeriodVicinityCheck")?.apply {
                        setReferenceCounted(false)
                        acquire(9000L)
                    }
                } catch (_: Exception) {
                    null
                }
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        handlePeriodNotification(context, intent)
                    } catch (e: Exception) {
                        Log.e("TimetableReceiver", "Error processing period notification", e)
                    } finally {
                        try {
                            if (wakeLock?.isHeld == true) {
                                wakeLock.release()
                            }
                        } catch (_: Exception) {}
                        pendingResult.finish()
                    }
                }
            }
            ACTION_DISMISS_PERIOD -> {
                handleDismissPeriodNotification(context)
            }
            ACTION_TRIGGER_BRIEF -> {
                handleBriefNotification(context, intent)
            }
            ACTION_CHECK_APP_UPDATE -> {
                val appContext = context.applicationContext
                val triggerMillis = intent.getLongExtra(EXTRA_TRIGGER_TIME_MILLIS, 0L)
                TimetableNotificationScheduler.scheduleNextDailyUpdateCheck(appContext, triggerMillis)
                val repository = TimetableRepository(appContext)
                if (!repository.notificationsEnabled.value) return
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        RemoteConfigManager.fetchAndCheck(
                            context = appContext,
                            postSystemNotificationIfDue = true
                        )
                    } catch (e: Exception) {
                        Log.w("TimetableReceiver", "Background update check failed: ${e.message}")
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val appContext = context.applicationContext
                val repository = TimetableRepository(appContext)
                TimetableNotificationScheduler.scheduleAll(appContext, repository)
                SchoolGeofenceManager.syncGeofenceRegistration(appContext, repository, force = true)
                if (repository.schoolVicinityCheckEnabled.value) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val check = SchoolVicinityChecker.checkIsAtSchool(appContext, repository, isBackgroundCheck = true)
                            if (check.result == SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY) {
                                repository.recordVicinityObservation(true, (check.distanceMeters ?: 0.0).toFloat(), source = check.source)
                            } else if (check.result == SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY) {
                                repository.recordVicinityObservation(false, (check.distanceMeters ?: 0.0).toFloat(), source = check.source)
                            } else {
                                repository.recordVicinityUnavailable(check.source)
                            }
                            withTimeoutOrNull(2500L) {
                                try {
                                    MobileWearableSyncManager.syncTimetableToWatches(appContext, repository)
                                } catch (_: Exception) {}
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }

    private fun applyPrecheckAction(
        context: Context,
        repository: TimetableRepository,
        action: SchoolVicinityChecker.PrecheckAction,
        todayIso: String
    ): Boolean {
        return when (action) {
            SchoolVicinityChecker.PrecheckAction.RETURNED_TO_SCHOOL -> {
                val hadPrompt = repository.pendingAttendancePrompt.value
                val wasAutoOff = repository.autoOffSchoolActive.value
                if (hadPrompt || wasAutoOff) {
                    repository.setAutoOffSchoolActive(false)
                    NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_VICINITY_STATUS)
                    true
                } else {
                    false
                }
            }
            SchoolVicinityChecker.PrecheckAction.PROMPT_ATTENDANCE_P1 -> {
                repository.triggerAttendancePrompt(todayIso)
                postAttendancePromptNotification(context)
                true
            }
            SchoolVicinityChecker.PrecheckAction.ENTER_AUTO_OUT_OF_SCHOOL -> {
                repository.enterAutoOutOfSchoolMode(todayIso)
                postOutOfSchoolModeNotification(context)
                true
            }
            SchoolVicinityChecker.PrecheckAction.ESCALATE_PERMANENT_OFF_SCHOOL -> {
                repository.escalateToManualOffSchoolMode()
                postPermanentOffSchoolNotification(context)
                true
            }
            SchoolVicinityChecker.PrecheckAction.STAY_SILENT_OUT_OF_SCHOOL,
            SchoolVicinityChecker.PrecheckAction.NONE -> false
        }
    }

    private suspend fun handleVicinityPrecheck(context: Context, intent: Intent) {
        val periodIndex = intent.getIntExtra(EXTRA_PERIOD_INDEX, -1)
        val dayOfWeekVal = intent.getIntExtra(EXTRA_DAY_OF_WEEK, -1)
        val startTimeStr = intent.getStringExtra(EXTRA_START_TIME) ?: ""
        val triggerMillis = intent.getLongExtra(EXTRA_TRIGGER_TIME_MILLIS, 0L)

        // 1. Immediately reschedule next week's pre-check alarm
        if (dayOfWeekVal > 0 && periodIndex > 0) {
            TimetableNotificationScheduler.scheduleNextWeekPrecheckAlarm(
                context = context,
                dayOfWeekVal = dayOfWeekVal,
                periodIndex = periodIndex,
                startTimeStr = startTimeStr,
                previousTriggerMillis = triggerMillis
            )
        }

        val appContext = context.applicationContext
        val repository = TimetableRepository(appContext)
        if (!repository.notificationsEnabled.value ||
            !repository.schoolVicinityCheckEnabled.value ||
            repository.offSchoolModeEnabled.value
        ) {
            return
        }

        // 2. Drop stale pre-check alarms
        val now = LocalDateTime.now()
        if (dayOfWeekVal > 0 && now.dayOfWeek.value != dayOfWeekVal) return
        if (startTimeStr.isNotBlank()) {
            try {
                val lessonStartTime = LocalTime.parse(startTimeStr)
                if (now.toLocalTime().isAfter(lessonStartTime)) return
            } catch (_: Exception) {}
        }
        if (triggerMillis > 0L) {
            val delayMillis = System.currentTimeMillis() - triggerMillis
            if (delayMillis > 4 * 60 * 1000L) return
        }

        // Note: Intentionally runs even if app is in foreground so HomeScreen Yes/No card or Out Of School banner updates live.
        val todayIso = LocalDate.now().toString()
        val checkDetails = SchoolVicinityChecker.checkIsAtSchool(appContext, repository, isBackgroundCheck = true)
        when (checkDetails.result) {
            SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY -> {
                val dist = (checkDetails.distanceMeters ?: 0.0).toFloat()
                val hadPromptOrAutoOff = repository.pendingAttendancePrompt.value || repository.autoOffSchoolActive.value
                Log.d("TimetableReceiver", "Pre-check: INSIDE school (${dist.toInt()}m, ${checkDetails.source})")
                repository.recordVicinityObservation(true, dist, source = checkDetails.source)
                val action = SchoolVicinityChecker.evaluatePrecheckTransition(
                    result = checkDetails.result,
                    periodIndex = periodIndex,
                    todayIso = todayIso,
                    manualOffSchoolMode = repository.offSchoolModeEnabled.value,
                    autoOffSchoolActive = repository.autoOffSchoolActive.value,
                    autoOffSchoolDate = repository.autoOffSchoolDate.value,
                    attendancePromptSentDate = repository.attendancePromptSentDate.value,
                    attendanceConfirmedYesDate = repository.attendanceConfirmedYesDate.value
                )
                applyPrecheckAction(appContext, repository, action, todayIso)
                if (hadPromptOrAutoOff) {
                    withTimeoutOrNull(2000L) {
                        try {
                            MobileWearableSyncManager.syncTimetableToWatches(appContext, repository)
                        } catch (_: Exception) {}
                    }
                }
            }
            SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY -> {
                val dist = (checkDetails.distanceMeters ?: 0.0).toFloat()
                Log.d("TimetableReceiver", "Pre-check: OUTSIDE school (${dist.toInt()}m, ${checkDetails.source}, P$periodIndex)")
                val action = SchoolVicinityChecker.evaluatePrecheckTransition(
                    result = checkDetails.result,
                    periodIndex = periodIndex,
                    todayIso = todayIso,
                    manualOffSchoolMode = repository.offSchoolModeEnabled.value,
                    autoOffSchoolActive = repository.autoOffSchoolActive.value,
                    autoOffSchoolDate = repository.autoOffSchoolDate.value,
                    attendancePromptSentDate = repository.attendancePromptSentDate.value,
                    attendanceConfirmedYesDate = repository.attendanceConfirmedYesDate.value
                )
                repository.recordVicinityObservation(false, dist, source = checkDetails.source)
                val changed = applyPrecheckAction(appContext, repository, action, todayIso)
                if (changed) {
                    withTimeoutOrNull(2000L) {
                        try {
                            MobileWearableSyncManager.syncTimetableToWatches(appContext, repository)
                        } catch (_: Exception) {}
                    }
                }
            }
            SchoolVicinityChecker.VicinityResult.LOCATION_UNAVAILABLE -> {
                Log.w("TimetableReceiver", "Pre-check: Location unavailable (${checkDetails.source})")
                repository.recordVicinityUnavailable(checkDetails.source)
            }
        }
    }

    private suspend fun handlePeriodNotification(context: Context, intent: Intent) {
        val subject = intent.getStringExtra(EXTRA_SUBJECT)?.trim() ?: "Class"
        val rawTeacher = intent.getStringExtra(EXTRA_TEACHER)?.trim() ?: ""
        val periodIndex = intent.getIntExtra(EXTRA_PERIOD_INDEX, -1)
        val dayOfWeekVal = intent.getIntExtra(EXTRA_DAY_OF_WEEK, -1)
        val startTimeStr = intent.getStringExtra(EXTRA_START_TIME)
        val triggerMillis = intent.getLongExtra(EXTRA_TRIGGER_TIME_MILLIS, 0L)
        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)

        // 1. Immediately reschedule for next week so this period's recurring alarm never dies
        if (!isTest && dayOfWeekVal > 0 && periodIndex > 0) {
            TimetableNotificationScheduler.scheduleNextWeekPeriodAlarm(
                context = context,
                dayOfWeekVal = dayOfWeekVal,
                periodIndex = periodIndex,
                subject = subject,
                teacher = rawTeacher,
                startTimeStr = startTimeStr ?: "",
                previousTriggerMillis = triggerMillis
            )
        }

        val repository = TimetableRepository(context.applicationContext)
        if (!repository.notificationsEnabled.value) {
            Log.d("TimetableReceiver", "Notifications disabled in settings; dropping period alert")
            return
        }

        // 2. Off School Mode check: immediately drop if manually enabled
        if (repository.offSchoolModeEnabled.value) {
            Log.d("TimetableReceiver", "Off School Mode active; suppressing period alert")
            return
        }

        // 3. Drop stale notifications BEFORE doing any location check (saves battery and avoid false checks)
        if (!isTest) {
            val now = LocalDateTime.now()
            // Check day
            if (dayOfWeekVal > 0 && now.dayOfWeek.value != dayOfWeekVal) {
                Log.w("TimetableReceiver", "Dropping stale notification: Day mismatch (expected $dayOfWeekVal, got ${now.dayOfWeek.value})")
                return
            }

            // Check start time: if lesson has already started, do NOT show "Starts in 5 minutes"
            if (!startTimeStr.isNullOrBlank()) {
                try {
                    val lessonStartTime = LocalTime.parse(startTimeStr)
                    if (now.toLocalTime().isAfter(lessonStartTime)) {
                        Log.w("TimetableReceiver", "Dropping stale notification: Class has already started at $lessonStartTime (current time: ${now.toLocalTime()})")
                        return
                    }
                } catch (e: Exception) {
                    Log.w("TimetableReceiver", "Failed to parse startTimeStr: $startTimeStr", e)
                }
            }

            // Check trigger delay: if alarm was delayed by Android by more than 3 minutes, drop it
            if (triggerMillis > 0) {
                val delayMillis = System.currentTimeMillis() - triggerMillis
                if (delayMillis > 3 * 60 * 1000L) {
                    Log.w("TimetableReceiver", "Dropping stale notification: Delayed by ${delayMillis / 1000}s")
                    return
                }
            }
        }

        // 4. Suppress system notification when the user is already inside the app (unless it is an explicit test trigger)
        if (!isTest && AppLifecycleTracker.isAppInForeground) {
            Log.d("TimetableReceiver", "App is currently in foreground; suppressing system notification")
            return
        }

        // 5. School Vicinity Check (reuse fresh 1-minute-ago pre-check if available)
        var shouldSyncWatchAfterPost = false
        if (repository.schoolVicinityCheckEnabled.value && !isTest) {
            val todayIso = LocalDate.now().toString()
            val nowMs = System.currentTimeMillis()
            val lastCheckTime = repository.lastVicinityCheckTime.value
            val lastCheckAgeMs = nowMs - lastCheckTime
            val hasFreshPrecheck = lastCheckTime > 0L && lastCheckAgeMs in 0L..SchoolVicinityChecker.MAX_INSTANT_CACHE_AGE_MS

            if (hasFreshPrecheck) {
                if (repository.offSchoolModeEnabled.value || repository.autoOffSchoolActive.value) {
                    Log.d("TimetableReceiver", "Out Of School Mode active from fresh pre-check; suppressing period alert")
                    return
                }
                if (periodIndex == 1 && repository.isAttendancePromptActiveToday(todayIso)) {
                    Log.d("TimetableReceiver", "Attendance prompt active for Period 1; suppressing duplicate 5m alert")
                    return
                }
                if (!repository.lastVicinityCheckAtSchool.value) {
                    if (!(periodIndex == 1 && repository.attendanceConfirmedYesDate.value == todayIso)) {
                        val action = SchoolVicinityChecker.evaluatePrecheckTransition(
                            result = SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY,
                            periodIndex = periodIndex,
                            todayIso = todayIso,
                            manualOffSchoolMode = repository.offSchoolModeEnabled.value,
                            autoOffSchoolActive = repository.autoOffSchoolActive.value,
                            autoOffSchoolDate = repository.autoOffSchoolDate.value,
                            attendancePromptSentDate = repository.attendancePromptSentDate.value,
                            attendanceConfirmedYesDate = repository.attendanceConfirmedYesDate.value
                        )
                        val changed = applyPrecheckAction(context, repository, action, todayIso)
                        if (changed) {
                            withTimeoutOrNull(2000L) {
                                try {
                                    MobileWearableSyncManager.syncTimetableToWatches(context, repository)
                                } catch (_: Exception) {}
                            }
                        }
                        return
                    }
                }
                Log.d("TimetableReceiver", "Using fresh pre-check (${lastCheckAgeMs / 1000}s old); proceeding with period alert")
            } else {
                val checkDetails = SchoolVicinityChecker.checkIsAtSchool(context, repository, isBackgroundCheck = true)
                when (checkDetails.result) {
                    SchoolVicinityChecker.VicinityResult.OUTSIDE_VICINITY -> {
                        val dist = checkDetails.distanceMeters ?: 0.0
                        Log.d("TimetableReceiver", "Device outside school vicinity (${dist.toInt()}m, ${checkDetails.source}); suppressing notification")
                        val action = SchoolVicinityChecker.evaluatePrecheckTransition(
                            result = checkDetails.result,
                            periodIndex = periodIndex,
                            todayIso = todayIso,
                            manualOffSchoolMode = repository.offSchoolModeEnabled.value,
                            autoOffSchoolActive = repository.autoOffSchoolActive.value,
                            autoOffSchoolDate = repository.autoOffSchoolDate.value,
                            attendancePromptSentDate = repository.attendancePromptSentDate.value,
                            attendanceConfirmedYesDate = repository.attendanceConfirmedYesDate.value
                        )
                        repository.recordVicinityObservation(false, dist.toFloat(), source = checkDetails.source)
                        if (periodIndex == 1 && repository.attendanceConfirmedYesDate.value == todayIso) {
                            Log.d("TimetableReceiver", "User confirmed attending school for P1 today; proceeding with P1 alert")
                        } else {
                            val changed = applyPrecheckAction(context, repository, action, todayIso)
                            if (changed) {
                                withTimeoutOrNull(2000L) {
                                    try {
                                        MobileWearableSyncManager.syncTimetableToWatches(context, repository)
                                    } catch (_: Exception) {}
                                }
                            }
                            return
                        }
                    }
                    SchoolVicinityChecker.VicinityResult.WITHIN_VICINITY -> {
                        val dist = checkDetails.distanceMeters ?: 0.0
                        Log.d("TimetableReceiver", "Device inside school vicinity (${dist.toInt()}m, ${checkDetails.source}); proceeding with notification")
                        val wasAutoOffOrPrompt = repository.autoOffSchoolActive.value || repository.pendingAttendancePrompt.value
                        repository.recordVicinityObservation(true, dist.toFloat(), source = checkDetails.source)
                        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_VICINITY_STATUS)
                        shouldSyncWatchAfterPost = wasAutoOffOrPrompt
                    }
                    SchoolVicinityChecker.VicinityResult.LOCATION_UNAVAILABLE -> {
                        repository.recordVicinityUnavailable(checkDetails.source)
                        val allow = !repository.isAttendancePromptActiveToday(todayIso) &&
                            SchoolVicinityChecker.shouldAllowNotificationOnUnavailable(
                                autoOffSchoolActive = repository.autoOffSchoolActive.value,
                                lastCheckAtSchool = repository.lastVicinityCheckAtSchool.value,
                                lastCheckTimeMs = repository.lastVicinityCheckTime.value,
                                nowMs = System.currentTimeMillis(),
                                source = checkDetails.source
                            )
                        if (!allow) {
                            Log.w("TimetableReceiver", "Location unavailable (${checkDetails.source}); suppressing period alert to avoid off-campus notification")
                            return
                        }
                        Log.w("TimetableReceiver", "Location temporarily unavailable (${checkDetails.source}); recent at-school verification valid, posting notification")
                    }
                }
            }
        }

        // Format subtext: e.g. "(Mr Thomas)"
        val teacherSubtext = if (rawTeacher.isNotBlank()) {
            "(${rawTeacher.removeSurrounding("(", ")").trim()})"
        } else {
            "Starts in 5 minutes"
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_SHOW_POPUP", true)
            putExtra(EXTRA_SUBJECT, subject)
            putExtra(EXTRA_TEACHER, rawTeacher)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_PERIOD,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Notification title: "Biology Starts in 5 minutes"
        // Underneath: "(Mr Thomas)"
        // Timeout: 10 minutes from now (which is 5 minutes into the period)
        val builder = NotificationCompat.Builder(context, CHANNEL_PERIOD_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("$subject Starts in 5 minutes")
            .setContentText(teacherSubtext)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setTimeoutAfter(10 * 60 * 1000L) // Auto-clears 5 minutes into next period

        if (canPostNotification(context)) {
            val notificationManager = NotificationManagerCompat.from(context)
            try {
                notificationManager.notify(NOTIFICATION_ID_PERIOD, builder.build())
            } catch (_: SecurityException) {
                // Permission not granted
            }
        }

        if (shouldSyncWatchAfterPost) {
            withTimeoutOrNull(2000L) {
                try {
                    MobileWearableSyncManager.syncTimetableToWatches(context, repository)
                } catch (_: Exception) {}
            }
        }
    }

    private fun handleDismissPeriodNotification(context: Context) {
        val notificationManager = NotificationManagerCompat.from(context)
        notificationManager.cancel(NOTIFICATION_ID_PERIOD)
    }

    private fun handleBriefNotification(context: Context, intent: Intent) {
        val dayOfWeekVal = intent.getIntExtra(EXTRA_DAY_OF_WEEK, -1)
        val triggerMillis = intent.getLongExtra(EXTRA_TRIGGER_TIME_MILLIS, 0L)
        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)

        // 1. Immediately reschedule for next week
        if (!isTest && dayOfWeekVal > 0) {
            TimetableNotificationScheduler.scheduleNextWeekDailyBriefAlarm(
                context = context,
                dayOfWeekVal = dayOfWeekVal,
                previousTriggerMillis = triggerMillis
            )
        }

        val repository = TimetableRepository(context.applicationContext)
        if (!repository.notificationsEnabled.value || !repository.dailyBriefEnabled.value) return
        if (repository.offSchoolModeEnabled.value) {
            Log.d("TimetableReceiver", "Manual Off School Mode active; suppressing daily brief")
            return
        }

        // 2. Suppress system notification if app is already open in foreground
        if (!isTest && AppLifecycleTracker.isAppInForeground) {
            Log.d("TimetableReceiver", "App in foreground; suppressing daily brief notification")
            return
        }

        // 3. Drop stale brief if outside active morning brief window
        if (!isTest) {
            val now = LocalDateTime.now()
            if (dayOfWeekVal > 0 && now.dayOfWeek.value != dayOfWeekVal) return
            val briefEndTime = repository.getDailyBriefEndTime()
            if (now.toLocalTime().isAfter(briefEndTime)) {
                Log.w("TimetableReceiver", "Dropping stale Daily Brief: Current time ${now.toLocalTime()} is after brief end $briefEndTime")
                return
            }
        }

        val today = LocalDate.now().dayOfWeek
        val todayPeriods = repository.getPeriodsForDay(today)
        val brief = DailyBriefManager.generateBrief(todayPeriods)

        if (!brief.hasLessons) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_BRIEF,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bulletSummary = brief.bulletPoints.take(3).joinToString("\n")

        val builder = NotificationCompat.Builder(context, CHANNEL_BRIEF_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Morning School Brief")
            .setContentText(brief.headline)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${brief.headline}\n\n$bulletSummary"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setTimeoutAfter(90 * 60 * 1000L) // 90 min timeout

        if (canPostNotification(context)) {
            val notificationManager = NotificationManagerCompat.from(context)
            try {
                notificationManager.notify(NOTIFICATION_ID_BRIEF, builder.build())
            } catch (_: SecurityException) {
                // Permission not granted
            }
        }
    }
}
