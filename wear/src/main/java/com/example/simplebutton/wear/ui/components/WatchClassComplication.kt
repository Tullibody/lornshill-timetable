package com.example.simplebutton.wear.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Text
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.wear.data.WatchTimetableRepository
import com.example.simplebutton.wear.ui.theme.Lexend
import com.example.simplebutton.wear.ui.theme.Staatliches
import com.example.simplebutton.wear.ui.theme.WatchActiveCardGradient
import com.example.simplebutton.wear.ui.theme.WatchAmber
import com.example.simplebutton.wear.ui.theme.WatchAmberGlow
import com.example.simplebutton.wear.ui.theme.WatchBorderSubtle
import com.example.simplebutton.wear.ui.theme.WatchCardGradient
import com.example.simplebutton.wear.ui.theme.WatchCobalt
import com.example.simplebutton.wear.ui.theme.WatchCyan
import com.example.simplebutton.wear.ui.theme.WatchCyanGlow
import com.example.simplebutton.wear.ui.theme.WatchEmerald
import com.example.simplebutton.wear.ui.theme.WatchEmeraldGlow
import com.example.simplebutton.wear.ui.theme.WatchSurfaceCard
import com.example.simplebutton.wear.ui.theme.WatchSurfaceDark
import com.example.simplebutton.wear.ui.theme.WatchTextMuted
import com.example.simplebutton.wear.ui.theme.WatchTextPrimary
import com.example.simplebutton.wear.ui.theme.WatchTextSecondary
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime

/**
 * Metric display mode for the hero complication readout:
 * - REMAINING: Remaining time countdown (default, e.g. "24:18")
 * - ELAPSED: Elapsed time count-up (e.g. "25:42")
 * - PERCENTAGE: Completion percentage (e.g. "51%")
 */
enum class ComplicationMetricMode {
    REMAINING,
    ELAPSED,
    PERCENTAGE
}

private enum class MilestoneHaptic {
    HALFWAY,
    PACK_UP
}

/**
 * Glanceable, high-contrast Hero Card for the active or next class.
 *
 * Designed specifically for Wear OS readability:
 * - Circular filling arch has been migrated to the Wear OS Tile for edge-to-edge aesthetics.
 * - Displays prominent, live ticking countdown in seconds.
 * - ZERO room displays across all states (Subject, Teacher, Time only).
 */
@Composable
fun WatchClassComplication(
    currentPeriod: TimetablePeriod?,
    nextPeriod: TimetablePeriod?,
    effectiveTime: LocalTime,
    effectiveDay: DayOfWeek,
    repository: WatchTimetableRepository,
    onOpenPeriodDetail: (TimetablePeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Tap-to-cycle metric mode: Remaining -> Elapsed -> Percentage
    var metricMode by remember { mutableStateOf(ComplicationMetricMode.REMAINING) }

    // Stealth haptic tracker: tracks milestones already fired for this period session
    var lastHapticPeriodId by remember { mutableStateOf<String?>(null) }
    var halfwayFired by remember { mutableStateOf(false) }
    var packUpFired by remember { mutableStateOf(false) }

    // Reset haptic tracking when current period changes
    LaunchedEffect(currentPeriod?.id) {
        if (currentPeriod?.id != lastHapticPeriodId) {
            lastHapticPeriodId = currentPeriod?.id
            halfwayFired = false
            packUpFired = false
        }
    }

    if (currentPeriod != null) {
        val countdown = repository.getPreciseCountdownStatus(currentPeriod, effectiveTime)
        val progressFraction = countdown.progressFraction
        val remainingSecs = countdown.totalSecondsDiff
        val isLastFiveMinutes = remainingSecs in 1..300

        // Total duration for elapsed calculation
        val totalSecs = Duration.between(currentPeriod.bellStartTime, currentPeriod.bellEndTime).seconds.coerceAtLeast(1)
        val elapsedSecs = (totalSecs - remainingSecs).coerceAtLeast(0)
        val elapsedMins = elapsedSecs / 60
        val elapsedSecRemainder = elapsedSecs % 60
        val percentValue = (progressFraction * 100f).toInt().coerceIn(0, 100)

        // Milestone Haptic Trigger
        LaunchedEffect(progressFraction, remainingSecs) {
            if (progressFraction >= 0.5f && !halfwayFired) {
                halfwayFired = true
                triggerHaptic(context, MilestoneHaptic.HALFWAY)
            }
            if (isLastFiveMinutes && !packUpFired) {
                packUpFired = true
                triggerHaptic(context, MilestoneHaptic.PACK_UP)
            }
        }

        val cardBorderColor by animateColorAsState(
            targetValue = if (isLastFiveMinutes) WatchAmber else WatchEmerald,
            animationSpec = tween(durationMillis = 500),
            label = "CardBorderColor"
        )

        // Hero Active Class Card (Clean card layout, zero room display)
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(WatchActiveCardGradient)
                .border(1.5.dp, cardBorderColor, RoundedCornerShape(22.dp))
                .clickable { onOpenPeriodDetail(currentPeriod) }
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Top Header Row: Period Badge, Subject, and Status Tag
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .background(if (isLastFiveMinutes) WatchAmber else WatchEmerald, CircleShape)
                        ) {
                            Text(
                                text = "P${currentPeriod.periodIndex}",
                                fontFamily = Lexend,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Text(
                            text = "${currentPeriod.departmentEmoji} ${currentPeriod.subject}",
                            fontFamily = Lexend,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(
                                if (isLastFiveMinutes) WatchAmberGlow else WatchEmeraldGlow,
                                RoundedCornerShape(8.dp)
                            )
                            .border(
                                0.8.dp,
                                if (isLastFiveMinutes) WatchAmber.copy(alpha = 0.5f) else WatchEmerald.copy(alpha = 0.5f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isLastFiveMinutes) "PACK UP" else "NOW",
                            fontFamily = Staatliches,
                            fontSize = 11.sp,
                            color = if (isLastFiveMinutes) WatchAmber else WatchEmerald,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Hero Countdown Readout (Tappable to cycle remaining / elapsed / percent)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            metricMode = when (metricMode) {
                                ComplicationMetricMode.REMAINING -> ComplicationMetricMode.ELAPSED
                                ComplicationMetricMode.ELAPSED -> ComplicationMetricMode.PERCENTAGE
                                ComplicationMetricMode.PERCENTAGE -> ComplicationMetricMode.REMAINING
                            }
                        }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        when (metricMode) {
                            ComplicationMetricMode.REMAINING -> {
                                Text(
                                    text = String.format("%02d:%02d", countdown.minutes, countdown.seconds),
                                    fontFamily = Staatliches,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = if (isLastFiveMinutes) WatchAmber else WatchTextPrimary,
                                    letterSpacing = 1.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (isLastFiveMinutes) "PACK UP SOON" else "TIME REMAINING",
                                    fontFamily = Lexend,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLastFiveMinutes) WatchAmber else WatchTextSecondary,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            ComplicationMetricMode.ELAPSED -> {
                                Text(
                                    text = String.format("%02d:%02d", elapsedMins, elapsedSecRemainder),
                                    fontFamily = Staatliches,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = WatchCyan,
                                    letterSpacing = 1.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "TIME ELAPSED",
                                    fontFamily = Lexend,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WatchCyan,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            ComplicationMetricMode.PERCENTAGE -> {
                                Text(
                                    text = "$percentValue%",
                                    fontFamily = Staatliches,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = if (isLastFiveMinutes) WatchAmber else WatchEmerald,
                                    letterSpacing = 1.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "CLASS COMPLETED",
                                    fontFamily = Lexend,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WatchTextSecondary,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Horizontal Class Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x33334155))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = progressFraction.coerceIn(0.01f, 1f))
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (isLastFiveMinutes) WatchAmber else WatchEmerald)
                    )
                }

                Spacer(modifier = Modifier.height(7.dp))

                // Teacher & Scheduled Time Row (ZERO rooms)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (currentPeriod.teacher.isNotBlank()) {
                            "${currentPeriod.teacher} · ${currentPeriod.formattedTime}"
                        } else {
                            currentPeriod.formattedTime
                        },
                        fontFamily = Lexend,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = WatchTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Up Next Preview Strip (ZERO rooms)
                if (nextPeriod != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WatchSurfaceDark)
                            .border(0.8.dp, WatchBorderSubtle, RoundedCornerShape(12.dp))
                            .clickable { onOpenPeriodDetail(nextPeriod) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "➔ NEXT:",
                                fontFamily = Lexend,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchCyan
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${nextPeriod.departmentEmoji} ${nextPeriod.subject}${if (nextPeriod.teacher.isNotBlank()) " (${nextPeriod.teacher})" else ""}",
                                fontFamily = Lexend,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WatchTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    } else if (nextPeriod != null) {
        // UPCOMING / PASSING PERIOD CARD (ZERO rooms)
        val countdown = repository.getPreciseCountdownStatus(nextPeriod, effectiveTime)

        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(WatchCardGradient)
                .border(1.5.dp, WatchCyan, RoundedCornerShape(22.dp))
                .clickable { onOpenPeriodDetail(nextPeriod) }
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .background(WatchCobalt, CircleShape)
                        ) {
                            Text(
                                text = "P${nextPeriod.periodIndex}",
                                fontFamily = Lexend,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Text(
                            text = "${nextPeriod.departmentEmoji} ${nextPeriod.subject}",
                            fontFamily = Lexend,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(WatchCyanGlow, RoundedCornerShape(8.dp))
                            .border(0.8.dp, WatchCyan.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "UP NEXT",
                            fontFamily = Staatliches,
                            fontSize = 11.sp,
                            color = WatchCyan,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Large Countdown
                Text(
                    text = String.format("%02d:%02d", countdown.minutes, countdown.seconds),
                    fontFamily = Staatliches,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Normal,
                    color = WatchCyan,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "STARTS AT ${nextPeriod.formattedStartTime}",
                    fontFamily = Lexend,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchTextSecondary,
                    letterSpacing = 0.8.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Teacher info (ZERO rooms)
                Text(
                    text = if (nextPeriod.teacher.isNotBlank()) {
                        "Teacher: ${nextPeriod.teacher}"
                    } else {
                        "Period ${nextPeriod.periodIndex} · ${nextPeriod.formattedTime}"
                    },
                    fontFamily = Lexend,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = WatchTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        // RESTING STATE (Weekend / School Day Over / No Timetable)
        val isWeekend = effectiveDay == DayOfWeek.SATURDAY || effectiveDay == DayOfWeek.SUNDAY
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(WatchCardGradient)
                .border(1.dp, WatchBorderSubtle, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isWeekend) "WEEKEND REST ☀️" else "NO ACTIVE CLASS",
                    fontFamily = Lexend,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isWeekend) "No classes scheduled today" else "You're done for the day or between terms",
                    fontFamily = Lexend,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = WatchTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Triggers subtle haptic feedback for in-class milestones.
 */
private fun triggerHaptic(context: Context, type: MilestoneHaptic) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (type) {
                MilestoneHaptic.HALFWAY -> {
                    // Two gentle taps (50% mark)
                    val timings = longArrayOf(0, 50, 70, 50)
                    val amplitudes = intArrayOf(0, 100, 0, 100)
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                }
                MilestoneHaptic.PACK_UP -> {
                    // Three distinct alert taps (5 min warning)
                    val timings = longArrayOf(0, 70, 60, 70, 60, 70)
                    val amplitudes = intArrayOf(0, 170, 0, 170, 0, 170)
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                }
            }
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0, 60, 60, 60), -1)
        }
    } catch (_: Exception) {
        // Graceful silent fallback
    }
}
