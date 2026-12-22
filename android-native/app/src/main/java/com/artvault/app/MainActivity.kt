package com.artvault.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush as UiBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

private val Ink = Color(0xFF090711)
private val Panel = Color(0xFF171322)
private val Violet = Color(0xFF9B72FF)
private val Cyan = Color(0xFF69D9E8)
private val Muted = Color(0xFFAAA4B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ArtVaultApp() }
    }
}

@Composable
private fun ArtVaultApp() {
    val context = LocalContext.current
    val api = remember { ApiClient.get(context) }
    val prefs = remember { context.getSharedPreferences("artvault_native", 0) }
    val gson = remember { Gson() }
    var user by remember { mutableStateOf<CurrentUser?>(null) }
    var role by remember { mutableStateOf("USER") }
    var offline by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var drawings by remember { mutableStateOf<List<Drawing>>(emptyList()) }
    var route by remember { mutableStateOf("explore") }
    var selected by remember { mutableStateOf<Drawing?>(null) }
    var adminUsers by remember { mutableStateOf<List<AdminUser>>(emptyList()) }
    var showUpload by remember { mutableStateOf(false) }

    fun saveDrawings(list: List<Drawing>) {
        prefs.edit().putString("cached_drawings", gson.toJson(list)).apply()
    }
    fun loadCached() {
        val json = prefs.getString("cached_drawings", null)
        if (!json.isNullOrBlank()) {
            val type = object : TypeToken<List<Drawing>>() {}.type
            drawings = runCatching { gson.fromJson<List<Drawing>>(json, type) }.getOrNull().orEmpty()
        }
    }
    fun loadArt() {
        (context as? ComponentActivity)?.lifecycleScope?.launch {
            try {
                val fresh = withContext(Dispatchers.IO) { api.drawings() }
                drawings = fresh
                saveDrawings(fresh)
                offline = false
                message = ""
            } catch (e: Exception) {
                loadCached()
                offline = true
                message = "Offline mode · showing your last synced artwork"
            }
        }
    }

    LaunchedEffect(Unit) {
        loadCached()
        val savedName = prefs.getString("username", null)
        val savedId = prefs.getLong("userId", -1L)
        val savedRole = prefs.getString("role", "USER") ?: "USER"
        try {
            val current = withContext(Dispatchers.IO) { api.me() }
            user = current
            role = savedRole
            prefs.edit().putString("username", current.username).putLong("userId", current.userId).apply()
            loadArt()
        } catch (_: Exception) {
            if (savedName != null && savedId > 0) {
                user = CurrentUser(savedId, savedName)
                role = savedRole
                offline = true
                message = "Offline mode · sign in again when you're connected to sync"
            }
        } finally {
            loading = false
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink, surface = Panel, primary = Violet,
            secondary = Cyan, onBackground = Color.White, onSurface = Color.White
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            when {
                loading -> LoadingScreen()
                user == null -> LoginScreen(
                    message = message,
                    onLogin = { identity, password ->
                        (context as? ComponentActivity)?.lifecycleScope?.launch {
                            loading = true
                            message = ""
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    api.login(LoginBody(identity.trim(), password))
                                }
                                val current = withContext(Dispatchers.IO) { api.me() }
                                user = current
                                role = result.role ?: "USER"
                                prefs.edit()
                                    .putString("username", current.username)
                                    .putLong("userId", current.userId)
                                    .putString("role", role).apply()
                                loadArt()
                            } catch (e: Exception) {
                                message = e.message?.substringAfter(": ") ?: "Could not sign in. Check your connection and details."
                            } finally { loading = false }
                        }
                    },
                    onRegister = { username, email, password, transactionId ->
                        (context as? ComponentActivity)?.lifecycleScope?.launch {
                            loading = true
                            message = ""
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    api.submitPaymentRequest(PaymentSubmission(username.trim(), email.trim(), password, transactionId.trim()))
                                }
                                message = "Request #${result.id} submitted. Your ₹20 payment will be verified by the ArtVault team. You can log in after approval."
                            } catch (e: Exception) {
                                message = e.message?.substringAfter(": ") ?: "Could not submit registration. Please check your details and connection."
                            } finally { loading = false }
                        }
                    }
                )
                selected != null -> DrawingDetail(
                    drawing = selected!!,
                    commentsApi = api,
                    offline = offline,
                    onBack = { selected = null }
                )
                else -> {
                    Column(Modifier.fillMaxSize()) {
                        if (offline) OfflineStrip(message)
                        when (route) {
                            "explore" -> ExploreScreen(api, drawings, user!!.username, onOpen = { selected = it }, onRefresh = { loadArt() })
                            "gallery" -> ExploreScreen(api, drawings.filter { it.ownerUserId == user!!.userId }, user!!.username, onOpen = { selected = it }, onRefresh = { loadArt() }, mine = true)
                            "create" -> MangaWorkspace()
                            "admin" -> AdminScreen(api, adminUsers, onLoaded = { adminUsers = it })
                            "profile" -> ProfileScreen(user!!.username, role, offline, onLogout = {
                                (context as? ComponentActivity)?.lifecycleScope?.launch {
                                    runCatching { withContext(Dispatchers.IO) { api.logout() } }
                                    user = null
                                    role = "USER"
                                    prefs.edit().remove("username").remove("userId").remove("role").apply()
                                    route = "explore"
                                }
                            })
                        }
                        if (showUpload) UploadDialog(
                            onDismiss = { showUpload = false },
                            onUpload = { title, description, uri ->
                                (context as? ComponentActivity)?.lifecycleScope?.launch {
                                    try {
                                        val bytes = withContext(Dispatchers.IO) {
                                            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                                ?: throw IllegalStateException("Unable to read selected image")
                                        }
                                        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                                        val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
                                        val part = MultipartBody.Part.createFormData("file", "artwork.jpg", body)
                                        withContext(Dispatchers.IO) {
                                            api.upload(title.toRequestBody("text/plain".toMediaTypeOrNull()),
                                                description.toRequestBody("text/plain".toMediaTypeOrNull()), part)
                                        }
                                        showUpload = false
                                        loadArt()
                                    } catch (e: Exception) {
                                        message = "Upload failed: ${e.message ?: "check your connection"}"
                                    }
                                }
                            }
                        )
                        BottomBar(route, role == "ADMIN", onSelect = { route = it }, onUpload = { showUpload = true })
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize().background(UiBrush.linearGradient(listOf(Ink, Color(0xFF21143B), Ink))), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark()
            Spacer(Modifier.height(18.dp))
            CircularProgressIndicator(color = Violet)
            Text("ENTERING THE VAULT", color = Muted, fontSize = 11.sp, letterSpacing = 3.sp, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

@Composable
private fun BrandMark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("ART", fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Text("VAULT", fontSize = 27.sp, fontWeight = FontWeight.Black, color = Violet, letterSpacing = 2.sp)
    }
}

@Composable
private fun LoginScreen(
    initialMessage: String,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, String) -> Unit
) {
    var registering by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf(initialMessage) }
    var identity by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var transactionId by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(UiBrush.linearGradient(listOf(Color(0xFF090711), Color(0xFF25153D), Color(0xFF090711))))) {
        Box(Modifier.align(Alignment.TopEnd).size(260.dp).offset(x = 80.dp, y = (-70).dp).background(Violet.copy(alpha = .12f), CircleShape))
        Column(
            Modifier.fillMaxSize().padding(horizontal = 26.dp).imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Text("✦  THE ARTISTS' SANCTUARY", color = Cyan, fontSize = 10.sp, letterSpacing = 3.sp)
            Spacer(Modifier.height(14.dp))
            BrandMark()
            Text(if (registering) "Your creative\njourney starts here." else "Every frame has\na story.", fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 20.dp))
            Text(if (registering) "Request your ArtVault membership." else "Sign in to explore the community.", color = Muted, modifier = Modifier.padding(top = 9.dp, bottom = 22.dp))
            Column(Modifier.clip(RoundedCornerShape(26.dp)).background(Panel.copy(alpha = .96f)).border(1.dp, Violet.copy(alpha = .28f), RoundedCornerShape(26.dp)).padding(20.dp)) {
                if (registering) {
                    VaultField("USERNAME", username, { username = it })
                    Spacer(Modifier.height(12.dp))
                    VaultField("EMAIL", email, { email = it })
                    Spacer(Modifier.height(12.dp))
                    VaultField("PASSWORD (MINIMUM 8 CHARACTERS)", password, { password = it }, secret = true)
                    Spacer(Modifier.height(12.dp))
                    Text("MEMBERSHIP FEE · ₹20", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Complete the ₹20 payment using the official ArtVault payment details shared by the team, then enter your UPI transaction ID below.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp, bottom = 10.dp))
                    VaultField("UPI TRANSACTION ID", transactionId, { transactionId = it })
                } else {
                    VaultField("USERNAME OR EMAIL", identity, { identity = it })
                    Spacer(Modifier.height(16.dp))
                    VaultField("PASSWORD", password, { password = it }, secret = true)
                }
                if (message.isNotBlank()) Text(message, color = if (message.startsWith("Request #")) Cyan else Color(0xFFFF8D9C), fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
                Button(
                    onClick = {
                        if (registering) onRegister(username, email, password, transactionId)
                        else onLogin(identity, password)
                    },
                    enabled = if (registering) username.isNotBlank() && email.isNotBlank() && password.length >= 8 && transactionId.length >= 5
                              else identity.isNotBlank() && password.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Violet),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Text(if (registering) "SUBMIT MEMBERSHIP REQUEST" else "ENTER ARTVAULT", fontWeight = FontWeight.Bold, letterSpacing = .5.sp)
                }
                TextButton(
                    onClick = { registering = !registering; password = ""; message = "" },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Text(if (registering) "Already a member? Sign in" else "New to ArtVault? Create an account", color = Cyan)
                }
            }
            Text("A COMMUNITY BUILT BY ARTISTS", color = Muted, fontSize = 9.sp, letterSpacing = 2.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 22.dp, bottom = 20.dp))
        }
    }
}

@Composable
private fun VaultField(label: String, value: String, onValue: (String) -> Unit, secret: Boolean = false) {
    Column {
        Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value, onValue, modifier = Modifier.fillMaxWidth(), singleLine = true,
            visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Violet, unfocusedBorderColor = Color(0xFF40364E), focusedTextColor = Color.White, unfocusedTextColor = Color.White))
    }
}

@Composable
private fun OfflineStrip(message: String) {
    Row(Modifier.fillMaxWidth().background(Color(0xFF3B2B16)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("◉  ", color = Color(0xFFFFC56E))
        Text(message.ifBlank { "Offline mode" }, color = Color(0xFFFFDDAA), fontSize = 11.sp)
    }
}

@Composable
private fun ExploreScreen(api: ArtVaultApi, drawings: List<Drawing>, username: String, onOpen: (Drawing) -> Unit, onRefresh: () -> Unit, mine: Boolean = false) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (mine) "YOUR COLLECTION" else "THE ART VAULT", color = Cyan, fontSize = 9.sp, letterSpacing = 3.sp)
                Text(if (mine) "My Gallery" else "Discover art.", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text("Welcome back, $username", color = Muted, fontSize = 12.sp)
            }
            IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Violet) }
        }
        if (drawings.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (mine) "Your gallery is waiting for its first artwork." else "No artwork is available yet.", color = Muted)
            }
        } else LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(drawings, key = { it.id }) { drawing ->
                DrawingCard(api, drawing, onClick = { onOpen(drawing) })
            }
        }
    }
}

@Composable
private fun DrawingCard(api: ArtVaultApi, drawing: Drawing, onClick: () -> Unit) {
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    var likeStatus by remember { mutableStateOf<LikeStatus?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(drawing.id) {
        runCatching { api.likeStatus(drawing.id) }.onSuccess { likeStatus = it }
    }
    val animatedX by animateFloatAsState(tiltX, label = "cardTiltX")
    val animatedY by animateFloatAsState(tiltY, label = "cardTiltY")
    val elevation by animateFloatAsState(if (tiltX != 0f || tiltY != 0f) 20f else 10f, label = "cardDepth")
    Column(
        Modifier.fillMaxWidth().graphicsLayer {
            rotationX = animatedX
            rotationY = animatedY
            cameraDistance = 18f * density
        }.shadow(elevation.dp, RoundedCornerShape(23.dp)).clip(RoundedCornerShape(23.dp))
            .background(Panel).border(1.dp, Violet.copy(alpha = .22f), RoundedCornerShape(23.dp))
            .pointerInput(Unit) {
                detectTapGestures(onPress = { point ->
                    tiltX = ((point.y / size.height) - .5f) * -9f
                    tiltY = ((point.x / size.width) - .5f) * 9f
                    tryAwaitRelease()
                    tiltX = 0f
                    tiltY = 0f
                    onClick()
                })
            }
    ) {
        AsyncImage(model = drawing.imageUrl, contentDescription = drawing.title, modifier = Modifier.fillMaxWidth().height(230.dp), contentScale = ContentScale.Crop)
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(drawing.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        scope.launch {
                            runCatching { api.toggleLike(drawing.id) }.onSuccess { likeStatus = it }
                        }
                    }) {
                        Icon(if (likeStatus?.liked == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like artwork", tint = if (likeStatus?.liked == true) Color(0xFFFF6B9D) else Violet)
                    }
                    Text((likeStatus?.count ?: 0L).toString(), color = Muted, fontSize = 11.sp)
                }
            }
            Text(drawing.description.orEmpty().ifBlank { "An original piece from the ArtVault community." }, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
            Text("BY ${drawing.artistUsername ?: "ARTIST"}  ·  VIEW DETAILS  ↗", color = Cyan, fontSize = 9.sp, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 13.dp))
        }
    }
}

@Composable
private fun DrawingDetail(drawing: Drawing, commentsApi: ArtVaultApi, offline: Boolean, onBack: () -> Unit) {
    var comments by remember { mutableStateOf<List<CommentItem>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(drawing.id) {
        if (!offline) runCatching { commentsApi.comments(drawing.id) }.onSuccess { comments = it }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("ARTWORK DETAILS", color = Cyan, fontSize = 11.sp, letterSpacing = 2.sp)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(18.dp)) {
            item {
                AsyncImage(drawing.imageUrl, drawing.title, Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(22.dp)), contentScale = ContentScale.Crop)
                Text(drawing.title, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                Text("By ${drawing.artistUsername ?: "ArtVault artist"}", color = Cyan, fontSize = 12.sp)
                Text(drawing.description.orEmpty(), color = Muted, modifier = Modifier.padding(top = 8.dp))
                Text("COMMENTS", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.padding(top = 24.dp, bottom = 12.dp))
            }
            items(comments) { item ->
                Column(Modifier.fillMaxWidth().padding(vertical = 7.dp).clip(RoundedCornerShape(12.dp)).background(Panel).padding(12.dp)) {
                    Text("ARTIST #${item.userId}", color = Violet, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(item.commentText, fontSize = 13.sp)
                }
            }
        }
        if (notice.isNotBlank()) Text(notice, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(draft, { draft = it }, modifier = Modifier.weight(1f), placeholder = { Text("Add a comment…") }, enabled = !offline, maxLines = 2)
            IconButton(enabled = draft.isNotBlank() && !offline, onClick = {
                scope.launch {
                    runCatching { commentsApi.addComment(drawing.id, CommentBody(draft.trim())) }
                        .onSuccess {
                            draft = ""
                            runCatching { commentsApi.comments(drawing.id) }.onSuccess { comments = it }
                        }.onFailure { notice = "Could not post comment: ${it.message}" }
                }
            }) { Icon(Icons.Default.Add, contentDescription = "Post comment", tint = Violet) }
        }
    }
}

@Composable
private fun UploadDialog(onDismiss: () -> Unit, onUpload: (String, String, Uri) -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var image by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { image = it }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Panel).padding(20.dp)) {
            Text("UPLOAD ARTWORK", color = Cyan, fontSize = 11.sp, letterSpacing = 2.sp)
            Text("Share your creation", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 12.dp))
            OutlinedTextField(title, { title = it }, label = { Text("Artwork title") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Icon(Icons.Default.Upload, contentDescription = null)
                Text(if (image == null) "Choose an image" else "Image selected")
            }
            Button(onClick = { image?.let { onUpload(title.trim(), description.trim(), it) } }, enabled = title.isNotBlank() && image != null, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("UPLOAD TO ARTVAULT") }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Cancel", color = Muted) }
        }
    }
}

@Composable
private fun MangaWorkspace() {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf(listOf<Offset>()) }
    var brushWidth by remember { mutableFloatStateOf(4f) }
    var colorIndex by remember { mutableIntStateOf(0) }
    var eraser by remember { mutableStateOf(false) }
    val colors = listOf(Color(0xFF211A2B), Color(0xFFB58AFF), Color(0xFF72E3E9), Color(0xFFFF8D9C))
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Text("MANGA STUDIO", color = Cyan, fontSize = 10.sp, letterSpacing = 3.sp)
        Text("Draw your next panel.", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Text("A local sketch canvas · your work stays on this device for now.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp, bottom = 16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("BRUSH", color = Muted, fontSize = 10.sp)
            Slider(brushWidth, { brushWidth = it }, valueRange = 1f..14f, modifier = Modifier.weight(1f))
            Text("${brushWidth.toInt()} px", color = Cyan, fontSize = 10.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            colors.forEachIndexed { index, color ->
                Box(Modifier.size(27.dp).clip(CircleShape).background(color).border(if (index == colorIndex) 3.dp else 1.dp, if (index == colorIndex) Violet else Muted, CircleShape).clickable { colorIndex = index })
            }
            TextButton(onClick = { eraser = !eraser }) { Text(if (eraser) "PEN" else "ERASER", color = Cyan) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { strokes.clear(); current = emptyList() }) { Text("CLEAR", color = Color(0xFFFF8D9C)) }
        }
        Canvas(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(Color(0xFFF8F5F0))
            .pointerInput(brushWidth, colorIndex, eraser) {
                detectDragGestures(onDragStart = { current = listOf(it) }, onDrag = { change, _ ->
                    current = current + change.position
                }, onDragEnd = { if (current.isNotEmpty()) strokes.add(current); current = emptyList() })
            }) {
            val all = strokes.toList() + listOf(current).filter { it.isNotEmpty() }
            all.forEach { points ->
                if (points.size > 1) {
                    val path = Path().apply { moveTo(points.first().x, points.first().y); points.drop(1).forEach { lineTo(it.x, it.y) } }
                    drawPath(path, if (eraser) Color(0xFFF8F5F0) else colors[colorIndex], style = Stroke(width = brushWidth * if (eraser) 3f else 1f, cap = StrokeCap.Round))
                }
            }
            for (x in 1..2) drawLine(Color(0xFFDAD3C9), Offset(size.width * x / 3f, 0f), Offset(size.width * x / 3f, size.height), 1f)
            for (y in 1..2) drawLine(Color(0xFFDAD3C9), Offset(0f, size.height * y / 3f), Offset(size.width, size.height * y / 3f), 1f)
        }
        Text("${strokes.size} strokes · Canvas prototype", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun AdminScreen(api: ArtVaultApi, users: List<AdminUser>, onLoaded: (List<AdminUser>) -> Unit) {
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        runCatching { api.adminUsers() }.onSuccess(onLoaded).onFailure { error = "Admin data unavailable: ${it.message}" }
    }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("CONTROL ROOM", color = Cyan, fontSize = 10.sp, letterSpacing = 3.sp)
        Text("Admin dashboard", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text("${users.size} registered accounts", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp, bottom = 16.dp))
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF8D9C))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(users) { item ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.username, fontWeight = FontWeight.Bold)
                        Text(item.email, color = Muted, fontSize = 11.sp)
                    }
                    Text(item.role, color = if (item.role == "ADMIN") Cyan else Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ProfileScreen(username: String, role: String, offline: Boolean, onLogout: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(100.dp).background(UiBrush.linearGradient(listOf(Violet, Color(0xFF39245C))), CircleShape), contentAlignment = Alignment.Center) {
            Text(username.take(1).uppercase(), fontSize = 42.sp, fontWeight = FontWeight.Black)
        }
        Text(username, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
        Text(role, color = Cyan, letterSpacing = 2.sp, fontSize = 10.sp)
        Text(if (offline) "Offline cache available" else "Connected to ArtVault", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        Text("Membership payments are managed separately from this Android app.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 24.dp))
        OutlinedButton(onClick = onLogout, modifier = Modifier.padding(top = 24.dp)) {
            Icon(Icons.Default.Logout, contentDescription = null)
            Text("  SIGN OUT")
        }
    }
}

@Composable
private fun BottomBar(route: String, isAdmin: Boolean, onSelect: (String) -> Unit, onUpload: () -> Unit) {
    NavigationBar(containerColor = Color(0xFF100D18), contentColor = Color.White) {
        NavigationBarItem(selected = route == "explore", onClick = { onSelect("explore") }, icon = { Icon(Icons.Default.Explore, null) }, label = { Text("Explore") })
        NavigationBarItem(selected = route == "gallery", onClick = { onSelect("gallery") }, icon = { Icon(Icons.Default.Collections, null) }, label = { Text("Gallery") })
        NavigationBarItem(selected = route == "create", onClick = { onSelect("create") }, icon = { Icon(Icons.Default.Brush, null) }, label = { Text("Manga") })
        NavigationBarItem(selected = false, onClick = onUpload, icon = { Icon(Icons.Default.Upload, null) }, label = { Text("Upload") })
        if (isAdmin) NavigationBarItem(selected = route == "admin", onClick = { onSelect("admin") }, icon = { Icon(Icons.Default.Collections, null) }, label = { Text("Admin") })
        NavigationBarItem(selected = route == "profile", onClick = { onSelect("profile") }, icon = { Icon(Icons.Default.Add, null) }, label = { Text("Profile") })
    }
}
