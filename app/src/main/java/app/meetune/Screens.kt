package app.meetune

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun AppRoot(vm: PlayerVM, openPlayer: Boolean = false, consumed: () -> Unit = {}) {
    var tab by remember { mutableIntStateOf(0) }
    var full by remember { mutableStateOf(false) }
    val tint by animateColorAsState(rememberTint(vm.now?.art).value, tween(800), label = "tint")
    BackHandler(full) { full = false }
    LaunchedEffect(openPlayer) { if (openPlayer) { full = true; consumed() } }
    Box(Modifier.fillMaxSize().background(Paper).washBehind(tint)) {
        Crossfade(tab, label = "tab") {
            when (it) { 0 -> HomeScreen(vm); 1 -> SearchScreen(vm); else -> LibraryScreen(vm) }
        }
        BottomBar(tab, { tab = it }, tint, Modifier.align(Alignment.BottomCenter))
        if (vm.now != null && !full) Island(vm, tint) { full = true }
        AnimatedVisibility(full, enter = slideInVertically(tween(450)) { it }, exit = slideOutVertically(tween(350)) { it }) {
            PlayerScreen(vm, tint) { full = false }
        }
    }
}

@Composable
fun SectionTitle(t: String) = Text(t, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Ink)

@Composable
fun HomeScreen(vm: PlayerVM) {
    LaunchedEffect(Unit) { vm.loadHome() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 100.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Good evening", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("Pick up where you left off.", color = Ink2)
        }
        if (vm.historyList.isNotEmpty()) {
            item { SectionTitle("Recently played") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(vm.historyList) { i, s ->
                        Column(Modifier.width(116.dp).tap { vm.play(vm.historyList, i) }) {
                            Art(s.art, Modifier.size(116.dp), 22.dp)
                            Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                            Text(s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = Ink2)
                        }
                    }
                }
            }
        }
        item { SectionTitle("Made for you") }
        vm.error?.let { e -> item { Text(e, color = Ink2) } }
        if (vm.home.isEmpty() && vm.error == null) item { Text("Loading…", color = Ink2) }
        items(vm.home.chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { s ->
                    Column(Modifier.weight(1f).tap { vm.play(vm.home, vm.home.indexOf(s)) }) {
                        Art(s.art, Modifier.fillMaxWidth().aspectRatio(1f), 30.dp)
                        Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink,
                            modifier = Modifier.padding(top = 6.dp))
                        Text(s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = Ink2)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SearchScreen(vm: PlayerVM) {
    var q by remember { mutableStateOf("") }
    LaunchedEffect(q) { delay(450); vm.search(q) }
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 100.dp)) {
        Text("Search", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(48.dp).glass(CircleShape, DefaultTint).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
            BasicTextField(q, { q = it }, singleLine = true, textStyle = TextStyle(color = Ink, fontSize = 16.sp), modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner -> if (q.isEmpty()) Text("Songs, albums, artists", color = Ink2); inner() })
        }
        vm.error?.let { Text(it, color = Ink2, modifier = Modifier.padding(top = 8.dp)) }
        LazyColumn(contentPadding = PaddingValues(top = 12.dp, bottom = 140.dp)) {
            itemsIndexed(vm.results) { i, s -> SongRow(s, vm) { vm.play(vm.results, i) } }
        }
    }
}

@Composable
fun BottomBar(sel: Int, onSel: (Int) -> Unit, tint: Color, m: Modifier) {
    val items = listOf("Home" to Icons.Rounded.Home, "Search" to Icons.Rounded.Search, "Library" to Icons.Rounded.LibraryMusic)
    Row(m.navigationBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp).fillMaxWidth().height(66.dp)
        .glass(CircleShape, tint).padding(6.dp)) {
        items.forEachIndexed { i, (label, icon) ->
            val c = if (i == sel) Ink else Ink2
            Column(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if (i == sel) Color.White else Color.Transparent).tap { onSel(i) },
                Arrangement.Center, Alignment.CenterHorizontally) {
                Icon(icon, label, tint = c, modifier = Modifier.size(22.dp))
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c)
            }
        }
    }
}

@Composable
fun Glyph(icon: ImageVector, size: Dp = 26.dp, onClick: () -> Unit) {
    Icon(icon, null, tint = Ink, modifier = Modifier.size(size).tap(onClick))
}

@Composable
fun BoxScope.Island(vm: PlayerVM, tint: Color, open: () -> Unit) {
    val s = vm.now ?: return
    var ex by remember { mutableStateOf(false) }
    val w by animateDpAsState(if (ex) 352.dp else 132.dp, spring(0.7f, 380f), label = "w")
    val h by animateDpAsState(if (ex) 92.dp else 36.dp, spring(0.7f, 380f), label = "h")
    val shape = RoundedCornerShape(if (ex) 30.dp else 20.dp)
    Row(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp).size(w, h)
        .glass(shape, tint, 0.7f)
        .tap { if (ex) { ex = false; open() } else ex = true }
        .pointerInput(Unit) { detectVerticalDragGestures { c, dy -> if (dy < -14f) { c.consume(); ex = false; open() } } }
        .padding(horizontal = if (ex) 14.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Art(s.art, Modifier.size(if (ex) 56.dp else 24.dp), if (ex) 16.dp else 12.dp)
        if (ex) {
            Column(Modifier.weight(1f)) {
                Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                Text(s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = Ink2)
            }
            Glyph(Icons.Rounded.SkipPrevious) { vm.prev() }
            Glyph(if (vm.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) { vm.toggle() }
            Glyph(Icons.Rounded.SkipNext) { vm.next() }
        } else {
            Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color(0x1F000000))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(vm.progress()).background(Ink))
            }
            Glyph(if (vm.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 22.dp) { vm.toggle() }
        }
    }
}
