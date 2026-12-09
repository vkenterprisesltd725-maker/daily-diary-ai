package com.dailydiary.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailydiary.app.R
import com.dailydiary.app.theme.CozyPalette
import com.dailydiary.app.theme.LiquidGlassCard
import com.dailydiary.app.ui.DiarySubView
import com.dailydiary.app.ui.JournalViewModel
import com.dailydiary.app.ui.PersonUi

@Composable
fun DiaryHubScreen(vm: JournalViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-navigation pill strip: Pages | AI Recap | People
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val subTabs = listOf(
                Triple(DiarySubView.PAGES, "Pages", R.drawable.ic_diary),
                Triple(DiarySubView.WEEKLY_RECAP, "AI Recap", R.drawable.ic_recap),
                Triple(DiarySubView.PEOPLE, "People", R.drawable.ic_people)
            )
            subTabs.forEach { (tab, label, iconRes) ->
                val selected = vm.diarySubView == tab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            vm.soundPlayer.playPaperClick()
                            vm.diarySubView = tab
                        },
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else if (vm.darkTheme) CozyPalette.MidnightSurface.copy(alpha = 0.85f)
                    else Color.White.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = label,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = vm.diarySubView,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { w -> if (forward) w / 4 else -w / 4 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { w -> if (forward) -w / 5 else w / 5 })
            },
            label = "diarySubView"
        ) { sub ->
            when (sub) {
                DiarySubView.PAGES -> DiaryPagesView(vm)
                DiarySubView.WEEKLY_RECAP -> WeeklyRecapView(vm)
                DiarySubView.PEOPLE -> PeopleManagerView(vm)
            }
        }

        Spacer(Modifier.height(72.dp))
    }

    if (vm.showAiBotSheet) {
        AiCompanionBotDialog(vm)
    }

    if (vm.showLocationDialog) {
        LocationEditDialog(vm)
    }
}

@Composable
private fun DiaryPagesView(vm: JournalViewModel) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
    var askQuestion by remember { mutableStateOf("") }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var voiceSeconds by remember { mutableIntStateOf(0) }
    var voiceRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceOutputFile by remember { mutableStateOf<File?>(null) }
    var playingAudioId by remember { mutableStateOf<String?>(null) }
    var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val filtered = vm.entries.filter { entry ->
        val matchesPerson = vm.personFilterId == null || vm.personFilterId in entry.peopleIds
        val q = vm.diarySearchQuery.trim()
        val matchesQuery = q.isEmpty() ||
            entry.title.contains(q, true) ||
            entry.body.contains(q, true) ||
            entry.location.contains(q, true)
        matchesPerson && matchesQuery
    }
    val activeIndex = vm.currentPageIndex.coerceAtMost((filtered.size - 1).coerceAtLeast(0))
    val activePage = filtered.getOrNull(activeIndex)

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
        vm.completeCameraCapture(captured)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val targetId = activePage?.id ?: vm.entries.firstOrNull()?.id.orEmpty()
            val uri = vm.prepareCameraCapture(context, target = "DIARY", pageId = targetId)
            cameraLauncher.launch(uri)
        } else {
            vm.statusMessage = "Camera permission is needed to capture diary photos"
        }
    }

    fun launchCameraFlow() {
        vm.soundPlayer.playPaperClick()
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val targetId = activePage?.id ?: vm.entries.firstOrNull()?.id.orEmpty()
            val uri = vm.prepareCameraCapture(context, target = "DIARY", pageId = targetId)
            cameraLauncher.launch(uri)
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    @Suppress("DEPRECATION")
    fun toggleVoiceRecording() {
        val pageTarget = activePage ?: vm.entries.firstOrNull() ?: return
        if (isRecordingVoice) {
            val capturedFile = voiceOutputFile
            runCatching { voiceRecorder?.stop() }
            runCatching { voiceRecorder?.release() }
            voiceRecorder = null
            isRecordingVoice = false
            val secs = voiceSeconds.coerceAtLeast(1)
            voiceOutputFile = null
            voiceSeconds = 0
            if (capturedFile != null) {
                vm.addAudioNoteToPage(pageTarget.id, capturedFile, secs)
            }
            return
        }
        val dir = File(context.filesDir, "voice_notes").apply { mkdirs() }
        val outFile = File(dir, "voice_${System.currentTimeMillis()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        val started = runCatching {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setOutputFile(outFile.absolutePath)
            rec.prepare()
            rec.start()
            true
        }.getOrDefault(false)
        if (started) {
            voiceRecorder = rec
            voiceOutputFile = outFile
            voiceSeconds = 0
            isRecordingVoice = true
            vm.statusMessage = "Recording audio note..."
        } else {
            runCatching { rec.release() }
            vm.statusMessage = "Unable to start microphone recorder"
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            toggleVoiceRecording()
        } else {
            vm.statusMessage = "Microphone permission is required for voice notes"
        }
    }

    LaunchedEffect(isRecordingVoice) {
        while (isRecordingVoice) {
            delay(1000)
            voiceSeconds += 1
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { voiceRecorder?.stop() }
            runCatching { voiceRecorder?.release() }
            runCatching { audioPlayer?.stop() }
            runCatching { audioPlayer?.release() }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && activePage != null) {
            vm.attachPhotoFromUri(activePage.id, uri, "Gallery")
        }
    }

    AnimatedVisibility(
        visible = vm.diarySearchOpen,
        enter = fadeIn(tween(200)) + expandVertically(tween(240)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(200))
    ) {
        LaunchedEffect(Unit) {
            if (vm.autoKeyboardEnabled) {
                searchFocus.requestFocus()
                keyboard?.show()
            }
        }
        OutlinedTextField(
            value = vm.diarySearchQuery,
            onValueChange = { vm.diarySearchQuery = it },
            leadingIcon = {
                Icon(painter = painterResource(R.drawable.ic_search), contentDescription = "Search", modifier = Modifier.size(18.dp))
            },
            label = { Text("Search encrypted pages & locations") },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
        )
    }

    vm.personFilterId?.let { fid ->
        val pname = vm.persons.find { it.id == fid }?.name ?: "Person"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(shape = RoundedCornerShape(50), color = CozyPalette.ApricotFixed) {
                Text(
                    "Filtered by: $pname",
                    fontSize = 11.sp,
                    color = CozyPalette.EspressoPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            TextButton(onClick = { vm.personFilterId = null }) { Text("Clear") }
        }
    }

    if (activePage == null) {
        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Text("No matching diary entries.", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    // Main Ruled Paper Notebook Surface with 3D Spine-Hinged Page Turn & Drag Swipe
    val paperBg = if (vm.darkTheme) CozyPalette.MidnightSurface else Color(0xFFFFFBF7)
    val lineColor = if (vm.darkTheme) Color.White.copy(alpha = 0.08f) else CozyPalette.DuskPeriwinkle.copy(alpha = 0.85f)
    val marginColor = CozyPalette.MarginCrimson.copy(alpha = if (vm.darkTheme) 0.45f else 0.30f)

    var prevIndexForTurn by remember { mutableIntStateOf(activeIndex) }
    var turnForward by remember { mutableStateOf(true) }
    if (activeIndex != prevIndexForTurn) {
        turnForward = activeIndex >= prevIndexForTurn
        prevIndexForTurn = activeIndex
    }

    var dragAccumX by remember { mutableFloatStateOf(0f) }
    val dragTiltDeg by animateFloatAsState(
        targetValue = (dragAccumX / 16f).coerceIn(-12f, 12f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "dragPageTilt"
    )
    val density = LocalDensity.current.density

    val aiPulseTransition = rememberInfiniteTransition(label = "aiPulse")
    val aiIconPulse by aiPulseTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "aiIconPulseScale"
    )

    AnimatedContent(
        targetState = activeIndex to activePage.id,
        transitionSpec = {
            val forward = targetState.first >= initialState.first
            (fadeIn(tween(240)) +
                slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { w -> if (forward) (w * 0.55f).toInt() else -(w * 0.55f).toInt() } +
                scaleIn(tween(340), initialScale = 0.94f)) togetherWith
                (fadeOut(tween(220)) +
                    slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { w -> if (forward) -(w * 0.45f).toInt() else (w * 0.45f).toInt() })
        },
        label = "diaryPageTurn"
    ) { pageKey ->
        val page = filtered.find { it.id == pageKey.second } ?: activePage
        val hingeAngle = remember(pageKey) { Animatable(if (turnForward) 26f else -26f) }
        LaunchedEffect(pageKey) {
            hingeAngle.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
        val activeTurnDegrees = hingeAngle.value + dragTiltDeg
        val spineShadowAlpha = (kotlin.math.abs(activeTurnDegrees) / 30f).coerceIn(0f, 0.24f)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = activeTurnDegrees
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    cameraDistance = 14f * density
                }
                .pointerInput(activeIndex, filtered.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumX = 0f },
                        onDragEnd = {
                            if (dragAccumX < -90f && activeIndex < filtered.lastIndex) {
                                vm.soundPlayer.playPaperClick()
                                vm.currentPageIndex = activeIndex + 1
                            } else if (dragAccumX > 90f && activeIndex > 0) {
                                vm.soundPlayer.playPaperClick()
                                vm.currentPageIndex = activeIndex - 1
                            }
                            dragAccumX = 0f
                        },
                        onDragCancel = { dragAccumX = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumX = (dragAccumX + dragAmount).coerceIn(-180f, 180f)
                        }
                    )
                },
            shape = RoundedCornerShape(26.dp),
            color = paperBg,
            border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.5f)),
            shadowElevation = 5.dp
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Spine page-turn crease shading during 3D leaf rotation
                if (spineShadowAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = spineShadowAlpha),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = spineShadowAlpha * 0.45f)
                                    )
                                )
                            )
                    )
                }
                // Ruled Notebook Lines + Left Crimson Margin + Top-Right Ribbon Flag
                Canvas(modifier = Modifier.matchParentSize()) {
                    val marginX = 28.dp.toPx()
                    drawLine(
                        color = marginColor,
                        start = Offset(marginX, 14.dp.toPx()),
                        end = Offset(marginX, size.height - 14.dp.toPx()),
                        strokeWidth = 1.3.dp.toPx()
                    )
                    val step = 28.dp.toPx()
                    var y = 116.dp.toPx()
                    while (y < size.height - 80.dp.toPx()) {
                        drawLine(
                            color = lineColor,
                            start = Offset(12.dp.toPx(), y),
                            end = Offset(size.width - 12.dp.toPx(), y),
                            strokeWidth = 1.dp.toPx()
                        )
                        y += step
                    }
                    // Ribbon bookmark at top-right
                    val rLeft = size.width - 48.dp.toPx()
                    val rRight = size.width - 22.dp.toPx()
                    val ribbonPath = Path().apply {
                        moveTo(rLeft, 0f)
                        lineTo(rRight, 0f)
                        lineTo(rRight, 44.dp.toPx())
                        lineTo((rLeft + rRight) / 2f, 34.dp.toPx())
                        lineTo(rLeft, 44.dp.toPx())
                        close()
                    }
                    drawPath(ribbonPath, color = if (page.pinned) CozyPalette.EspressoPrimary else CozyPalette.AntiqueGold)
                }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 36.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Date + Metadata Header
                Text(
                    text = page.dateLabel,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                    fontSize = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Page ${page.pageNumber} • ${page.weather} • ${page.mood}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Location Tag Chip
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable {
                        vm.soundPlayer.playPaperClick()
                        vm.showLocationDialog = true
                    },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_location),
                            contentDescription = "Location",
                            tint = CozyPalette.MarginCrimson,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(page.location, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                // Formatting Toolbar matching Prototype
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val formatTools = listOf(
                        "B" to "**Highlight** ",
                        "I" to "*Italic* ",
                        "H1" to "\n# Heading\n",
                        "• List" to "\n• ",
                        "\" Quote" to "\n> \"Note\""
                    )
                    formatTools.forEach { (lbl, snippet) ->
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                vm.soundPlayer.playPaperClick()
                                vm.entries = vm.entries.map {
                                    if (it.id == page.id) it.copy(body = it.body + snippet) else it
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = lbl,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Editable Serif Title
                BasicTextField(
                    value = page.title,
                    onValueChange = { newTitle ->
                        vm.updateDiaryPage(page.id) { it.copy(title = newTitle) }
                    },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )

                // Editable Journal Body
                BasicTextField(
                    value = page.body,
                    onValueChange = { newBody ->
                        vm.updateDiaryPage(page.id) { it.copy(body = newBody) }
                    },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )

                // Tagged People Pills
                val tagged = page.peopleIds.mapNotNull { pid -> vm.persons.find { it.id == pid } }
                if (tagged.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tagged.forEach { person ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CozyPalette.ApricotFixed.copy(alpha = if (vm.darkTheme) 0.2f else 0.7f),
                                border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_people),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("${person.name} (${person.relation})", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Live Encrypted Photos Strip + Camera + Gallery + Voice Note
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    page.photoNames.forEach { pName ->
                        val b64 = page.photoThumbnails[pName]
                        val bmp = remember(b64) {
                            if (b64.isNullOrBlank()) null
                            else runCatching {
                                val bytes = Base64.decode(b64, Base64.NO_WRAP)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }.getOrNull()
                        }
                        Surface(
                            modifier = Modifier.size(width = 110.dp, height = 74.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = CozyPalette.ApricotFixed.copy(alpha = if (vm.darkTheme) 0.25f else 0.8f),
                            border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.6f))
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = pName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                                        color = Color.Black.copy(alpha = 0.55f)
                                    ) {
                                        Text(
                                            pName,
                                            fontSize = 9.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(8.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_photo),
                                            contentDescription = pName,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(pName, fontSize = 10.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(width = 92.dp, height = 74.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { launchCameraFlow() },
                        shape = RoundedCornerShape(14.dp),
                        color = CozyPalette.ApricotFixed.copy(alpha = if (vm.darkTheme) 0.22f else 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_photo),
                                contentDescription = "Take Photo",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Camera", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(width = 92.dp, height = 74.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                vm.soundPlayer.playPaperClick()
                                photoPicker.launch("image/*")
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, CozyPalette.OutlineSoft)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_photo),
                                contentDescription = "Add Photo",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Gallery", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(width = 96.dp, height = 74.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                vm.soundPlayer.playPaperClick()
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted || isRecordingVoice) {
                                    toggleVoiceRecording()
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isRecordingVoice) MaterialTheme.colorScheme.errorContainer else Color.Transparent,
                        border = BorderStroke(1.dp, if (isRecordingVoice) MaterialTheme.colorScheme.error else CozyPalette.OutlineSoft)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_sound),
                                contentDescription = "Voice Note",
                                tint = if (isRecordingVoice) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                if (isRecordingVoice) "Stop ${voiceSeconds}s" else "Voice Note",
                                fontSize = 10.sp,
                                color = if (isRecordingVoice) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Recorded Audio Note Attachments (Real Playable Audio Clips, not text!)
                if (page.audioNotes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        page.audioNotes.forEach { an ->
                            val isPlaying = playingAudioId == an.id
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CozyPalette.ApricotFixed.copy(alpha = if (vm.darkTheme) 0.18f else 0.55f),
                                border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                        Button(
                                            onClick = {
                                                vm.soundPlayer.playPaperClick()
                                                if (isPlaying) {
                                                    runCatching { audioPlayer?.stop() }
                                                    runCatching { audioPlayer?.release() }
                                                    audioPlayer = null
                                                    playingAudioId = null
                                                } else {
                                                    runCatching { audioPlayer?.stop() }
                                                    runCatching { audioPlayer?.release() }
                                                    val audioFile = File(File(context.filesDir, "voice_notes"), an.fileName)
                                                    if (!audioFile.exists()) {
                                                        vm.statusMessage = "Audio file missing on device"
                                                    } else {
                                                        val mp = MediaPlayer()
                                                        runCatching {
                                                            mp.setDataSource(audioFile.absolutePath)
                                                            mp.setOnCompletionListener {
                                                                playingAudioId = null
                                                                runCatching { it.release() }
                                                                audioPlayer = null
                                                            }
                                                            mp.prepare()
                                                            mp.start()
                                                            audioPlayer = mp
                                                            playingAudioId = an.id
                                                        }.onFailure {
                                                            runCatching { mp.release() }
                                                            vm.statusMessage = "Unable to play audio clip"
                                                        }
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(if (isPlaying) "■ Stop" else "▶ Play", fontSize = 11.sp)
                                        }
                                        Column {
                                            Text(an.createdAtLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text(an.fileName, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                    }
                                    TextButton(onClick = {
                                        if (isPlaying) {
                                            runCatching { audioPlayer?.stop() }
                                            runCatching { audioPlayer?.release() }
                                            audioPlayer = null
                                            playingAudioId = null
                                        }
                                        vm.deleteAudioNote(page.id, an.id)
                                    }) { Text("✕", fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }

                // AI Bot & Offline Gemma Actions (only when Offline AI is switched ON)
                if (vm.offlineAiEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { vm.soundPlayer.playPaperClick(); vm.showAiBotSheet = true },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(painter = painterResource(R.drawable.ic_bot), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI Bot", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.runAiTask("rewrite") },
                            enabled = !vm.aiBusy,
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_ai),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer {
                                        val s = if (vm.aiBusy) aiIconPulse else 1f
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (vm.aiBusy) "Working..." else "Rewrite", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.runAiTask("summary") },
                            enabled = !vm.aiBusy,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Summary", fontSize = 12.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = askQuestion,
                            onValueChange = { askQuestion = it },
                            label = { Text("Ask My Journal (Offline Gemma)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { if (askQuestion.isNotBlank()) vm.runAiTask("ask", askQuestion) },
                            enabled = !vm.aiBusy,
                            shape = RoundedCornerShape(16.dp)
                        ) { Text("Ask") }
                    }

                    if (vm.aiOutputPreview.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(painter = painterResource(R.drawable.ic_ai), contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            if (vm.hasGemmaWeights) "Offline Gemma 3 1B" else "On-Device AI Preview",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    TextButton(onClick = {
                                        vm.aiOutputPreview = ""
                                        vm.aiResultText = ""
                                    }) { Text("Clear", fontSize = 11.sp) }
                                }
                                Text(vm.aiOutputPreview, style = MaterialTheme.typography.bodySmall)
                                if (vm.aiResultText.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (vm.aiOutputIsRewrite) {
                                            Button(
                                                onClick = { vm.applyAiToCurrentPage(replace = true) },
                                                shape = RoundedCornerShape(50)
                                            ) { Text("Apply Rewrite", fontSize = 11.sp) }
                                        }
                                        OutlinedButton(
                                            onClick = { vm.applyAiToCurrentPage(replace = false) },
                                            shape = RoundedCornerShape(50)
                                        ) { Text("Append to Page", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "Offline AI is turned OFF in App Settings (0 MB model RAM).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Page Flip Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { vm.soundPlayer.playPaperClick(); if (activeIndex > 0) vm.currentPageIndex = activeIndex - 1 },
                        enabled = activeIndex > 0,
                        shape = RoundedCornerShape(50)
                    ) { Text("Prev Page") }
                    Text(
                        "Page ${activeIndex + 1} / ${filtered.size}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { vm.soundPlayer.playPaperClick(); if (activeIndex < filtered.lastIndex) vm.currentPageIndex = activeIndex + 1 },
                        enabled = activeIndex < filtered.lastIndex,
                        shape = RoundedCornerShape(50)
                    ) { Text("Next Page") }
                }
            }
        }
    }
    }
}

@Composable
private fun WeeklyRecapView(vm: JournalViewModel) {
    val allPhotos = vm.entries.flatMap { e -> e.photoNames.map { it to e.location } }
    var slideIdx by remember { mutableIntStateOf(0) }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("AI Weekly Recap", style = MaterialTheme.typography.titleLarge)
                Text("Live Photo Moments & Locations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                Text(
                    "${vm.entries.size} Entries",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (allPhotos.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CozyPalette.ApricotFixed.copy(alpha = if (vm.darkTheme) 0.22f else 0.78f),
                border = BorderStroke(1.dp, CozyPalette.OutlineSoft.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(130.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    AnimatedContent(
                        targetState = slideIdx.coerceIn(0, allPhotos.lastIndex),
                        transitionSpec = {
                            (fadeIn(tween(240)) + slideInHorizontally(tween(280)) { it / 3 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally(tween(240)) { -it / 3 })
                        },
                        modifier = Modifier.align(Alignment.Center),
                        label = "recapPhotoSlide"
                    ) { idx ->
                        val cur = allPhotos[idx]
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(painter = painterResource(R.drawable.ic_photo), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(cur.first, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(cur.second, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(modifier = Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { if (allPhotos.isNotEmpty()) slideIdx = (slideIdx - 1 + allPhotos.size) % allPhotos.size }) { Text("<") }
                        OutlinedButton(onClick = { if (allPhotos.isNotEmpty()) slideIdx = (slideIdx + 1) % allPhotos.size }) { Text(">") }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (vm.offlineAiEnabled) {
            Button(
                onClick = { vm.runAiTask("recap") },
                enabled = !vm.aiBusy,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(painter = painterResource(R.drawable.ic_recap), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (vm.aiBusy) "Generating Weekly Recap..." else "Generate Offline Gemma Recap")
            }
            if (vm.aiOutputPreview.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(vm.aiOutputPreview, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Text("Enable Offline AI in App Settings to generate Weekly Recaps.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PeopleManagerView(vm: JournalViewModel) {
    var name by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf("Friend") }
    var notes by remember { mutableStateOf("") }

    LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painter = painterResource(R.drawable.ic_people), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text("Add Person or Character", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = relation, onValueChange = { relation = it }, label = { Text("Relation (Friend, Family, Mentor, Character)") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (name.isNotBlank()) {
                    vm.soundPlayer.playVaultUnlock()
                    vm.persons = listOf(PersonUi("p${System.currentTimeMillis()}", name.trim(), relation.trim(), notes.trim())) + vm.persons
                    name = ""; notes = ""
                }
            },
            shape = RoundedCornerShape(50)
        ) { Text("+ Add Person") }
    }

    vm.persons.forEach { p ->
        val count = vm.entries.count { p.id in it.peopleIds }
        LiquidGlassCard(darkTheme = vm.darkTheme, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                    Surface(modifier = Modifier.size(40.dp), shape = CircleShape, color = CozyPalette.ApricotFixed) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(p.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = CozyPalette.EspressoPrimary)
                        }
                    }
                    Column {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text("${p.relation} • $count diary entries", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedButton(
                    onClick = {
                        vm.soundPlayer.playPaperClick()
                        vm.personFilterId = p.id
                        vm.diarySubView = DiarySubView.PAGES
                    },
                    shape = RoundedCornerShape(50)
                ) { Text("View Entries", fontSize = 11.sp) }
            }
            if (p.notes.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(p.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AiCompanionBotDialog(vm: JournalViewModel) {
    var botQuestion by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { vm.showAiBotSheet = false },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painter = painterResource(R.drawable.ic_bot), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Text("Reflections AI Bot")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (vm.hasGemmaWeights) "Offline Gemma 3 1B (LiteRT-LM) Ready"
                    else "On-Device Preview Active (Import gemma3-1b-it-int4.litertlm in Settings for Gemma 3 1B)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { vm.runAiTask("rewrite"); vm.showAiBotSheet = false }, modifier = Modifier.fillMaxWidth()) { Text("Warm & Poetic Rewrite") }
                OutlinedButton(onClick = { vm.runAiTask("grammar"); vm.showAiBotSheet = false }, modifier = Modifier.fillMaxWidth()) { Text("Fix Grammar & Clarity") }
                OutlinedButton(onClick = { vm.runAiTask("markdown"); vm.showAiBotSheet = false }, modifier = Modifier.fillMaxWidth()) { Text("Format with Headings & Bullets") }
                OutlinedButton(onClick = { vm.runAiTask("summary"); vm.showAiBotSheet = false }, modifier = Modifier.fillMaxWidth()) { Text("3-Sentence Daily Summary") }
                OutlinedButton(onClick = { vm.runAiTask("mood"); vm.showAiBotSheet = false }, modifier = Modifier.fillMaxWidth()) { Text("Mood Pattern Reflection") }
                OutlinedTextField(
                    value = botQuestion,
                    onValueChange = { botQuestion = it },
                    label = { Text("Ask anything about your journal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (botQuestion.isNotBlank()) {
                            vm.runAiTask("ask", botQuestion)
                            vm.showAiBotSheet = false
                        }
                    },
                    enabled = botQuestion.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Ask Reflections Bot") }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.showAiBotSheet = false }) { Text("Close") }
        }
    )
}

@Composable
private fun LocationEditDialog(vm: JournalViewModel) {
    val cur = vm.entries.getOrNull(vm.currentPageIndex)
    var loc by remember(cur?.id) { mutableStateOf(cur?.location ?: "Home Desk") }
    AlertDialog(
        onDismissRequest = { vm.showLocationDialog = false },
        title = { Text("Tag Entry Location") },
        text = {
            OutlinedTextField(
                value = loc,
                onValueChange = { loc = it },
                label = { Text("Place / Neighborhood / Cafe") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = {
                if (cur != null && loc.isNotBlank()) {
                    vm.entries = vm.entries.map { if (it.id == cur.id) it.copy(location = loc.trim()) else it }
                }
                vm.showLocationDialog = false
            }) { Text("Save Place") }
        },
        dismissButton = {
            TextButton(onClick = { vm.showLocationDialog = false }) { Text("Cancel") }
        }
    )
}
