package com.example.simplebutton.wear.tile

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.StateBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.TypeBuilders
import androidx.wear.protolayout.expression.AppDataKey
import androidx.wear.protolayout.expression.DynamicBuilders
import androidx.wear.protolayout.expression.DynamicDataBuilders
import androidx.wear.protolayout.material.ChipColors
import androidx.wear.protolayout.material.CircularProgressIndicator
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.ProgressIndicatorColors
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.EdgeContentLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.wear.R
import com.example.simplebutton.wear.WatchMainActivity
import com.example.simplebutton.wear.data.WatchTimetableRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private const val RESOURCES_VERSION = "2"
private const val ID_IMAGE_CREST = "lornshill_crest_logo"

private const val PREFS_NAME = "lornshill_tile_preferences"
private const val KEY_DISPLAY_MODE = "tile_hero_display_mode"

private const val MODE_REMAINING = "REMAINING"
private const val MODE_PERCENTAGE = "PERCENTAGE"
private const val MODE_ELAPSED = "ELAPSED"

private const val CLICK_ID_TOGGLE_METRIC = "tile_toggle_metric"
private const val CLICK_ID_OPEN_APP = "tile_open_app"

/**
 * Modern Wear OS Tile Service for Lornshill Academy Timetable.
 *
 * Features:
 * - Dynamic ticking countdown in seconds using ProtoLayout expressions.
 * - Interactive tap to toggle metric mode (Remaining MM:SS -> Completion % -> Elapsed MM:SS).
 * - Refined dual progress bars: sleek in-card horizontal bar + elegant perimeter circular arch.
 * - Branded top emblem with the official Lornshill Academy Crest graphic and crisp typography.
 * - Strict Zero-Room compliance across all states.
 */
class LornshillTileService : TileService() {

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val repository = WatchTimetableRepository(applicationContext)
        val deviceParams = requestParams.deviceConfiguration
        val timelineBuilder = TimelineBuilders.Timeline.Builder()

        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        var displayMode = prefs.getString(KEY_DISPLAY_MODE, MODE_REMAINING) ?: MODE_REMAINING

        // Cycle display mode on hero tap
        val lastClicked = requestParams.currentState?.lastClickableId
        val stateMode = try {
            requestParams.currentState?.keyToValueMapping?.get(AppDataKey<DynamicBuilders.DynamicString>("display_mode"))?.stringValue
        } catch (_: Exception) {
            null
        }

        if (!stateMode.isNullOrBlank()) {
            displayMode = stateMode
            prefs.edit().putString(KEY_DISPLAY_MODE, displayMode).apply()
        } else if (lastClicked == CLICK_ID_TOGGLE_METRIC) {
            displayMode = when (displayMode) {
                MODE_REMAINING -> MODE_PERCENTAGE
                MODE_PERCENTAGE -> MODE_ELAPSED
                else -> MODE_REMAINING
            }
            prefs.edit().putString(KEY_DISPLAY_MODE, displayMode).apply()
        }

        val effectiveDay = repository.getEffectiveDay()
        val effectiveTime = repository.getEffectiveTime()
        val isSimulated = repository.simulatedTime.value != null || repository.simulatedDay.value != null

        val isWeekend = effectiveDay == DayOfWeek.SATURDAY || effectiveDay == DayOfWeek.SUNDAY
        val todayPeriods = if (isWeekend) emptyList() else repository.getPeriodsForDay(effectiveDay).filter { it.isAssigned }

        if (repository.isOffSchoolMode.value) {
            val layout = buildRestingTileLayout(
                deviceParams = deviceParams,
                badgeText = "OFF SCHOOL",
                headline = "Off School Mode 🏖️",
                subtitle = "Alerts & countdown paused",
                buttonText = "View Schedule",
                accentColorArgb = 0xFFF59E0B.toInt() // Amber
            )
            timelineBuilder.addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(layout).build())
                    .build()
            )
        } else if (!repository.hasTimetable || todayPeriods.isEmpty()) {
            val badge = if (isWeekend) "WEEKEND" else if (repository.hasTimetable) "NO CLASSES" else "TIMETABLE"
            val title = if (isWeekend) "Enjoy Weekend ☀️" else if (repository.hasTimetable) "No Classes Today" else "No Timetable"
            val sub = if (repository.hasTimetable) "Tap to view week schedule" else "Tap to sync from phone"
            val layout = buildRestingTileLayout(
                deviceParams = deviceParams,
                badgeText = badge,
                headline = title,
                subtitle = sub,
                buttonText = "View Schedule",
                accentColorArgb = 0xFF38BDF8.toInt()
            )
            timelineBuilder.addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(layout).build())
                    .build()
            )
        } else if (isSimulated) {
            // Simulated snapshot for testing
            val (currentPeriod, nextPeriod) = repository.getCurrentAndNextPeriod(effectiveTime, effectiveDay)
            val layout = createEntryLayoutForPeriod(
                deviceParams = deviceParams,
                repository = repository,
                currentPeriod = currentPeriod,
                nextPeriod = nextPeriod,
                effectiveTime = effectiveTime,
                displayMode = displayMode,
                nowInstant = Instant.now()
            )
            timelineBuilder.addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(layout).build())
                    .build()
            )
        } else {
            // Real-time schedule: Generate timeline entries with validity intervals
            val today = LocalDate.now()
            val zoneId = ZoneId.systemDefault()
            val nowTime = LocalTime.now()

            // 1. If currently before the first class starts
            val firstPeriod = todayPeriods.first()
            if (nowTime.isBefore(firstPeriod.bellStartTime)) {
                val startInstant = today.atTime(firstPeriod.bellStartTime).atZone(zoneId).toInstant()
                val layout = buildActiveTileLayout(
                    deviceParams = deviceParams,
                    periodNumber = firstPeriod.periodIndex,
                    subjectWithEmoji = "${firstPeriod.departmentEmoji} ${firstPeriod.subject}",
                    statusTag = "UP NEXT",
                    teacherOrTime = firstPeriod.teacher.ifBlank { "Starts ${firstPeriod.formattedStartTime}" },
                    progressFraction = 0.04f,
                    heroValueProp = buildDynamicCountdown(
                        targetInstant = startInstant,
                        fallbackText = firstPeriod.formattedStartTime
                    ),
                    heroConstraintTemplate = "00:00",
                    heroSubtitle = "STARTS IN • TAP FOR %",
                    displayMode = displayMode,
                    buttonText = "Open",
                    accentColorArgb = 0xFF38BDF8.toInt(),
                    accentGlowArgb = 0x2E38BDF8
                )
                val startMillis = System.currentTimeMillis()
                val endMillis = startInstant.toEpochMilli()
                if (endMillis > startMillis) {
                    timelineBuilder.addTimelineEntry(
                        TimelineBuilders.TimelineEntry.Builder()
                            .setValidity(
                                TimelineBuilders.TimeInterval.Builder()
                                    .setStartMillis(startMillis)
                                    .setEndMillis(endMillis)
                                    .build()
                            )
                            .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(layout).build())
                            .build()
                    )
                }
            }

            // 2. Minute-by-minute entries for each period window & passing periods
            for (i in todayPeriods.indices) {
                val p = todayPeriods[i]
                val nextP = todayPeriods.getOrNull(i + 1)

                val gapEnd = nextP?.bellStartTime ?: p.bellEndTime
                if (nowTime.isAfter(gapEnd)) continue

                if (!nowTime.isAfter(p.bellEndTime)) {
                    val startMinute = if (nowTime.isAfter(p.bellStartTime)) nowTime.minute else p.bellStartTime.minute
                    val startHour = if (nowTime.isAfter(p.bellStartTime)) nowTime.hour else p.bellStartTime.hour
                    var currentSlot = LocalTime.of(startHour, startMinute)

                    val periodEndInstant = today.atTime(p.bellEndTime).atZone(zoneId).toInstant()
                    val periodStartInstant = today.atTime(p.bellStartTime).atZone(zoneId).toInstant()

                    while (!currentSlot.isAfter(p.bellEndTime.minusMinutes(1))) {
                        val nextSlot = currentSlot.plusMinutes(1)
                        val totalSecs = Duration.between(p.bellStartTime, p.bellEndTime).seconds.coerceAtLeast(1)
                        val elapsedSecs = Duration.between(p.bellStartTime, currentSlot).seconds.coerceAtLeast(0)
                        val progress = (elapsedSecs.toFloat() / totalSecs.toFloat()).coerceIn(0.01f, 1.0f)

                        val remainingSecs = (totalSecs - elapsedSecs).coerceAtLeast(0)
                        val remainingMins = (remainingSecs / 60)
                        val remainingSecPart = (remainingSecs % 60)
                        val isLastFive = remainingSecs in 1..300

                        val accentColor = if (isLastFive) 0xFFF59E0B.toInt() else 0xFF10B981.toInt()
                        val accentGlow = if (isLastFive) 0x33F59E0B.toInt() else 0x3310B981.toInt()
                        val statusTag = if (isLastFive) "PACK UP" else "NOW"

                        val percentInt = (progress * 100f).toInt().coerceIn(0, 100)
                        val elapsedMins = elapsedSecs / 60
                        val elapsedSecPart = elapsedSecs % 60

                        val heroProp = when (displayMode) {
                            MODE_PERCENTAGE -> TypeBuilders.StringProp.Builder("$percentInt%").build()
                            MODE_ELAPSED -> buildDynamicCountdown(
                                targetInstant = periodEndInstant,
                                fallbackText = String.format("%02d:%02d", elapsedMins, elapsedSecPart),
                                countUp = true,
                                startInstant = periodStartInstant
                            )
                            else -> buildDynamicCountdown(
                                targetInstant = periodEndInstant,
                                fallbackText = String.format("%02d:%02d", remainingMins, remainingSecPart)
                            )
                        }

                        val heroSubtitle = when (displayMode) {
                            MODE_PERCENTAGE -> "CLASS COMPLETED • TAP FOR TIME"
                            MODE_ELAPSED -> "TIME ELAPSED • TAP FOR %"
                            else -> if (isLastFive) "PACK UP SOON • TAP FOR %" else "TIME REMAINING • TAP FOR %"
                        }

                        val layout = buildActiveTileLayout(
                            deviceParams = deviceParams,
                            periodNumber = p.periodIndex,
                            subjectWithEmoji = "${p.departmentEmoji} ${p.subject}",
                            statusTag = statusTag,
                            teacherOrTime = if (p.teacher.isNotBlank()) "${p.teacher} · ${p.formattedTime}" else p.formattedTime,
                            progressFraction = progress,
                            heroValueProp = heroProp,
                            heroConstraintTemplate = if (displayMode == MODE_PERCENTAGE) "100%" else "00:00",
                            heroSubtitle = heroSubtitle,
                            displayMode = displayMode,
                            buttonText = "Open",
                            accentColorArgb = accentColor,
                            accentGlowArgb = accentGlow
                        )

                        val startMillis = today.atTime(currentSlot).atZone(zoneId).toInstant().toEpochMilli()
                        val endMillis = today.atTime(nextSlot).atZone(zoneId).toInstant().toEpochMilli()

                        timelineBuilder.addTimelineEntry(
                            TimelineBuilders.TimelineEntry.Builder()
                                .setValidity(
                                    TimelineBuilders.TimeInterval.Builder()
                                        .setStartMillis(startMillis)
                                        .setEndMillis(endMillis)
                                        .build()
                                )
                                .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(layout).build())
                                .build()
                        )

                        currentSlot = nextSlot
                    }
                }

                // Break or lunch interval between periods
                if (nextP != null && p.bellEndTime.isBefore(nextP.bellStartTime)) {
                    val gapEndMillis = today.atTime(nextP.bellStartTime).atZone(zoneId).toInstant().toEpochMilli()
                    val gapStartMillis = today.atTime(p.bellEndTime).atZone(zoneId).toInstant().toEpochMilli()
                    val nowMillis = System.currentTimeMillis()
                    val effectiveGapStart = if (nowMillis in gapStartMillis until gapEndMillis) nowMillis else gapStartMillis

                    if (gapEndMillis > effectiveGapStart) {
                        val nextStartInstant = today.atTime(nextP.bellStartTime).atZone(zoneId).toInstant()

                        val layout = buildActiveTileLayout(
                            deviceParams = deviceParams,
                            periodNumber = nextP.periodIndex,
                            subjectWithEmoji = "${nextP.departmentEmoji} ${nextP.subject}",
                            statusTag = "UP NEXT",
                            teacherOrTime = if (nextP.teacher.isNotBlank()) "${nextP.teacher} · Starts ${nextP.formattedStartTime}" else "Starts ${nextP.formattedStartTime}",
                            progressFraction = 0.05f,
                            heroValueProp = buildDynamicCountdown(
                                targetInstant = nextStartInstant,
                                fallbackText = nextP.formattedStartTime
                            ),
                            heroConstraintTemplate = "00:00",
                            heroSubtitle = "STARTS IN • TAP FOR %",
                            displayMode = displayMode,
                            buttonText = "Open",
                            accentColorArgb = 0xFF38BDF8.toInt(),
                            accentGlowArgb = 0x2E38BDF8
                        )

                        timelineBuilder.addTimelineEntry(
                            TimelineBuilders.TimelineEntry.Builder()
                                .setValidity(
                                    TimelineBuilders.TimeInterval.Builder()
                                        .setStartMillis(effectiveGapStart)
                                        .setEndMillis(gapEndMillis)
                                        .build()
                                )
                                .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(layout).build())
                                .build()
                        )
                    }
                }
            }

            // 3. After the final period finishes
            val lastPeriod = todayPeriods.last()
            val endOfDayMillis = today.atTime(lastPeriod.bellEndTime).atZone(zoneId).toInstant().toEpochMilli()
            val finishedLayout = buildRestingTileLayout(
                deviceParams = deviceParams,
                badgeText = "CLASSES FINISHED",
                headline = "Classes Finished 🎉",
                subtitle = "Done for today • Tap to view week",
                buttonText = "View Schedule",
                accentColorArgb = 0xFF38BDF8.toInt()
            )
            timelineBuilder.addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setValidity(
                        TimelineBuilders.TimeInterval.Builder()
                            .setStartMillis(endOfDayMillis)
                            .setEndMillis(Long.MAX_VALUE)
                            .build()
                    )
                    .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(finishedLayout).build())
                    .build()
            )

            // 4. Default fallback entry covering current moment
            val (curr, next) = repository.getCurrentAndNextPeriod(nowTime, effectiveDay)
            val fallbackLayout = createEntryLayoutForPeriod(
                deviceParams = deviceParams,
                repository = repository,
                currentPeriod = curr,
                nextPeriod = next,
                effectiveTime = nowTime,
                displayMode = displayMode,
                nowInstant = Instant.now()
            )
            timelineBuilder.addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(fallbackLayout).build())
                    .build()
            )
        }

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(timelineBuilder.build())
            .setFreshnessIntervalMillis(60_000L)
            .build()

        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> {
        val resources = ResourceBuilders.Resources.Builder()
            .setVersion(RESOURCES_VERSION)
            .addIdToImageMapping(
                ID_IMAGE_CREST,
                ResourceBuilders.ImageResource.Builder()
                    .setAndroidResourceByResId(
                        ResourceBuilders.AndroidImageResourceByResId.Builder()
                            .setResourceId(R.drawable.ic_lornshill_logo)
                            .build()
                    )
                    .build()
            )
            .build()

        return Futures.immediateFuture(resources)
    }

    private fun createEntryLayoutForPeriod(
        deviceParams: DeviceParametersBuilders.DeviceParameters,
        repository: WatchTimetableRepository,
        currentPeriod: TimetablePeriod?,
        nextPeriod: TimetablePeriod?,
        effectiveTime: LocalTime,
        displayMode: String,
        nowInstant: Instant
    ): LayoutElementBuilders.LayoutElement {
        return when {
            currentPeriod != null -> {
                val countdown = repository.getPreciseCountdownStatus(currentPeriod, effectiveTime)
                val isLastFive = countdown.totalSecondsDiff in 1..300
                val accentColor = if (isLastFive) 0xFFF59E0B.toInt() else 0xFF10B981.toInt()
                val accentGlow = if (isLastFive) 0x33F59E0B.toInt() else 0x3310B981.toInt()
                val statusTag = if (isLastFive) "PACK UP" else "NOW"

                val totalSecs = Duration.between(currentPeriod.bellStartTime, currentPeriod.bellEndTime).seconds.coerceAtLeast(1)
                val remainingSecs = countdown.totalSecondsDiff.coerceAtLeast(0)
                val elapsedSecs = (totalSecs - remainingSecs).coerceAtLeast(0)
                val elapsedMins = elapsedSecs / 60
                val elapsedSecPart = elapsedSecs % 60
                val percentInt = (countdown.progressFraction * 100f).toInt().coerceIn(0, 100)

                val periodEndInstant = nowInstant.plusSeconds(remainingSecs.toLong())
                val periodStartInstant = nowInstant.minusSeconds(elapsedSecs.toLong())

                val heroProp = when (displayMode) {
                    MODE_PERCENTAGE -> TypeBuilders.StringProp.Builder("$percentInt%").build()
                    MODE_ELAPSED -> buildDynamicCountdown(
                        targetInstant = periodEndInstant,
                        fallbackText = String.format("%02d:%02d", elapsedMins, elapsedSecPart),
                        countUp = true,
                        startInstant = periodStartInstant
                    )
                    else -> buildDynamicCountdown(
                        targetInstant = periodEndInstant,
                        fallbackText = String.format("%02d:%02d", countdown.minutes, countdown.seconds)
                    )
                }

                val heroSubtitle = when (displayMode) {
                    MODE_PERCENTAGE -> "CLASS COMPLETED • TAP FOR TIME"
                    MODE_ELAPSED -> "TIME ELAPSED • TAP FOR %"
                    else -> if (isLastFive) "PACK UP SOON • TAP FOR %" else "TIME REMAINING • TAP FOR %"
                }

                buildActiveTileLayout(
                    deviceParams = deviceParams,
                    periodNumber = currentPeriod.periodIndex,
                    subjectWithEmoji = "${currentPeriod.departmentEmoji} ${currentPeriod.subject}",
                    statusTag = statusTag,
                    teacherOrTime = if (currentPeriod.teacher.isNotBlank()) "${currentPeriod.teacher} · ${currentPeriod.formattedTime}" else currentPeriod.formattedTime,
                    progressFraction = countdown.progressFraction,
                    heroValueProp = heroProp,
                    heroConstraintTemplate = if (displayMode == MODE_PERCENTAGE) "100%" else "00:00",
                    heroSubtitle = heroSubtitle,
                    displayMode = displayMode,
                    buttonText = "Open",
                    accentColorArgb = accentColor,
                    accentGlowArgb = accentGlow
                )
            }
            nextPeriod != null -> {
                val countdown = repository.getPreciseCountdownStatus(nextPeriod, effectiveTime)
                val targetInstant = nowInstant.plusSeconds(countdown.totalSecondsDiff)

                buildActiveTileLayout(
                    deviceParams = deviceParams,
                    periodNumber = nextPeriod.periodIndex,
                    subjectWithEmoji = "${nextPeriod.departmentEmoji} ${nextPeriod.subject}",
                    statusTag = "UP NEXT",
                    teacherOrTime = if (nextPeriod.teacher.isNotBlank()) "${nextPeriod.teacher} · Starts ${nextPeriod.formattedStartTime}" else "Starts ${nextPeriod.formattedStartTime}",
                    progressFraction = 0.05f,
                    heroValueProp = buildDynamicCountdown(
                        targetInstant = targetInstant,
                        fallbackText = nextPeriod.formattedStartTime
                    ),
                    heroConstraintTemplate = "00:00",
                    heroSubtitle = "STARTS IN • TAP FOR %",
                    displayMode = displayMode,
                    buttonText = "Open",
                    accentColorArgb = 0xFF38BDF8.toInt(),
                    accentGlowArgb = 0x2E38BDF8
                )
            }
            else -> {
                buildRestingTileLayout(
                    deviceParams = deviceParams,
                    badgeText = "CLASSES FINISHED",
                    headline = "Classes Finished 🎉",
                    subtitle = "Done for today • Tap to view week",
                    buttonText = "View Schedule",
                    accentColorArgb = 0xFF38BDF8.toInt()
                )
            }
        }
    }

    /**
     * Builds the Active/Upcoming Class layout matching the Wear OS App Hero Complication Card.
     */
    private fun buildActiveTileLayout(
        deviceParams: DeviceParametersBuilders.DeviceParameters,
        periodNumber: Int,
        subjectWithEmoji: String,
        statusTag: String,
        teacherOrTime: String,
        progressFraction: Float,
        heroValueProp: TypeBuilders.StringProp,
        heroConstraintTemplate: String,
        heroSubtitle: String,
        displayMode: String,
        buttonText: String = "Open",
        accentColorArgb: Int,
        accentGlowArgb: Int
    ): LayoutElementBuilders.LayoutElement {
        val launchAppAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName(WatchMainActivity::class.java.name)
                    .build()
            )
            .build()

        val openAppModifier = ModifiersBuilders.Clickable.Builder()
            .setId(CLICK_ID_OPEN_APP)
            .setOnClick(launchAppAction)
            .build()

        // Tap Hero Readout to toggle: Remaining -> Percentage -> Elapsed
        val nextMode = when (displayMode) {
            MODE_REMAINING -> MODE_PERCENTAGE
            MODE_PERCENTAGE -> MODE_ELAPSED
            else -> MODE_REMAINING
        }
        val nextState = StateBuilders.State.Builder()
            .addKeyToValueMapping(
                AppDataKey<DynamicBuilders.DynamicString>("display_mode"),
                DynamicDataBuilders.DynamicDataValue.fromString(nextMode)
            )
            .build()

        val toggleMetricClick = ModifiersBuilders.Clickable.Builder()
            .setId(CLICK_ID_TOGGLE_METRIC)
            .setOnClick(
                ActionBuilders.LoadAction.Builder()
                    .setRequestState(nextState)
                    .build()
            )
            .build()

        // --- 1. Top Period & Subject Header Row ---
        val periodCircle = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.dp(18f))
            .setHeight(DimensionBuilders.dp(18f))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(accentColorArgb))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(9f)).build())
                            .build()
                    )
                    .build()
            )
            .addContent(
                Text.Builder(this, "P$periodNumber")
                    .setTypography(Typography.TYPOGRAPHY_CAPTION2)
                    .setColor(ColorBuilders.argb(0xFF000000.toInt()))
                    .setMaxLines(1)
                    .build()
            )
            .build()

        val subjectText = Text.Builder(this, subjectWithEmoji)
            .setTypography(Typography.TYPOGRAPHY_TITLE3)
            .setColor(ColorBuilders.argb(0xFFFFFFFF.toInt()))
            .setMaxLines(1)
            .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
            .build()

        val tagBadge = LayoutElementBuilders.Box.Builder()
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(accentGlowArgb))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(6f)).build())
                            .build()
                    )
                    .setBorder(
                        ModifiersBuilders.Border.Builder()
                            .setWidth(DimensionBuilders.dp(0.8f))
                            .setColor(ColorBuilders.argb(accentColorArgb))
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(5f))
                            .setEnd(DimensionBuilders.dp(5f))
                            .setTop(DimensionBuilders.dp(1.5f))
                            .setBottom(DimensionBuilders.dp(1.5f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                Text.Builder(this, statusTag)
                    .setTypography(Typography.TYPOGRAPHY_CAPTION2)
                    .setColor(ColorBuilders.argb(accentColorArgb))
                    .setMaxLines(1)
                    .build()
            )
            .build()

        val classHeaderRow = LayoutElementBuilders.Row.Builder()
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(periodCircle)
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(DimensionBuilders.dp(5f)).build())
            .addContent(subjectText)
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(DimensionBuilders.dp(5f)).build())
            .addContent(tagBadge)
            .build()

        // --- 2. Hero Tappable Readout (Countdown / % / Elapsed) ---
        val heroConstraint = TypeBuilders.StringLayoutConstraint.Builder(heroConstraintTemplate)
            .setAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
            .build()

        val heroText = Text.Builder(this, heroValueProp, heroConstraint)
            .setTypography(Typography.TYPOGRAPHY_DISPLAY2)
            .setColor(ColorBuilders.argb(accentColorArgb))
            .setMaxLines(1)
            .build()

        val subtitleText = Text.Builder(this, heroSubtitle)
            .setTypography(Typography.TYPOGRAPHY_CAPTION2)
            .setColor(ColorBuilders.argb(0xFF94A3B8.toInt()))
            .setMaxLines(1)
            .build()

        val heroColumn = LayoutElementBuilders.Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(toggleMetricClick).build())
            .addContent(heroText)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(1f)).build())
            .addContent(subtitleText)
            .build()

        // --- 3. Sleek In-Card Horizontal Progress Bar ---
        val barWidth = 126f
        val barHeight = 4f
        val fillWidth = (barWidth * progressFraction.coerceIn(0.03f, 1f))

        val fillSegment = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.dp(fillWidth))
            .setHeight(DimensionBuilders.dp(barHeight))
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(accentColorArgb))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(2f)).build())
                            .build()
                    )
                    .build()
            )
            .build()

        val horizontalProgressBar = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.dp(barWidth))
            .setHeight(DimensionBuilders.dp(barHeight))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(0x33334155))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(2f)).build())
                            .build()
                    )
                    .build()
            )
            .addContent(fillSegment)
            .build()

        // --- 4. Teacher & Time Line (Zero Room displays) ---
        val teacherLine = Text.Builder(this, teacherOrTime)
            .setTypography(Typography.TYPOGRAPHY_BODY2)
            .setColor(ColorBuilders.argb(0xFFCBD5E1.toInt()))
            .setMaxLines(1)
            .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
            .build()

        // Assemble center column
        val centerColumn = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.wrap())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(classHeaderRow)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
            .addContent(heroColumn)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
            .addContent(horizontalProgressBar)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
            .addContent(teacherLine)
            .build()

        // Secondary bottom chip
        val chip = CompactChip.Builder(
            this,
            buttonText,
            openAppModifier,
            deviceParams
        )
        .setChipColors(
            ChipColors(
                ColorBuilders.argb(0xFF1E293B.toInt()),
                ColorBuilders.argb(0xFFFFFFFF.toInt())
            )
        )
        .build()

        // Top Brand Header: Official Crest Graphic + Lornshill pill
        val brandHeader = buildBrandHeader()

        // Refined circular perimeter indicator with 4.5dp stroke
        val edgeArch = CircularProgressIndicator.Builder()
            .setProgress(progressFraction.coerceIn(0.01f, 1.0f))
            .setStrokeWidth(DimensionBuilders.dp(4.5f))
            .setCircularProgressIndicatorColors(
                ProgressIndicatorColors(
                    ColorBuilders.argb(accentColorArgb),
                    ColorBuilders.argb(0x26334155)
                )
            )
            .build()

        return EdgeContentLayout.Builder(deviceParams)
            .setPrimaryLabelTextContent(brandHeader)
            .setContent(centerColumn)
            .setSecondaryLabelTextContent(chip)
            .setEdgeContent(edgeArch)
            .build()
    }

    /**
     * Builds the resting tile layout (No classes / weekend / finish / empty).
     */
    private fun buildRestingTileLayout(
        deviceParams: DeviceParametersBuilders.DeviceParameters,
        badgeText: String,
        headline: String,
        subtitle: String,
        buttonText: String = "Open",
        accentColorArgb: Int = 0xFF38BDF8.toInt()
    ): LayoutElementBuilders.LayoutElement {
        val launchAppAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName(WatchMainActivity::class.java.name)
                    .build()
            )
            .build()

        val clickModifier = ModifiersBuilders.Clickable.Builder()
            .setId(CLICK_ID_OPEN_APP)
            .setOnClick(launchAppAction)
            .build()

        val badgeBox = LayoutElementBuilders.Box.Builder()
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(0x2638BDF8))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(8f)).build())
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(8f))
                            .setEnd(DimensionBuilders.dp(8f))
                            .setTop(DimensionBuilders.dp(2f))
                            .setBottom(DimensionBuilders.dp(2f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                Text.Builder(this, badgeText)
                    .setTypography(Typography.TYPOGRAPHY_CAPTION2)
                    .setColor(ColorBuilders.argb(accentColorArgb))
                    .setMaxLines(1)
                    .build()
            )
            .build()

        val centerColumn = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.wrap())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(clickModifier).build())
            .addContent(badgeBox)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(6f)).build())
            .addContent(
                Text.Builder(this, headline)
                    .setTypography(Typography.TYPOGRAPHY_TITLE2)
                    .setColor(ColorBuilders.argb(0xFFFFFFFF.toInt()))
                    .setMaxLines(1)
                    .build()
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(3f)).build())
            .addContent(
                Text.Builder(this, subtitle)
                    .setTypography(Typography.TYPOGRAPHY_BODY2)
                    .setColor(ColorBuilders.argb(0xFFCBD5E1.toInt()))
                    .setMaxLines(1)
                    .build()
            )
            .build()

        val chip = CompactChip.Builder(
            this,
            buttonText,
            clickModifier,
            deviceParams
        )
        .setChipColors(
            ChipColors(
                ColorBuilders.argb(0xFF1E293B.toInt()),
                ColorBuilders.argb(0xFFFFFFFF.toInt())
            )
        )
        .build()

        val brandHeader = buildBrandHeader()

        return EdgeContentLayout.Builder(deviceParams)
            .setPrimaryLabelTextContent(brandHeader)
            .setContent(centerColumn)
            .setSecondaryLabelTextContent(chip)
            .build()
    }

    /**
     * Builds the high-contrast Brand Header pill featuring the official Lornshill Academy Crest.
     * Replaces the unstyled blue "LORNSHILL" text.
     */
    private fun buildBrandHeader(): LayoutElementBuilders.LayoutElement {
        val logoImage = LayoutElementBuilders.Image.Builder()
            .setResourceId(ID_IMAGE_CREST)
            .setWidth(DimensionBuilders.dp(16f))
            .setHeight(DimensionBuilders.dp(16f))
            .setContentScaleMode(LayoutElementBuilders.CONTENT_SCALE_MODE_FIT)
            .build()

        val brandText = Text.Builder(this, "LORNSHILL")
            .setTypography(Typography.TYPOGRAPHY_CAPTION2)
            .setColor(ColorBuilders.argb(0xFFFFFFFF.toInt()))
            .setMaxLines(1)
            .build()

        val row = LayoutElementBuilders.Row.Builder()
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(logoImage)
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(DimensionBuilders.dp(4.5f)).build())
            .addContent(brandText)
            .build()

        return LayoutElementBuilders.Box.Builder()
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(0x800F172A.toInt()))
                            .setCorner(ModifiersBuilders.Corner.Builder().setRadius(DimensionBuilders.dp(10f)).build())
                            .build()
                    )
                    .setBorder(
                        ModifiersBuilders.Border.Builder()
                            .setWidth(DimensionBuilders.dp(0.8f))
                            .setColor(ColorBuilders.argb(0x4038BDF8))
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(8f))
                            .setEnd(DimensionBuilders.dp(8f))
                            .setTop(DimensionBuilders.dp(2f))
                            .setBottom(DimensionBuilders.dp(2f))
                            .build()
                    )
                    .build()
            )
            .addContent(row)
            .build()
    }

    /**
     * Creates a ProtoLayout DynamicString countdown expression that ticks live in seconds.
     */
    private fun buildDynamicCountdown(
        targetInstant: Instant,
        fallbackText: String,
        countUp: Boolean = false,
        startInstant: Instant? = null
    ): TypeBuilders.StringProp {
        return try {
            val now = DynamicBuilders.DynamicInstant.platformTimeWithSecondsPrecision()
            val duration = if (countUp && startInstant != null) {
                val start = DynamicBuilders.DynamicInstant.withSecondsPrecision(startInstant)
                start.durationUntil(now)
            } else {
                val target = DynamicBuilders.DynamicInstant.withSecondsPrecision(targetInstant)
                now.durationUntil(target)
            }

            val minutes = duration.toIntMinutes()
            val seconds = duration.getSecondsPart()

            val formatter = DynamicBuilders.DynamicInt32.IntFormatter.Builder()
                .setMinIntegerDigits(2)
                .build()

            val minStr = minutes.format(formatter)
            val secStr = seconds.format(formatter)
            val colonStr = DynamicBuilders.DynamicString.constant(":")
            val dynamicCountdown = minStr.concat(colonStr).concat(secStr)

            TypeBuilders.StringProp.Builder(fallbackText)
                .setDynamicValue(dynamicCountdown)
                .build()
        } catch (_: Exception) {
            TypeBuilders.StringProp.Builder(fallbackText).build()
        }
    }
}
