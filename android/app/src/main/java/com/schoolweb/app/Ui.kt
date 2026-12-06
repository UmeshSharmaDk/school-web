package com.schoolweb.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.random.Random

// Classroom-desk theme: graph paper, crayon colours, ink outlines — same as the website.
val Ink = Color(0xFF1B2A4A)
val Paper = Color(0xFFF4F8FF)
val GridLine = Color(0xFFDBE6F7)
val Tomato = Color(0xFFFF5A5F)
val Sun = Color(0xFFFFC93C)
val Grass = Color(0xFF3BB273)
val Sky = Color(0xFF3A86FF)
val Grape = Color(0xFF8338EC)
val Chalk = Color(0xFF24443A)
val Wood = Color(0xFFA0703F)
val Muted = Color(0xFF5B6B86)
val Crayons = listOf(Tomato, Sun, Grass, Sky, Grape)
fun crayon(i: Int) = Crayons[i % Crayons.size]
fun onCrayon(c: Color) = if (c == Sun) Ink else Color.White
fun tilt(i: Int) = listOf(-3f, 2f, -1.5f, 3f, -2.5f, 1.5f)[i % 6]
fun pastel(c: Color) = Color(
    red = c.red * .4f + .6f, green = c.green * .4f + .6f, blue = c.blue * .4f + .6f,
)

val AppColors = lightColorScheme(
    primary = Grape, onPrimary = Color.White, secondary = Sun, onSecondary = Ink,
    background = Paper, surface = Color.White, onSurface = Ink, onBackground = Ink, error = Tomato,
)

fun Modifier.graphPaper() = background(Paper).drawBehind {
    val step = 28.dp.toPx()
    var x = 0f
    while (x < size.width) { drawLine(GridLine, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
    var y = 0f
    while (y < size.height) { drawLine(GridLine, Offset(0f, y), Offset(size.width, y), 1f); y += step }
}

/** A wavy yellow crayon line under a heading. */
fun Modifier.squiggle(color: Color = Sun) = drawBehind {
    val h = 4.dp.toPx(); val wave = 14.dp.toPx(); val y = size.height + 2.dp.toPx()
    val p = Path().apply {
        moveTo(0f, y)
        var x = 0f
        while (x < size.width) { quadraticTo(x + wave / 4, y - h, x + wave / 2, y); quadraticTo(x + wave * 3 / 4, y + h, x + wave, y); x += wave }
    }
    drawPath(p, color, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
}

/** Outlined block with a solid offset shadow, like a sticker on the page. */
@Composable
fun InkBox(
    modifier: Modifier = Modifier, color: Color = Color.White, rotation: Float = 0f, shadow: Dp = 5.dp,
    shape: Shape = RoundedCornerShape(20.dp), content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.rotate(rotation).padding(end = shadow, bottom = shadow)) {
        Box(Modifier.matchParentSize().offset(shadow, shadow).background(Ink, shape))
        Column(Modifier.fillMaxWidth().background(color, shape).border(3.dp, Ink, shape).padding(16.dp), content = content)
    }
}

/** Big friendly button that sinks when pressed. */
@Composable
fun ChunkyButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Sun, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val drop = if (pressed) 4.dp else 0.dp
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.heightIn(min = 48.dp).padding(bottom = 5.dp)) {
        Box(Modifier.matchParentSize().offset(y = 5.dp).background(Ink, shape))
        Box(
            Modifier.offset(y = drop).background(if (enabled) color else Color(0xFFE1E6EF), shape).border(3.dp, Ink, shape)
                .clickable(source, indication = null, enabled = enabled, onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, color = if (color == Sun || !enabled || color == Color.White) Ink else Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp) }
    }
}

@Composable
fun PageTitle(text: String, sub: String? = null) {
    Column(Modifier.padding(bottom = 16.dp)) {
        Text(text, fontSize = 36.sp, fontWeight = FontWeight.Black, color = Ink, modifier = Modifier.squiggle())
        if (!sub.isNullOrBlank()) Text(sub, color = Muted, fontSize = 16.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
fun SectionTitle(text: String) =
    Text(text, fontSize = 24.sp, fontWeight = FontWeight.Black, color = Ink, modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

/** Sticky note with a red pin. */
@Composable
fun StickyNote(title: String, body: String, color: Color, rotation: Float, modifier: Modifier = Modifier) {
    Box(modifier.rotate(rotation).padding(top = 8.dp)) {
        Column(
            Modifier.fillMaxWidth().background(pastel(color), RoundedCornerShape(2.dp, 2.dp, 18.dp, 2.dp)).padding(18.dp),
        ) {
            Text(title, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Ink)
            Spacer(Modifier.height(4.dp))
            Text(body, color = Ink)
        }
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-8).dp).size(18.dp).background(Tomato, CircleShape).border(2.dp, Ink, CircleShape))
    }
}

/** Instant photo with a strip of tape. */
@Composable
fun Polaroid(url: String?, caption: String, rotation: Float, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Box(modifier.rotate(rotation).padding(top = 10.dp, end = 6.dp, bottom = 6.dp)) {
        Box(Modifier.matchParentSize().offset(6.dp, 6.dp).background(Ink))
        Column(
            Modifier.fillMaxWidth().background(Color.White).border(2.dp, Ink)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(10.dp),
        ) {
            AsyncImage(url, caption, Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(Paper), contentScale = ContentScale.Crop)
            Text(caption, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = Ink)
        }
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-10).dp).rotate(-4f).size(80.dp, 22.dp).background(Sun.copy(alpha = .7f)))
    }
}

/** Round photo, or initials when there is no photo. */
@Composable
fun Avatar(url: String?, name: String, size: Dp = 96.dp, bg: Color = Paper) {
    val m = Modifier.size(size).clip(CircleShape).background(bg).border(3.dp, Ink, CircleShape)
    if (url != null) AsyncImage(url, name, m, contentScale = ContentScale.Crop)
    else Box(m, contentAlignment = Alignment.Center) {
        Text(initials(name), fontWeight = FontWeight.Black, fontSize = (size.value / 3).sp, color = Ink)
    }
}

fun initials(name: String) = name.replace(Regex("^(Mr|Mrs|Ms|Dr|Prof)\\.?\\s+", RegexOption.IGNORE_CASE), "")
    .split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }

/** A number that counts up from zero when it first appears. */
@Composable
fun CountUp(value: Int, fontSize: Int = 38, color: Color = Color.White) {
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(value) { target = value }
    val shown by animateIntAsState(target, tween(900), label = "count")
    Text("$shown", fontSize = fontSize.sp, fontWeight = FontWeight.Black, color = color)
}

@Composable
fun StatSticker(value: Int, label: String, color: Color, rotation: Float, modifier: Modifier = Modifier) {
    InkBox(modifier, color = color, rotation = rotation, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            CountUp(value, color = onCrayon(color))
            Text(label, fontWeight = FontWeight.Bold, color = onCrayon(color), textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun EmptyNote(text: String) = Text(text, Modifier.fillMaxWidth().padding(32.dp), color = Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

// ---- Confetti: a burst of paper bits, fired by tapping the logo ----

private class Bit(val vx: Float, val vy: Float, val spin: Float, val color: Color, val w: Float)

@Composable
fun Confetti(trigger: Int) {
    if (trigger == 0) return
    val progress = remember(trigger) { Animatable(0f) }
    val bits = remember(trigger) {
        List(140) { Bit(Random.nextFloat() * 1400 - 700, -Random.nextFloat() * 1300 - 300, Random.nextFloat() * 1440 - 720, Crayons.random(), 10f + Random.nextFloat() * 12) }
    }
    LaunchedEffect(trigger) { progress.animateTo(1f, tween(2400, easing = LinearEasing)) }
    if (progress.value >= 1f) return
    Canvas(Modifier.fillMaxSize()) {
        val t = progress.value * 2.4f
        val origin = Offset(size.width / 2, size.height / 3)
        bits.forEach { b ->
            val p = Offset(origin.x + b.vx * t, origin.y + b.vy * t + 1400f * t * t)
            rotate(b.spin * t, pivot = p) { drawRect(b.color, p, Size(b.w, b.w / 2)) }
        }
    }
}
