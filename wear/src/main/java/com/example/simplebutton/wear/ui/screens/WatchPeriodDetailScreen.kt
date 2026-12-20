package com.example.simplebutton.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.example.simplebutton.model.PeriodCountdownStatus
import com.example.simplebutton.model.PeriodState
import com.example.simplebutton.model.PrecisePeriodCountdownStatus
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.wear.data.WatchTimetableRepository
import com.example.simplebutton.wear.ui.theme.Lexend
import com.example.simplebutton.wear.ui.theme.Staatliches
import com.example.simplebutton.wear.ui.theme.WatchAmber
import com.example.simplebutton.wear.ui.theme.WatchAmberGlow
import com.example.simplebutton.wear.ui.theme.WatchBorderSubtle
import com.example.simplebutton.wear.ui.theme.WatchCardGradient
import com.example.simplebutton.wear.ui.theme.WatchCobalt
import com.example.simplebutton.wear.ui.theme.WatchCobaltGlow
import com.example.simplebutton.wear.ui.theme.WatchCyan
import com.example.simplebutton.wear.ui.theme.WatchCyanGlow
import com.example.simplebutton.wear.ui.theme.WatchEmerald
import com.example.simplebutton.wear.ui.theme.WatchEmeraldGlow
import com.example.simplebutton.wear.ui.theme.WatchPureBlack
import com.example.simplebutton.wear.ui.theme.WatchSurfaceCardElevated
import com.example.simplebutton.wear.ui.theme.WatchTextMuted
import com.example.simplebutton.wear.ui.theme.WatchTextPrimary
import com.example.simplebutton.wear.ui.theme.WatchTextSecondary
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.format.DateTimeFormatter

@Composable
fun WatchPeriodDetailScreen(
    repository: WatchTimetableRepository,
    period: TimetablePeriod,
    onDismiss: () -> Unit
) {
    // 1-second live ticker to keep countdowns and clock synchronized to the exact second
    var currentTime by remember { mutableStateOf(repository.getEffectiveTime()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            currentTime = repository.getEffectiveTime()
        }
    }

    val countdown = repository.getPreciseCountdownStatus(period, currentTime)

    WatchPeriodDetailContent(
        period = period,
        countdown = countdown,
        currentTimeFormatted = currentTime.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
        onDismiss = onDismiss
    )
}

// Overload for testing or static previews
@Composable
fun WatchPeriodDetailScreen(
    period: TimetablePeriod,
    countdownStatus: PeriodCountdownStatus,
    onDismiss: () -> Unit
) {
    val fallback = PrecisePeriodCountdownStatus(
        state = countdownStatus.state,
        totalSecondsDiff = countdownStatus.minutesDiff * 60,
        minutes = countdownStatus.minutesDiff,
        seconds = 0,
        badgeText = countdownStatus.badgeText,
        badgeTextWithSeconds = countdownStatus.badgeText,
        progressFraction = 0f
    )
    WatchPeriodDetailContent(
        period = period,
        countdown = fallback,
        currentTimeFormatted = null,
        onDismiss = onDismiss
    )
}

@Composable
private fun WatchPeriodDetailContent(
    period: TimetablePeriod,
    countdown: PrecisePeriodCountdownStatus,
    currentTimeFormatted: String?,
    onDismiss: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0, initialCenterItemScrollOffset = 0)

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        modifier = Modifier
            .fillMaxSize()
            .background(WatchPureBlack)
    ) {
        ScalingLazyColumn(
            state = listState,
            autoCentering = null,
            contentPadding = PaddingValues(top = 34.dp, bottom = 44.dp, start = 10.dp, end = 10.dp),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Period and Day Header Badge
            item {
                Box(
                    modifier = Modifier
                        .background(WatchCyanGlow, RoundedCornerShape(16.dp))
                        .border(1.dp, WatchCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${period.formattedPeriodTitle.uppercase()} • ${period.dayOfWeek.name}",
                        fontFamily = Lexend,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchCyan,
                        letterSpacing = 1.sp
                    )
                }
            }

            // Big Readable Subject Title with Department Emoji
            item {
                Text(
                    text = "${period.departmentEmoji}  ${period.subject.ifBlank { "Free Period" }}",
                    fontFamily = Lexend,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                )
            }

            // EXTENDED LIVE COUNTDOWN BADGE (With Seconds Precision)
            item {
                val (badgeBg, badgeBorder, badgeTextColor) = when (countdown.state) {
                    PeriodState.IN_PROGRESS -> Triple(WatchEmeraldGlow, WatchEmerald, WatchEmerald)
                    PeriodState.STARTING_NOW -> Triple(WatchAmberGlow, WatchAmber, WatchAmber)
                    PeriodState.UPCOMING -> Triple(WatchCobaltGlow, WatchCobalt, WatchCyan)
                    PeriodState.PASSED -> Triple(WatchBorderSubtle, WatchTextMuted, WatchTextSecondary)
                }

                Box(
                    modifier = Modifier
                        .background(badgeBg, RoundedCornerShape(14.dp))
                        .border(1.dp, badgeBorder.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(badgeTextColor, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (countdown.state) {
                                PeriodState.IN_PROGRESS -> "In Progress • ${countdown.badgeTextWithSeconds}"
                                PeriodState.STARTING_NOW -> countdown.badgeTextWithSeconds
                                PeriodState.UPCOMING -> countdown.badgeTextWithSeconds
                                PeriodState.PASSED -> "Class Completed"
                            },
                            fontFamily = Lexend,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = badgeTextColor
                        )
                    }
                }
            }

            // In-Progress Live Elapsed Progress Bar
            if (countdown.state == PeriodState.IN_PROGRESS) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(WatchBorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = countdown.progressFraction)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(WatchEmerald)
                        )
                    }
                }
            }

            // EXTENDED LIVE CLOCK WITH SECONDS
            if (currentTimeFormatted != null) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .background(WatchSurfaceCardElevated, RoundedCornerShape(12.dp))
                            .border(1.dp, WatchBorderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "CLOCK: $currentTimeFormatted",
                            fontFamily = Lexend,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchTextSecondary,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Teacher & Time Details Card (NO rooms, purely teacher & scheduled time)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(WatchCardGradient)
                        .border(1.dp, WatchBorderSubtle, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Teacher Row
                        if (period.teacher.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "TEACHER",
                                    fontFamily = Lexend,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WatchTextSecondary
                                )

                                Text(
                                    text = period.teacher,
                                    fontFamily = Lexend,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WatchTextPrimary
                                )
                            }
                        }

                        // Time Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "SCHEDULED",
                                fontFamily = Lexend,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchTextSecondary
                            )

                            Text(
                                text = period.formattedTime,
                                fontFamily = Lexend,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchAmber
                            )
                        }

                        // Duration Row
                        val periodDurationMins = Duration.between(period.startTime, period.endTime).toMinutes()
                        if (periodDurationMins > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "DURATION",
                                    fontFamily = Lexend,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WatchTextSecondary
                                )

                                Text(
                                    text = "$periodDurationMins mins",
                                    fontFamily = Lexend,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WatchTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Back Button
            item {
                Chip(
                    onClick = onDismiss,
                    label = {
                        Text(
                            text = "‹ Back",
                            fontFamily = Lexend,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchCyan,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    colors = ChipDefaults.chipColors(
                        backgroundColor = WatchSurfaceCardElevated,
                        contentColor = WatchCyan
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
