package com.example.simplebutton.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.simplebutton.model.Faculty
import com.example.simplebutton.model.FacultyDatabase
import com.example.simplebutton.model.SubjectDepartmentHelper
import com.example.simplebutton.model.TimetablePeriod
import com.example.simplebutton.ui.theme.Lexend
import com.example.simplebutton.ui.theme.LornshillButtonGradient
import com.example.simplebutton.ui.theme.LornshillHeaderGradient
import com.example.simplebutton.ui.theme.Staatliches
import com.example.simplebutton.ui.theme.appColors
import java.time.format.TextStyle
import java.util.Locale

private data class SubjectOptionItem(
    val subject: String,
    val faculty: Faculty,
    val emoji: String,
    val score: Int = 0
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditPeriodDialog(
    period: TimetablePeriod,
    studentYear: String = "S1",
    allPeriods: List<TimetablePeriod> = emptyList(),
    findDefaultTeacher: (String) -> String? = { null },
    onDismiss: () -> Unit,
    onSave: (TimetablePeriod) -> Unit,
    onClear: () -> Unit
) {
    val colors = appColors()
    val stageCategory = FacultyDatabase.getStageCategory(studentYear)
    val stageFaculties = remember(studentYear, FacultyDatabase.faculties.size) {
        FacultyDatabase.getFacultiesForStage(studentYear)
    }

    var subject by remember(period.id) {
        mutableStateOf(
            if (period.subject.isNotBlank()) FacultyDatabase.normalizeSubjectName(period.subject) else ""
        )
    }
    var teacher by remember(period.id) {
        mutableStateOf(
            if (period.teacher.isNotBlank()) FacultyDatabase.normalizeTeacherName(period.teacher) else ""
        )
    }
    var isTeacherAutoFilled by remember(period.id) { mutableStateOf(false) }
    var hasManuallyChosenTeacher by remember(period.id) { mutableStateOf(period.teacher.isNotBlank()) }

    var showSubjectPicker by remember { mutableStateOf(false) }
    var showTeacherPicker by remember { mutableStateOf(false) }

    val dayName = period.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val matchedFaculty = remember(subject, studentYear) {
        FacultyDatabase.getFacultyForSubject(subject, studentYear)
    }
    val subjectEmoji = remember(subject) {
        if (subject.isBlank()) "📖" else SubjectDepartmentHelper.getDepartmentEmoji(subject)
    }

    // Quick picks from classes the student already added elsewhere in the timetable
    val existingClassPicks = remember(allPeriods) {
        allPeriods
            .filter { it.isAssigned }
            .map { FacultyDatabase.normalizeSubjectName(it.subject) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    val applySelectedSubject: (String) -> Unit = { chosenRaw ->
        val clean = FacultyDatabase.normalizeSubjectName(chosenRaw)
        subject = clean

        if (clean.isBlank()) {
            teacher = ""
            isTeacherAutoFilled = false
        } else {
            val defaultTeacher = findDefaultTeacher(clean)
            if (!defaultTeacher.isNullOrBlank()) {
                val canonicalTeacher = FacultyDatabase.normalizeTeacherName(defaultTeacher)
                teacher = canonicalTeacher
                isTeacherAutoFilled = true
                hasManuallyChosenTeacher = false
            } else if (!hasManuallyChosenTeacher) {
                teacher = ""
                isTeacherAutoFilled = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .imePadding(),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LornshillHeaderGradient)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "EDIT PERIOD ${period.periodIndex}",
                                fontFamily = Staatliches,
                                fontSize = 22.sp,
                                color = Color.White,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "$dayName · ${period.formattedTime}",
                                fontFamily = Lexend,
                                fontSize = 12.sp,
                                color = Color(0xFFBAE6FD)
                            )
                        }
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Mobile Subject Picker Field Card
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SUBJECT ($stageCategory CATALOG)",
                                fontFamily = Staatliches,
                                fontSize = 13.sp,
                                color = colors.textMuted,
                                letterSpacing = 0.8.sp
                            )
                            if (matchedFaculty != null && subject.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = colors.blueContainer
                                ) {
                                    Text(
                                        text = "${matchedFaculty.emoji} ${matchedFaculty.name}",
                                        fontFamily = Lexend,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.accentCobalt,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showSubjectPicker = true },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.cardSecondaryBg,
                            border = BorderStroke(
                                1.5.dp,
                                if (subject.isNotBlank()) colors.accentCobalt.copy(alpha = 0.45f) else colors.cardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.blueContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = subjectEmoji, fontSize = 20.sp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (subject.isNotBlank()) subject else "Tap to choose subject",
                                        fontFamily = Lexend,
                                        fontSize = 15.sp,
                                        fontWeight = if (subject.isNotBlank()) FontWeight.Bold else FontWeight.Medium,
                                        color = if (subject.isNotBlank()) colors.textPrimary else colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Search by name, alias (PE, RME, HE) or faculty",
                                        fontFamily = Lexend,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Choose subject",
                                    tint = colors.accentCobalt
                                )
                            }
                        }

                        // Quick pills from existing classes in timetable + Free Period
                        if (existingClassPicks.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(top = 2.dp)
                            ) {
                                items(existingClassPicks) { pick ->
                                    val selected = subject.equals(pick, ignoreCase = true)
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { applySelectedSubject(pick) },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) colors.accentCobalt else colors.chipBg
                                    ) {
                                        Text(
                                            text = "${SubjectDepartmentHelper.getDepartmentEmoji(pick)} $pick",
                                            fontFamily = Lexend,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else colors.textPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Mobile Teacher Picker Field Card
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TEACHER",
                                fontFamily = Staatliches,
                                fontSize = 13.sp,
                                color = colors.textMuted,
                                letterSpacing = 0.8.sp
                            )
                            if (isTeacherAutoFilled && teacher.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (colors.isDark) Color(0xFF064E3B) else Color(0xFFD1FAE5)
                                ) {
                                    Text(
                                        text = "✓ Matched from your timetable",
                                        fontFamily = Lexend,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (colors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showTeacherPicker = true },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.cardSecondaryBg,
                            border = BorderStroke(
                                1.5.dp,
                                if (teacher.isNotBlank()) colors.accentCobalt.copy(alpha = 0.35f) else colors.cardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.chipBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = colors.accentCobalt,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (teacher.isNotBlank()) teacher else "Tap to choose teacher (optional)",
                                        fontFamily = Lexend,
                                        fontSize = 15.sp,
                                        fontWeight = if (teacher.isNotBlank()) FontWeight.Bold else FontWeight.Medium,
                                        color = if (teacher.isNotBlank()) colors.textPrimary else colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (matchedFaculty != null && matchedFaculty.teachers.isNotEmpty()) {
                                            "Grouped by ${matchedFaculty.name} & Other Staff"
                                        } else {
                                            "Browse all Lornshill staff or enter custom name"
                                        },
                                        fontFamily = Lexend,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Choose teacher",
                                    tint = colors.accentCobalt
                                )
                            }
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (period.isAssigned || period.teacher.isNotBlank()) {
                            OutlinedButton(
                                onClick = onClear,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Clear lesson",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Clear",
                                    fontFamily = Lexend,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                fontFamily = Lexend,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1.4f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(LornshillButtonGradient)
                                .clickable {
                                    val cleanSubject = FacultyDatabase.normalizeSubjectName(subject)
                                    val cleanTeacher = FacultyDatabase.normalizeTeacherName(teacher)
                                    onSave(
                                        period.copy(
                                            subject = cleanSubject,
                                            teacher = cleanTeacher,
                                            room = ""
                                        )
                                    )
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Save Lesson",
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
    }

    // Mobile-Adapted Full-Width Searchable Subject Chooser Sheet/Dialog
    if (showSubjectPicker) {
        MobileSubjectChooserDialog(
            stageCategory = stageCategory,
            faculties = stageFaculties,
            currentSubject = subject,
            existingClasses = existingClassPicks,
            onSelect = { chosen ->
                applySelectedSubject(chosen)
                showSubjectPicker = false
            },
            onDismiss = { showSubjectPicker = false }
        )
    }

    // Mobile-Adapted Faculty-Grouped Teacher Chooser Sheet/Dialog
    if (showTeacherPicker) {
        MobileTeacherChooserDialog(
            subjectName = subject,
            matchedFaculty = matchedFaculty,
            currentTeacher = teacher,
            recommendedTeacher = if (subject.isNotBlank()) findDefaultTeacher(subject) else null,
            allPeriods = allPeriods,
            onSelect = { chosen ->
                teacher = if (chosen.isBlank()) "" else FacultyDatabase.normalizeTeacherName(chosen)
                isTeacherAutoFilled = false
                hasManuallyChosenTeacher = chosen.isNotBlank()
                showTeacherPicker = false
            },
            onDismiss = { showTeacherPicker = false }
        )
    }
}

@Composable
private fun MobileSubjectChooserDialog(
    stageCategory: String,
    faculties: List<Faculty>,
    currentSubject: String,
    existingClasses: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = appColors()
    var searchQuery by remember { mutableStateOf("") }
    var selectedFacultyFilter by remember { mutableStateOf<String?>(null) }

    val allItems = remember(faculties) {
        faculties.flatMap { fac ->
            fac.subjects.map { sub ->
                SubjectOptionItem(
                    subject = sub,
                    faculty = fac,
                    emoji = SubjectDepartmentHelper.getDepartmentEmoji(sub)
                )
            }
        }
    }

    val filteredByFaculty = remember(allItems, selectedFacultyFilter) {
        if (selectedFacultyFilter == null) allItems
        else allItems.filter { it.faculty.id == selectedFacultyFilter }
    }

    val searchMatches = remember(filteredByFaculty, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else filteredByFaculty
            .map { item ->
                item.copy(score = FacultyDatabase.scoreSubject(item.subject, item.faculty.name, q))
            }
            .filter { it.score > 0 }
            .sortedWith(compareByDescending<SubjectOptionItem> { it.score }.thenBy { it.subject })
    }

    val visibleFaculties = remember(faculties, selectedFacultyFilter) {
        if (selectedFacultyFilter == null) faculties
        else faculties.filter { it.id == selectedFacultyFilter }
    }

    val trimmedQuery = searchQuery.trim()
    val hasExactCatalogMatch = remember(allItems, trimmedQuery) {
        trimmedQuery.isNotEmpty() && allItems.any { it.subject.equals(trimmedQuery, ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 22.dp)
                .imePadding(),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LornshillHeaderGradient)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CHOOSE SUBJECT",
                                fontFamily = Staatliches,
                                fontSize = 21.sp,
                                color = Color.White,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "$stageCategory Lornshill Offerings · Smart Search",
                                fontFamily = Lexend,
                                fontSize = 11.5.sp,
                                color = Color(0xFFBAE6FD)
                            )
                        }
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

                // Search Bar + Horizontal Faculty Chips
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search subject, e.g. PE, RME, HE, Lab, GC...",
                                fontFamily = Lexend,
                                fontSize = 13.sp,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = colors.accentCobalt
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = colors.textMuted
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedBorderColor = colors.accentCobalt,
                            unfocusedBorderColor = colors.cardBorder,
                            focusedContainerColor = colors.cardSecondaryBg,
                            unfocusedContainerColor = colors.cardSecondaryBg
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            val isAll = selectedFacultyFilter == null
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedFacultyFilter = null },
                                shape = RoundedCornerShape(999.dp),
                                color = if (isAll) colors.accentCobalt else colors.chipBg
                            ) {
                                Text(
                                    text = "All Faculties",
                                    fontFamily = Lexend,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isAll) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isAll) Color.White else colors.chipText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                        items(faculties, key = { it.id }) { fac ->
                            val selected = selectedFacultyFilter == fac.id
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        selectedFacultyFilter = if (selected) null else fac.id
                                    },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) colors.accentCobalt else colors.chipBg
                            ) {
                                Text(
                                    text = "${fac.emoji} ${fac.name}",
                                    fontFamily = Lexend,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else colors.chipText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.cardBorder)

                // Scrollable Results List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (trimmedQuery.isNotEmpty() && !hasExactCatalogMatch) {
                        item(key = "custom_subject_row") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelect(trimmedQuery) },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.blueContainer,
                                border = BorderStroke(1.dp, colors.accentCobalt.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = colors.accentCobalt
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Use custom subject \"$trimmedQuery\"",
                                            fontFamily = Lexend,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accentCobalt
                                        )
                                        Text(
                                            text = "Not in the standard list? Tap to use anyway",
                                            fontFamily = Lexend,
                                            fontSize = 11.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (trimmedQuery.isNotEmpty()) {
                        if (searchMatches.isEmpty()) {
                            item(key = "no_matches") {
                                Text(
                                    text = "No standard subjects matched \"$trimmedQuery\". Tap the button above to add it as a custom class.",
                                    fontFamily = Lexend,
                                    fontSize = 12.5.sp,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            items(searchMatches, key = { "${it.faculty.id}_${it.subject}" }) { item ->
                                SubjectChooserRow(
                                    subject = item.subject,
                                    subtitle = item.faculty.name,
                                    emoji = item.emoji,
                                    isSelected = currentSubject.equals(item.subject, ignoreCase = true),
                                    onClick = { onSelect(item.subject) }
                                )
                            }
                        }
                    } else {
                        if (selectedFacultyFilter == null && existingClasses.isNotEmpty()) {
                            item(key = "quick_picks_header") {
                                Text(
                                    text = "YOUR SCHEDULED CLASSES",
                                    fontFamily = Staatliches,
                                    fontSize = 13.sp,
                                    color = colors.accentCobalt,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                                )
                            }
                            items(existingClasses, key = { "quick_$it" }) { sub ->
                                SubjectChooserRow(
                                    subject = sub,
                                    subtitle = FacultyDatabase.getFacultyForSubject(sub)?.name ?: "Your Timetable",
                                    emoji = SubjectDepartmentHelper.getDepartmentEmoji(sub),
                                    isSelected = currentSubject.equals(sub, ignoreCase = true),
                                    onClick = { onSelect(sub) }
                                )
                            }
                        }

                        visibleFaculties.forEach { faculty ->
                            item(key = "header_${faculty.id}") {
                                Text(
                                    text = "${faculty.emoji} ${faculty.name.uppercase()}",
                                    fontFamily = Staatliches,
                                    fontSize = 13.5.sp,
                                    color = colors.textMuted,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                )
                            }
                            items(faculty.subjects, key = { "${faculty.id}_$it" }) { sub ->
                                SubjectChooserRow(
                                    subject = sub,
                                    subtitle = faculty.name,
                                    emoji = SubjectDepartmentHelper.getDepartmentEmoji(sub),
                                    isSelected = currentSubject.equals(sub, ignoreCase = true),
                                    onClick = { onSelect(sub) }
                                )
                            }
                        }
                    }

                    // Free / Study Period row
                    item(key = "clear_subject_row") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect("") },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.cardSecondaryBg,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "☕", fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Leave Blank / Free Period",
                                    fontFamily = Lexend,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectChooserRow(
    subject: String,
    subtitle: String,
    emoji: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = appColors()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) colors.blueContainer else colors.cardSecondaryBg,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) colors.accentCobalt else colors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSelected) colors.accentCobalt.copy(alpha = 0.14f) else colors.chipBg),
                contentAlignment = Alignment.Center
            ) {
                Text(text = emoji, fontSize = 18.sp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subject,
                    fontFamily = Lexend,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) colors.accentCobalt else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontFamily = Lexend,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = colors.accentCobalt,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MobileTeacherChooserDialog(
    subjectName: String,
    matchedFaculty: Faculty?,
    currentTeacher: String,
    recommendedTeacher: String?,
    allPeriods: List<TimetablePeriod>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = appColors()
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase()

    val facultyTeachers = remember(matchedFaculty) {
        (matchedFaculty?.teachers ?: emptyList()).distinct()
    }
    val customExistingTeachers = remember(allPeriods) {
        allPeriods
            .map { FacultyDatabase.normalizeTeacherName(it.teacher) }
            .filter { it.isNotBlank() }
            .distinct()
    }
    val otherStaff = remember(facultyTeachers, customExistingTeachers) {
        (FacultyDatabase.ALL_TEACHERS + customExistingTeachers)
            .distinct()
            .filterNot { ft -> facultyTeachers.any { it.equals(ft, ignoreCase = true) } }
            .sorted()
    }

    val filteredFacultyTeachers = remember(facultyTeachers, q) {
        if (q.isEmpty()) facultyTeachers else facultyTeachers.filter { it.lowercase().contains(q) }
    }
    val filteredOtherStaff = remember(otherStaff, q) {
        if (q.isEmpty()) otherStaff else otherStaff.filter { it.lowercase().contains(q) }
    }

    val trimmedQuery = searchQuery.trim()
    val hasExactTeacherMatch = remember(facultyTeachers, otherStaff, trimmedQuery) {
        trimmedQuery.isNotEmpty() && (
            facultyTeachers.any { it.equals(trimmedQuery, ignoreCase = true) } ||
                otherStaff.any { it.equals(trimmedQuery, ignoreCase = true) }
            )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 26.dp)
                .imePadding(),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LornshillHeaderGradient)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CHOOSE TEACHER",
                                fontFamily = Staatliches,
                                fontSize = 21.sp,
                                color = Color.White,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = if (subjectName.isNotBlank() && matchedFaculty != null) {
                                    "$subjectName · ${matchedFaculty.name}"
                                } else if (subjectName.isNotBlank()) {
                                    subjectName
                                } else {
                                    "All Lornshill Staff"
                                },
                                fontFamily = Lexend,
                                fontSize = 11.5.sp,
                                color = Color(0xFFBAE6FD),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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

                // Search bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search teacher name or enter custom...",
                                fontFamily = Lexend,
                                fontSize = 13.sp,
                                color = colors.textMuted
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = colors.accentCobalt
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = colors.textMuted
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedBorderColor = colors.accentCobalt,
                            unfocusedBorderColor = colors.cardBorder,
                            focusedContainerColor = colors.cardSecondaryBg,
                            unfocusedContainerColor = colors.cardSecondaryBg
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider(color = colors.cardBorder)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (trimmedQuery.isNotEmpty() && !hasExactTeacherMatch) {
                        item(key = "custom_teacher_row") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelect(trimmedQuery) },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.blueContainer,
                                border = BorderStroke(1.dp, colors.accentCobalt.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = colors.accentCobalt
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Use custom teacher \"$trimmedQuery\"",
                                        fontFamily = Lexend,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accentCobalt
                                    )
                                }
                            }
                        }
                    }

                    if (!recommendedTeacher.isNullOrBlank() && q.isEmpty()) {
                        val normRec = FacultyDatabase.normalizeTeacherName(recommendedTeacher)
                        item(key = "recommended_teacher") {
                            Text(
                                text = "YOUR $subjectName TEACHER".uppercase(),
                                fontFamily = Staatliches,
                                fontSize = 13.sp,
                                color = colors.accentCobalt,
                                letterSpacing = 0.8.sp
                            )
                        }
                        item(key = "recommended_teacher_card") {
                            TeacherChooserRow(
                                teacher = normRec,
                                groupLabel = "Already assigned to $subjectName",
                                isSelected = currentTeacher.equals(normRec, ignoreCase = true),
                                onClick = { onSelect(normRec) }
                            )
                        }
                    }

                    if (filteredFacultyTeachers.isNotEmpty()) {
                        val facHeader = matchedFaculty?.let { "${it.name.uppercase()} TEACHERS" } ?: "DEPARTMENT TEACHERS"
                        item(key = "fac_teachers_header") {
                            Text(
                                text = facHeader,
                                fontFamily = Staatliches,
                                fontSize = 13.sp,
                                color = colors.textMuted,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(filteredFacultyTeachers, key = { "fac_$it" }) { staff ->
                            TeacherChooserRow(
                                teacher = staff,
                                groupLabel = matchedFaculty?.name ?: "Department Staff",
                                isSelected = currentTeacher.equals(staff, ignoreCase = true),
                                onClick = { onSelect(staff) }
                            )
                        }
                    }

                    if (filteredOtherStaff.isNotEmpty()) {
                        item(key = "other_staff_header") {
                            Text(
                                text = if (filteredFacultyTeachers.isNotEmpty()) "OTHER STAFF" else "ALL LORNSHILL STAFF",
                                fontFamily = Staatliches,
                                fontSize = 13.sp,
                                color = colors.textMuted,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(filteredOtherStaff, key = { "other_$it" }) { staff ->
                            TeacherChooserRow(
                                teacher = staff,
                                groupLabel = "Staff Directory",
                                isSelected = currentTeacher.equals(staff, ignoreCase = true),
                                onClick = { onSelect(staff) }
                            )
                        }
                    }

                    item(key = "no_teacher_row") {
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect("") },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.cardSecondaryBg,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "No Teacher / Independent Study",
                                    fontFamily = Lexend,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherChooserRow(
    teacher: String,
    groupLabel: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = appColors()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) colors.blueContainer else colors.cardSecondaryBg,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) colors.accentCobalt else colors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.accentCobalt else colors.chipBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else colors.accentCobalt,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = teacher,
                    fontFamily = Lexend,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) colors.accentCobalt else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = groupLabel,
                    fontFamily = Lexend,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = colors.accentCobalt,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
