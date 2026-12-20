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
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.example.simplebutton.wear.ui.theme.Lexend
import com.example.simplebutton.wear.ui.theme.WatchAmber
import com.example.simplebutton.wear.ui.theme.WatchAmberGlow
import com.example.simplebutton.wear.ui.theme.WatchBorderSubtle
import com.example.simplebutton.wear.ui.theme.WatchButtonGradient
import com.example.simplebutton.wear.ui.theme.WatchCardGradient
import com.example.simplebutton.wear.ui.theme.WatchCyan
import com.example.simplebutton.wear.ui.theme.WatchPureBlack
import com.example.simplebutton.wear.ui.theme.WatchTextMuted
import com.example.simplebutton.wear.ui.theme.WatchTextPrimary
import com.example.simplebutton.wear.ui.theme.WatchTextSecondary

@Composable
fun WatchLunchScreen(
    onBack: () -> Unit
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
            // Top Screen Badge
            item {
                Box(
                    modifier = Modifier
                        .background(WatchAmberGlow, RoundedCornerShape(16.dp))
                        .border(1.dp, WatchAmber.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "LUNCH & CANTEEN",
                        fontFamily = Lexend,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchAmber,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Main "Under Construction" Hero Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(WatchCardGradient)
                        .border(1.2.dp, WatchAmber.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "🥪 🚧",
                            fontSize = 28.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Under Construction",
                            fontFamily = Lexend,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchAmber,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Daily canteen menus & lunch meal deals are coming soon!",
                            fontFamily = Lexend,
                            fontSize = 11.5.sp,
                            color = WatchTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Lunch & Interval Times Reference Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(WatchCardGradient)
                        .border(1.dp, WatchBorderSubtle, RoundedCornerShape(20.dp))
                        .padding(12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "⏰", fontSize = 13.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "BELL SCHEDULE",
                                fontFamily = Lexend,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchCyan,
                                letterSpacing = 0.8.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Interval
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Morning Interval",
                                fontFamily = Lexend,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WatchTextPrimary
                            )
                            Text(
                                text = "10:45 – 11:00",
                                fontFamily = Lexend,
                                fontSize = 11.sp,
                                color = WatchCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Lunch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lunch Break",
                                fontFamily = Lexend,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WatchTextPrimary
                            )
                            Text(
                                text = "12:40 – 13:15",
                                fontFamily = Lexend,
                                fontSize = 11.sp,
                                color = WatchAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Wed Lunch: 12:30–13:00 • Mon/Tue/Thu/Fri: 12:40–13:15",
                            fontFamily = Lexend,
                            fontSize = 9.5.sp,
                            color = WatchTextMuted
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Back Button
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(WatchButtonGradient)
                        .clickable { onBack() }
                        .padding(vertical = 10.dp)
                ) {
                    Text(
                        text = "Back to Home",
                        fontFamily = Lexend,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
