package com.example.simplebutton.wear.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.example.simplebutton.model.PeriodState
import com.example.simplebutton.model.PrecisePeriodCountdownStatus
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.wear.R
import com.example.simplebutton.wear.data.WatchTimetableRepository
import com.example.simplebutton.wear.ui.components.WatchClassComplication
import com.example.simplebutton.wear.ui.theme.Lexend
import com.example.simplebutton.wear.ui.theme.Staatliches
import com.example.simplebutton.wear.ui.theme.WatchActiveCardGradient
import com.example.simplebutton.wear.ui.theme.WatchAmber
import com.example.simplebutton.wear.ui.theme.WatchAmberGlow
import com.example.simplebutton.wear.ui.theme.WatchBorderSubtle
import com.example.simplebutton.wear.ui.theme.WatchButtonGradient
import com.example.simplebutton.wear.ui.theme.WatchCardGradient
import com.example.simplebutton.wear.ui.theme.WatchCobalt
import com.example.simplebutton.wear.ui.theme.WatchCobaltGlow
import com.example.simplebutton.wear.ui.theme.WatchCyan
import com.example.simplebutton.wear.ui.theme.WatchCyanGlow
import com.example.simplebutton.wear.ui.theme.WatchEmerald
import com.example.simplebutton.wear.ui.theme.WatchEmeraldGlow
import com.example.simplebutton.wear.ui.theme.WatchPassedCardGradient
import com.example.simplebutton.wear.ui.theme.WatchPureBlack
import com.example.simplebutton.wear.ui.theme.WatchSubtleCardGradient
import com.example.simplebutton.wear.ui.theme.WatchSurfaceCard
import com.example.simplebutton.wear.ui.theme.WatchSurfaceCardElevated
import com.example.simplebutton.wear.ui.theme.WatchSurfaceDark
import com.example.simplebutton.wear.ui.theme.WatchTextMuted
import com.example.simplebutton.wear.ui.theme.WatchTextPrimary
import com.example.simplebutton.wear.ui.theme.WatchTextSecondary
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun WatchHomeScreen(
    repository: WatchTimetableRepository,
    onOpenPeriodDetail: (TimetablePeriod) -> Unit,
    onOpenWeekView: () -> Unit,
    onOpenLunch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0, initialCenterItemScrollOffset = 0)

    // 1-second live ticker to keep countdowns and extended clock synchronized
    var currentTime by remember { mutableStateOf(repository.getEffectiveTime()) }
    var currentDay by remember { mutableStateOf(repository.getEffectiveDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            currentTime = repository.getEffectiveTime()
            currentDay = repository.getEffectiveDay()
        }
    }

    val (currentPeriod, nextPeriod) = repository.getCurrentAndNextPeriod(currentTime, currentDay)
    val todayPeriods = repository.getPeriodsForDay(currentDay)

    val isWeekend = currentDay == DayOfWeek.SATURDAY || currentDay == DayOfWeek.SUNDAY
    val dayFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM")
    val formattedDate = LocalDate.now().format(dayFormatter)
    val clockTimeString = currentTime.format(DateTimeFormatter.ofPattern("HH:mm:ss"))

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
            // Top Header: Soft Rounded Brand Pill with Crest & Lornshill Timetable
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(WatchButtonGradient, RoundedCornerShape(18.dp))
                            .border(1.dp, WatchCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_lornshill_logo),
                                contentDescription = "Lornshill Academy Crest",
                                modifier = Modifier
                                    .size(19.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LORNSHILL TIMETABLE",
                                fontFamily = Staatliches,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = Color.White,
                                letterSpacing = 1.1.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (isWeekend) "Weekend • No School ($clockTimeString)" else "$formattedDate • $clockTimeString",
                        fontFamily = Lexend,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = WatchTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Off School Mode Status Pill (when enabled on phone)
            if (repository.isOffSchoolMode.value) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(WatchAmber.copy(alpha = 0.20f))
                            .border(1.dp, WatchAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "🏖️ OFF SCHOOL MODE",
                            fontFamily = Lexend,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchAmber,
                            letterSpacing = 0.6.sp
                        )
                    }
                }
            }

            // =========================================================================
            // HIGH-EFFICIENCY IN-CLASS COMPLICATION (Glanceable Focal Point)
            // =========================================================================
            if (currentPeriod != null || nextPeriod != null) {
                item {
                    WatchClassComplication(
                        currentPeriod = currentPeriod,
                        nextPeriod = nextPeriod,
                        effectiveTime = currentTime,
                        effectiveDay = currentDay,
                        repository = repository,
                        onOpenPeriodDetail = onOpenPeriodDetail
                    )
                }
            } else if (!repository.hasTimetable) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(WatchCardGradient)
                            .border(1.5.dp, WatchAmber.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                            .clickable { onOpenSettings() }
                            .padding(16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No Timetable Loaded",
                                fontFamily = Lexend,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap to sync with phone or select preset",
                                fontFamily = Lexend,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                color = WatchAmber
                            )
                        }
                    }
                }
            } else {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(WatchCardGradient)
                            .border(1.2.dp, WatchCyan.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                            .clickable { onOpenWeekView() }
                            .padding(16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isWeekend) "Enjoy your weekend! ☀️" else "Classes finished for today! 🎉",
                                fontFamily = Lexend,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchTextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "View the full week schedule below",
                                fontFamily = Lexend,
                                fontSize = 12.sp,
                                color = WatchTextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Today's Schedule Section Title
            if (!isWeekend && todayPeriods.any { it.isAssigned }) {
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "TODAY'S CLASSES",
                        fontFamily = Lexend,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchCyan,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        textAlign = TextAlign.Center
                    )
                }

                // Today's Periods List (ZERO rooms, purely Subject + Teacher + Time)
                items(todayPeriods) { period ->
                    val countdown = repository.getCountdownStatus(period, currentTime)
                    val isCurrent = countdown.state == PeriodState.IN_PROGRESS
                    val isPassed = countdown.state == PeriodState.PASSED

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                when {
                                    isCurrent -> WatchActiveCardGradient
                                    isPassed -> WatchPassedCardGradient
                                    period.isAssigned -> WatchCardGradient
                                    else -> WatchSubtleCardGradient
                                }
                            )
                            .border(
                                width = if (isCurrent) 1.5.dp else 1.dp,
                                color = if (isCurrent) WatchEmerald else WatchBorderSubtle,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { onOpenPeriodDetail(period) }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Circular Period Badge
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(
                                        when {
                                            isCurrent -> WatchEmerald
                                            isPassed -> WatchTextMuted.copy(alpha = 0.25f)
                                            else -> WatchCobalt
                                        },
                                        CircleShape
                                    )
                            ) {
                                Text(
                                    text = "P${period.periodIndex}",
                                    fontFamily = Lexend,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCurrent) Color.Black else Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            // Subject & Teacher info
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = period.departmentEmoji,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = period.subject.ifBlank { "Free Period" },
                                        fontFamily = Lexend,
                                        fontSize = 13.sp,
                                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Bold,
                                        color = if (isPassed) WatchTextMuted else WatchTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = period.teacher.ifBlank { "—" },
                                    fontFamily = Lexend,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isPassed) WatchTextMuted else WatchTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            // Constant, decoupled Time Column
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = period.formattedStartTime,
                                    fontFamily = Lexend,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isCurrent) WatchCyan else (if (isPassed) WatchTextMuted else WatchTextPrimary),
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = period.formattedEndTime,
                                    fontFamily = Lexend,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = if (isPassed) WatchTextMuted.copy(alpha = 0.7f) else WatchTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Quick Navigation Action Cards (Styled with WatchCardGradient & Rounded Corners)
            item {
                Spacer(modifier = Modifier.height(10.dp))
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(WatchCardGradient)
                        .border(1.dp, WatchBorderSubtle, RoundedCornerShape(22.dp))
                        .clickable { onOpenWeekView() }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "📅", fontSize = 18.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Week Timetable",
                                fontFamily = Lexend,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchTextPrimary
                            )
                            Text(
                                text = "Mon — Fri schedule",
                                fontFamily = Lexend,
                                fontSize = 10.5.sp,
                                color = WatchTextSecondary
                            )
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(WatchCardGradient)
                        .border(1.dp, WatchBorderSubtle, RoundedCornerShape(22.dp))
                        .clickable { onOpenLunch() }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "🥪", fontSize = 18.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Lunch",
                                fontFamily = Lexend,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchTextPrimary
                            )
                            Text(
                                text = "Canteen & break times",
                                fontFamily = Lexend,
                                fontSize = 10.5.sp,
                                color = WatchTextSecondary
                            )
                        }
                    }
                }
            }

            // Separate Circular Settings Button at the bottom (Dark Grey, White Icon)
            item {
                Spacer(modifier = Modifier.height(10.dp))
            }

            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF26262B))
                        .border(1.2.dp, Color(0xFF3F3F46), CircleShape)
                        .clickable { onOpenSettings() }
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_settings),
                        contentDescription = "Settings & Sync",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}
