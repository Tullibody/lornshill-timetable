package com.example.simplebutton.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.simplebutton.model.TimetableRepository
import com.example.simplebutton.remote.ActiveCloudSyncMeta
import com.example.simplebutton.remote.CloudFetchResult
import com.example.simplebutton.remote.CloudTimetableEntry
import com.example.simplebutton.remote.CloudUploadResult
import com.example.simplebutton.remote.CodeStrength
import com.example.simplebutton.remote.TimetableCloudSyncManager
import com.example.simplebutton.ui.theme.Lexend
import com.example.simplebutton.ui.theme.LornshillButtonGradient
import com.example.simplebutton.ui.theme.LornshillHeaderGradient
import com.example.simplebutton.ui.theme.LornshillSuccessPillGradient
import com.example.simplebutton.ui.theme.Staatliches
import com.example.simplebutton.ui.theme.appColors
import com.example.simplebutton.ui.theme.getHouseColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

enum class CloudSyncTab { PULL, PUSH }

private enum class AndroidPullStage { IDLE, FETCHING, PREVIEW, APPLYING }

/**
 * Renders the pupil's synced profile avatar (custom thumbnail, emoji, house crest, or initials).
 */
@Composable
fun SyncedAvatarBadge(
    name: String,
    house: String,
    avatarType: String,
    avatar: String,
    avatarColor: String = "",
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val decodedBitmap = remember(avatarType, avatar) {
        if (avatarType == "custom" && avatar.startsWith("data:image")) {
            try {
                val commaIdx = avatar.indexOf(',')
                if (commaIdx > 0) {
                    val base64Part = avatar.substring(commaIdx + 1)
                    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                } else null
            } catch (_: Exception) {
                null
            }
        } else null
    }

    val houseColor = getHouseColor(house)
    val parsedCustomColor = remember(avatarColor) {
        try {
            if (avatarColor.startsWith("#")) Color(android.graphics.Color.parseColor(avatarColor))
            else null
        } catch (_: Exception) {
            null
        }
    }
    val bgColor = parsedCustomColor ?: houseColor

    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.isEmpty() -> "LH"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.ENGLISH)
            else -> "${parts.first().first()}${parts.last().first()}".uppercase(Locale.ENGLISH)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(bgColor, bgColor.copy(alpha = 0.78f))
                )
            )
            .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = "Student Profile Picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
            avatarType == "emoji" && avatar.isNotBlank() -> {
                Text(
                    text = avatar,
                    fontSize = (size.value * 0.48f).sp
                )
            }
            avatarType == "house" -> {
                Text(
                    text = house.take(1).uppercase(Locale.ENGLISH),
                    fontFamily = Staatliches,
                    fontSize = (size.value * 0.45f).sp,
                    color = Color.White
                )
            }
            else -> {
                Text(
                    text = initials,
                    fontFamily = Lexend,
                    fontSize = (size.value * 0.35f).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun CloudSyncDialog(
    repository: TimetableRepository,
    initialTab: CloudSyncTab = CloudSyncTab.PULL,
    markOnboardingComplete: Boolean = true,
    onDismiss: () -> Unit,
    onSyncCompleted: (CloudTimetableEntry) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val colors = appColors()
    val coroutineScope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(initialTab) }
    var activeMeta by remember { mutableStateOf<ActiveCloudSyncMeta?>(TimetableCloudSyncManager.loadActiveMeta(context)) }

    // Pull state
    var pullCode by remember { mutableStateOf("") }
    var pullStage by remember { mutableStateOf(AndroidPullStage.IDLE) }
    var pullError by remember { mutableStateOf<String?>(null) }
    var fetchedEntry by remember { mutableStateOf<CloudTimetableEntry?>(null) }

    // Push state
    var pushCode by remember {
        mutableStateOf(
            activeMeta?.takeIf { !it.pulledFromCode }?.code
                ?: TimetableCloudSyncManager.generateMemorableSyncCode(repository.userProfile.value.house)
        )
    }
    var pushTouched by remember { mutableStateOf(false) }
    var pushSubmitted by remember { mutableStateOf(false) }
    var pushError by remember { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadedEntry by remember { mutableStateOf<CloudTimetableEntry?>(null) }
    var isDeletingCloud by remember { mutableStateOf(false) }

    val pushValidation = remember(pushCode) { TimetableCloudSyncManager.validateSyncCode(pushCode) }
    val showPushValidation = pushTouched || pushSubmitted
    val displayedPushError = pushError ?: if (showPushValidation && !pushValidation.valid) pushValidation.reason else null

    // Smoothly animate applying curtain before closing dialog
    LaunchedEffect(pullStage, fetchedEntry) {
        if (pullStage == AndroidPullStage.APPLYING && fetchedEntry != null) {
            val entry = fetchedEntry!!
            TimetableCloudSyncManager.applyCloudEntryToRepository(
                context = context,
                repository = repository,
                entry = entry,
                markOnboardingComplete = markOnboardingComplete
            )
            activeMeta = TimetableCloudSyncManager.loadActiveMeta(context)
            delay(850L)
            onSyncCompleted(entry)
            onDismiss()
        }
    }

    val startPull: () -> Unit = {
        val normalized = TimetableCloudSyncManager.normalizeSyncCode(pullCode)
        if (normalized.replace("-", "").length < 4) {
            pullError = "Enter a sync code with at least 4 characters."
        } else {
            pullError = null
            pullStage = AndroidPullStage.FETCHING
            coroutineScope.launch {
                val res = TimetableCloudSyncManager.fetchTimetableFromCloud(normalized)
                when (res) {
                    is CloudFetchResult.Success -> {
                        fetchedEntry = res.entry
                        pullStage = AndroidPullStage.PREVIEW
                    }
                    is CloudFetchResult.Error -> {
                        pullError = res.message
                        pullStage = AndroidPullStage.IDLE
                    }
                }
            }
        }
    }

    val startPush: () -> Unit = {
        pushSubmitted = true
        if (pushValidation.valid) {
            pushError = null
            isUploading = true
            coroutineScope.launch {
                when (val res = TimetableCloudSyncManager.uploadTimetableToCloud(context, repository, pushCode)) {
                    is CloudUploadResult.Success -> {
                        uploadedEntry = res.entry
                        activeMeta = TimetableCloudSyncManager.loadActiveMeta(context)
                        pushError = null
                    }
                    is CloudUploadResult.Error -> {
                        pushError = res.message
                    }
                }
                isUploading = false
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (pullStage != AndroidPullStage.FETCHING && pullStage != AndroidPullStage.APPLYING && !isUploading) {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .imePadding(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Hero Gradient Header + Tab Switcher
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LornshillHeaderGradient)
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LORNSHILL CLOUD SYNC",
                                    fontFamily = Staatliches,
                                    fontSize = 22.sp,
                                    color = Color.White,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Weekly sync with lornshill.com · Auto-deletes Friday",
                                    fontFamily = Lexend,
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFBAE6FD)
                                )
                            }
                            if (pullStage != AndroidPullStage.APPLYING && !isUploading) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (pullStage != AndroidPullStage.APPLYING) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(alpha = 0.25f))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SyncTabButton(
                                    label = "Sync from Site",
                                    selected = activeTab == CloudSyncTab.PULL,
                                    onClick = {
                                        activeTab = CloudSyncTab.PULL
                                        pullError = null
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SyncTabButton(
                                    label = "Create Weekly Code",
                                    selected = activeTab == CloudSyncTab.PUSH,
                                    onClick = {
                                        activeTab = CloudSyncTab.PUSH
                                        pushError = null
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Smoothly Animated Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    if (activeTab == CloudSyncTab.PULL) {
                        AnimatedContent(
                            targetState = pullStage,
                            transitionSpec = {
                                (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240)))
                                    .togetherWith(fadeOut(tween(180)))
                            },
                            label = "PullStageTransition"
                        ) { stage ->
                            when (stage) {
                                AndroidPullStage.IDLE -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        if (activeMeta != null) {
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (colors.isDark) Color(0xFF064E3B).copy(alpha = 0.45f) else Color(0xFFECFDF5),
                                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.35f))
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Text(
                                                        text = "Active sync: ${activeMeta!!.code}",
                                                        fontFamily = Lexend,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (colors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                                    )
                                                    Text(
                                                        text = TimetableCloudSyncManager.formatExpirySummary(activeMeta!!.expiresAt),
                                                        fontFamily = Lexend,
                                                        fontSize = 11.sp,
                                                        color = colors.textSecondary
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = "Enter your weekly sync code from lornshill.com to download your Name, Profile Picture, House and Timetable onto your phone & watch.",
                                            fontFamily = Lexend,
                                            fontSize = 12.5.sp,
                                            color = colors.textSecondary,
                                            lineHeight = 18.sp
                                        )

                                        OutlinedTextField(
                                            value = pullCode,
                                            onValueChange = {
                                                pullCode = it.uppercase(Locale.ENGLISH)
                                                pullError = null
                                            },
                                            placeholder = {
                                                Text(
                                                    text = "e.g. OCHIL-482",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 16.sp,
                                                    color = colors.textMuted,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            },
                                            textStyle = TextStyle(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 2.5.sp,
                                                textAlign = TextAlign.Center,
                                                color = colors.textPrimary
                                            ),
                                            singleLine = true,
                                            isError = pullError != null,
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Characters,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(onDone = { startPull() }),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = colors.accentCobalt,
                                                unfocusedBorderColor = colors.cardBorder,
                                                focusedContainerColor = colors.cardSecondaryBg,
                                                unfocusedContainerColor = colors.cardSecondaryBg
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (pullError != null) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (colors.isDark) Color(0xFF450A0A) else Color(0xFFFEF2F2),
                                                border = BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.5f))
                                            ) {
                                                Text(
                                                    text = "⚠️ $pullError",
                                                    fontFamily = Lexend,
                                                    fontSize = 12.sp,
                                                    color = if (colors.isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp)
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(LornshillButtonGradient)
                                                .clickable { startPull() }
                                                .padding(vertical = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Sync from lornshill.com",
                                                fontFamily = Lexend,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                AndroidPullStage.FETCHING -> {
                                    val pulseTransition = rememberInfiniteTransition(label = "FetchingPulse")
                                    val pulseScale by pulseTransition.animateFloat(
                                        initialValue = 0.94f,
                                        targetValue = 1.08f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(750, easing = FastOutSlowInEasing),
                                            repeatMode = RepeatMode.Reverse
                                        ),
                                        label = "PulseScale"
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .scale(pulseScale)
                                                .clip(CircleShape)
                                                .background(colors.blueContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(34.dp),
                                                color = colors.accentCobalt,
                                                strokeWidth = 3.dp
                                            )
                                        }
                                        Text(
                                            text = "Finding your timetable...",
                                            fontFamily = Lexend,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Connecting to lornshill.com & removing expired codes",
                                            fontFamily = Lexend,
                                            fontSize = 12.sp,
                                            color = colors.textSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                AndroidPullStage.PREVIEW -> {
                                    val entry = fetchedEntry ?: return@AnimatedContent
                                    val houseColor = getHouseColor(entry.house)
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(18.dp),
                                            color = colors.cardSecondaryBg,
                                            border = BorderStroke(1.5.dp, houseColor.copy(alpha = 0.45f))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                SyncedAvatarBadge(
                                                    name = entry.name,
                                                    house = entry.house,
                                                    avatarType = entry.avatarType,
                                                    avatar = entry.avatar,
                                                    avatarColor = entry.avatarColor,
                                                    size = 54.dp
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = entry.name.ifBlank { "Student Timetable" },
                                                            fontFamily = Lexend,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = colors.textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = houseColor
                                                        ) {
                                                            Text(
                                                                text = "${entry.year} · ${entry.house}",
                                                                fontFamily = Lexend,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    Text(
                                                        text = "${entry.assignedLessonsCount} lessons synced · ${TimetableCloudSyncManager.formatExpirySummary(entry.expiresAt)}",
                                                        fontFamily = Lexend,
                                                        fontSize = 11.5.sp,
                                                        color = colors.textSecondary
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    pullStage = AndroidPullStage.IDLE
                                                    fetchedEntry = null
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = "Back",
                                                    fontFamily = Lexend,
                                                    fontSize = 13.sp,
                                                    color = colors.textSecondary
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1.7f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(LornshillSuccessPillGradient)
                                                    .clickable { pullStage = AndroidPullStage.APPLYING }
                                                    .padding(vertical = 13.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Load Timetable",
                                                        fontFamily = Lexend,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                AndroidPullStage.APPLYING -> {
                                    val entry = fetchedEntry
                                    var barProgress by remember { mutableStateOf(0.25f) }
                                    val animatedProgress by animateFloatAsState(
                                        targetValue = barProgress,
                                        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                                        label = "ApplyProgress"
                                    )
                                    LaunchedEffect(Unit) { barProgress = 1f }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (entry != null) {
                                            SyncedAvatarBadge(
                                                name = entry.name,
                                                house = entry.house,
                                                avatarType = entry.avatarType,
                                                avatar = entry.avatar,
                                                avatarColor = entry.avatarColor,
                                                size = 64.dp
                                            )
                                        }
                                        Text(
                                            text = "Applying ${entry?.name?.takeIf { it.isNotBlank() } ?: "Your"} Timetable...",
                                            fontFamily = Lexend,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                        LinearProgressIndicator(
                                            progress = { animatedProgress },
                                            color = Color(0xFF10B981),
                                            trackColor = colors.chipBg,
                                            modifier = Modifier
                                                .fillMaxWidth(0.75f)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                        Text(
                                            text = "Syncing notifications, widgets & Wear OS watch",
                                            fontFamily = Lexend,
                                            fontSize = 11.5.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // PUSH TAB: Upload timetable & create weekly code
                        val currentFridaySummary = remember {
                            TimetableCloudSyncManager.formatExpirySummary(TimetableCloudSyncManager.getNextFridayExpiryMs())
                        }
                        val assignedCount = remember(repository.periods.toList()) {
                            repository.periods.count { it.isAssigned }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (uploadedEntry != null) {
                                val entry = uploadedEntry!!
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (colors.isDark) Color(0xFF064E3B).copy(alpha = 0.45f) else Color(0xFFECFDF5),
                                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "✓ Sync Code Active for This Week",
                                            fontFamily = Lexend,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (colors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = entry.displayCode,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 2.sp,
                                                color = colors.textPrimary
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(entry.displayCode))
                                                    Toast.makeText(context, "Code copied!", Toast.LENGTH_SHORT).show()
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Share,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Copy", fontFamily = Lexend, fontSize = 12.sp)
                                            }
                                        }
                                        Text(
                                            text = "${entry.assignedLessonsCount} lessons shared · ${TimetableCloudSyncManager.formatExpirySummary(entry.expiresAt)}",
                                            fontFamily = Lexend,
                                            fontSize = 11.5.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Choose a memorable code (4–16 chars)",
                                    fontFamily = Lexend,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                TextButton(
                                    onClick = {
                                        pushCode = TimetableCloudSyncManager.generateMemorableSyncCode(repository.userProfile.value.house)
                                        pushTouched = true
                                        pushError = null
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = colors.accentCobalt,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Suggest",
                                        fontFamily = Lexend,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accentCobalt
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = pushCode,
                                onValueChange = {
                                    pushCode = it.uppercase(Locale.ENGLISH)
                                    pushTouched = true
                                    pushError = null
                                },
                                placeholder = {
                                    Text(
                                        text = "e.g. OCHIL-482",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 16.sp,
                                        color = colors.textMuted,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.5.sp,
                                    textAlign = TextAlign.Center,
                                    color = colors.textPrimary
                                ),
                                singleLine = true,
                                isError = displayedPushError != null,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { startPush() }),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.accentCobalt,
                                    unfocusedBorderColor = colors.cardBorder,
                                    focusedContainerColor = colors.cardSecondaryBg,
                                    unfocusedContainerColor = colors.cardSecondaryBg
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (displayedPushError != null) {
                                Text(
                                    text = "⚠️ $displayedPushError",
                                    fontFamily = Lexend,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (colors.isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                )
                            } else if (pushValidation.valid) {
                                Text(
                                    text = if (pushValidation.strength == CodeStrength.STRONG) {
                                        "🛡️ Strong weekly code · Works on lornshill.com too"
                                    } else {
                                        "🛡️ Good code · Avoids easy-to-guess patterns"
                                    },
                                    fontFamily = Lexend,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (colors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                )
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = colors.cardSecondaryBg,
                                border = BorderStroke(1.dp, colors.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = currentFridaySummary,
                                        fontFamily = Lexend,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Shares your name, avatar, year, house & $assignedCount lessons. Removed automatically after Friday.",
                                        fontFamily = Lexend,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(LornshillButtonGradient)
                                    .clickable(enabled = !isUploading) { startPush() }
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isUploading) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Uploading for this week...",
                                            fontFamily = Lexend,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Upload & Activate Weekly Code",
                                        fontFamily = Lexend,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            if (activeMeta != null) {
                                OutlinedButton(
                                    onClick = {
                                        isDeletingCloud = true
                                        coroutineScope.launch {
                                            val deleted = TimetableCloudSyncManager.deleteTimetableFromCloud(
                                                context = context,
                                                rawCode = activeMeta!!.code
                                            )
                                            isDeletingCloud = false
                                            if (deleted) {
                                                activeMeta = null
                                                uploadedEntry = null
                                                Toast.makeText(context, "Removed from cloud", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    enabled = !isDeletingCloud,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isDeletingCloud) "Removing..." else "Remove ${activeMeta!!.code} from Cloud",
                                        fontFamily = Lexend,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) Color.White else Color.Transparent
    ) {
        Text(
            text = label,
            fontFamily = Lexend,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color(0xFF0F172A) else Color(0xFFE0F2FE),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
        )
    }
}
