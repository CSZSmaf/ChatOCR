package dev.chatocr.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chatocr.app.*
import dev.chatocr.app.R

internal data class LibraryBook(val id: String, val title: String, val detail: String, val pending: Int,
    val recent: Boolean = false, val status: String = "")

@Composable
internal fun ArchiveHome(books: List<LibraryBook>, preferences: UiPreferences, loading: Boolean, library: String,
    switchLibrary: (String) -> Unit, notice: String, open: (String) -> Unit, create: () -> Unit,
    createEnabled: Boolean, settings: () -> Unit, task: @Composable () -> Unit) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(library) { mutableStateOf("") }
    var list by rememberSaveable { mutableStateOf(preferences.listView) }
    val visible = remember(books, query) { books.filter { query.isBlank() || it.title.contains(query, true) || it.detail.contains(query, true) } }
    val articles = library == "articles"
    val largeType = LocalDensity.current.fontScale > 1.3f
    val rows = list || largeType
    fun closeSearch() { searching = false; query = "" }
    BackHandler(searching, onBack = ::closeSearch)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(Accent, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.requiredSize(48.dp),
                    tint = MaterialTheme.colorScheme.onPrimary)
            }
            Text("拾语", color = Ink, style = MaterialTheme.typography.headlineMedium, letterSpacing = 2.sp,
                modifier = Modifier.weight(1f).padding(start = 10.dp))
            IconButton({ if (searching) closeSearch() else searching = true }) {
                Icon(if (searching) Icons.Outlined.Close else Icons.Outlined.Search, if (searching) "关闭搜索" else "搜索收藏", tint = Ink)
            }
            IconButton(settings) { Icon(Icons.Outlined.Settings, "设置", tint = Ink) }
        }
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                listOf("chats" to "聊天", "articles" to "文章").forEach { (key, label) ->
                    val selected = key == library
                    Column(Modifier.selectable(selected, role = Role.Tab) { if (!selected) switchLibrary(key) },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, Modifier.padding(horizontal = 3.dp, vertical = 12.dp),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) Accent else Ink, fontSize = 19.sp, lineHeight = 26.sp)
                        Box(Modifier.size(28.dp, 3.dp).background(if (selected) Accent else Color.Transparent, RoundedCornerShape(2.dp)))
                    }
                }
            }
            if (!largeType) IconButton({ list = !list; preferences.listView = list }) {
                Icon(if (list) Icons.Outlined.GridView else Icons.Outlined.ViewAgenda,
                    if (list) "切换到书架" else "切换到列表", tint = Ink, modifier = Modifier.size(22.dp))
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 22.dp), color = Line)
        if (searching) {
            val requester = remember { FocusRequester() }
            TextField(query, { query = it }, placeholder = { Text("搜索名称") }, singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = RoundedCornerShape(16.dp),
                colors = archiveFieldColors(), modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)
                    .padding(top = 14.dp).focusRequester(requester))
            LaunchedEffect(library) { requester.requestFocus() }
        }
        Spacer(Modifier.height(14.dp))
        task()
        if (notice.isNotBlank()) Text(notice, color = Accent, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 24.dp))
        if (!loading && visible.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                Column(Modifier.padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (query.isNotBlank()) Icon(Icons.Outlined.Search, null, Modifier.size(44.dp), tint = Accent)
                    else EmptyShelf(articles)
                    Spacer(Modifier.height(18.dp))
                    Text(if (query.isNotBlank()) "换个名称搜索" else if (articles) "从录屏提取正文" else "悬浮窗采集或导入录屏",
                        color = Ink, style = MaterialTheme.typography.titleMedium)
                }
            }
        } else key(library) {
            LazyVerticalGrid(columns = if (rows) GridCells.Fixed(1) else GridCells.Adaptive(148.dp),
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(if (rows) 0.dp else 22.dp)) {
                items(visible, key = { it.id }) { book -> AlbumCover(book, rows, articles, open) }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 10.dp, bottom = 14.dp)) {
            Button(create, enabled = createEnabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(16.dp)) {
                Icon(if (articles) Icons.Outlined.VideoLibrary else Icons.Outlined.Add, null, Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp)); Text(if (articles) "导入录屏" else "新建纪念册", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
internal fun LibraryTaskCard(title: String, action: String, enabled: Boolean = true, progress: Float? = null, onAction: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp),
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp)) {
        Column(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                TextButton(onAction, enabled = enabled) { Text(action) }
            }
            if (progress != null) LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 8.dp))
        }
    }
}

private data class Binding(val cloth: Color, val ink: Color, val sun: Color)
private val bindings = listOf(
    Binding(Color(0xFFC5D5FA), Color(0xFF233C72), Color(0xFFFFF3D9)),
    Binding(Color(0xFFF3D3C0), Color(0xFF713F37), Color(0xFFFFF3C8)),
    Binding(Color(0xFFDBD0F5), Color(0xFF49346A), Color(0xFFFFECE0)),
    Binding(Color(0xFFEFE1BC), Color(0xFF5D4323), Color(0xFFFFF7D8)),
    Binding(Color(0xFFCCDFF3), Color(0xFF213959), Color(0xFFFFDBB1)),
    Binding(Color(0xFFF2CFDB), Color(0xFF672E53), Color(0xFFFFE6CA))
)

@Composable
private fun EmptyShelf(articles: Boolean) {
    Box(Modifier.size(180.dp, 146.dp), contentAlignment = Alignment.Center) {
        for (index in listOf(-1, 1, 0)) {
            Box(Modifier.offset(x = (index * 38).dp, y = if (index == 0) 0.dp else 6.dp)
                .rotate(index * 14f).size(86.dp, 114.dp)) {
                BookCloth(bindings[if (index == 0) 0 else index + 2], index + 1, false)
            }
        }
        Icon(if (articles) Icons.Outlined.Description else Icons.Outlined.Forum, null,
            Modifier.offset(y = (-9).dp).size(30.dp), tint = if (Paper.luminance() < .5f) bindings[0].cloth else bindings[0].ink)
    }
}

@Composable
private fun BookCloth(binding: Binding, motif: Int, recent: Boolean) {
    val shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp)
    val night = Paper.luminance() < .5f
    val base = if (night) binding.ink else binding.cloth
    val line = if (night) binding.cloth else binding.ink
    Box(Modifier.fillMaxSize().shadow(3.dp, shape).clip(shape).background(base)) {
        Image(painterResource(R.drawable.book_cover), null, Modifier.matchParentSize(),
            contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(base, BlendMode.Modulate))
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val reverse = motif % 2 == 1
            drawCircle(binding.sun.copy(alpha = if (night) .75f else .88f), w * .085f,
                Offset(w * if (reverse) .29f else .74f, h * .725f))
            for (i in 0..8) {
                val y = h * (.71f + .031f * i)
                val rise = h * (.26f - .008f * i)
                val path = Path().apply {
                    moveTo(w * .055f, if (reverse) y + rise * .68f else y)
                    cubicTo(w * .4f, if (reverse) y - rise else y + rise * .9f,
                        w * .67f, if (reverse) y + rise * 1.1f else y - rise * .25f,
                        w * 1.04f, if (reverse) y else y + rise * .77f)
                }
                drawPath(path, line.copy(alpha = if (night) .5f else .42f), style = Stroke(.8.dp.toPx()))
            }
            drawLine(line.copy(alpha = .19f), Offset(w * .055f, 0f), Offset(w * .055f, h), 1.dp.toPx())
            drawLine(Color.White.copy(alpha = .26f), Offset(w * .055f + 1.dp.toPx(), 0f),
                Offset(w * .055f + 1.dp.toPx(), h), 1.dp.toPx())
            if (recent) {
                drawPath(Path().apply {
                    moveTo(.78f * w, 0f); lineTo(.88f * w, 0f); lineTo(.88f * w, .155f * h)
                    lineTo(.83f * w, .126f * h); lineTo(.78f * w, .155f * h); close()
                }, line)
            }
        }
    }
}

@Composable
private fun AlbumCover(album: LibraryBook, rows: Boolean, articles: Boolean, open: (String) -> Unit) {
    val index = Math.floorMod(album.id.hashCode(), bindings.size)
    val binding = bindings[index]
    val color = if (Paper.luminance() < .5f) binding.cloth else binding.ink
    val action = Modifier.fillMaxWidth().clickable { open(album.id) }.semantics(mergeDescendants = true) {
        if (album.recent) stateDescription = "上次阅读"
    }
    if (rows) {
        Row(action.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(60.dp, 76.dp), contentAlignment = Alignment.Center) {
                BookCloth(binding, index, album.recent)
                Icon(if (articles) Icons.Outlined.Description else Icons.Outlined.Forum,
                    null, Modifier.offset(y = (-6).dp).size(22.dp), tint = color)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(album.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
                    lineHeight = 27.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Details(album)
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = Ink)
        }
        HorizontalDivider(Modifier.padding(start = 76.dp), color = Line)
    } else {
        Column(action) {
            Box(Modifier.fillMaxWidth().aspectRatio(.88f)) {
                BookCloth(binding, index, album.recent)
                Column(Modifier.fillMaxWidth().fillMaxHeight(.67f).padding(start = 22.dp, end = 14.dp, top = 20.dp)) {
                    HorizontalDivider(Modifier.width(24.dp), color = color, thickness = 1.5.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(album.title, color = color, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold,
                        fontSize = if (album.title.length > 11) 18.sp else 21.sp,
                        lineHeight = if (album.title.length > 11) 26.sp else 30.sp, maxLines = 3,
                        overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading))
                }
            }
            Spacer(Modifier.height(10.dp))
            Details(album)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(album: LibraryBook) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(album.detail, color = Ink, style = MaterialTheme.typography.bodyMedium)
        if (album.status.isNotBlank()) Text(album.status, color = Accent, style = MaterialTheme.typography.bodyMedium)
        if (album.pending > 0) Text("待校对 ${album.pending}", color = Amber, style = MaterialTheme.typography.bodyMedium)
    }
}
