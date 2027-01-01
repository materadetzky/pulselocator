package com.pulse.locator

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsManager

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (prefs.isSetupDone) startLocatorService()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsManager(this)
        val api = SupabaseApi(prefs)

        setContent {
            var palette by remember { mutableStateOf(prefs.themePalette) }
            var darkMode by remember { mutableStateOf(prefs.darkMode) }
            var setupDone by remember { mutableStateOf(prefs.isSetupDone) }
            var showIntro by remember { mutableStateOf(true) }

            PulseTheme(palette = palette, darkMode = darkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (!setupDone) {
                        SetupScreen(
                            prefs = prefs,
                            api = api,
                            onFinished = {
                                prefs.isSetupDone = true
                                setupDone = true
                                requestAppPermissions()
                                startLocatorService()
                            }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            MainApp(
                                prefs = prefs,
                                api = api,
                                palette = palette,
                                darkMode = darkMode,
                                onPaletteChange = {
                                    palette = it
                                    prefs.themePalette = it
                                },
                                onDarkModeChange = {
                                    darkMode = it
                                    prefs.darkMode = it
                                }
                            )
                            if (showIntro) {
                                CompassIntroOverlay(onFinished = { showIntro = false })
                            }
                        }
                    }
                }
            }
        }

        if (prefs.isSetupDone) {
            requestAppPermissions()
            startLocatorService()
        }
    }

    private fun requestAppPermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun startLocatorService() {
        val serviceIntent = Intent(this, LocationForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }
}

@Composable
fun PulseTheme(palette: String, darkMode: Boolean, content: @Composable () -> Unit) {
    val primary = when (palette) {
        "lavender" -> Color(0xFF6750A4)
        "peach" -> Color(0xFFB55A30)
        "ocean" -> Color(0xFF006782)
        else -> Color(0xFF2E6B4E) // sage
    }
    val container = when (palette) {
        "lavender" -> Color(0xFFEADDFF)
        "peach" -> Color(0xFFFFDBCC)
        "ocean" -> Color(0xFFBBE9FF)
        else -> Color(0xFFB4F1CE)
    }
    val scheme = if (darkMode) {
        darkColorScheme(primary = primary, primaryContainer = primary.copy(alpha = 0.35f))
    } else {
        lightColorScheme(primary = primary, primaryContainer = container)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun CompassIntroOverlay(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.2f) }
    val rotation = remember { Animatable(-120f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(1f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 220f))
        }
        launch {
            rotation.animateTo(0f, animationSpec = tween(1400, easing = FastOutSlowInEasing))
        }
        delay(2200L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .scale(scale.value)
                    .rotate(rotation.value),
                contentAlignment = Alignment.Center
            ) {
                val primary = MaterialTheme.colorScheme.primary
                val container = MaterialTheme.colorScheme.primaryContainer
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(color = container, radius = size.minDimension / 2f)
                    drawCircle(color = primary, radius = size.minDimension / 2.3f, style = Stroke(width = 6f))
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val needle = Path().apply {
                        moveTo(center.x, center.y - 46.dp.toPx())
                        lineTo(center.x - 14.dp.toPx(), center.y)
                        lineTo(center.x, center.y + 46.dp.toPx())
                        lineTo(center.x + 14.dp.toPx(), center.y)
                        close()
                    }
                    drawPath(needle, color = primary)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Pulse", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SetupScreen(prefs: PrefsManager, api: SupabaseApi, onFinished: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Welcome to Pulse", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("First-time setup · Saved to device", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Your Name") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = username,
            onValueChange = { username = it.lowercase().replace(" ", "") },
            label = { Text("Username (no @)") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                val cleanName = name.ifBlank { "Friend" }
                val cleanUser = username.ifBlank { "user${(100..999).random()}" }
                prefs.displayName = cleanName
                prefs.username = cleanUser
                scope.launch {
                    api.upsertProfile(cleanName, cleanUser, "online")
                    onFinished()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp)
        ) {
            Text("Get Started", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun MainApp(
    prefs: PrefsManager,
    api: SupabaseApi,
    palette: String,
    darkMode: Boolean,
    onPaletteChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(prefs.status) }
    val friends = remember { mutableStateListOf<Friend>() }
    val locations = remember { mutableStateListOf<LiveLocation>() }
    val messages = remember { mutableStateListOf<ChatMessage>() }

    LaunchedEffect(Unit) {
        while (true) {
            val remoteLocs = api.fetchLocations()
            if (remoteLocs.isNotEmpty()) {
                locations.clear()
                locations.addAll(remoteLocs)
            }
            val remoteMsgs = api.fetchMessages()
            if (remoteMsgs.isNotEmpty()) {
                messages.clear()
                messages.addAll(remoteMsgs)
            }
            delay(2500L)
        }
    }

    Scaffold(
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val tabs = listOf(
                    Triple(0, "Map", Icons.Rounded.LocationOn),
                    Triple(1, "Talk", Icons.Rounded.Mic),
                    Triple(2, "Chat", Icons.Rounded.ChatBubble),
                    Triple(3, "Settings", Icons.Rounded.Settings)
                )
                tabs.forEach { (idx, label, icon) ->
                    val active = selectedTab == idx
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(26.dp))
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (active) {
                            Spacer(Modifier.width(6.dp))
                            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                0 -> MapTab(
                    prefs = prefs,
                    status = status,
                    locations = locations,
                    onStatusChange = {
                        status = it
                        prefs.status = it
                    }
                )
                1 -> TalkTab(api = api, friends = friends)
                2 -> ChatTab(api = api, prefs = prefs, messages = messages)
                3 -> SettingsTab(
                    prefs = prefs,
                    api = api,
                    friends = friends,
                    palette = palette,
                    darkMode = darkMode,
                    onPaletteChange = onPaletteChange,
                    onDarkModeChange = onDarkModeChange
                )
            }
        }
    }
}

@Composable
fun MapTab(
    prefs: PrefsManager,
    status: String,
    locations: List<LiveLocation>,
    onStatusChange: (String) -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.6f, 2.5f)
                    offsetX += pan.x
                    offsetY += pan.y
                }
            }
    ) {
        val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 60.dp.toPx() * scale
            var x = (offsetX % step)
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f)
                x += step
            }
            var y = (offsetY % step)
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
                y += step
            }
        }

        // View-only user pin
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .clip(RoundedCornerShape(20.dp))
                .background(if (status == "online") MaterialTheme.colorScheme.primary else Color.Gray)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (status == "online") "@${prefs.username}" else "@${prefs.username} (Invisible)",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        // View-only friend pins
        locations.filter { it.username != prefs.username }.forEachIndexed { idx, loc ->
            val dx = ((idx + 1) * 110 * (if (idx % 2 == 0) 1 else -1)).toFloat()
            val dy = ((idx + 1) * 90 * (if (idx % 2 == 0) -1 else 1)).toFloat()
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset((offsetX + dx).roundToInt(), (offsetY + dy).roundToInt()) }
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(loc.displayName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Top-left Online / Invisible pill dropdown
        Box(modifier = Modifier.align(Alignment.TopStart).padding(16.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { menuExpanded = true }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (status == "online") Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = if (status == "online") Color(0xFF2E7D32) else Color.Gray,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (status == "online") "Online" else "Invisible", fontWeight = FontWeight.SemiBold)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Online (Sharing location)") },
                    onClick = { onStatusChange("online"); menuExpanded = false }
                )
                DropdownMenuItem(
                    text = { Text("Invisible (Paused)") },
                    onClick = { onStatusChange("invisible"); menuExpanded = false }
                )
            }
        }
    }
}

@Composable
fun TalkTab(api: SupabaseApi, friends: List<Friend>) {
    var recipient by remember { mutableStateOf("ALL") }
    var isTalking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val infinite = rememberInfiniteTransition(label = "wt")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Walkie-Talkie", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = recipient == "ALL", onClick = { recipient = "ALL" }, label = { Text("All") })
                friends.forEach { f ->
                    FilterChip(
                        selected = recipient == f.username,
                        onClick = { recipient = f.username },
                        label = { Text(f.name) }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(210.dp)
                .pointerInput(recipient) {
                    detectTapGestures(
                        onPress = {
                            isTalking = true
                            tryAwaitRelease()
                            isTalking = false
                            scope.launch { api.sendWalkieEvent(recipient, null) }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val primary = MaterialTheme.colorScheme.primary
            val container = MaterialTheme.colorScheme.primaryContainer
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(if (isTalking) spin else 0f)
                    .scale(if (isTalking) 0.92f else 1f)
            ) {
                val r = size.minDimension / 2.2f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val path = Path()
                for (i in 0..72) {
                    val angle = Math.toRadians(i * 5.0)
                    val wobble = sin(angle * 12).toFloat() * 10.dp.toPx()
                    val rad = r + wobble
                    val x = cx + cos(angle).toFloat() * rad
                    val y = cy + sin(angle).toFloat() * rad
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color = if (isTalking) primary else container)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = "Hold to Talk",
                    modifier = Modifier.size(44.dp),
                    tint = if (isTalking) Color.White else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (isTalking) "Talking..." else "Hold to Talk",
                    fontWeight = FontWeight.Bold,
                    color = if (isTalking) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Text("Sending to: $recipient", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ChatTab(api: SupabaseApi, prefs: PrefsManager, messages: MutableList<ChatMessage>) {
    var draft by remember { mutableStateOf("") }
    var selectedProfile by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages) { msg ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${msg.senderName} (@${msg.senderUsername})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable {
                                selectedProfile = msg.senderName to msg.senderUsername
                            }
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(msg.body)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Message...") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(28.dp)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val text = draft.trim()
                    if (text.isNotEmpty()) {
                        draft = ""
                        messages.add(ChatMessage("local", prefs.displayName, prefs.username, text, ""))
                        scope.launch { api.sendMessage(text) }
                    }
                }
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Send")
            }
        }
    }

    selectedProfile?.let { (name, user) ->
        AlertDialog(
            onDismissRequest = { selectedProfile = null },
            confirmButton = { TextButton(onClick = { selectedProfile = null }) { Text("Close") } },
            title = { Text(name) },
            text = { Text("@$user") }
        )
    }
}

@Composable
fun SettingsTab(
    prefs: PrefsManager,
    api: SupabaseApi,
    friends: MutableList<Friend>,
    palette: String,
    darkMode: Boolean,
    onPaletteChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit
) {
    var username by remember { mutableStateOf(prefs.username) }
    var showAddFriend by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.lowercase().replace(" ", "") },
                    label = { Text("Username") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    prefs.username = username
                    scope.launch { api.upsertProfile(prefs.displayName, username, prefs.status) }
                }) { Text("Save") }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dark Mode", fontWeight = FontWeight.SemiBold)
                Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
            }
        }
        item {
            Text("Theme Color", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("sage", "lavender", "peach", "ocean").forEach { p ->
                    FilterChip(
                        selected = palette == p,
                        onClick = { onPaletteChange(p) },
                        label = { Text(p.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Friends (${friends.size})", fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { showAddFriend = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add friend")
                }
            }
        }
        items(friends) { f ->
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(f.name, fontWeight = FontWeight.Bold)
                    Text("@${f.username}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (showAddFriend) {
        var fName by remember { mutableStateOf("") }
        var fUser by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFriend = false },
            title = { Text("Add Friend") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fName, onValueChange = { fName = it }, label = { Text("Name") })
                    OutlinedTextField(value = fUser, onValueChange = { fUser = it }, label = { Text("Username") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (fName.isNotBlank() && fUser.isNotBlank()) {
                        val clean = fUser.lowercase().trim().removePrefix("@")
                        friends.add(Friend(fName.trim(), clean))
                        scope.launch { api.addFriend(fName.trim(), clean) }
                        showAddFriend = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddFriend = false }) { Text("Cancel") } }
        )
    }
}
