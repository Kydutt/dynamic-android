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
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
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

private enum class IslandTab { MUSIC, NOTES, APPS }
private enum class ActiveMiniApp { DOCK, POMODORO, CALCULATOR, LAN_SYNC }

@Composable
fun DynamicIslandOverlay(
    coreBridge: CoreEngineBridge,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    // Keeps Pomodoro countdown running smoothly even when notch is collapsed
    PomodoroTickerEffect()

    val mediaState by MediaStateHolder.state.collectAsState()
    val pomodoroState by PomodoroStateHolder.state.collectAsState()
    var activeTab by remember { mutableStateOf(IslandTab.MUSIC) }

    val targetWidth by animateDpAsState(
        targetValue = if (isExpanded) 348.dp else if (pomodoroState.isRunning) 240.dp else 204.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandWidth",
    )

    val targetHeight by animateDpAsState(
        targetValue = if (isExpanded) 344.dp else 36.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "islandHeight",
    )

    val targetCorner by animateDpAsState(
        targetValue = if (isExpanded) 28.dp else 20.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "islandCorner",
    )

    val accentColor = Color(mediaState.accentColor)

    Box(
        modifier = Modifier
            .width(targetWidth)
            .height(targetHeight)
            .clip(RoundedCornerShape(targetCorner))
            .background(
                Brush.verticalGradient(
                    colors = if (isExpanded) {
                        listOf(
                            accentColor.copy(alpha = 0.22f),
                            Color(0xFF101014),
                            Color(0xFF0A0A0D),
                        )
                    } else {
                        listOf(Color(0xFF050507), Color(0xFF050507))
                    }
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (isExpanded) 0.14f else 0.12f),
                shape = RoundedCornerShape(targetCorner),
            )
            .clickable(enabled = !isExpanded) { onExpandedChange(true) }
    ) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
            label = "islandContent",
        ) { expanded ->
            if (!expanded) {
                IdleNotchContent(mediaState = mediaState, pomodoroState = pomodoroState)
            } else {
                ExpandedIslandContent(
                    mediaState = mediaState,
                    activeTab = activeTab,
                    coreBridge = coreBridge,
                    onTabSelect = { activeTab = it },
                    onCollapse = { onExpandedChange(false) },
                )
            }
        }
    }
}

@Composable
private fun IdleNotchContent(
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
        // Left: Mini Album Art
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1E1E24)),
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
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Center: Live Activity Pomodoro countdown when running
        if (pomodoroState.isRunning) {
            Text(
                text = PomodoroStateHolder.format(pomodoroState.remainingSeconds),
                color = Color(0xFFFCA5A5),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
            )
        }

        // Right: 5-Bar Animated Amber Waveform (Apple Dynamic Island style)
        AnimatedWaveform(isPlaying = mediaState.isPlaying)
    }
}

@Composable
private fun AnimatedWaveform(isPlaying: Boolean) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val bar1 by transition.animateFloat(
        initialValue = 4f,
        targetValue = if (isPlaying) 14f else 5f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 12f,
        targetValue = if (isPlaying) 5f else 9f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 6f,
        targetValue = if (isPlaying) 16f else 11f,
        animationSpec = infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3",
    )
    val bar4 by transition.animateFloat(
        initialValue = 11f,
        targetValue = if (isPlaying) 4f else 7f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b4",
    )
    val bar5 by transition.animateFloat(
        initialValue = 5f,
        targetValue = if (isPlaying) 13f else 5f,
        animationSpec = infiniteRepeatable(tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b5",
    )

    val heights = listOf(bar1, bar2, bar3, bar4, bar5)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        heights.forEachIndexed { idx, h ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(h.dp)
                    .clip(CircleShape)
                    .background(
                        if (idx % 2 == 0) Color(0xFFF59E0B) else Color(0xFFFB923C)
                    )
            )
        }
    }
}

@Composable
private fun ExpandedIslandContent(
    mediaState: MediaPlaybackState,
    activeTab: IslandTab,
    coreBridge: CoreEngineBridge,
    onTabSelect: (IslandTab) -> Unit,
    onCollapse: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
    ) {
        // Header: Segmented Tab Switcher + Collapse Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TabChip("Music", Icons.Rounded.MusicNote, activeTab == IslandTab.MUSIC) {
                    onTabSelect(IslandTab.MUSIC)
                }
                TabChip("Notes", Icons.Rounded.StickyNote2, activeTab == IslandTab.NOTES) {
                    onTabSelect(IslandTab.NOTES)
                }
                TabChip("Apps", Icons.Rounded.Apps, activeTab == IslandTab.APPS) {
                    onTabSelect(IslandTab.APPS)
                }
            }

            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Ciutkan ke Dynamic Island",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (activeTab) {
            IslandTab.MUSIC -> MusicTabView(mediaState = mediaState)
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
            .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else Color(0xFFA1A1AA),
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFA1A1AA),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun MusicTabView(mediaState: MediaPlaybackState) {
    val accent = Color(mediaState.accentColor)
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Album Art + Track Info
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1F1F26)),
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
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mediaState.appName,
                    color = accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = mediaState.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mediaState.artist,
                    color = Color(0xFFA1A1AA),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Progress Slider
        val duration = mediaState.durationMs.coerceAtLeast(1L)
        val fraction = (mediaState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        Column {
            Slider(
                value = fraction,
                onValueChange = { MediaStateHolder.seekTo((it * duration).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                ),
                modifier = Modifier.height(24.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatMs(mediaState.positionMs), color = Color(0xFF8E8E98), fontSize = 10.sp)
                Text(formatMs(mediaState.durationMs), color = Color(0xFF8E8E98), fontSize = 10.sp)
            }
        }

        // Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { MediaStateHolder.previous() }) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { MediaStateHolder.togglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.Black,
                    modifier = Modifier.size(28.dp),
                )
            }
            IconButton(onClick = { MediaStateHolder.next() }) {
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(28.dp))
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
        // Note Header Actions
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
                        MiniAppTile("Notes", Color(0xFFA78BFA), Icons.Rounded.StickyNote2, Modifier.weight(1f), onOpenNotes)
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
                            "● Rust Core Engine Aktif (SQLite + Sync + Color)"
                        } else {
                            "○ Kotlin Fallback (Build Rust .so untuk native SQLite)"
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
