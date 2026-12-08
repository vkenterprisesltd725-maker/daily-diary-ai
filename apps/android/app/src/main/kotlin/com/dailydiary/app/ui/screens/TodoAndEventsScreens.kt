package com.dailydiary.app.ui.screens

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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailydiary.app.R
import com.dailydiary.app.notifications.BirthdayReminderReceiver
import com.dailydiary.app.theme.CozyPalette
import com.dailydiary.app.theme.LiquidGlassCard
import com.dailydiary.app.ui.JournalViewModel
import com.dailydiary.app.ui.TodoUi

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
    var showBirthdays by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Upcoming Events", true to "Friend Birthdays").forEach { (isBday, label) ->
                val selected = showBirthdays == isBday
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable { vm.soundPlayer.playPaperClick(); showBirthdays = isBday },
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
                        Icon(painter = painterResource(R.drawable.ic_events), contentDescription = null, modifier = Modifier.size(15.dp), tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        AnimatedContent(
            targetState = showBirthdays,
            transitionSpec = {
                val forward = targetState
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { w -> if (forward) w / 3 else -w / 3 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { w -> if (forward) -w / 4 else w / 4 })
            },
            label = "eventsModeSwitch"
        ) { isBday ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isBday) {
                    vm.events.forEach { ev ->
                        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(shape = RoundedCornerShape(14.dp), color = CozyPalette.ApricotFixed) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(ev.month, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CozyPalette.EspressoPrimary)
                                        Text(ev.day, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CozyPalette.EspressoPrimary)
                                    }
                                }
                                Column {
                                    Text(ev.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${ev.time} • ${ev.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                } else {
                    vm.birthdays.forEach { b ->
                        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
                            Text("${b.name} • ${b.dateLabel}", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text("\"${b.wish}\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    vm.soundPlayer.playPaperClick()
                                    val intent = BirthdayReminderReceiver.buildWhatsAppWishIntent(b.phone, b.wish)
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { vm.statusMessage = "WhatsApp not installed on device" }
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = CozyPalette.WhatsAppGreen, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(painter = painterResource(R.drawable.ic_whatsapp), contentDescription = "WhatsApp", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Send Auto WhatsApp Wish", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
