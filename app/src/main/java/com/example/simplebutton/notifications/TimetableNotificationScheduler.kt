package com.example.simplebutton.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.simplebutton.model.SchoolSchedule
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.model.TimetableRepository
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object TimetableNotificationScheduler {

    private const val TAG = "TimetableScheduler"
    const val PERIOD_ALERT_LEAD_MINUTES = 5L
    const val VICINITY_PRECHECK_LEAD_MINUTES = 6L
    private const val REQUEST_CODE_UPDATE_CHECK = 40001
    private const val UPDATE_CHECK_HOUR = 16
    private const val UPDATE_CHECK_MINUTE = 0

    /**
     * Computes the next daily trigger epoch millis for [hour]:[minute] in a DST-safe way.
     */
    fun computeNextDailyTriggerMillis(
        hour: Int = UPDATE_CHECK_HOUR,
        minute: Int = UPDATE_CHECK_MINUTE,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        var target = now.toLocalDate().atTime(hour, minute).atZone(zoneId)
        val nowZdt = now.atZone(zoneId)
        if (!target.toInstant().isAfter(nowZdt.toInstant().plusSeconds(1L))) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli()
    }

    /**
     * Computes next day's trigger epoch millis in a DST-safe way using [ZonedDateTime.plusDays].
     */
    fun computeNextDayTriggerMillis(
        previousTriggerMillis: Long,
        currentMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val baseMillis = if (previousTriggerMillis > 0L) previousTriggerMillis else currentMillis
        var nextZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(baseMillis), zoneId).plusDays(1)
        while (nextZdt.toInstant().toEpochMilli() <= currentMillis + 1000L) {
            nextZdt = nextZdt.plusDays(1)
        }
        return nextZdt.toInstant().toEpochMilli()
    }

    /**
     * Computes next week's trigger epoch millis in a DST-safe way using [ZonedDateTime.plusWeeks].
     * Prevents +/- 1 hour drift across UK GMT/BST transitions.
     */
    fun computeNextWeekTriggerMillis(
        previousTriggerMillis: Long,
        currentMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val baseMillis = if (previousTriggerMillis > 0L) previousTriggerMillis else currentMillis
        var nextZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(baseMillis), zoneId).plusWeeks(1)
        while (nextZdt.toInstant().toEpochMilli() <= currentMillis + 1000L) {
            nextZdt = nextZdt.plusWeeks(1)
        }
        return nextZdt.toInstant().toEpochMilli()
    }

    /**
     * Schedules all period reminder alarms, optional vicinity pre-check alarms,
     * period dismissal alarms, and daily brief alarms.
     * Cancels stale alarms for cleared, free, or study periods.
     */
    fun scheduleAll(context: Context, repository: TimetableRepository) {
        val appContext = context.applicationContext

        // If user disabled notifications in settings, cancel all alarms
        if (!repository.notificationsEnabled.value) {
            Log.d(TAG, "Notifications are disabled in settings; cancelling alarms")
            cancelAll(appContext, repository)
            return
        }

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // First, ensure notification channels exist
        TimetableNotificationReceiver.createNotificationChannels(appContext)

        val periodsByKey = repository.periods.associateBy { "${it.dayOfWeek.name}_P${it.periodIndex}" }
        val canonicalSlots = SchoolSchedule.createAllWeeklySlots()
        val now = LocalDateTime.now()
        val vicinityEnabled = repository.schoolVicinityCheckEnabled.value

        // 1. Schedule 5-minute pre-period alerts, 6-minute vicinity pre-checks & auto-dismissals
        for (slot in canonicalSlots) {
            val period = periodsByKey["${slot.dayOfWeek.name}_P${slot.periodIndex}"]
            if (period == null || period.isBreakOrLunch || !period.isAssigned) {
                cancelPeriodSlotAlarms(appContext, alarmManager, slot.dayOfWeek.value, slot.periodIndex)
                continue
            }

            schedulePeriodAlarms(
                context = appContext,
                alarmManager = alarmManager,
                period = period,
                now = now,
                schedulePrecheck = vicinityEnabled
            )
            if (!vicinityEnabled) {
                cancelPrecheckAlarm(appContext, alarmManager, period.dayOfWeek.value, period.periodIndex)
            }
        }

        // 2. Schedule Morning Daily Brief for school days (Monday - Friday)
        if (repository.dailyBriefEnabled.value) {
            val briefTime = repository.getDailyBriefStartTime()
            scheduleDailyBriefAlarms(appContext, alarmManager, briefTime, now)
        } else {
            cancelDailyBriefAlarms(appContext, alarmManager)
        }

        // 3. Schedule daily background update check (stays active even in Off School Mode)
        scheduleDailyUpdateCheck(appContext)
    }

    fun scheduleDailyUpdateCheck(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerMillis = computeNextDailyTriggerMillis()
        scheduleUpdateCheckAlarm(appContext, alarmManager, triggerMillis)
    }

    fun scheduleNextDailyUpdateCheck(context: Context, previousTriggerMillis: Long = 0L) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerMillis = computeNextDayTriggerMillis(previousTriggerMillis)
        scheduleUpdateCheckAlarm(appContext, alarmManager, triggerMillis)
    }

    private fun scheduleUpdateCheckAlarm(
        context: Context,
        alarmManager: AlarmManager,
        triggerEpochMillis: Long
    ) {
        val intent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_CHECK_APP_UPDATE
            putExtra(TimetableNotificationReceiver.EXTRA_TRIGGER_TIME_MILLIS, triggerEpochMillis)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_UPDATE_CHECK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerEpochMillis,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule daily update check: ${e.message}")
        }
    }

    private fun cancelDailyUpdateCheck(context: Context, alarmManager: AlarmManager) {
        val intent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_CHECK_APP_UPDATE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_UPDATE_CHECK,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    /**
     * Calculates the next LocalDateTime for a target day of week and time.
     * Guaranteed to return a timestamp strictly after [now] and in the future.
     */
    fun calculateNextOccurrence(
        targetDay: DayOfWeek,
        targetTime: LocalTime,
        now: LocalDateTime = LocalDateTime.now(),
        leadMinutes: Long = 0
    ): Pair<LocalDateTime, LocalDateTime> {
        val today = now.toLocalDate()
        var daysUntil = targetDay.value - today.dayOfWeek.value
        if (daysUntil < 0) {
            daysUntil += 7
        }

        var eventDateTime = LocalDateTime.of(today.plusDays(daysUntil.toLong()), targetTime)
        var alertDateTime = eventDateTime.minusMinutes(leadMinutes)

        // If the alert time is now or has already elapsed, advance to next week
        if (!alertDateTime.isAfter(now)) {
            eventDateTime = eventDateTime.plusDays(7)
            alertDateTime = eventDateTime.minusMinutes(leadMinutes)
        }

        // Double check against now epoch millis to prevent any millisecond boundary issue
        val nowMillis = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val alertMillis = alertDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (alertMillis <= nowMillis + 1000L) {
            eventDateTime = eventDateTime.plusDays(7)
            alertDateTime = eventDateTime.minusMinutes(leadMinutes)
        }

        return eventDateTime to alertDateTime
    }

    private fun schedulePeriodAlarms(
        context: Context,
        alarmManager: AlarmManager,
        period: TimetablePeriod,
        now: LocalDateTime,
        schedulePrecheck: Boolean
    ) {
        val bellStart = period.bellStartTime
        val (targetLessonDateTime, preAlertDateTime) = calculateNextOccurrence(
            targetDay = period.dayOfWeek,
            targetTime = bellStart,
            now = now,
            leadMinutes = PERIOD_ALERT_LEAD_MINUTES
        )
        val dismissDateTime = targetLessonDateTime.plusMinutes(5)

        val triggerEpochMillis = preAlertDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val dismissEpochMillis = dismissDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val periodRequestCode = period.dayOfWeek.value * 100 + period.periodIndex
        val dismissRequestCode = 10000 + periodRequestCode

        val alertIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_TRIGGER_PERIOD
            putExtra(TimetableNotificationReceiver.EXTRA_SUBJECT, period.subject)
            putExtra(TimetableNotificationReceiver.EXTRA_TEACHER, period.teacher)
            putExtra(TimetableNotificationReceiver.EXTRA_PERIOD_INDEX, period.periodIndex)
            putExtra(TimetableNotificationReceiver.EXTRA_DAY_OF_WEEK, period.dayOfWeek.value)
            putExtra(TimetableNotificationReceiver.EXTRA_START_TIME, bellStart.toString())
            putExtra(TimetableNotificationReceiver.EXTRA_TRIGGER_TIME_MILLIS, triggerEpochMillis)
        }

        val alertPendingIntent = PendingIntent.getBroadcast(
            context,
            periodRequestCode,
            alertIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Auto-dismiss Intent
        val dismissIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_DISMISS_PERIOD
        }

        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            dismissRequestCode,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        setAlarm(alarmManager, triggerEpochMillis, alertPendingIntent)
        setAlarm(alarmManager, dismissEpochMillis, dismissPendingIntent)

        // Optional 1-minute-earlier vicinity pre-check alarm (6m before bell)
        if (schedulePrecheck) {
            val (_, precheckDateTime) = calculateNextOccurrence(
                targetDay = period.dayOfWeek,
                targetTime = bellStart,
                now = now,
                leadMinutes = VICINITY_PRECHECK_LEAD_MINUTES
            )
            val precheckEpochMillis = precheckDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val precheckRequestCode = 30000 + periodRequestCode

            val precheckIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
                action = TimetableNotificationReceiver.ACTION_VICINITY_PRECHECK
                putExtra(TimetableNotificationReceiver.EXTRA_PERIOD_INDEX, period.periodIndex)
                putExtra(TimetableNotificationReceiver.EXTRA_DAY_OF_WEEK, period.dayOfWeek.value)
                putExtra(TimetableNotificationReceiver.EXTRA_START_TIME, bellStart.toString())
                putExtra(TimetableNotificationReceiver.EXTRA_TRIGGER_TIME_MILLIS, precheckEpochMillis)
            }

            val precheckPendingIntent = PendingIntent.getBroadcast(
                context,
                precheckRequestCode,
                precheckIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            setAlarm(alarmManager, precheckEpochMillis, precheckPendingIntent)
        }
    }

    private fun scheduleDailyBriefAlarms(
        context: Context,
        alarmManager: AlarmManager,
        briefTime: LocalTime,
        now: LocalDateTime
    ) {
        val schoolDays = listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY
        )

        for (day in schoolDays) {
            val (_, briefDateTime) = calculateNextOccurrence(
                targetDay = day,
                targetTime = briefTime,
                now = now,
                leadMinutes = 0
            )

            val briefEpochMillis = briefDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val briefRequestCode = 20000 + day.value

            val briefIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
                action = TimetableNotificationReceiver.ACTION_TRIGGER_BRIEF
                putExtra(TimetableNotificationReceiver.EXTRA_DAY_OF_WEEK, day.value)
                putExtra(TimetableNotificationReceiver.EXTRA_TRIGGER_TIME_MILLIS, briefEpochMillis)
            }

            val briefPendingIntent = PendingIntent.getBroadcast(
                context,
                briefRequestCode,
                briefIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            setAlarm(alarmManager, briefEpochMillis, briefPendingIntent)
        }
    }

    fun scheduleNextWeekPeriodAlarm(
        context: Context,
        dayOfWeekVal: Int,
        periodIndex: Int,
        subject: String,
        teacher: String,
        startTimeStr: String,
        previousTriggerMillis: Long
    ) {
        val alarmManager = context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nextTriggerMillis = computeNextWeekTriggerMillis(previousTriggerMillis)
        val nextDismissMillis = nextTriggerMillis + 10 * 60 * 1000L

        val periodRequestCode = dayOfWeekVal * 100 + periodIndex
        val dismissRequestCode = 10000 + periodRequestCode

        val alertIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_TRIGGER_PERIOD
            putExtra(TimetableNotificationReceiver.EXTRA_SUBJECT, subject)
            putExtra(TimetableNotificationReceiver.EXTRA_TEACHER, teacher)
            putExtra(TimetableNotificationReceiver.EXTRA_PERIOD_INDEX, periodIndex)
            putExtra(TimetableNotificationReceiver.EXTRA_DAY_OF_WEEK, dayOfWeekVal)
            putExtra(TimetableNotificationReceiver.EXTRA_START_TIME, startTimeStr)
            putExtra(TimetableNotificationReceiver.EXTRA_TRIGGER_TIME_MILLIS, nextTriggerMillis)
        }

        val alertPendingIntent = PendingIntent.getBroadcast(
            context,
            periodRequestCode,
            alertIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_DISMISS_PERIOD
        }

        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            dismissRequestCode,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        setAlarm(alarmManager, nextTriggerMillis, alertPendingIntent)
        setAlarm(alarmManager, nextDismissMillis, dismissPendingIntent)
    }

    fun scheduleNextWeekPrecheckAlarm(
        context: Context,
        dayOfWeekVal: Int,
        periodIndex: Int,
        startTimeStr: String,
        previousTriggerMillis: Long
    ) {
        val alarmManager = context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nextTriggerMillis = computeNextWeekTriggerMillis(previousTriggerMillis)
        val precheckRequestCode = 30000 + (dayOfWeekVal * 100 + periodIndex)

        val precheckIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_VICINITY_PRECHECK
            putExtra(TimetableNotificationReceiver.EXTRA_PERIOD_INDEX, periodIndex)
            putExtra(TimetableNotificationReceiver.EXTRA_DAY_OF_WEEK, dayOfWeekVal)
            putExtra(TimetableNotificationReceiver.EXTRA_START_TIME, startTimeStr)
            putExtra(TimetableNotificationReceiver.EXTRA_TRIGGER_TIME_MILLIS, nextTriggerMillis)
        }

        val precheckPendingIntent = PendingIntent.getBroadcast(
            context,
            precheckRequestCode,
            precheckIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        setAlarm(alarmManager, nextTriggerMillis, precheckPendingIntent)
    }

    fun scheduleNextWeekDailyBriefAlarm(
        context: Context,
        dayOfWeekVal: Int,
        previousTriggerMillis: Long
    ) {
        val alarmManager = context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nextTriggerMillis = computeNextWeekTriggerMillis(previousTriggerMillis)
        val briefRequestCode = 20000 + dayOfWeekVal

        val briefIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_TRIGGER_BRIEF
            putExtra(TimetableNotificationReceiver.EXTRA_DAY_OF_WEEK, dayOfWeekVal)
            putExtra(TimetableNotificationReceiver.EXTRA_TRIGGER_TIME_MILLIS, nextTriggerMillis)
        }

        val briefPendingIntent = PendingIntent.getBroadcast(
            context,
            briefRequestCode,
            briefIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        setAlarm(alarmManager, nextTriggerMillis, briefPendingIntent)
    }

    private fun setAlarm(alarmManager: AlarmManager, epochMillis: Long, pendingIntent: PendingIntent) {
        val currentMillis = System.currentTimeMillis()
        if (epochMillis <= currentMillis + 1000L) {
            Log.w(TAG, "Refusing to schedule alarm in past or current millisecond: $epochMillis vs $currentMillis")
            return
        }

        try {
            val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }

            if (canScheduleExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    epochMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    epochMillis,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm permission restricted: ${e.message}")
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    epochMillis,
                    pendingIntent
                )
            } catch (e2: Exception) {
                Log.e(TAG, "Failed to schedule alarm: ${e2.message}")
            }
        }
    }

    private fun cancelPrecheckAlarm(context: Context, alarmManager: AlarmManager, dayOfWeekVal: Int, periodIndex: Int) {
        val precheckRequestCode = 30000 + (dayOfWeekVal * 100 + periodIndex)
        val precheckIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_VICINITY_PRECHECK
        }
        val precheckPendingIntent = PendingIntent.getBroadcast(
            context,
            precheckRequestCode,
            precheckIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (precheckPendingIntent != null) {
            alarmManager.cancel(precheckPendingIntent)
            precheckPendingIntent.cancel()
        }
    }

    private fun cancelPeriodSlotAlarms(context: Context, alarmManager: AlarmManager, dayOfWeekVal: Int, periodIndex: Int) {
        val periodRequestCode = dayOfWeekVal * 100 + periodIndex
        val dismissRequestCode = 10000 + periodRequestCode

        val alertIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_TRIGGER_PERIOD
        }
        val alertPendingIntent = PendingIntent.getBroadcast(
            context,
            periodRequestCode,
            alertIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (alertPendingIntent != null) {
            alarmManager.cancel(alertPendingIntent)
            alertPendingIntent.cancel()
        }

        val dismissIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
            action = TimetableNotificationReceiver.ACTION_DISMISS_PERIOD
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            dismissRequestCode,
            dismissIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (dismissPendingIntent != null) {
            alarmManager.cancel(dismissPendingIntent)
            dismissPendingIntent.cancel()
        }

        cancelPrecheckAlarm(context, alarmManager, dayOfWeekVal, periodIndex)
    }

    private fun cancelDailyBriefAlarms(context: Context, alarmManager: AlarmManager) {
        for (dayVal in 1..5) {
            val briefRequestCode = 20000 + dayVal
            val briefIntent = Intent(context, TimetableNotificationReceiver::class.java).apply {
                action = TimetableNotificationReceiver.ACTION_TRIGGER_BRIEF
            }
            val briefPendingIntent = PendingIntent.getBroadcast(
                context,
                briefRequestCode,
                briefIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (briefPendingIntent != null) {
                alarmManager.cancel(briefPendingIntent)
                briefPendingIntent.cancel()
            }
        }
    }

    /**
     * Cancels all scheduled alarms across all canonical weekday slots.
     */
    fun cancelAll(context: Context, repository: TimetableRepository) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        for (dayVal in 1..5) {
            for (periodIndex in 1..7) {
                cancelPeriodSlotAlarms(appContext, alarmManager, dayVal, periodIndex)
            }
        }

        cancelDailyBriefAlarms(appContext, alarmManager)
        cancelDailyUpdateCheck(appContext, alarmManager)
    }
}
