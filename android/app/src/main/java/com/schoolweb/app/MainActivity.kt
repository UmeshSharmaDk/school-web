package com.schoolweb.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.ImageLoader
import coil.decode.SvgDecoder
import kotlinx.coroutines.launch

enum class Screen(val label: String, val emoji: String) {
    Home("Home", "🏠"), About("About", "🏫"), Gallery("Gallery", "📸"), Staff("Staff", "🧑‍🏫"), Enroll("Students", "📊")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Photos come from the school server; SVG support covers the sample pictures.
        Coil.setImageLoader(ImageLoader.Builder(this).components { add(SvgDecoder.Factory()) }.crossfade(true).build())
        val store = Store(applicationContext)
        setContent { MaterialTheme(colorScheme = AppColors) { App(store) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(store: Store) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Screen.Home) }
    var admin by rememberSaveable { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var confetti by remember { mutableIntStateOf(0) }
    var update by remember { mutableStateOf<Updater.Release?>(null) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        refreshing = store.data == null
        loadError = store.refresh()
        refreshing = false
        if (loadError != null && store.data != null) snack.showSnackbar("Showing saved information. ${loadError}")
        update = Updater.check(ctx) // once per launch
    }

    if (admin) {
        AdminScreen(store) { admin = false }
        return
    }
    BackHandler(enabled = tab != Screen.Home) { tab = Screen.Home }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Paper,
            snackbarHost = { SnackbarHost(snack) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val spin by animateFloatAsState(if (confetti % 2 == 1) 360f else 0f, tween(600), label = "logo")
                            val name = store.data?.school()?.s("name").orEmpty().ifBlank { "School" }
                            Box(
                                Modifier.rotate(-6f + spin).size(40.dp).background(Sun, RoundedCornerShape(12.dp))
                                    .border(3.dp, Ink, RoundedCornerShape(12.dp)).clickable { confetti++ },
                                contentAlignment = Alignment.Center,
                            ) { Text(name.take(1), fontWeight = FontWeight.Black, fontSize = 20.sp, color = Ink) }
                            Text(name, Modifier.padding(start = 10.dp), fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    actions = { IconButton({ admin = true }) { Icon(Icons.Filled.Lock, "Admin panel", tint = Ink) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White, titleContentColor = Ink),
                )
            },
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    Screen.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t, onClick = { tab = t },
                            icon = { Text(t.emoji, fontSize = 22.sp) },
                            label = { Text(t.label, fontWeight = FontWeight.Bold) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = pastel(Sun)),
                        )
                    }
                }
            },
        ) { inner ->
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    refreshing = true
                    scope.launch {
                        loadError = store.refresh()
                        refreshing = false
                        loadError?.let { snack.showSnackbar(it) }
                    }
                },
                modifier = Modifier.padding(inner).fillMaxSize().graphPaper(),
            ) {
                val d = store.data
                when {
                    d != null -> when (tab) {
                        Screen.Home -> HomeScreen(store, d, update) { tab = it }
                        Screen.About -> AboutScreen(store, d)
                        Screen.Gallery -> GalleryScreen(store, d)
                        Screen.Staff -> StaffScreen(store, d)
                        Screen.Enroll -> EnrollScreen(d)
                    }
                    refreshing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Sharpening pencils…", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Ink)
                    }
                    else -> FirstRun(store, loadError)
                }
            }
        }
        Confetti(confetti)
    }
}

/** Shown when the app has never reached the school server: explain and let them fix the address. */
@Composable
private fun FirstRun(store: Store, error: String?) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        PageTitle("Hello! 👋", "The app couldn't load the school information yet.")
        if (error != null) Text(error, color = Tomato, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 16.dp))
        ServerPanel(store, loggedIn = false) {}
    }
}

// ---- self-update (same as the other apps: from this repo's android-app release) ----

@Composable
fun UpdateBanner(r: Updater.Release) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    OutlinedCard(Modifier.fillMaxWidth(), border = BorderStroke(2.dp, Grape)) {
        Column(Modifier.padding(16.dp)) {
            Text("Update available", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Version ${r.versionName}, build ${r.versionCode}.", color = Muted)
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Tomato) }
            Spacer(Modifier.height(8.dp))
            val p = progress
            if (p != null) {
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                Text("Downloading ${(p * 100).toInt()}%", color = Muted)
            } else Button({
                error = null
                progress = 0f
                scope.launch { error = Updater.install(ctx, r) { progress = it }; progress = null }
            }, Modifier.heightIn(min = 44.dp)) { Text("Update now") }
        }
    }
}
