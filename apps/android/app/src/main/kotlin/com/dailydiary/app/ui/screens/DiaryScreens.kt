package com.dailydiary.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.dailydiary.app.ui.DiarySubView
import com.dailydiary.app.ui.JournalViewModel
import com.dailydiary.app.ui.PersonUi

@Composable
fun DiaryHubScreen(vm: JournalViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-navigation: Pages | AI Recap | People
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = vm.diarySubView == DiarySubView.PAGES,
                onClick = { vm.soundPlayer.playPaperClick(); vm.diarySubView = DiarySubView.PAGES },
                label = { Text("Pages") }
            )
            FilterChip(
                selected = vm.diarySubView == DiarySubView.WEEKLY_RECAP,
                onClick = { vm.soundPlayer.playPaperClick(); vm.diarySubView = DiarySubView.WEEKLY_RECAP },
                label = { Text("AI Recap") }
            )
            FilterChip(
                selected = vm.diarySubView == DiarySubView.PEOPLE,
                onClick = { vm.soundPlayer.playPaperClick(); vm.diarySubView = DiarySubView.PEOPLE },
                label = { Text("People") }
            )
        }

        when (vm.diarySubView) {
            DiarySubView.PAGES -> DiaryPagesView(vm)
            DiarySubView.WEEKLY_RECAP -> WeeklyRecapView(vm)
            DiarySubView.PEOPLE -> PeopleManagerView(vm)
        }
    }
}

@Composable
private fun DiaryPagesView(vm: JournalViewModel) {
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
    var askQuestion by remember { mutableStateOf("") }

    if (vm.diarySearchOpen) {
        LaunchedEffect(Unit) {
            if (vm.autoKeyboardEnabled) {
                searchFocus.requestFocus()
                keyboard?.show()
            }
        }
        OutlinedTextField(
            value = vm.diarySearchQuery,
            onValueChange = { vm.diarySearchQuery = it },
            label = { Text("Search encrypted pages & locations") },
            modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
        )
    }

    val filtered = vm.entries.filter { entry ->
        val matchesPerson = vm.personFilterId == null || vm.personFilterId in entry.peopleIds
        val q = vm.diarySearchQuery.trim()
        val matchesQuery = q.isEmpty() || entry.title.contains(q, true) || entry.body.contains(q, true) || entry.location.contains(q, true)
        matchesPerson && matchesQuery
    }
    val page = filtered.getOrNull(vm.currentPageIndex.coerceAtMost((filtered.size - 1).coerceAtLeast(0)))

    if (page == null) {
        Text("No matching diary entries.")
        return
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${page.dateLabel} • Page ${page.pageNumber}", style = MaterialTheme.typography.titleMedium)
            Text("${page.weather} • Mood: ${page.mood} • Place: ${page.location}", style = MaterialTheme.typography.bodySmall)

            // Formatting toolbar
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Bold" to "**Highlight** ", "Bullet" to "\n• ", "Quote" to "\n> \"Note\"").forEach { (label, snippet) ->
                    OutlinedButton(onClick = {
                        vm.soundPlayer.playPaperClick()
                        vm.entries = vm.entries.map { if (it.id == page.id) it.copy(body = it.body + snippet) else it }
                    }) { Text(label) }
                }
            }

            OutlinedTextField(
                value = page.title,
                onValueChange = { newTitle ->
                    vm.entries = vm.entries.map { if (it.id == page.id) it.copy(title = newTitle) else it }
                },
                label = { Text("Page Title") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = page.body,
                onValueChange = { newBody ->
                    vm.entries = vm.entries.map { if (it.id == page.id) it.copy(body = newBody) else it }
                },
                label = { Text("Journal Entry") },
                minLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            // Tagged People + Photos info
            val taggedNames = page.peopleIds.mapNotNull { pid -> vm.persons.find { it.id == pid }?.name }
            if (taggedNames.isNotEmpty()) {
                Text("People: ${taggedNames.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
            }
            if (page.photoNames.isNotEmpty()) {
                Text("Encrypted Photos: ${page.photoNames.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
            }

            // Offline Gemma 3 1B Actions (Respects User AI Toggle)
            if (vm.offlineAiEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.runAiTask("rewrite") }, enabled = !vm.aiBusy) { Text("AI Rewrite") }
                    OutlinedButton(onClick = { vm.runAiTask("summary") }, enabled = !vm.aiBusy) { Text("Daily Summary") }
                    OutlinedButton(onClick = { vm.runAiTask("mood") }, enabled = !vm.aiBusy) { Text("Mood") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = askQuestion,
                        onValueChange = { askQuestion = it },
                        label = { Text("Ask My Journal (Offline Gemma)") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { if (askQuestion.isNotBlank()) vm.runAiTask("ask", askQuestion) },
                        enabled = !vm.aiBusy
                    ) { Text("Ask") }
                }
                if (vm.aiOutputPreview.isNotBlank()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Offline Gemma 3 1B Output:", style = MaterialTheme.typography.labelMedium)
                            Text(vm.aiOutputPreview, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                Text(
                    "Offline AI is turned OFF in App Settings (0 MB model RAM).",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Page Flip Navigation
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(
                    onClick = { vm.soundPlayer.playPaperClick(); if (vm.currentPageIndex > 0) vm.currentPageIndex-- },
                    enabled = vm.currentPageIndex > 0
                ) { Text("Prev Page") }
                OutlinedButton(
                    onClick = { vm.soundPlayer.playPaperClick(); if (vm.currentPageIndex < filtered.lastIndex) vm.currentPageIndex++ },
                    enabled = vm.currentPageIndex < filtered.lastIndex
                ) { Text("Next Page") }
            }
        }
    }
}

@Composable
private fun WeeklyRecapView(vm: JournalViewModel) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("AI Weekly Recap (Live Encrypted Photos)", style = MaterialTheme.typography.titleMedium)
            val allPhotos = vm.entries.flatMap { e -> e.photoNames.map { "$it (${e.location})" } }
            Text("Live Photos this week: ${allPhotos.joinToString(" • ")}", style = MaterialTheme.typography.bodySmall)
            if (vm.offlineAiEnabled) {
                Button(onClick = { vm.runAiTask("recap") }, enabled = !vm.aiBusy) {
                    Text(if (vm.aiBusy) "Generating Offline Recap..." else "Generate Offline Gemma Weekly Recap")
                }
                if (vm.aiOutputPreview.isNotBlank()) {
                    Text(vm.aiOutputPreview, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text("Enable Offline AI in App Settings to generate AI Weekly Recaps.")
            }
        }
    }
}

@Composable
private fun PeopleManagerView(vm: JournalViewModel) {
    var name by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf("Friend") }
    var notes by remember { mutableStateOf("") }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Add Person or Character", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = relation, onValueChange = { relation = it }, label = { Text("Relation (Friend, Family, Mentor, Character)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                if (name.isNotBlank()) {
                    vm.soundPlayer.playVaultUnlock()
                    vm.persons = listOf(PersonUi("p${System.currentTimeMillis()}", name.trim(), relation.trim(), notes.trim())) + vm.persons
                    name = ""; notes = ""
                }
            }) { Text("Save Person") }
        }
    }

    Spacer(Modifier.height(4.dp))
    vm.persons.forEach { p ->
        val count = vm.entries.count { p.id in it.peopleIds }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("${p.name} (${p.relation}) • $count entries", style = MaterialTheme.typography.titleSmall)
                Text(p.notes, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    vm.soundPlayer.playPaperClick()
                    vm.personFilterId = p.id
                    vm.diarySubView = DiarySubView.PAGES
                }) { Text("Filter Diary Pages") }
            }
        }
    }
}
