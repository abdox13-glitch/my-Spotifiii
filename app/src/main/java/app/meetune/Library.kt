package app.meetune

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Act(icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    Icon(icon, null, tint = if (on) Ink else Ink2, modifier = Modifier.size(26.dp).tap(onClick))
}

@Composable
fun Pill(label: String, onClick: () -> Unit) {
    Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink,
        modifier = Modifier.glass(CircleShape, DefaultTint).tap(onClick).padding(horizontal = 16.dp, vertical = 9.dp))
}

@Composable
fun SongRow(s: Song, vm: PlayerVM, onClick: () -> Unit) {
    val prog = vm.dlProgress[s.id]
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).tap(onClick), verticalAlignment = Alignment.CenterVertically) {
        Art(s.art, Modifier.size(54.dp), 14.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = Ink)
            Text(s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = Ink2)
        }
        when {
            vm.isDownloaded(s.id) -> Icon(Icons.Rounded.DownloadDone, null, tint = Ink2, modifier = Modifier.size(22.dp))
            prog != null -> Text("$prog%", fontSize = 12.sp, color = Ink2)
            else -> Icon(Icons.Rounded.Download, null, tint = Ink2, modifier = Modifier.size(22.dp).tap { vm.download(s) })
        }
    }
}

@Composable
fun SongList(list: List<Song>, vm: PlayerVM, empty: String = "Nothing here yet.") {
    if (list.isEmpty()) Text(empty, color = Ink2, modifier = Modifier.padding(top = 12.dp))
    LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 140.dp)) {
        itemsIndexed(list) { i, s -> SongRow(s, vm) { vm.play(list, i) } }
    }
}

@Composable
fun LibraryScreen(vm: PlayerVM) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Liked", "Playlists", "History", "Downloads")
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 100.dp)) {
        Text("Library", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Ink)
        LazyRow(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs.size) { i ->
                Text(tabs[i], fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink,
                    modifier = Modifier.then(if (i == tab) Modifier.background(Color.White, CircleShape) else Modifier.glass(CircleShape, DefaultTint))
                        .tap { tab = i }.padding(horizontal = 16.dp, vertical = 9.dp))
            }
        }
        when (tab) {
            0 -> SongList(vm.likedList, vm, "Songs you like appear here.")
            1 -> PlaylistsTab(vm)
            2 -> SongList(vm.historyList, vm, "Nothing played yet.")
            else -> SongList(vm.downloadsList, vm, "No downloads yet. Tap the download icon on a song.")
        }
    }
}

@Composable
fun PlaylistsTab(vm: PlayerVM) {
    val open = vm.openPl
    if (open != null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.ArrowBack, null, tint = Ink, modifier = Modifier.size(24.dp).tap { vm.openPlaylist(null) })
            Text(open.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Play") { vm.play(vm.plSongs, 0) }
            Pill("Download all") { vm.downloadAll(vm.plSongs) }
            Pill("Delete") { vm.deletePlaylist(open.id) }
        }
        SongList(vm.plSongs, vm, "Empty playlist. Add songs from the player.")
    } else {
        var name by remember { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(44.dp).glass(CircleShape, DefaultTint).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                BasicTextField(name, { name = it }, singleLine = true, textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                    modifier = Modifier.fillMaxWidth(), decorationBox = { inner -> if (name.isEmpty()) Text("New playlist", color = Ink2); inner() })
            }
            Pill("Create") { vm.createPlaylist(name); name = "" }
        }
        LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 140.dp)) {
            items(vm.playlists) { p ->
                Row(Modifier.fillMaxWidth().tap { vm.openPlaylist(p) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.LibraryMusic, null, tint = Ink2, modifier = Modifier.size(26.dp))
                    Text(p.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                }
            }
        }
    }
}

@Composable
fun PlaylistPicker(vm: PlayerVM, s: Song, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = close,
        confirmButton = { Text("Done", Modifier.tap(close).padding(8.dp), color = Ink, fontWeight = FontWeight.SemiBold) },
        title = { Text("Add to playlist") },
        text = {
            Column {
                vm.playlists.forEach { p ->
                    Text(p.name, Modifier.fillMaxWidth().tap { vm.addToPlaylist(p.id, s); close() }.padding(vertical = 10.dp), color = Ink)
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(name, { name = it }, singleLine = true, textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                        modifier = Modifier.weight(1f), decorationBox = { inner -> if (name.isEmpty()) Text("New playlist", color = Ink2); inner() })
                    Text("Create", Modifier.tap { vm.createPlaylist(name, s); close() }.padding(8.dp), color = Ink, fontWeight = FontWeight.SemiBold)
                }
            }
        })
}
