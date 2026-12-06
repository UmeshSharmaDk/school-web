package com.schoolweb.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class FType { Text, Long, Number, Date, Image }
data class Field(val key: String, val label: String, val type: FType = FType.Text)

/** One admin tab. listKey == null edits the "school" object; otherwise a list in the data. */
data class Section(val title: String, val listKey: String?, val fields: List<Field>, val addLabel: String = "Add", val bulkPhotos: Boolean = false)

// Same sections and fields as the website's admin panel.
val SECTIONS = listOf(
    Section("Landing page", null, listOf(
        Field("name", "School name"), Field("tagline", "Tagline"), Field("heroText", "Intro text (under the name)", FType.Long),
        Field("heroImage", "Main banner photo", FType.Image), Field("admissionNote", "Highlighted notice (leave blank to hide)"),
        Field("address", "Address"), Field("phone", "Phone"), Field("email", "Email"),
    )),
    Section("About us", null, listOf(
        Field("founded", "Established (year)", FType.Number), Field("affiliation", "Affiliation / board"),
        Field("about", "About the school", FType.Long), Field("mission", "Mission", FType.Long), Field("vision", "Vision", FType.Long),
        Field("principalName", "Principal name"), Field("principalMessage", "Principal's message", FType.Long),
        Field("principalPhoto", "Principal photo", FType.Image),
    )),
    Section("Highlights", "highlights", listOf(Field("title", "Title"), Field("text", "Description", FType.Long)), "Add highlight"),
    Section("Notices", "notices", listOf(Field("date", "Date (YYYY-MM-DD)", FType.Date), Field("text", "Notice", FType.Long)), "Add notice"),
    Section("Gallery", "gallery", listOf(Field("src", "Photo", FType.Image), Field("caption", "Caption")), "Add photo", bulkPhotos = true),
    Section("Staff", "staff", listOf(
        Field("photo", "Photo", FType.Image), Field("name", "Name"), Field("designation", "Designation"),
        Field("subject", "Subject / department"), Field("qualification", "Qualification"),
    ), "Add staff member"),
    Section("Enrollments", "enrollments", listOf(
        Field("class", "Class"), Field("category", "Category"), Field("boys", "Boys", FType.Number), Field("girls", "Girls", FType.Number),
    ), "Add class row"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(store: Store, close: () -> Unit) {
    // The draft lives here, above the login check, so a session timeout never loses edits.
    var draft by remember { mutableStateOf<JSONObject?>(null) }
    var dirty by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val leave: () -> Unit = { if (dirty) { askLeave = true } else { close() } }
    BackHandler(onBack = leave)

    if (askLeave) AlertDialog(
        onDismissRequest = { askLeave = false },
        title = { Text("Leave without saving?") },
        text = { Text("Your changes haven't been saved to the school server yet.") },
        confirmButton = { TextButton({ askLeave = false; close() }) { Text("Discard changes", color = Tomato) } },
        dismissButton = { TextButton({ askLeave = false }) { Text("Keep editing") } },
    )

    Scaffold(
        containerColor = Paper,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(if (dirty) "Admin · unsaved" else "Admin", fontWeight = FontWeight.Black) },
                navigationIcon = { IconButton(leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to the school app") } },
                actions = {
                    val d = draft
                    if (store.token != null && d != null) Button(
                        onClick = {
                            saving = true
                            scope.launch {
                                val err = store.save(d)
                                saving = false
                                if (err == null) dirty = false
                                snack.showSnackbar(err ?: "Saved. The website and app now show your changes.")
                            }
                        },
                        enabled = dirty && !saving, colors = ButtonDefaults.buttonColors(containerColor = Sun, contentColor = Ink),
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(if (saving) "Saving…" else "Save changes", fontWeight = FontWeight.Bold) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            )
        },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            val d = draft
            if (store.token == null || d == null) {
                LoginPanel(store) {
                    if (draft == null) { draft = store.data?.copy() }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    ScrollableTabRow(tab, edgePadding = 12.dp, containerColor = Color.White) {
                        (SECTIONS.map { it.title } + "Server").forEachIndexed { i, t ->
                            Tab(tab == i, { tab = i }, text = { Text(t, fontWeight = FontWeight.Bold) })
                        }
                    }
                    if (tab < SECTIONS.size) SectionEditor(store, d, SECTIONS[tab], snack) { dirty = true }
                    else ServerPanel(store, loggedIn = true) { store.token = null; draft = null; dirty = false }
                }
            }
        }
    }
}

@Composable
private fun LoginPanel(store: Store, onIn: () -> Unit) {
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        InkBox {
            Text("Admin login", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Ink)
            Text("Use the same username and password as the website's admin panel.", color = Muted)
            OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text("Username") }, singleLine = true)
            OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            error?.let { Text(it, color = Tomato, modifier = Modifier.padding(top = 8.dp)) }
            ChunkyButton(if (busy) "Logging in…" else "Log in", {
                busy = true; error = null
                scope.launch {
                    error = store.login(user.trim(), pass)
                    if (error == null && store.data == null) error = store.refresh()
                    busy = false
                    if (error == null) { pass = ""; onIn() }
                }
            }, Modifier.padding(top = 14.dp), enabled = !busy && user.isNotBlank() && pass.isNotEmpty())
        }
        Spacer(Modifier.height(20.dp))
        ServerPanel(store, loggedIn = false) {}
    }
}

/** Where the school server lives. Needed before anything else works. */
@Composable
fun ServerPanel(store: Store, loggedIn: Boolean, logout: () -> Unit) {
    var url by remember { mutableStateOf(store.baseUrl) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(if (loggedIn) 20.dp else 0.dp)) {
        InkBox(color = pastel(Sky)) {
            Text("School server", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Ink)
            Text("The address where server.js runs. For a PC on the same Wi-Fi it looks like http://192.168.1.5:3000", color = Muted)
            OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text("Server address") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            note?.let { Text(it, color = Ink, modifier = Modifier.padding(top = 8.dp)) }
            ChunkyButton(if (busy) "Connecting…" else "Save and connect", {
                busy = true
                store.setServer(url)
                url = store.baseUrl
                scope.launch { note = store.refresh() ?: "Connected. School information loaded."; busy = false }
            }, Modifier.padding(top = 12.dp), color = Color.White, enabled = !busy && url.isNotBlank())
        }
        if (loggedIn) ChunkyButton("Log out", logout, Modifier.padding(top = 20.dp), color = Tomato)
    }
}

@Composable
private fun SectionEditor(store: Store, draft: JSONObject, sec: Section, snack: SnackbarHostState, changed: () -> Unit) {
    if (sec.listKey == null) {
        val school = draft.optJSONObject("school") ?: JSONObject().also { draft.put("school", it) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            sec.fields.forEach { f -> key(sec.title, f.key) { FieldEditor(store, school, f, snack, changed) } }
            Spacer(Modifier.height(40.dp))
        }
        return
    }
    val arr = draft.optJSONArray(sec.listKey) ?: JSONArray().also { draft.put(sec.listKey, it) }
    var rev by remember { mutableIntStateOf(0) }  // bumped on add/remove/move so the list redraws
    var confirmDelete by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val bump = { rev++; changed() }

    val multi = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        scope.launch {
            var added = 0
            for (u in uris) {
                try { arr.put(JSONObject().put("src", store.upload(u)).put("caption", "")); added++ }
                catch (e: Exception) { if (e is SessionExpired) store.token = null; snack.showSnackbar(e.message ?: "A photo could not be uploaded."); break }
            }
            if (added > 0) { bump(); snack.showSnackbar("$added photo(s) added. Add captions, then Save changes.") }
        }
    }

    confirmDelete?.let { i ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this entry?") },
            text = { Text("It disappears from the website and app once you save.") },
            confirmButton = { TextButton({ arr.remove(i); confirmDelete = null; bump() }) { Text("Delete", color = Tomato) } },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Cancel") } },
        )
    }

    key(rev) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${sec.title} (${arr.length()})", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Ink, modifier = Modifier.weight(1f))
                    if (sec.bulkPhotos) ChunkyButton("Upload photos", {
                        multi.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, color = Color.White)
                }
                ChunkyButton("+ ${sec.addLabel}", {
                    arr.put(JSONObject().apply { sec.fields.forEach { put(it.key, if (it.type == FType.Number) 0 else "") } })
                    bump()
                }, Modifier.padding(top = 8.dp))
            }
            items(arr.length()) { i ->  // field state is keyed by the row object, so reordering stays correct
                val obj = arr.getJSONObject(i)
                InkBox(shadow = 4.dp, shape = RoundedCornerShape(16.dp)) {
                    sec.fields.forEach { f -> FieldEditor(store, obj, f, snack, changed); Spacer(Modifier.height(8.dp)) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton({ if (i > 0) { arr.swap(i, i - 1); bump() } }, enabled = i > 0) { Icon(Icons.Filled.KeyboardArrowUp, "Move up") }
                        IconButton({ if (i < arr.length() - 1) { arr.swap(i, i + 1); bump() } }, enabled = i < arr.length() - 1) { Icon(Icons.Filled.KeyboardArrowDown, "Move down") }
                        IconButton({ confirmDelete = i }) { Icon(Icons.Filled.Delete, "Delete", tint = Tomato) }
                    }
                }
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}

@Composable
private fun FieldEditor(store: Store, obj: JSONObject, f: Field, snack: SnackbarHostState, changed: () -> Unit) {
    if (f.type == FType.Image) return ImageField(store, obj, f, snack, changed)
    var v by remember(obj, f.key) { mutableStateOf(if (f.type == FType.Number) obj.optInt(f.key).toString() else obj.s(f.key)) }
    OutlinedTextField(
        value = v,
        onValueChange = { text ->
            if (f.type == FType.Number) {
                v = text.filter { it.isDigit() }.take(6)
                obj.put(f.key, v.toIntOrNull() ?: 0)
            } else {
                v = text
                obj.put(f.key, text)
            }
            changed()
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(f.label) },
        singleLine = f.type != FType.Long,
        minLines = if (f.type == FType.Long) 3 else 1,
        keyboardOptions = KeyboardOptions(keyboardType = if (f.type == FType.Number) KeyboardType.Number else KeyboardType.Text),
    )
}

@Composable
private fun ImageField(store: Store, obj: JSONObject, f: Field, snack: SnackbarHostState, changed: () -> Unit) {
    var src by remember(obj, f.key) { mutableStateOf(obj.s(f.key)) }
    var uploading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            uploading = true
            scope.launch {
                try { src = store.upload(uri); obj.put(f.key, src); changed() }
                catch (e: Exception) { if (e is SessionExpired) store.token = null; snack.showSnackbar(e.message ?: "The photo could not be uploaded.") }
                finally { uploading = false }
            }
        }
    }
    Column {
        Text(f.label, fontWeight = FontWeight.Bold, color = Muted, fontSize = 13.sp)
        val url = store.img(src)
        if (url != null) AsyncImage(url, f.label, Modifier.padding(vertical = 6.dp).fillMaxWidth(.6f).aspectRatio(4f / 3f).clip(RoundedCornerShape(10.dp))
            .border(2.dp, Ink, RoundedCornerShape(10.dp)).background(Paper), contentScale = ContentScale.Crop)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChunkyButton(if (uploading) "Uploading…" else if (url == null) "Choose photo" else "Change photo",
                { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, color = Color.White, enabled = !uploading)
            if (url != null) ChunkyButton("Remove", { src = ""; obj.put(f.key, ""); changed() }, color = Color.White)
        }
    }
}
