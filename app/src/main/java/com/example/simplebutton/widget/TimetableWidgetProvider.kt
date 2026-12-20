package com.example.simplebutton.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.simplebutton.MainActivity
import com.example.simplebutton.R
import com.example.simplebutton.model.PeriodState
import com.example.simplebutton.model.SchoolSchedule
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.model.TimetableRepository
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Modern Android Phone Home Screen Widget Provider for Lornshill Academy Timetable.
 * Displays live countdowns, next period details (Subject, Teacher, Time),
 * active class status, and up next previews with Material You styling.
 */
class TimetableWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return

        when (action) {
            ACTION_REFRESH_WIDGET,
            ACTION_SCHEDULED_UPDATE,
            Intent.ACTION_TIME_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED -> {
                updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.simplebutton.ACTION_REFRESH_WIDGET"
        const val ACTION_SCHEDULED_UPDATE = "com.example.simplebutton.ACTION_WIDGET_SCHEDULED_UPDATE"

        /**
         * Triggers an immediate refresh of all active Lornshill Timetable widgets.
         */
        fun updateAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
                val componentName = ComponentName(context, TimetableWidgetProvider::class.java)
                val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
                if (appWidgetIds != null && appWidgetIds.isNotEmpty()) {
                    for (appWidgetId in appWidgetIds) {
                        updateAppWidget(context, appWidgetManager, appWidgetId)
                    }
                    val intent = Intent(context, TimetableWidgetProvider::class.java).apply {
                        this.action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
                    }
                    context.sendBroadcast(intent)
                }
            } catch (_: Exception) {
                // Ignore any IPC failure during rapid app shutdown
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_timetable_layout)
            val repository = TimetableRepository(context)

            val nowTime = repository.getEffectiveTime()
            val nowDay = repository.getEffectiveDay()
            val isSchoolDay = SchoolSchedule.getPeriodCountForDay(nowDay) > 0

            // Base launch intent: clicking anywhere opens the Timetable tab in the app
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_TARGET_TAB, "TIMETABLE")
            }
            val pendingLaunch = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingLaunch)

            // Manual refresh button intent
            val refreshIntent = Intent(context, TimetableWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
            }
            val pendingRefresh = PendingIntent.getBroadcast(
                context,
                appWidgetId + 20000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, pendingRefresh)
            views.setOnClickPendingIntent(R.id.widget_empty_btn_refresh, pendingRefresh)

            var nextAlarmTime: LocalTime? = null

            if (!isSchoolDay) {
                // Weekend State
                showEmptyState(
                    views = views,
                    title = "WEEKEND",
                    subtitle = "No classes scheduled today · See you Monday!",
                    iconRes = R.drawable.ic_widget_calendar
                )
            } else {
                val assignedPeriods = repository.getPeriodsForDay(nowDay).filter { it.isAssigned }

                if (assignedPeriods.isEmpty()) {
                    // No periods configured for this school day
                    showEmptyState(
                        views = views,
                        title = "NO CLASSES ADDED",
                        subtitle = "Tap here to add your timetable in the Lornshill app.",
                        iconRes = R.drawable.ic_widget_school
                    )
                } else {
                    val (currentPeriod, nextPeriod) = repository.getCurrentAndNextPeriod(nowTime, nowDay)

                    when {
                        // 1. A lesson is currently in progress
                        currentPeriod != null -> {
                            bindActivePeriod(views, currentPeriod, nextPeriod, repository, nowTime)
                            nextAlarmTime = currentPeriod.bellEndTime
                        }

                        // 2. An upcoming lesson is scheduled later today
                        nextPeriod != null -> {
                            bindUpcomingPeriod(views, nextPeriod, repository, nowTime)
                            nextAlarmTime = nextPeriod.bellStartTime
                        }

                        // 3. All periods for today have finished
                        else -> {
                            val lastPeriodEnd = assignedPeriods.maxOfOrNull { it.bellEndTime }
                            if (lastPeriodEnd != null && nowTime.isAfter(lastPeriodEnd)) {
                                showEmptyState(
                                    views = views,
                                    title = "ALL LESSONS COMPLETED",
                                    subtitle = "You're done with all periods for today. Rest up!",
                                    iconRes = R.drawable.ic_widget_check
                                )
                            } else {
                                showEmptyState(
                                    views = views,
                                    title = "NO CLASSES",
                                    subtitle = "No upcoming classes scheduled today.",
                                    iconRes = R.drawable.ic_widget_check
                                )
                            }
                        }
                    }
                }
            }

            // Apply update to the launcher
            appWidgetManager.updateAppWidget(appWidgetId, views)

            // Smart schedule: refresh right when the period starts/ends or every minute if imminent
            scheduleSmartUpdate(context, nowTime, nextAlarmTime)
        }

        private fun bindActivePeriod(
            views: RemoteViews,
            currentPeriod: TimetablePeriod,
            nextPeriod: TimetablePeriod?,
            repository: TimetableRepository,
            nowTime: LocalTime
        ) {
            views.setViewVisibility(R.id.widget_content_container, View.VISIBLE)
            views.setViewVisibility(R.id.widget_empty_container, View.GONE)

            // Header & live indicator
            val headerText = if (currentPeriod.periodIndex > 0) {
                "PERIOD ${currentPeriod.periodIndex} · IN PROGRESS"
            } else {
                "NOW IN PROGRESS"
            }
            views.setTextViewText(R.id.widget_header_label, headerText)

            val remainingMillis = Duration.between(nowTime, currentPeriod.bellEndTime).toMillis()
            val remainingMinutes = Duration.between(nowTime, currentPeriod.bellEndTime).toMinutes()

            if (remainingMillis in 1..(60 * 60 * 1000L)) {
                // Live ticking hardware countdown via Chronometer (zero host CPU wakeup)
                val baseTime = SystemClock.elapsedRealtime() + remainingMillis
                views.setViewVisibility(R.id.widget_countdown_chronometer, View.VISIBLE)
                views.setViewVisibility(R.id.widget_countdown_badge, View.GONE)
                views.setChronometerCountDown(R.id.widget_countdown_chronometer, true)
                views.setChronometer(R.id.widget_countdown_chronometer, baseTime, "%s left", true)
                views.setInt(R.id.widget_countdown_chronometer, "setBackgroundResource", R.drawable.widget_pill_success)
            } else {
                // Static text fallback
                views.setViewVisibility(R.id.widget_countdown_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_countdown_badge, View.VISIBLE)
                views.setChronometer(R.id.widget_countdown_chronometer, 0L, null, false)
                val badgeText = if (remainingMinutes <= 0) "Finishing now" else "${remainingMinutes}m left"
                views.setTextViewText(R.id.widget_countdown_badge, badgeText)
                views.setInt(R.id.widget_countdown_badge, "setBackgroundResource", R.drawable.widget_pill_success)
            }

            // Subject
            views.setTextViewText(R.id.widget_subject_title, currentPeriod.subject)

            // Teacher
            val teacherName = currentPeriod.teacher.ifBlank {
                repository.findDefaultTeacherForSubject(currentPeriod.subject) ?: ""
            }
            if (teacherName.isNotBlank()) {
                views.setViewVisibility(R.id.widget_teacher_container, View.VISIBLE)
                views.setTextViewText(R.id.widget_teacher_name, teacherName)
            } else {
                views.setViewVisibility(R.id.widget_teacher_container, View.GONE)
            }

            // Time
            views.setViewVisibility(R.id.widget_time_container, View.VISIBLE)
            views.setTextViewText(R.id.widget_time_range, "${currentPeriod.formattedStartTime} — ${currentPeriod.formattedEndTime}")

            // Up Next Preview Strip
            if (nextPeriod != null) {
                views.setViewVisibility(R.id.widget_up_next_container, View.VISIBLE)
                val upNextTeacher = nextPeriod.teacher.ifBlank {
                    repository.findDefaultTeacherForSubject(nextPeriod.subject) ?: ""
                }
                val upNextInfo = buildString {
                    append(nextPeriod.subject)
                    append(" · ")
                    append(nextPeriod.formattedStartTime)
                    if (upNextTeacher.isNotBlank()) {
                        append(" (")
                        append(upNextTeacher)
                        append(")")
                    }
                }
                views.setTextViewText(R.id.widget_up_next_text, upNextInfo)
            } else {
                views.setViewVisibility(R.id.widget_up_next_container, View.GONE)
            }
        }

        private fun bindUpcomingPeriod(
            views: RemoteViews,
            nextPeriod: TimetablePeriod,
            repository: TimetableRepository,
            nowTime: LocalTime
        ) {
            views.setViewVisibility(R.id.widget_content_container, View.VISIBLE)
            views.setViewVisibility(R.id.widget_empty_container, View.GONE)

            // Check for Morning Break or Lunch context
            val interval = SchoolSchedule.getIntervalTimes(nextPeriod.dayOfWeek)
            val lunch = SchoolSchedule.getLunchTimes(nextPeriod.dayOfWeek)
            val isMorningBreak = !nowTime.isBefore(interval.first) && nowTime.isBefore(interval.second)
            val isLunchTime = !nowTime.isBefore(lunch.first) && nowTime.isBefore(lunch.second)

            val headerText = when {
                isMorningBreak -> if (nextPeriod.periodIndex > 0) "BREAK · NEXT P${nextPeriod.periodIndex}" else "MORNING BREAK"
                isLunchTime -> if (nextPeriod.periodIndex > 0) "LUNCH · NEXT P${nextPeriod.periodIndex}" else "LUNCH TIME"
                nextPeriod.periodIndex > 0 -> "NEXT: PERIOD ${nextPeriod.periodIndex}"
                else -> "NEXT PERIOD"
            }
            views.setTextViewText(R.id.widget_header_label, headerText)

            val remainingMillis = Duration.between(nowTime, nextPeriod.bellStartTime).toMillis()
            val minutesUntil = Duration.between(nowTime, nextPeriod.bellStartTime).toMinutes()

            val badgeBg = when {
                minutesUntil <= 0 -> R.drawable.widget_pill_success
                minutesUntil <= 10 -> R.drawable.widget_pill_warning
                else -> R.drawable.widget_pill_accent
            }

            if (remainingMillis in 1..(60 * 60 * 1000L)) {
                // Live ticking hardware countdown via Chronometer (zero host CPU wakeup)
                val baseTime = SystemClock.elapsedRealtime() + remainingMillis
                views.setViewVisibility(R.id.widget_countdown_chronometer, View.VISIBLE)
                views.setViewVisibility(R.id.widget_countdown_badge, View.GONE)
                views.setChronometerCountDown(R.id.widget_countdown_chronometer, true)
                views.setChronometer(R.id.widget_countdown_chronometer, baseTime, "Starts in %s", true)
                views.setInt(R.id.widget_countdown_chronometer, "setBackgroundResource", badgeBg)
            } else {
                // Static text fallback
                views.setViewVisibility(R.id.widget_countdown_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_countdown_badge, View.VISIBLE)
                views.setChronometer(R.id.widget_countdown_chronometer, 0L, null, false)
                val badgeText = when {
                    minutesUntil <= 0 -> "Starting now"
                    minutesUntil == 1L -> "Starts in 1m"
                    minutesUntil <= 60 -> "Starts in ${minutesUntil}m"
                    else -> {
                        val hours = minutesUntil / 60
                        val mins = minutesUntil % 60
                        if (mins == 0L) "Starts in ${hours}h" else "Starts in ${hours}h ${mins}m"
                    }
                }
                views.setTextViewText(R.id.widget_countdown_badge, badgeText)
                views.setInt(R.id.widget_countdown_badge, "setBackgroundResource", badgeBg)
            }

            // Subject
            views.setTextViewText(R.id.widget_subject_title, nextPeriod.subject)

            // Teacher
            val teacherName = nextPeriod.teacher.ifBlank {
                repository.findDefaultTeacherForSubject(nextPeriod.subject) ?: ""
            }
            if (teacherName.isNotBlank()) {
                views.setViewVisibility(R.id.widget_teacher_container, View.VISIBLE)
                views.setTextViewText(R.id.widget_teacher_name, teacherName)
            } else {
                views.setViewVisibility(R.id.widget_teacher_container, View.GONE)
            }

            // Time
            views.setViewVisibility(R.id.widget_time_container, View.VISIBLE)
            views.setTextViewText(R.id.widget_time_range, "${nextPeriod.formattedStartTime} — ${nextPeriod.formattedEndTime}")

            // No up-next strip needed when displaying the next period directly
            views.setViewVisibility(R.id.widget_up_next_container, View.GONE)
        }

        private fun showEmptyState(
            views: RemoteViews,
            title: String,
            subtitle: String,
            iconRes: Int
        ) {
            views.setViewVisibility(R.id.widget_content_container, View.GONE)
            views.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)
            views.setViewVisibility(R.id.widget_countdown_chronometer, View.GONE)
            views.setChronometer(R.id.widget_countdown_chronometer, 0L, null, false)
            views.setTextViewText(R.id.widget_empty_title, title)
            views.setTextViewText(R.id.widget_empty_subtitle, subtitle)
            views.setImageViewResource(R.id.widget_empty_icon, iconRes)
        }

        private fun scheduleSmartUpdate(
            context: Context,
            nowTime: LocalTime,
            nextCriticalTime: LocalTime?
        ) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

                val targetMillis = if (nextCriticalTime != null) {
                    val remainingMillis = Duration.between(nowTime, nextCriticalTime).toMillis()
                    if (remainingMillis > 0) {
                        System.currentTimeMillis() + remainingMillis
                    } else {
                        System.currentTimeMillis() + 60_000L
                    }
                } else {
                    // Check again in 30 minutes as regular keep-alive
                    System.currentTimeMillis() + 30 * 60_000L
                }

                val updateIntent = Intent(context, TimetableWidgetProvider::class.java).apply {
                    action = ACTION_SCHEDULED_UPDATE
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    9901,
                    updateIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            targetMillis,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            targetMillis,
                            pendingIntent
                        )
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        targetMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        targetMillis,
                        pendingIntent
                    )
                }
            } catch (_: SecurityException) {
                // Alarm permission not granted or revoked
            } catch (_: Exception) {
                // Ignore general scheduling errors
            }
        }
    }
}
