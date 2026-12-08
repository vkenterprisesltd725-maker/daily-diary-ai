package com.dailydiary.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.dailydiary.app.R
import com.dailydiary.app.calendar.IndianFestivalCalendar
import com.dailydiary.app.theme.CozyPalette
import com.dailydiary.app.theme.LiquidGlassCard
import com.dailydiary.app.ui.JournalViewModel
import com.dailydiary.app.ui.TodoUi
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodosScreen(vm: JournalViewModel) {
    var weeklyMode by remember { mutableStateOf(false) }
    var newTask by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Daily To-Do", true to "Weekly Marking").forEach { (isWeekly, label) ->
                val selected = weeklyMode == isWeekly
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable { vm.soundPlayer.playPaperClick(); weeklyMode = isWeekly },
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else if (vm.darkTheme) CozyPalette.MidnightSurface.copy(alpha = 0.85f)
                    else Color.White.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_todos), contentDescription = null, modifier = Modifier.size(15.dp), tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        AnimatedContent(
            targetState = weeklyMode,
            transitionSpec = {
                val forward = targetState
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { w -> if (forward) w / 3 else -w / 3 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { w -> if (forward) -w / 4 else w / 4 })
            },
            label = "todosModeSwitch"
        ) { isWeekly ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isWeekly) {
                    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newTask,
                                onValueChange = { newTask = it },
                                label = { Text("Add daily task") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (newTask.isNotBlank()) {
                                        vm.soundPlayer.playPaperClick()
                                        vm.todos = listOf(TodoUi("t${System.currentTimeMillis()}", newTask.trim(), "Med", "Today", false)) + vm.todos
                                        newTask = ""
                                    }
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("Add") }
                        }
                    }

                    vm.todos.forEach { t ->
                        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = t.done,
                                    onCheckedChange = { checked ->
                                        vm.soundPlayer.playPaperClick()
                                        vm.todos = vm.todos.map { if (it.id == t.id) it.copy(done = checked) else it }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("${t.priority} • ${t.due}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                } else {
                    val cycle = listOf("✓", "◐", "✗", "·")
                    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
                    vm.weeklyHabits.forEach { h ->
                        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                            Text(h.name, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                h.marks.forEachIndexed { idx, mark ->
                                    val targetBg = when (mark) {
                                        "✓" -> CozyPalette.SuccessGreen.copy(alpha = 0.22f)
                                        "◐" -> Color(0xFFD97706).copy(alpha = 0.22f)
                                        "✗" -> CozyPalette.MarginCrimson.copy(alpha = 0.20f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                    val chipBg by animateColorAsState(targetValue = targetBg, animationSpec = tween(200), label = "habitBg")
                                    val chipScale by animateFloatAsState(
                                        targetValue = if (mark == "✓") 1.08f else 1f,
                                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                                        label = "habitScale"
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(dayLabels.getOrElse(idx) { "" }, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Surface(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
                                                .clip(RoundedCornerShape(11.dp))
                                                .clickable {
                                                    vm.soundPlayer.playPaperClick()
                                                    val next = cycle[(cycle.indexOf(mark) + 1) % cycle.size]
                                                    val updated = h.marks.toMutableList().apply { set(idx, next) }
                                                    vm.weeklyHabits = vm.weeklyHabits.map { if (it.id == h.id) it.copy(marks = updated) else it }
                                                },
                                            shape = RoundedCornerShape(11.dp),
                                            color = chipBg,
                                            border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.4f))
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(mark, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun EventsAndBirthdaysScreen(vm: JournalViewModel) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var subTab by remember { mutableIntStateOf(0) } // 0 = Upcoming Events, 1 = Birthdays, 2 = Indian Festivals
    var showCreateEventDialog by remember { mutableStateOf(false) }
    var showAddBirthdayDialog by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val monthFestivals = remember(visibleMonth, vm.otaRevision) {
        IndianFestivalCalendar.festivalsInMonth(visibleMonth.year, visibleMonth.monthValue)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Action Row: Create Event & Add Birthday
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { vm.soundPlayer.playPaperClick(); ensureNotifPermission(); showCreateEventDialog = true },
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            ) {
                Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create Event", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { vm.soundPlayer.playPaperClick(); ensureNotifPermission(); showAddBirthdayDialog = true },
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            ) {
                Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Birthday", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Full Monthly Calendar Card with Indian Festivals, Events & Birthdays
        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { vm.soundPlayer.playPaperClick(); visibleMonth = visibleMonth.minusMonths(1) },
                    shape = RoundedCornerShape(50)
                ) { Text("‹", fontSize = 16.sp) }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        vm.soundPlayer.playPaperClick()
                        visibleMonth = YearMonth.from(today)
                        selectedDate = today
                    }
                ) {
                    Text(
                        "${visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${visibleMonth.year}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Tap to jump to Today", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                OutlinedButton(
                    onClick = { vm.soundPlayer.playPaperClick(); visibleMonth = visibleMonth.plusMonths(1) },
                    shape = RoundedCornerShape(50)
                ) { Text("›", fontSize = 16.sp) }
            }

            Spacer(Modifier.height(10.dp))

            // Weekday Header Row
            val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { d ->
                    Text(
                        text = d,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Full Calendar Grid
            val firstDay = visibleMonth.atDay(1)
            val leadingEmpty = firstDay.dayOfWeek.value % 7 // Sunday = 0 .. Saturday = 6
            val totalDays = visibleMonth.lengthOfMonth()
            val totalCells = ((leadingEmpty + totalDays + 6) / 7) * 7
            val festivalColor = Color(0xFFD97706)
            val birthdayColor = CozyPalette.MarginCrimson
            val eventColor = CozyPalette.SuccessGreen

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (rowStart in 0 until totalCells step 7) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0 until 7) {
                            val cellIdx = rowStart + col
                            val dayNum = cellIdx - leadingEmpty + 1
                            if (dayNum < 1 || dayNum > totalDays) {
                                Spacer(Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val cellDate = visibleMonth.atDay(dayNum)
                                val hasFestival = monthFestivals.containsKey(cellDate)
                                val hasEvent = vm.events.any { it.isoDate == cellDate.toString() }
                                val hasBday = vm.birthdays.any { IndianFestivalCalendar.isBirthdayOnDate(it.monthDay, cellDate) }
                                val isSelected = cellDate == selectedDate
                                val isToday = cellDate == today

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            vm.soundPlayer.playPaperClick()
                                            selectedDate = cellDate
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        hasFestival -> festivalColor.copy(alpha = 0.14f)
                                        else -> Color.Transparent
                                    },
                                    border = if (isToday && !isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected || isToday || hasFestival) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (hasFestival) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) MaterialTheme.colorScheme.onPrimary else festivalColor))
                                            if (hasEvent) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) MaterialTheme.colorScheme.onPrimary else eventColor))
                                            if (hasBday) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) MaterialTheme.colorScheme.onPrimary else birthdayColor))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                LegendDot("Indian Festival", festivalColor)
                LegendDot("Your Event", eventColor)
                LegendDot("Birthday", birthdayColor)
            }
        }

        // Selected Date Agenda Card
        val dayFestivals = remember(selectedDate, vm.otaRevision) { IndianFestivalCalendar.festivalsForDate(selectedDate) }
        val dayEvents = vm.events.filter { it.isoDate == selectedDate.toString() }
        val dayBirthdays = vm.birthdays.filter { IndianFestivalCalendar.isBirthdayOnDate(it.monthDay, selectedDate) }

        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            val formattedDay = "${selectedDate.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)}, ${selectedDate.month.getDisplayName(TextStyle.SHORT, Locale.US)} ${selectedDate.dayOfMonth}, ${selectedDate.year}"
            Text(formattedDay, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))

            if (dayFestivals.isEmpty() && dayEvents.isEmpty() && dayBirthdays.isEmpty()) {
                Text("No festivals, events, or birthdays scheduled on this day.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dayFestivals.forEach { fest ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFD97706).copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text("Indian Festival • ${fest.name}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFFB45309))
                                Text(fest.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    dayBirthdays.forEach { b ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CozyPalette.MarginCrimson.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text("Birthday • ${b.name}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(b.note.ifBlank { "9:00 AM Calendar Reminder" }, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (b.remind9Am) "Bell On" else "Muted", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    dayEvents.forEach { ev ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CozyPalette.SuccessGreen.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(ev.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("${ev.time} • ${ev.location}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (ev.remindEnabled) "Reminder On" else "Muted", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tabs: Events | Birthdays | Festivals
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "Events (${vm.events.size})", 1 to "Birthdays (${vm.birthdays.size})", 2 to "Festivals").forEach { (idx, label) ->
                val selected = subTab == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable { vm.soundPlayer.playPaperClick(); subTab = idx },
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else if (vm.darkTheme) CozyPalette.MidnightSurface.copy(alpha = 0.85f)
                    else Color.White.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.45f))
                ) {
                    Text(
                        label,
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp)
                    )
                }
            }
        }

        AnimatedContent(
            targetState = subTab,
            transitionSpec = {
                val forward = targetState >= initialState
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { w -> if (forward) w / 3 else -w / 3 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { w -> if (forward) -w / 4 else w / 4 })
            },
            label = "calendarListTab"
        ) { activeSub ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (activeSub) {
                    0 -> {
                        if (vm.events.isEmpty()) {
                            LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                                Text("Tap Create Event above to schedule your first event & reminder.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        vm.events.forEach { ev ->
                            LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Surface(shape = RoundedCornerShape(14.dp), color = CozyPalette.ApricotFixed) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(ev.month, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CozyPalette.EspressoPrimary)
                                            Text(ev.day, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CozyPalette.EspressoPrimary)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ev.title, style = MaterialTheme.typography.titleMedium)
                                        Text("${ev.isoDate} • ${ev.time} • ${ev.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { ensureNotifPermission(); vm.toggleEventReminder(ev.id) }, shape = RoundedCornerShape(50)) {
                                        Text(if (ev.remindEnabled) "Reminder: ON" else "Reminder: OFF", fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { vm.deleteEvent(ev.id) }) {
                                        Text("Delete", fontSize = 11.sp, color = CozyPalette.MarginCrimson)
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (vm.birthdays.isEmpty()) {
                            LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                                Text("Tap Add Birthday above to save birthdays directly onto your calendar.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        vm.birthdays.forEach { b ->
                            LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${b.name} • ${b.dateLabel}", style = MaterialTheme.typography.titleMedium)
                                        if (b.note.isNotBlank()) {
                                            Text(b.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = CozyPalette.ApricotFixed) {
                                        Text(b.monthDay, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CozyPalette.EspressoPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { ensureNotifPermission(); vm.toggleBirthdayReminder(b.id) }, shape = RoundedCornerShape(50)) {
                                        Text(if (b.remind9Am) "9:00 AM Reminder: ON" else "Reminder: OFF", fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { vm.deleteBirthday(b.id) }) {
                                        Text("Delete", fontSize = 11.sp, color = CozyPalette.MarginCrimson)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val sortedMonthFests = monthFestivals.entries.sortedBy { it.key }
                        if (sortedMonthFests.isEmpty()) {
                            LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                                Text("No major Indian festivals listed in ${visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.US)}. Switch months above to explore.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        sortedMonthFests.forEach { (fDate, list) ->
                            list.forEach { fest ->
                                LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFD97706).copy(alpha = 0.2f)) {
                                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(fDate.month.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                                                Text("%02d".format(fDate.dayOfMonth), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                                            }
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(fest.name, style = MaterialTheme.typography.titleMedium)
                                            Text("${fDate.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)} • ${fest.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showCreateEventDialog) {
        var evTitle by remember { mutableStateOf("") }
        var evDate by remember { mutableStateOf(selectedDate.toString()) }
        var evTime by remember { mutableStateOf("10:00 AM") }
        var evLocation by remember { mutableStateOf("") }
        var evRemind by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showCreateEventDialog = false },
            title = { Text("Create Calendar Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = evTitle, onValueChange = { evTitle = it }, label = { Text("Event Title") }, singleLine = true)
                    OutlinedTextField(value = evDate, onValueChange = { evDate = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = evTime, onValueChange = { evTime = it }, label = { Text("Time (e.g. 10:00 AM)") }, singleLine = true)
                    OutlinedTextField(value = evLocation, onValueChange = { evLocation = it }, label = { Text("Location (optional)") }, singleLine = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Schedule Notification Reminder", fontSize = 12.sp)
                        Switch(checked = evRemind, onCheckedChange = { evRemind = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.createEvent(evTitle, evDate, evTime, evLocation, evRemind)
                        runCatching { LocalDate.parse(evDate.trim()) }.getOrNull()?.let { d ->
                            selectedDate = d
                            visibleMonth = YearMonth.from(d)
                        }
                        showCreateEventDialog = false
                    },
                    enabled = evTitle.isNotBlank()
                ) { Text("Save Event") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateEventDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddBirthdayDialog) {
        var bName by remember { mutableStateOf("") }
        var bMonthDay by remember { mutableStateOf("%02d-%02d".format(selectedDate.monthValue, selectedDate.dayOfMonth)) }
        var bNote by remember { mutableStateOf("") }
        var bRemind by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAddBirthdayDialog = false },
            title = { Text("Add Birthday") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bName, onValueChange = { bName = it }, label = { Text("Person Name") }, singleLine = true)
                    OutlinedTextField(value = bMonthDay, onValueChange = { bMonthDay = it }, label = { Text("Birthday (MM-DD or YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = bNote, onValueChange = { bNote = it }, label = { Text("Relation / Gift Idea (optional)") }, singleLine = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("9:00 AM Birthday Reminder", fontSize = 12.sp)
                        Switch(checked = bRemind, onCheckedChange = { bRemind = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.addBirthday(bName, bMonthDay, bNote, bRemind)
                        showAddBirthdayDialog = false
                    },
                    enabled = bName.isNotBlank()
                ) { Text("Add Birthday") }
            },
            dismissButton = {
                TextButton(onClick = { showAddBirthdayDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
