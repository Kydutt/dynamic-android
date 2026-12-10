package com.islandstudio.android.ui.overlay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandstudio.android.core.CoreEngineBridge
import com.islandstudio.android.core.IslandNote
import com.islandstudio.android.core.NoteBlockType
import com.islandstudio.android.media.MediaPlaybackState
import com.islandstudio.android.media.MediaStateHolder
import kotlin.math.abs

private enum class IslandTab { MUSIC, NOTES, APPS }
private enum class ActiveMiniApp { DOCK, POMODORO, CALCULATOR, LAN_SYNC }

@Composable
fun DynamicIslandOverlay(
    coreBridge: CoreEngineBridge,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onManualHide: () -> Unit,
) {
    // Keeps Pomodoro countdown running smoothly even when notch is collapsed
    PomodoroTickerEffect()

    val mediaState by MediaStateHolder.state.collectAsState()
    val pomodoroState by PomodoroStateHolder.state.collectAsState()
    var activeTab by remember { mutableStateOf(IslandTab.MUSIC) }
    // Swipe left/right dismisses compact Live Activity into minimal iPhone camera pill
    var liveActivityDismissed by remember { mutableStateOf(false) }

    val hasLiveActivity = (mediaState.isPlaying || pomodoroState.isRunning) && !liveActivityDismissed

    val targetWidth by animateDpAsState(
        targetValue = when {
            isExpanded -> 348.dp
            hasLiveActivity -> 216.dp
            else -> 118.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandWidth",
    )

    val targetHeight by animateDpAsState(
        targetValue = when {
            isExpanded && activeTab == IslandTab.MUSIC -> 236.dp
            isExpanded -> 334.dp
            hasLiveActivity -> 36.dp
            else -> 32.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandHeight",
    )

    val targetCorner by animateDpAsState(
        targetValue = if (isExpanded) 34.dp else 20.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "islandCorner",
    )

    Box(
        modifier = Modifier
            .width(targetWidth)
            .height(targetHeight)
            .clip(RoundedCornerShape(targetCorner))
            .background(if (isExpanded) Color(0xFF060608) else Color(0xFF000000))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (isExpanded) 0.12f else 0.08f),
                shape = RoundedCornerShape(targetCorner),
            )
            .pointerInput(isExpanded, liveActivityDismissed) {
                var totalDx = 0f
                var totalDy = 0f
                detectDragGestures(
                    onDragStart = {
                        totalDx = 0f
                        totalDy = 0f
                    },
                    onDragEnd = {
                        if (!isExpanded) {
                            if (totalDy < -36f && abs(totalDy) > abs(totalDx)) {
                                // Swipe up -> Hide Dynamic Island (Game Mode)
                                onManualHide()
                            } else if (abs(totalDx) > 42f && abs(totalDx) > abs(totalDy)) {
                                // Swipe left/right -> Toggle minimal iPhone pill vs Live Activity
                                liveActivityDismissed = !liveActivityDismissed
                            }
                        } else if (totalDy < -60f && abs(totalDy) > abs(totalDx)) {
                            onExpandedChange(false)
                        }
                    },
                    onDrag = { _, dragAmount ->
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y
                    },
                )
            }
            .clickable(enabled = !isExpanded) {
                liveActivityDismissed = false
                onExpandedChange(true)
            }
    ) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
            label = "islandContent",
        ) { expanded ->
            if (!expanded) {
                if (hasLiveActivity) {
                    CompactLiveActivityContent(
                        mediaState = mediaState,
                        pomodoroState = pomodoroState,
                    )
                } else {
                    MinimalIphonePill()
                }
            } else {
                ExpandedIslandContent(
                    mediaState = mediaState,
                    activeTab = activeTab,
                    coreBridge = coreBridge,
                    onTabSelect = { activeTab = it },
                    onCollapse = { onExpandedChange(false) },
                    onManualHide = onManualHide,
                )
            }
        }
    }
}

/** State 1 (Top iPhone image): Pure minimal black cutout pill */
@Composable
private fun MinimalIphonePill() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        // Subtle camera-lens reflection dot on right like iPhone Dynamic Island
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(Color(0xFF10131C))
                .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
        )
    }
}

/** State 2 (Middle iPhone image): Compact Live Activity with left badge/art + right multi-bar waveform */
@Composable
private fun CompactLiveActivityContent(
    mediaState: MediaPlaybackState,
    pomodoroState: PomodoroState,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (pomodoroState.isRunning) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = Color(0xFF4ADE80),
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = PomodoroStateHolder.format(pomodoroState.remainingSeconds),
                    color = Color(0xFF4ADE80),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF1C1C22)),
                contentAlignment = Alignment.Center,
            ) {
                val art = mediaState.albumArt
                if (art != null) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = mediaState.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        IphoneSpectrumWaveform(
            isPlaying = mediaState.isPlaying || pomodoroState.isRunning,
            accentColor = Color(mediaState.accentColor),
        )
    }
}

@Composable
private fun IphoneSpectrumWaveform(
    isPlaying: Boolean,
    accentColor: Color,
) {
    val transition = rememberInfiniteTransition(label = "iphoneSpectrum")
    val bars = listOf(
        transition.animateFloat(4f, if (isPlaying) 11f else 4f, infiniteRepeatable(tween(400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s1"),
        transition.animateFloat(10f, if (isPlaying) 5f else 7f, infiniteRepeatable(tween(320, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s2"),
        transition.animateFloat(6f, if (isPlaying) 15f else 10f, infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s3"),
        transition.animateFloat(12f, if (isPlaying) 5f else 8f, infiniteRepeatable(tween(350, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s4"),
        transition.animateFloat(5f, if (isPlaying) 14f else 6f, infiniteRepeatable(tween(430, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s5"),
        transition.animateFloat(9f, if (isPlaying) 4f else 5f, infiniteRepeatable(tween(370, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s6"),
    )

    val palette = listOf(
        Color(0xFF4ADE80),
        Color(0xFFA3E635),
        Color(0xFFFACC15),
        Color(0xFFFB923C),
        accentColor,
        Color(0xFFF59E0B),
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bars.forEachIndexed { idx, state ->
            Box(
                modifier = Modifier
                    .width(2.2.dp)
                    .height(state.value.dp)
                    .clip(CircleShape)
                    .background(palette[idx % palette.size])
            )
        }
    }
}

/** State 3 (Bottom iPhone image): Clean Apple Expanded Dynamic Island Card */
@Composable
private fun ExpandedIslandContent(
    mediaState: MediaPlaybackState,
    activeTab: IslandTab,
    coreBridge: CoreEngineBridge,
    onTabSelect: (IslandTab) -> Unit,
    onCollapse: () -> Unit,
    onManualHide: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Minimal top pill bar: Switcher + Hide (Game Mode) + Collapse
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TabChip("Music", Icons.Rounded.MusicNote, activeTab == IslandTab.MUSIC) {
                    onTabSelect(IslandTab.MUSIC)
                }
                TabChip("Notes", Icons.AutoMirrored.Rounded.StickyNote2, activeTab == IslandTab.NOTES) {
                    onTabSelect(IslandTab.NOTES)
                }
                TabChip("Apps", Icons.Rounded.Apps, activeTab == IslandTab.APPS) {
                    onTabSelect(IslandTab.APPS)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onManualHide,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = "Sembunyikan (Mode Game)",
                        tint = Color(0xFFA1A1AA),
                        modifier = Modifier.size(15.dp),
                    )
                }
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Ciutkan ke Dynamic Island",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (activeTab) {
            IslandTab.MUSIC -> IphoneMusicExpandedView(mediaState = mediaState)
            IslandTab.NOTES -> NotesTabView(coreBridge = coreBridge)
            IslandTab.APPS -> MiniAppsDockView(
                coreBridge = coreBridge,
                onOpenMusic = { onTabSelect(IslandTab.MUSIC) },
                onOpenNotes = { onTabSelect(IslandTab.NOTES) },
            )
        }
    }
}

@Composable
private fun TabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else Color(0xFF9CA3AF),
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFF9CA3AF),
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

/** Authentic iPhone Expanded Dynamic Island Music Card (matches reference image bottom layer) */
@Composable
private fun IphoneMusicExpandedView(mediaState: MediaPlaybackState) {
    val accent = Color(mediaState.accentColor)
    val duration = mediaState.durationMs.coerceAtLeast(1L)
    val fraction = (mediaState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val remainingMs = (mediaState.durationMs - mediaState.positionMs).coerceAtLeast(0L)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Row: Square Rounded Album Art + Title/Artist + Subtle Waveform
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1C1C22)),
                contentAlignment = Alignment.Center,
            ) {
                val art = mediaState.albumArt
                if (art != null) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = mediaState.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mediaState.title,
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = mediaState.artist,
                    color = Color(0xFF9E9EA8),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IphoneSpectrumWaveform(isPlaying = mediaState.isPlaying, accentColor = accent)
        }

        // Middle Row: iPhone White Scrubber Bar with Elapsed & -Remaining Time
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = formatMs(mediaState.positionMs),
                color = Color(0xFF8E8E98),
                fontSize = 10.5.sp,
            )
            Slider(
                value = fraction,
                onValueChange = { MediaStateHolder.seekTo((it * duration).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(22.dp),
            )
            Text(
                text = "-${formatMs(remainingMs)}",
                color = Color(0xFF8E8E98),
                fontSize = 10.5.sp,
            )
        }

        // Bottom Row: Bold White iPhone Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { MediaStateHolder.previous() }) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            IconButton(
                onClick = { MediaStateHolder.togglePlayPause() },
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }
            IconButton(onClick = { MediaStateHolder.next() }) {
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
    }
}

@Composable
private fun NotesTabView(coreBridge: CoreEngineBridge) {
    var notes by remember { mutableStateOf(coreBridge.listNotes()) }
    var selectedNote by remember { mutableStateOf<IslandNote?>(notes.firstOrNull()) }
    var editMode by remember { mutableStateOf(false) }

    val current = selectedNote ?: notes.firstOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = current?.title ?: "Quick Notes",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (editMode) "Selesai" else "Edit",
                    color = Color(0xFFF59E0B),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B).copy(alpha = 0.16f))
                        .clickable { editMode = !editMode }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
                IconButton(
                    onClick = {
                        val created = coreBridge.upsertNote("", "Catatan ${notes.size + 1}", "- [ ] ", false)
                        notes = coreBridge.listNotes()
                        selectedNote = created
                        editMode = true
                    },
                    modifier = Modifier.size(26.dp),
                ) {
                    Icon(Icons.Rounded.Add, "Baru", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                if (current != null && notes.size > 1) {
                    IconButton(
                        onClick = {
                            coreBridge.deleteNote(current.id)
                            notes = coreBridge.listNotes()
                            selectedNote = notes.firstOrNull()
                        },
                        modifier = Modifier.size(26.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, "Hapus", tint = Color(0xFFF87171), modifier = Modifier.size(15.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (current != null) {
            if (editMode) {
                BasicTextField(
                    value = current.content,
                    onValueChange = { updatedText ->
                        val saved = coreBridge.upsertNote(current.id, current.title, updatedText, current.pinned)
                        selectedNote = saved
                        notes = coreBridge.listNotes()
                    },
                    textStyle = TextStyle(color = Color.White, fontSize = 12.sp, lineHeight = 18.sp),
                    cursorBrush = SolidColor(Color(0xFFF59E0B)),
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(10.dp),
                )
            } else {
                val blocks = remember(current.content) { coreBridge.parseNoteBlocks(current.content) }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    items(blocks, key = { it.lineIndex }) { block ->
                        when (block.type) {
                            NoteBlockType.CHECKLIST_UNCHECKED, NoteBlockType.CHECKLIST_CHECKED -> {
                                val checked = block.type == NoteBlockType.CHECKLIST_CHECKED
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val updated = coreBridge.toggleChecklistLine(current.id, block.lineIndex)
                                            if (updated != null) {
                                                selectedNote = updated
                                                notes = coreBridge.listNotes()
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = null,
                                        tint = if (checked) Color(0xFF10B981) else Color(0xFFA1A1AA),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = block.text,
                                        color = if (checked) Color(0xFF71717A) else Color.White,
                                        fontSize = 12.sp,
                                        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                }
                            }
                            NoteBlockType.HEADING -> {
                                Text(block.text, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }
                            NoteBlockType.BULLET -> {
                                Text("• ${block.text}", color = Color(0xFFE4E4E7), fontSize = 12.sp)
                            }
                            NoteBlockType.PARAGRAPH -> {
                                Text(block.text, color = Color(0xFFD4D4D8), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAppsDockView(
    coreBridge: CoreEngineBridge,
    onOpenMusic: () -> Unit,
    onOpenNotes: () -> Unit,
) {
    var activeApp by remember { mutableStateOf(ActiveMiniApp.DOCK) }

    when (activeApp) {
        ActiveMiniApp.POMODORO -> PomodoroTimerView(onBack = { activeApp = ActiveMiniApp.DOCK })
        ActiveMiniApp.CALCULATOR -> QuickCalculatorView(onBack = { activeApp = ActiveMiniApp.DOCK })
        ActiveMiniApp.LAN_SYNC -> LanSyncNotesView(coreBridge = coreBridge, onBack = { activeApp = ActiveMiniApp.DOCK })
        ActiveMiniApp.DOCK -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniAppTile("Pomodoro", Color(0xFFEF4444), Icons.Rounded.Timer, Modifier.weight(1f)) {
                            activeApp = ActiveMiniApp.POMODORO
                        }
                        MiniAppTile("Calculator", Color(0xFFF59E0B), Icons.Rounded.Calculate, Modifier.weight(1f)) {
                            activeApp = ActiveMiniApp.CALCULATOR
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniAppTile("LAN Sync", Color(0xFF38BDF8), Icons.Rounded.Sync, Modifier.weight(1f)) {
                            activeApp = ActiveMiniApp.LAN_SYNC
                        }
                        MiniAppTile("Spotify", Color(0xFF10B981), Icons.Rounded.MusicNote, Modifier.weight(1f), onOpenMusic)
                        MiniAppTile("Notes", Color(0xFFA78BFA), Icons.AutoMirrored.Rounded.StickyNote2, Modifier.weight(1f), onOpenNotes)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = if (coreBridge.isRustActive) {
                            "● Rust Core Engine Aktif • Geser atas untuk Hide"
                        } else {
                            "○ Kotlin Fallback • Geser atas untuk Hide"
                        },
                        color = if (coreBridge.isRustActive) Color(0xFF34D399) else Color(0xFFFBBF24),
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniAppTile(
    title: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(82.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Text(title, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%d:%02d".format(mins, secs)
}
