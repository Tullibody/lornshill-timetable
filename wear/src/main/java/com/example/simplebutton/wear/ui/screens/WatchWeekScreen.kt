package com.example.simplebutton.wear.ui.screens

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.wear.data.WatchTimetableRepository
import com.example.simplebutton.wear.ui.theme.Lexend
import com.example.simplebutton.wear.ui.theme.WatchAmber
import com.example.simplebutton.wear.ui.theme.WatchBorderSubtle
import com.example.simplebutton.wear.ui.theme.WatchButtonGradient
import com.example.simplebutton.wear.ui.theme.WatchCardGradient
import com.example.simplebutton.wear.ui.theme.WatchCobalt
import com.example.simplebutton.wear.ui.theme.WatchCyan
import com.example.simplebutton.wear.ui.theme.WatchCyanGlow
import com.example.simplebutton.wear.ui.theme.WatchPureBlack
import com.example.simplebutton.wear.ui.theme.WatchSubtleCardGradient
import com.example.simplebutton.wear.ui.theme.WatchSurfaceCardElevated
import com.example.simplebutton.wear.ui.theme.WatchSurfaceDark
import com.example.simplebutton.wear.ui.theme.WatchTextMuted
import com.example.simplebutton.wear.ui.theme.WatchTextPrimary
import com.example.simplebutton.wear.ui.theme.WatchTextSecondary
import java.time.DayOfWeek

@Composable
fun WatchWeekScreen(
    repository: WatchTimetableRepository,
    onSelectPeriod: (TimetablePeriod) -> Unit,
    onBack: () -> Unit
) {
    val initialDay = when (repository.getEffectiveDay()) {
        DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> DayOfWeek.MONDAY
        else -> repository.getEffectiveDay()
    }
    var selectedDay by remember { mutableStateOf(initialDay) }
    WatchWeekScreen(
        repository = repository,
        selectedDay = selectedDay,
        onDaySelected = { selectedDay = it },
        onSelectPeriod = onSelectPeriod,
        onBack = onBack
    )
}

@Composable
fun WatchWeekScreen(
    repository: WatchTimetableRepository,
    selectedDay: DayOfWeek,
    onDaySelected: (DayOfWeek) -> Unit,
    onSelectPeriod: (TimetablePeriod) -> Unit,
    onBack: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0, initialCenterItemScrollOffset = 0)

    val daysOfWeek = listOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY
    )

    val periodsForSelectedDay = repository.getPeriodsForDay(selectedDay)
    val currentDayIndex = daysOfWeek.indexOf(selectedDay).coerceAtLeast(0)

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
            // Top Screen Badge
            item {
                Box(
                    modifier = Modifier
                        .background(WatchCyanGlow, RoundedCornerShape(16.dp))
                        .border(1.dp, WatchCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "WEEK SCHEDULE",
                        fontFamily = Lexend,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchCyan,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            // Interactive Day Switcher: Arrow Buttons + Full Day Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Previous Day Circular Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(WatchSurfaceCardElevated)
                            .border(1.dp, WatchBorderSubtle, CircleShape)
                            .clickable {
                                val prevIdx = if (currentDayIndex > 0) currentDayIndex - 1 else daysOfWeek.lastIndex
                                onDaySelected(daysOfWeek[prevIdx])
                            }
                    ) {
                        Text(
                            text = "‹",
                            fontFamily = Lexend,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchCyan,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Centered Current Day Name & Schedule Summary
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = selectedDay.name,
                            fontFamily = Lexend,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchTextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = when (selectedDay) {
                                DayOfWeek.MONDAY -> "7 Periods • Ends 15:45"
                                DayOfWeek.WEDNESDAY -> "6 Periods • Ends 14:40"
                                DayOfWeek.FRIDAY -> "6 Periods • Ends 15:00"
                                else -> "6 Periods • Ends 14:55"
                            },
                            fontFamily = Lexend,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WatchTextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }

                    // Next Day Circular Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(WatchSurfaceCardElevated)
                            .border(1.dp, WatchBorderSubtle, CircleShape)
                            .clickable {
                                val nextIdx = if (currentDayIndex < daysOfWeek.lastIndex) currentDayIndex + 1 else 0
                                onDaySelected(daysOfWeek[nextIdx])
                            }
                    ) {
                        Text(
                            text = "›",
                            fontFamily = Lexend,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchCyan,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Circular Day Selector Pills (M, Tu, W, Th, F)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    daysOfWeek.forEach { day ->
                        val isSelected = day == selectedDay
                        val dayLabel = when (day) {
                            DayOfWeek.MONDAY -> "M"
                            DayOfWeek.TUESDAY -> "Tu"
                            DayOfWeek.WEDNESDAY -> "W"
                            DayOfWeek.THURSDAY -> "Th"
                            DayOfWeek.FRIDAY -> "F"
                            else -> ""
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(horizontal = 2.5.dp)
                                .size(31.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) WatchButtonGradient else WatchSubtleCardGradient
                                )
                                .then(
                                    if (isSelected) Modifier.border(1.5.dp, WatchCyan, CircleShape)
                                    else Modifier.border(1.dp, WatchBorderSubtle, CircleShape)
                                )
                                .clickable { onDaySelected(day) }
                        ) {
                            Text(
                                text = dayLabel,
                                fontFamily = Lexend,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) Color.White else WatchTextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Periods List (ZERO rooms, purely Subject + Teacher + Time)
            items(periodsForSelectedDay) { period ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (period.isAssigned) WatchCardGradient else WatchSubtleCardGradient
                        )
                        .border(1.dp, WatchBorderSubtle, RoundedCornerShape(20.dp))
                        .clickable { onSelectPeriod(period) }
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
                                    if (period.isAssigned) WatchCobalt else WatchTextMuted.copy(alpha = 0.25f),
                                    CircleShape
                                )
                        ) {
                            Text(
                                text = "P${period.periodIndex}",
                                fontFamily = Lexend,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (period.isAssigned) Color.White else WatchTextMuted
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Subject & Teacher Info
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
                                    fontWeight = FontWeight.Bold,
                                    color = if (period.isAssigned) WatchTextPrimary else WatchTextMuted,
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
                                color = WatchTextSecondary,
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
                                color = if (period.isAssigned) WatchCyan else WatchTextMuted,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = period.formattedEndTime,
                                fontFamily = Lexend,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = WatchTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Back to Home Button
            item {
                Chip(
                    onClick = onBack,
                    label = {
                        Text(
                            text = "Back to Home",
                            fontFamily = Lexend,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    colors = ChipDefaults.chipColors(
                        backgroundColor = WatchSurfaceCardElevated,
                        contentColor = WatchTextPrimary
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
