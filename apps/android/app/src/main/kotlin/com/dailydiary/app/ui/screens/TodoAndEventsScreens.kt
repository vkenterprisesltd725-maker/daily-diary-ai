package com.dailydiary.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dailydiary.app.notifications.BirthdayReminderReceiver
import com.dailydiary.app.ui.JournalViewModel
import com.dailydiary.app.ui.TodoUi

@Composable
fun TodosScreen(vm: JournalViewModel) {
    var weeklyMode by remember { mutableStateOf(false) }
    var newTask by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !weeklyMode, onClick = { vm.soundPlayer.playPaperClick(); weeklyMode = false }, label = { Text("Daily To-Do") })
            FilterChip(selected = weeklyMode, onClick = { vm.soundPlayer.playPaperClick(); weeklyMode = true }, label = { Text("Weekly Marking") })
        }

        if (!weeklyMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newTask,
                    onValueChange = { newTask = it },
                    label = { Text("Add daily task") },
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (newTask.isNotBlank()) {
                        vm.soundPlayer.playPaperClick()
                        vm.todos = listOf(TodoUi("t${System.currentTimeMillis()}", newTask.trim(), "Med", "Today", false)) + vm.todos
                        newTask = ""
                    }
                }) { Text("Add") }
            }

            vm.todos.forEach { t ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = t.done,
                            onCheckedChange = { checked ->
                                vm.soundPlayer.playPaperClick()
                                vm.todos = vm.todos.map { if (it.id == t.id) it.copy(done = checked) else it }
                            }
                        )
                        Column {
                            Text(t.title, style = MaterialTheme.typography.bodyMedium)
                            Text("${t.priority} • ${t.due}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        } else {
            val cycle = listOf("✓", "◐", "✗", "·")
            vm.weeklyHabits.forEach { h ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(h.name, style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            h.marks.forEachIndexed { idx, mark ->
                                OutlinedButton(onClick = {
                                    vm.soundPlayer.playPaperClick()
                                    val next = cycle[(cycle.indexOf(mark) + 1) % cycle.size]
                                    val updated = h.marks.toMutableList().apply { set(idx, next) }
                                    vm.weeklyHabits = vm.weeklyHabits.map { if (it.id == h.id) it.copy(marks = updated) else it }
                                }) { Text(mark) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EventsAndBirthdaysScreen(vm: JournalViewModel) {
    val context = LocalContext.current
    var showBirthdays by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showBirthdays, onClick = { vm.soundPlayer.playPaperClick(); showBirthdays = false }, label = { Text("Upcoming Events") })
            FilterChip(selected = showBirthdays, onClick = { vm.soundPlayer.playPaperClick(); showBirthdays = true }, label = { Text("Friend Birthdays") })
        }

        if (!showBirthdays) {
            vm.events.forEach { ev ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("${ev.month} ${ev.day} — ${ev.title}", style = MaterialTheme.typography.titleSmall)
                        Text("${ev.time} • ${ev.location}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            vm.birthdays.forEach { b ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${b.name} • ${b.dateLabel}", style = MaterialTheme.typography.titleSmall)
                        Text("\"${b.wish}\"", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = {
                            vm.soundPlayer.playPaperClick()
                            val intent = BirthdayReminderReceiver.buildWhatsAppWishIntent(b.phone, b.wish)
                            runCatching { context.startActivity(intent) }
                                .onFailure { vm.statusMessage = "WhatsApp not installed on device" }
                        }) { Text("Send Auto WhatsApp Wish") }
                    }
                }
            }
        }
    }
}
