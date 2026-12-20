package com.example.simplebutton.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.wear.data.WatchTimetableRepository
import com.example.simplebutton.wear.ui.screens.WatchHomeScreen
import com.example.simplebutton.wear.ui.screens.WatchLunchScreen
import com.example.simplebutton.wear.ui.screens.WatchPeriodDetailScreen
import com.example.simplebutton.wear.ui.screens.WatchSettingsScreen
import com.example.simplebutton.wear.ui.screens.WatchWeekScreen
import com.example.simplebutton.wear.ui.theme.LornshillWatchTheme
import java.time.DayOfWeek

enum class WatchScreen {
    HOME,
    WEEK,
    LUNCH,
    SETTINGS,
    PERIOD_DETAIL
}

class WatchMainActivity : ComponentActivity() {

    private lateinit var repository: WatchTimetableRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        repository = WatchTimetableRepository(applicationContext)

        setContent {
            LornshillWatchTheme {
                WatchApp(repository = repository)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        repository.requestTileUpdate(this)
    }
}

@Composable
fun WatchApp(repository: WatchTimetableRepository) {
    val navigationStack = remember { mutableStateListOf(WatchScreen.HOME) }
    var selectedPeriod by remember { mutableStateOf<TimetablePeriod?>(null) }

    val initialDay = when (repository.getEffectiveDay()) {
        DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> DayOfWeek.MONDAY
        else -> repository.getEffectiveDay()
    }
    var selectedWeekDay by remember { mutableStateOf(initialDay) }

    val currentScreen = navigationStack.lastOrNull() ?: WatchScreen.HOME

    fun navigateTo(screen: WatchScreen) {
        navigationStack.add(screen)
    }

    fun navigateBack() {
        if (navigationStack.size > 1) {
            val popped = navigationStack.removeAt(navigationStack.lastIndex)
            if (popped == WatchScreen.PERIOD_DETAIL) {
                selectedPeriod = null
            }
        }
    }

    if (navigationStack.size > 1) {
        BackHandler {
            navigateBack()
        }
    }

    when (currentScreen) {
        WatchScreen.HOME -> WatchHomeScreen(
            repository = repository,
            onOpenPeriodDetail = { period ->
                selectedPeriod = period
                navigateTo(WatchScreen.PERIOD_DETAIL)
            },
            onOpenWeekView = { navigateTo(WatchScreen.WEEK) },
            onOpenLunch = { navigateTo(WatchScreen.LUNCH) },
            onOpenSettings = { navigateTo(WatchScreen.SETTINGS) }
        )

        WatchScreen.WEEK -> WatchWeekScreen(
            repository = repository,
            selectedDay = selectedWeekDay,
            onDaySelected = { selectedWeekDay = it },
            onSelectPeriod = { period ->
                selectedPeriod = period
                navigateTo(WatchScreen.PERIOD_DETAIL)
            },
            onBack = { navigateBack() }
        )

        WatchScreen.LUNCH -> WatchLunchScreen(
            onBack = { navigateBack() }
        )

        WatchScreen.SETTINGS -> WatchSettingsScreen(
            repository = repository,
            onBack = { navigateBack() }
        )

        WatchScreen.PERIOD_DETAIL -> {
            val period = selectedPeriod
            if (period != null) {
                WatchPeriodDetailScreen(
                    repository = repository,
                    period = period,
                    onDismiss = { navigateBack() }
                )
            } else {
                navigateBack()
            }
        }
    }
}
