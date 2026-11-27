package app.meetune

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

private fun mmss(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

@Composable
fun SeekBar(frac: Float, onSeek: (Float) -> Unit) {
    var w by remember { mutableIntStateOf(1) }
    Box(Modifier.fillMaxWidth().height(10.dp).onSizeChanged { w = it.width }.glass(CircleShape, Color.White)
        .pointerInput(Unit) { detectTapGestures { onSeek((it.x / w).coerceIn(0f, 1f)) } }
        .pointerInput(Unit) { detectHorizontalDragGestures { c, _ -> onSeek((c.position.x / w).coerceIn(0f, 1f)) } }) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0f, 1f)).clip(CircleShape).background(Ink))
    }
}

@Composable
fun PlayerScreen(vm: PlayerVM, tint: Color, close: () -> Unit) {
    val s = vm.now ?: return
    var showLy by remember { mutableStateOf(false) }
    var showPl by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Paper.copy(alpha = 0.9f)).tap { }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 26.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(vertical = 8.dp).width(40.dp).height(5.dp).clip(CircleShape).background(Color(0x2E000000)).tap(close))
            Spacer(Modifier.height(14.dp))
            Art(s.art, Modifier.fillMaxWidth().aspectRatio(1f).shadow(24.dp, RoundedCornerShape(36.dp), ambientColor = tint, spotColor = tint), 36.dp)
            Spacer(Modifier.height(22.dp))
            Column(Modifier.fillMaxWidth()) {
                Text(s.title, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, fontSize = 16.sp, color = Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(20.dp))
            SeekBar(vm.progress()) { vm.seekFrac(it) }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(mmss(vm.pos), fontSize = 12.sp, color = Ink2); Text(mmss(vm.dur), fontSize = 12.sp, color = Ink2)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                Glyph(Icons.Rounded.SkipPrevious, 38.dp) { vm.prev() }
                Box(Modifier.size(74.dp).clip(CircleShape).background(Ink).tap { vm.toggle() }, contentAlignment = Alignment.Center) {
                    Icon(if (vm.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(38.dp))
                }
                Glyph(Icons.Rounded.SkipNext, 38.dp) { vm.next() }
            }
            Spacer(Modifier.weight(1f))
            val liked = vm.isLiked(s.id)
            val dlDone = vm.isDownloaded(s.id)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Act(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, liked) { vm.toggleLike(s) }
                Act(Icons.Rounded.Lyrics, showLy) { showLy = !showLy }
                Act(Icons.Rounded.PlaylistAdd, false) { showPl = true }
                Act(if (dlDone) Icons.Rounded.DownloadDone else Icons.Rounded.Download, dlDone) { vm.download(s) }
                Act(Icons.Rounded.Shuffle, vm.shuffle) { vm.toggleShuffle() }
                Act(if (vm.repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, vm.repeat != Player.REPEAT_MODE_OFF) { vm.cycleRepeat() }
                Act(Icons.Rounded.Bedtime, vm.sleepMin > 0) { vm.cycleSleep() }
            }
            if (vm.sleepMin > 0) Text("Sleep in ${vm.sleepMin} min", fontSize = 12.sp, color = Ink2, modifier = Modifier.padding(top = 6.dp))
        }
        if (showPl) PlaylistPicker(vm, s) { showPl = false }
        AnimatedVisibility(showLy, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            val st = rememberLazyListState()
            val idx = vm.lyrics.indexOfLast { it.timeMs in 0..vm.pos }
            LaunchedEffect(idx) { if (idx >= 0) st.animateScrollToItem((idx - 2).coerceAtLeast(0)) }
            Box(Modifier.padding(12.dp).fillMaxWidth().fillMaxHeight(0.78f).glass(RoundedCornerShape(36.dp), tint, 0.75f).tap { showLy = false }) {
                if (vm.lyrics.isEmpty()) Text("No lyrics found for this song.", color = Ink2, modifier = Modifier.padding(28.dp))
                else LazyColumn(state = st, contentPadding = PaddingValues(28.dp)) {
                    itemsIndexed(vm.lyrics) { i, l ->
                        Text(l.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp,
                            color = if (i == idx || l.timeMs < 0) Ink else Ink.copy(alpha = 0.3f), modifier = Modifier.padding(bottom = 18.dp))
                    }
                }
            }
        }
    }
}
