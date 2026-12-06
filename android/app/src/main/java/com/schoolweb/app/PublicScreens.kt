package com.schoolweb.app

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val pad = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 32.dp)
private val dayFmt = DateTimeFormatter.ofPattern("d MMM yyyy")
private fun niceDate(d: String) = runCatching { LocalDate.parse(d).format(dayFmt) }.getOrDefault(d)

// ---------------- Home ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(store: Store, d: JSONObject, update: Updater.Release?, go: (Screen) -> Unit) {
    val s = d.school()
    val ctx = LocalContext.current
    val rows = d.rows()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
        if (update != null) item { UpdateBanner(update); Spacer(Modifier.height(16.dp)) }
        item { BouncyName(s.s("name")) }
        item {
            Text(s.s("tagline"), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink,
                modifier = Modifier.padding(top = 8.dp).squiggle())
            Text(s.s("heroText"), fontSize = 17.sp, color = Ink, modifier = Modifier.padding(top = 18.dp))
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChunkyButton("Meet our school", { go(Screen.About) })
                ChunkyButton("See the photos", { go(Screen.Gallery) }, color = Color.White)
            }
        }
        item { Polaroid(store.img(s.s("heroImage")), if (s.s("founded").isNotBlank()) "Since ${s.s("founded")}" else s.s("name"), 3f, Modifier.padding(16.dp)) }
        if (s.s("admissionNote").isNotBlank()) item {
            InkBox(color = pastel(Sun), shadow = 4.dp, shape = RoundedCornerShape(14.dp)) {
                Text("📢  ${s.s("admissionNote")}", fontWeight = FontWeight.Bold, color = Ink)
            }
        }
        item {
            val total = rows.sumOf { it.boys + it.girls }
            val founded = s.s("founded").toIntOrNull()
            val stats = buildList {
                add(Triple(total, "Students", Grass)); add(Triple(d.list("staff").size, "Teachers & staff", Sky))
                add(Triple(rows.map { it.cls }.distinct().size, "Classes", Grape))
                if (founded != null) add(Triple(LocalDate.now().year - founded, "Years of learning", Tomato))
            }
            FlowRow(Modifier.padding(top = 20.dp), maxItemsInEachRow = 2, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                stats.forEachIndexed { i, (n, l, c) -> StatSticker(n, l, c, tilt(i) / 2, Modifier.weight(1f).padding(bottom = 12.dp)) }
            }
        }
        item { SectionTitle("Why families pick us") }
        itemsIndexedCompat(d.list("highlights")) { i, h ->
            StickyNote(h.s("title"), h.s("text"), crayon(i + 1), tilt(i), Modifier.padding(horizontal = 8.dp, vertical = 10.dp))
        }
        item { SectionTitle("On the notice board") }
        item { Chalkboard(d.list("notices")) }
        item {
            Spacer(Modifier.height(24.dp))
            InkBox {
                Text("Say hello 👋", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Ink)
                Text(s.s("address"), color = Ink, modifier = Modifier.padding(vertical = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (s.s("phone").isNotBlank()) ChunkyButton("📞 ${s.s("phone")}", { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${s.s("phone")}"))) }, color = Color.White)
                    if (s.s("email").isNotBlank()) ChunkyButton("✉️ Email us", { runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${s.s("email")}"))) } }, color = Color.White)
                }
            }
        }
    }
}

/** LazyColumn helper: items with their index. */
private fun <T> androidx.compose.foundation.lazy.LazyListScope.itemsIndexedCompat(list: List<T>, content: @Composable (Int, T) -> Unit) =
    items(list.size) { i -> content(i, list[i]) }

/** The school name, letter by letter dropping in with a bounce. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BouncyName(name: String) {
    var i = 0
    FlowRow {
        name.split(" ").forEach { word ->
            Row(Modifier.padding(end = 10.dp)) {
                word.forEach { ch ->
                    val index = i++
                    val drop = remember(name) { Animatable(-60f) }
                    LaunchedEffect(name) {
                        delay(index * 35L)
                        drop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
                    }
                    val color = when (index % 5) { 0 -> Tomato; 2 -> Sky; 3 -> Grass; else -> Ink }
                    Text(ch.toString(), fontSize = 44.sp, fontWeight = FontWeight.Black, color = color,
                        modifier = Modifier.graphicsLayer { translationY = drop.value * density; rotationZ = drop.value / 5; alpha = 1f - abs(drop.value) / 60f })
                }
            }
        }
    }
}

@Composable
private fun Chalkboard(notices: List<JSONObject>) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Wood).padding(10.dp)
            .background(Chalk, RoundedCornerShape(4.dp)).padding(18.dp),
    ) {
        if (notices.isEmpty()) Text("Nothing new today. Check back soon!", color = Color.White)
        notices.forEachIndexed { i, n ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Color.White.copy(alpha = .2f))
            Text(niceDate(n.s("date")), color = Color(0xFF9FE3C1), fontWeight = FontWeight.Bold)
            Text(n.s("text"), color = Color(0xFFF2F5EF), fontSize = 16.sp)
        }
    }
}

// ---------------- About ----------------

@Composable
fun AboutScreen(store: Store, d: JSONObject) {
    val s = d.school()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
        item { PageTitle("About us", listOf(s.s("affiliation"), s.s("founded").takeIf { it.isNotBlank() }?.let { "teaching since $it" }).filter { !it.isNullOrBlank() }.joinToString(", ")) }
        item { InkBox { Text(s.s("about"), fontSize = 17.sp, color = Ink, lineHeight = 26.sp) } }
        item { StickyNote("🎯 Our mission", s.s("mission"), Sun, 2f, Modifier.padding(top = 20.dp, start = 6.dp, end = 6.dp)) }
        item { StickyNote("🔭 Our vision", s.s("vision"), Grass, -2f, Modifier.padding(top = 20.dp, start = 6.dp, end = 6.dp)) }
        if (s.s("principalMessage").isNotBlank()) {
            item { SectionTitle("A note from our principal") }
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Avatar(store.img(s.s("principalPhoto")), s.s("principalName"), 150.dp, Sun)
                    Text("“${s.s("principalMessage")}”", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                    Text(s.s("principalName"), fontWeight = FontWeight.Black, color = Ink, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

// ---------------- Gallery ----------------

@Composable
fun GalleryScreen(store: Store, d: JSONObject) {
    val photos = d.list("gallery")
    var open by remember { mutableStateOf<Int?>(null) }
    LazyVerticalGrid(GridCells.Adaptive(160.dp), Modifier.fillMaxSize(), contentPadding = pad,
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) { PageTitle("Gallery", "Snapshots from our classrooms, playground and celebrations. Tap a photo to see it bigger.") }
        if (photos.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyNote("No photos yet. They will appear here once the school adds them.") }
        itemsIndexed(photos) { i, g -> Polaroid(store.img(g.s("src")), g.s("caption"), tilt(i), onClick = { open = i }) }
    }
    open?.let { start -> PhotoViewer(store, photos, start) { open = null } }
}

@Composable
private fun PhotoViewer(store: Store, photos: List<JSONObject>, start: Int, close: () -> Unit) {
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = start, pageCount = { photos.size })
        Box(Modifier.fillMaxSize().background(Ink.copy(alpha = .95f))) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { p ->
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(store.img(photos[p].s("src")), photos[p].s("caption"), Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Fit)
                    Text(photos[p].s("caption"), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                    Text("${p + 1} of ${photos.size} · swipe for more", color = Color.White.copy(alpha = .7f))
                }
            }
            IconButton(close, Modifier.align(Alignment.TopEnd).padding(12.dp).background(Sun, CircleShape)) {
                Icon(Icons.Filled.Close, "Close", tint = Ink)
            }
        }
    }
}

// ---------------- Staff ----------------

@Composable
fun StaffScreen(store: Store, d: JSONObject) {
    var q by remember { mutableStateOf("") }
    val staff = d.list("staff").mapIndexed { i, p -> i to p }
        .filter { (_, p) -> q.isBlank() || listOf("name", "designation", "subject").any { p.s(it).contains(q.trim(), ignoreCase = true) } }
    LazyVerticalGrid(GridCells.Adaptive(160.dp), Modifier.fillMaxSize(), contentPadding = pad,
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                PageTitle("Our staff", "The people who teach, coach and look after our students. Tap a card to flip it.")
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Find a teacher or subject") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true, shape = RoundedCornerShape(14.dp))
            }
        }
        if (staff.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyNote("No one matches “$q”. Try a subject like Maths or English.") }
        items(staff.size) { k -> val (i, p) = staff[k]; FlipCard(store, p, crayon(i)) }
    }
}

@Composable
private fun FlipCard(store: Store, p: JSONObject, color: Color) {
    var flipped by remember { mutableStateOf(false) }
    val angle by animateFloatAsState(if (flipped) 180f else 0f, spring(dampingRatio = .6f, stiffness = 300f), label = "flip")
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.height(260.dp).padding(end = 5.dp, bottom = 5.dp)
            .graphicsLayer { rotationY = angle; cameraDistance = 14 * density }
            .clickable { flipped = !flipped },
    ) {
        Box(Modifier.matchParentSize().offset(5.dp, 5.dp).background(Ink, shape))
        if (angle <= 90f) {
            Column(Modifier.fillMaxSize().clip(shape).background(Color.White).border(3.dp, Ink, shape), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(70.dp).background(color))
                Box(Modifier.offset(y = (-48).dp)) { Avatar(store.img(p.s("photo")), p.s("name"), 96.dp) }
                Column(Modifier.offset(y = (-40).dp).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.s("name"), fontWeight = FontWeight.Black, fontSize = 17.sp, color = Ink, textAlign = TextAlign.Center)
                    Text(p.s("designation"), fontWeight = FontWeight.Bold, color = Muted, textAlign = TextAlign.Center)
                    Text("↻ tap to flip", fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 4.dp))
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.clip(shape).background(color).border(3.dp, Ink, shape).padding(14.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Teaches", color = onCrayon(color))
                Text(p.s("subject"), fontSize = 22.sp, fontWeight = FontWeight.Black, color = onCrayon(color), textAlign = TextAlign.Center)
                Text(p.s("qualification"), color = onCrayon(color), fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

// ---------------- Enrollments ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnrollScreen(d: JSONObject) {
    val rows = d.rows()
    val cats = rows.map { it.cat }.filter { it.isNotBlank() }.distinct()
    val classes = rows.map { it.cls }.filter { it.isNotBlank() }.distinct()
    var cat by remember { mutableStateOf("") }
    var cls by remember { mutableStateOf("") }
    val groups = groupEnrollments(rows, cat, cls)
    val boys = groups.sumOf { it.boys }
    val girls = groups.sumOf { it.girls }
    val max = (groups.maxOfOrNull { it.total } ?: 1).coerceAtLeast(1)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad) {
        item { PageTitle("Enrollments", "How many students are in each class. Pick a category or a class to narrow it down.") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("") + cats) { c ->
                    FilterChip(cat == c, { cat = c }, { Text(c.ifEmpty { "All categories" }, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Grape, selectedLabelColor = Color.White),
                        border = FilterChipDefaults.filterChipBorder(true, cat == c, borderColor = Ink, selectedBorderColor = Ink, borderWidth = 2.dp, selectedBorderWidth = 2.dp))
                }
            }
        }
        item {
            var open by remember { mutableStateOf(false) }
            Box(Modifier.padding(top = 8.dp)) {
                OutlinedButton({ open = true }, border = androidx.compose.foundation.BorderStroke(2.dp, Ink)) {
                    Text("Class: ${cls.ifEmpty { "All classes" }}  ▾", color = Ink, fontWeight = FontWeight.Bold)
                }
                DropdownMenu(open, { open = false }) {
                    (listOf("") + classes).forEach { c ->
                        DropdownMenuItem({ Text(c.ifEmpty { "All classes" }) }, { cls = c; open = false })
                    }
                }
            }
        }
        item {
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatSticker(boys + girls, "Students", Grape, -1f, Modifier.weight(1f))
                StatSticker(boys, "Boys", Sky, 1f, Modifier.weight(1f))
                StatSticker(girls, "Girls", Tomato, -.5f, Modifier.weight(1f))
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            InkBox {
                if (groups.isEmpty()) EmptyNote("No students match this filter. Try “All categories”.")
                else {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                        Legend(Sky, "Boys"); Legend(Tomato, "Girls")
                    }
                    groups.forEach { g -> Bar(g, max) }
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), thickness = 2.dp, color = Color(0xFFD5DEEC))
                    Row { Text("Total", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Ink, modifier = Modifier.weight(1f)); Text("${boys + girls}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Ink) }
                }
            }
        }
    }
}

@Composable
private fun Legend(c: Color, label: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(14.dp).background(c, RoundedCornerShape(4.dp)).border(2.dp, Ink, RoundedCornerShape(4.dp)))
    Text(" $label", fontWeight = FontWeight.Bold, color = Ink)
}

/** One class (or category) as a pill split into boys and girls, growing in when it appears. */
@Composable
private fun Bar(g: Group, max: Int) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val fb by animateFloatAsState(if (shown) g.boys.toFloat() / max else 0f, tween(900), label = "boys")
    val fg by animateFloatAsState(if (shown) g.girls.toFloat() / max else 0f, tween(900), label = "girls")
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(g.name, Modifier.width(84.dp), fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, fontSize = 14.sp)
        BoxWithConstraints(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(50)).background(Paper).border(2.dp, Ink, RoundedCornerShape(50))) {
            val w = maxWidth
            Row {
                Box(Modifier.width(w * fb).fillMaxHeight().background(Sky), contentAlignment = Alignment.Center) {
                    if (fb > .06f) Text("${g.boys}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.width(w * fg).fillMaxHeight().background(Tomato), contentAlignment = Alignment.Center) {
                    if (fg > .06f) Text("${g.girls}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text("${g.total}", Modifier.width(44.dp), textAlign = TextAlign.End, fontWeight = FontWeight.Black, color = Ink)
    }
}
