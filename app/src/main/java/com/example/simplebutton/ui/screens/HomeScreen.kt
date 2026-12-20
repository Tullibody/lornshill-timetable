package com.example.simplebutton.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.painterResource
import com.example.simplebutton.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simplebutton.model.DailyBriefManager
import com.example.simplebutton.model.PeriodState
import com.example.simplebutton.model.SchoolSchedule
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.model.TimetableRepository
import com.example.simplebutton.notifications.SchoolVicinityChecker
import com.example.simplebutton.ui.components.BreakRowItem
import com.example.simplebutton.ui.components.CloudSyncDialog
import com.example.simplebutton.ui.components.CloudSyncTab
import com.example.simplebutton.ui.components.DailyBriefCard
import com.example.simplebutton.ui.components.FloatingNextPeriodBar
import com.example.simplebutton.ui.components.NextPeriodCard
import com.example.simplebutton.ui.components.PeriodRowItem
import com.example.simplebutton.ui.components.SyncedAvatarBadge
import com.example.simplebutton.ui.theme.Lexend
import com.example.simplebutton.ui.theme.LornshillCanvasBg
import com.example.simplebutton.ui.theme.LornshillCobalt
import com.example.simplebutton.ui.theme.LornshillHeroGradient
import com.example.simplebutton.ui.theme.LornshillNavy
import com.example.simplebutton.ui.theme.LornshillTextSecondary
import com.example.simplebutton.ui.theme.Staatliches
import com.example.simplebutton.ui.theme.appColors
import com.example.simplebutton.wear.MobileWearableSyncManager
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    repository: TimetableRepository,
    onViewFullTimetable: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditPeriod: (TimetablePeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = appColors()
    val isOffSchoolMode = repository.isEffectiveOffSchoolMode

    // 5-second ticker to update countdowns and dynamically grey out passed periods throughout the day
    var ticker by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            ticker++
        }
    }

    val effectiveTime = remember(ticker) { repository.getEffectiveTime() }
    val effectiveDay = remember(ticker) { repository.getEffectiveDay() }
    val (currentPeriod, nextPeriod) = repository.getCurrentAndNextPeriod(effectiveTime, effectiveDay)
    val countdownStatus = (currentPeriod ?: nextPeriod)?.let {
        repository.getCountdownStatus(it, effectiveTime)
    }

    val todayPeriods = repository.getPeriodsForDay(effectiveDay)
    val intervalTimes = SchoolSchedule.getIntervalTimes(effectiveDay)
    val lunchTimes = SchoolSchedule.getLunchTimes(effectiveDay)
    val intervalStr = String.format("%02d:%02d — %02d:%02d", intervalTimes.first.hour, intervalTimes.first.minute, intervalTimes.second.hour, intervalTimes.second.minute)
    val lunchStr = String.format("%02d:%02d — %02d:%02d", lunchTimes.first.hour, lunchTimes.first.minute, lunchTimes.second.hour, lunchTimes.second.minute)

    val dateDisplay = try {
        val now = LocalDate.now()
        val formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
        now.format(formatter)
    } catch (e: Exception) {
        "Friday, 11 September"
    }

    val userProfile = repository.userProfile.value
    val greetingTitle = if (userProfile.name.isNotBlank()) {
        "HELLO, ${userProfile.name.uppercase()}"
    } else {
        "LORNSHILL TIMETABLE"
    }

    val subtitle = if (userProfile.formattedBadge.isNotBlank()) {
        "${userProfile.formattedBadge} · $dateDisplay"
    } else {
        dateDisplay
    }

    val briefSummary = remember(todayPeriods) {
        DailyBriefManager.generateBrief(todayPeriods)
    }

    var briefDismissed by remember { mutableStateOf(false) }
    val isBriefActive = repository.isDailyBriefActive()
    var showCloudSyncDialog by remember { mutableStateOf(false) }
    val hasAnyAssignedLessons = repository.periods.any { it.isAssigned }

    // Scroll state & scroll-away detection for floating bottom bar
    val listState = rememberLazyListState()
    var isFloatingBarVisible by remember { mutableStateOf(true) }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                if (delta < -8f) {
                    // Scrolling down: hide floating bar
                    isFloatingBarVisible = false
                } else if (delta > 8f) {
                    // Scrolling up: reveal floating bar
                    isFloatingBarVisible = true
                }
                return Offset.Zero
            }
        }
    }

    // Auto-reveal floating bar when resting at the top
    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 20) {
            isFloatingBarVisible = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .nestedScroll(nestedScrollConnection)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
        // Hero Gradient Header extending seamlessly into Android Status Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(LornshillHeroGradient)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val hasSyncedCustomAvatar = userProfile.avatarDataUrl.isNotBlank() ||
                        (userProfile.avatarType == "emoji" && userProfile.avatarEmoji.isNotBlank())
                    if (hasSyncedCustomAvatar) {
                        SyncedAvatarBadge(
                            name = userProfile.name,
                            house = userProfile.house,
                            avatarType = userProfile.avatarType,
                            avatar = if (userProfile.avatarType == "custom") userProfile.avatarDataUrl else userProfile.avatarEmoji,
                            avatarColor = userProfile.avatarColor,
                            size = 40.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_lornshill_logo),
                                contentDescription = "Lornshill Academy Logo",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = greetingTitle,
                            fontFamily = Staatliches,
                            fontSize = 20.sp,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = subtitle,
                            fontFamily = Lexend,
                            fontSize = 12.sp,
                            color = Color(0xFFBAE6FD)
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Scrollable Body Content
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Subtle onboarding-friendly cloud sync prompt if user has not set up lessons yet
            if (!hasAnyAssignedLessons) {
                item(key = "home_sync_prompt") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showCloudSyncDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        color = colors.blueContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            colors.accentCobalt.copy(alpha = 0.25f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = "☁️", fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Sync from lornshill.com",
                                        fontFamily = Lexend,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accentCobalt
                                    )
                                    Text(
                                        text = "Already built your timetable online? Load it with your weekly code.",
                                        fontFamily = Lexend,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Text(
                                text = "Sync →",
                                fontFamily = Lexend,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accentCobalt
                            )
                        }
                    }
                }
            }

            // Morning Daily Brief Card (7:30 - 8:55 AM or when force previewed)
            if (isBriefActive && !briefDismissed) {
                item {
                    DailyBriefCard(
                        summary = briefSummary,
                        onDismiss = {
                            briefDismissed = true
                            repository.forceDailyBriefPreview.value = false
                        }
                    )
                }
            }

            // Centrepiece Next Period / NOW Card
            if (todayPeriods.any { it.isAssigned }) {
                item {
                    NextPeriodCard(
                        currentPeriod = currentPeriod,
                        nextPeriod = nextPeriod,
                        countdownStatus = countdownStatus
                    )
                }
            }

            // Today's Schedule Section Title
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "TODAY'S SCHEDULE",
                            fontFamily = Staatliches,
                            fontSize = 17.sp,
                            color = colors.textPrimary,
                            letterSpacing = 0.8.sp
                        )
                        if (!isBriefActive || briefDismissed) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (colors.isDark) Color(0xFF78350F) else Color(0xFFFEF3C7))
                                    .clickable {
                                        briefDismissed = false
                                        repository.forceDailyBriefPreview.value = true
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "🌅 Brief",
                                    fontFamily = Lexend,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (colors.isDark) Color(0xFFFDE68A) else Color(0xFFB45309)
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = onViewFullTimetable
                    ) {
                        Text(
                            text = "View full →",
                            fontFamily = Lexend,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accentCobalt
                        )
                    }
                }
            }

            // Warning if School Vicinity Checker is enabled but missing precise/background location or GPS
            val vicinityMissingBg = repository.schoolVicinityCheckEnabled.value &&
                (!SchoolVicinityChecker.hasForegroundLocationPermission(context) ||
                    !SchoolVicinityChecker.hasPreciseLocationPermission(context) ||
                    !SchoolVicinityChecker.hasBackgroundLocationPermission(context) ||
                    !SchoolVicinityChecker.isSystemLocationEnabled(context))
            if (vicinityMissingBg) {
                item(key = "vicinity_permission_warning") {
                    val warningTitle = when {
                        !SchoolVicinityChecker.hasForegroundLocationPermission(context) -> "Location permission needed"
                        !SchoolVicinityChecker.hasPreciseLocationPermission(context) -> "Enable 'Precise' location"
                        !SchoolVicinityChecker.hasBackgroundLocationPermission(context) -> "Set location to 'Allow all the time'"
                        else -> "Location Services are turned off"
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSettings() },
                        shape = RoundedCornerShape(12.dp),
                        color = if (colors.isDark) Color(0xFF451A03).copy(alpha = 0.7f) else Color(0xFFFFFBEB),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (colors.isDark) Color(0xFF92400E) else Color(0xFFFCD34D)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = "⚠️", fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = warningTitle,
                                        fontFamily = Lexend,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (colors.isDark) Color(0xFFFDE68A) else Color(0xFF92400E)
                                    )
                                    Text(
                                        text = "Tap to open Settings for reliable Off School detection",
                                        fontFamily = Lexend,
                                        fontSize = 11.sp,
                                        color = if (colors.isDark) Color(0xFFFCD34D).copy(alpha = 0.85f) else Color(0xFFB45309)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Period 1 Attendance Prompt Card when away before Period 1
            if (repository.isAttendancePromptActiveToday()) {
                item(key = "attendance_prompt_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (colors.isDark) Color(0xFF172554).copy(alpha = 0.85f) else Color(0xFFEFF6FF),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (colors.isDark) Color(0xFF1D4ED8) else Color(0xFF93C5FD)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "🏫", fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Are you going to school?",
                                        fontFamily = Lexend,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (colors.isDark) Color(0xFFBFDBFE) else Color(0xFF1E3A8A)
                                    )
                                    Text(
                                        text = "We're not sure if you're in school based on your location.",
                                        fontFamily = Lexend,
                                        fontSize = 11.5.sp,
                                        color = if (colors.isDark) Color(0xFF93C5FD) else Color(0xFF1E40AF)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.accentCobalt)
                                        .clickable(
                                            role = androidx.compose.ui.semantics.Role.Button,
                                            onClickLabel = "Yes, going to school"
                                        ) {
                                            repository.confirmGoingToSchoolToday()
                                            MobileWearableSyncManager.syncAsync(context, repository)
                                            Toast.makeText(context, "Got it — notifications stay active", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Yes",
                                        fontFamily = Lexend,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (colors.isDark) Color(0xFF7F1D1D) else Color(0xFFFEE2E2))
                                        .clickable(
                                            role = androidx.compose.ui.semantics.Role.Button,
                                            onClickLabel = "No, not going to school"
                                        ) {
                                            repository.confirmNotGoingToSchoolToday()
                                            MobileWearableSyncManager.syncAsync(context, repository)
                                            Toast.makeText(context, "Out Of School Mode enabled · Notifications paused", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No",
                                        fontFamily = Lexend,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (colors.isDark) Color(0xFFFECACA) else Color(0xFF991B1B)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Small UI Element when Off School Mode is on (only in the main day timetable section)
            if (isOffSchoolMode) {
                item(key = "off_school_mode_indicator") {
                    val isManual = repository.offSchoolModeEnabled.value
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (colors.isDark) Color(0xFF3F1D1D).copy(alpha = 0.7f) else Color(0xFFFEF2F2),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (colors.isDark) Color(0xFF7F1D1D) else Color(0xFFFCA5A5)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isManual) "🏖️" else "📍",
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Off School Mode is on",
                                        fontFamily = Lexend,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (colors.isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B)
                                    )
                                    Text(
                                        text = if (isManual) "Notifications are paused until you turn this off" else "Away from school · Paused until you're back",
                                        fontFamily = Lexend,
                                        fontSize = 11.sp,
                                        color = if (colors.isDark) Color(0xFFF87171).copy(alpha = 0.85f) else Color(0xFFB91C1C)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (colors.isDark) Color(0xFFEF4444) else Color(0xFFDC2626))
                                    .clickable(
                                        role = androidx.compose.ui.semantics.Role.Button,
                                        onClickLabel = "Turn off Off School Mode"
                                    ) {
                                        repository.turnOffOffSchoolMode(context)
                                        MobileWearableSyncManager.syncAsync(context, repository)
                                        Toast.makeText(context, "Off School Mode turned off", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Turn off",
                                    fontFamily = Lexend,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            if (todayPeriods.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.cardBg),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "WEEKEND / NO CLASSES TODAY",
                                fontFamily = Staatliches,
                                fontSize = 16.sp,
                                color = colors.textPrimary,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap 'View full' to check your upcoming Monday schedule.",
                                fontFamily = Lexend,
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(todayPeriods, key = { it.id }) { period ->
                    val isActive = currentPeriod?.id == period.id
                    val isNext = nextPeriod?.id == period.id && !isActive
                    val periodCountdown = repository.getCountdownStatus(period, effectiveTime)
                    val isPassed = periodCountdown.state == PeriodState.PASSED

                    PeriodRowItem(
                        period = period,
                        isActive = isActive,
                        isNext = isNext,
                        isPassed = isPassed,
                        onClick = { onEditPeriod(period) }
                    )

                    // Render Interval separator after Period 2 (non-editable)
                    if (period.periodIndex == 2) {
                        val intervalPassed = !effectiveTime.isBefore(intervalTimes.second)
                        Spacer(modifier = Modifier.height(6.dp))
                        BreakRowItem(
                            title = "Interval",
                            timeText = intervalStr,
                            emoji = "☕",
                            isPassed = intervalPassed
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    // Render Lunch separator after Period 4 (non-editable)
                    if (period.periodIndex == 4) {
                        val lunchPassed = !effectiveTime.isBefore(lunchTimes.second)
                        Spacer(modifier = Modifier.height(6.dp))
                        BreakRowItem(
                            title = "Lunch",
                            timeText = lunchStr,
                            emoji = "🥪",
                            isPassed = lunchPassed
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }

            item {
                // Generous bottom spacer so floating bar does not occlude the last period
                Spacer(modifier = Modifier.height(84.dp))
            }
        }
    }

    // Floating Next Period Bar at the bottom (hides on scroll down, opens full timetable on tap)
    AnimatedVisibility(
        visible = isFloatingBarVisible,
        enter = slideInVertically(initialOffsetY = { it * 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it * 2 }) + fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
    ) {
        FloatingNextPeriodBar(
            currentPeriod = currentPeriod,
            nextPeriod = nextPeriod,
            countdownStatus = countdownStatus,
            onTap = onViewFullTimetable
        )
    }

    if (showCloudSyncDialog) {
        CloudSyncDialog(
            repository = repository,
            initialTab = CloudSyncTab.PULL,
            onDismiss = { showCloudSyncDialog = false },
            onSyncCompleted = { entry ->
                Toast.makeText(
                    context,
                    "Synced ${entry.assignedLessonsCount} lessons from lornshill.com!",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}
}

