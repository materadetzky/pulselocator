package com.pulse.locator

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.util.Base64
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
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
    val scheme = when (palette) {
        "lavender" -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFFD0BCFF),
                onPrimary = Color(0xFF381E72),
                primaryContainer = Color(0xFF4F378B),
                onPrimaryContainer = Color(0xFFEADDFF),
                background = Color(0xFF141218),
                surface = Color(0xFF1D1B20),
                surfaceVariant = Color(0xFF2B2930)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF6750A4),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFEADDFF),
                onPrimaryContainer = Color(0xFF21005D),
                background = Color(0xFFFEF7FF),
                surface = Color(0xFFF3EDF7),
                surfaceVariant = Color(0xFFE7E0EC)
            )
        }
        "peach" -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFFFFB59D),
                onPrimary = Color(0xFF5A1D06),
                primaryContainer = Color(0xFF7D3418),
                onPrimaryContainer = Color(0xFFFFDBCF),
                background = Color(0xFF1A110E),
                surface = Color(0xFF231916),
                surfaceVariant = Color(0xFF352824)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFB55A30),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFDBCC),
                onPrimaryContainer = Color(0xFF3B1200),
                background = Color(0xFFFFF8F6),
                surface = Color(0xFFFCEEE8),
                surfaceVariant = Color(0xFFF2DFD7)
            )
        }
        "ocean" -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFF7BD0FF),
                onPrimary = Color(0xFF00354A),
                primaryContainer = Color(0xFF004C69),
                onPrimaryContainer = Color(0xFFC4E7FF),
                background = Color(0xFF0E1417),
                surface = Color(0xFF161E23),
                surfaceVariant = Color(0xFF242F36)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF006782),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFBBE9FF),
                onPrimaryContainer = Color(0xFF001F29),
                background = Color(0xFFF6FAFD),
                surface = Color(0xFFEAF3F8),
                surfaceVariant = Color(0xFFDCE7EE)
            )
        }
        else -> if (darkMode) { // sage
            darkColorScheme(
                primary = Color(0xFF8FD8B0),
                onPrimary = Color(0xFF003920),
                primaryContainer = Color(0xFF0E5233),
                onPrimaryContainer = Color(0xFFB4F1CE),
                background = Color(0xFF0F1512),
                surface = Color(0xFF171F1B),
                surfaceVariant = Color(0xFF24302A)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF2E6B4E),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFB4F1CE),
                onPrimaryContainer = Color(0xFF002111),
                background = Color(0xFFF6FBF7),
                surface = Color(0xFFEBF3EE),
                surfaceVariant = Color(0xFFDDE8E1)
            )
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/**
 * Matches the HTML prototype's Bump-inspired scalloped compass intro:
 * Elastic swoosh -> rotating degree ticks -> 3 staggered radar rings -> needle snap to North -> circular iris fade.
 */
@Composable
fun CompassIntroOverlay(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.18f) }
    val ringRotation = remember { Animatable(-160f) }
    val needleRotation = remember { Animatable(-140f) }
    val titleAlpha = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }
    val wave1 = remember { Animatable(0f) }
    val wave2 = remember { Animatable(0f) }
    val wave3 = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 210f))
        }
        launch {
            ringRotation.animateTo(0f, tween(1350, easing = FastOutSlowInEasing))
        }
        launch {
            needleRotation.animateTo(18f, tween(900, easing = FastOutSlowInEasing))
            needleRotation.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 360f))
        }
        launch {
            delay(250L)
            wave1.animateTo(1f, tween(1100, easing = LinearEasing))
        }
        launch {
            delay(500L)
            wave2.animateTo(1f, tween(1100, easing = LinearEasing))
        }
        launch {
            delay(750L)
            wave3.animateTo(1f, tween(1100, easing = LinearEasing))
        }
        launch {
            delay(900L)
            titleAlpha.animateTo(1f, tween(500))
        }
        delay(2250L)
        overlayAlpha.animateTo(0f, tween(380))
        onFinished()
    }

    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val bg = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(overlayAlpha.value)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        // Staggered radar rings
        Canvas(modifier = Modifier.size(320.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            listOf(wave1.value, wave2.value, wave3.value).forEach { progress ->
                if (progress > 0f && progress < 1f) {
                    drawCircle(
                        color = primary.copy(alpha = (1f - progress) * 0.45f),
                        radius = 40.dp.toPx() + progress * 120.dp.toPx(),
                        center = c,
                        style = Stroke(width = 4f)
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .scale(scale.value),
                contentAlignment = Alignment.Center
            ) {
                // Rotating scalloped badge & degree ticks
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(ringRotation.value)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension / 2.25f
                    val path = Path()
                    for (i in 0..72) {
                        val angle = i * 5.0 * PI / 180.0
                        val rad = r + sin(angle * 12).toFloat() * 8.dp.toPx()
                        val x = cx + cos(angle).toFloat() * rad
                        val y = cy + sin(angle).toFloat() * rad
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(path, color = container)

                    // Degree ticks
                    for (t in 0 until 24) {
                        val a = Math.toRadians(t * 15.0)
                        val inner = if (t % 6 == 0) r - 18.dp.toPx() else r - 11.dp.toPx()
                        val outer = r - 4.dp.toPx()
                        drawLine(
                            color = primary.copy(alpha = if (t % 6 == 0) 0.9f else 0.4f),
                            start = Offset(cx + cos(a).toFloat() * inner, cy + sin(a).toFloat() * inner),
                            end = Offset(cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer),
                            strokeWidth = if (t % 6 == 0) 5f else 2.5f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Independent compass needle snapping to North
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(needleRotation.value)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val north = Path().apply {
                        moveTo(cx, cy - 48.dp.toPx())
                        lineTo(cx - 13.dp.toPx(), cy)
                        lineTo(cx, cy - 6.dp.toPx())
                        lineTo(cx + 13.dp.toPx(), cy)
                        close()
                    }
                    val south = Path().apply {
                        moveTo(cx, cy + 48.dp.toPx())
                        lineTo(cx - 13.dp.toPx(), cy)
                        lineTo(cx, cy + 6.dp.toPx())
                        lineTo(cx + 13.dp.toPx(), cy)
                        close()
                    }
                    drawPath(north, color = primary)
                    drawPath(south, color = primary.copy(alpha = 0.4f))
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = primary, radius = 3.dp.toPx(), center = Offset(cx, cy))
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "Pulse",
                modifier = Modifier.alpha(titleAlpha.value),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = primary
            )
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
            shape = RoundedCornerShape(22.dp)
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = username,
            onValueChange = { username = it.lowercase().replace(" ", "") },
            label = { Text("Username (no @)") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp)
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
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(prefs.status) }
    val friends = remember { mutableStateListOf<Friend>() }
    val locations = remember { mutableStateListOf<LiveLocation>() }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val playedWalkieIds = remember { mutableStateListOf<String>() }

    // Poll locations, chat messages, and incoming walkie-talkie voice clips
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
            val walkies = api.fetchLatestWalkieEvents()
            walkies.forEach { ev ->
                val forMe = ev.recipientUsername == "ALL" || ev.recipientUsername.equals(prefs.username, true)
                val notFromMe = !ev.senderName.equals(prefs.displayName, true)
                if (forMe && notFromMe && ev.audioBase64 != null && ev.id !in playedWalkieIds) {
                    playedWalkieIds.add(ev.id)
                    playBase64Audio(context, ev.audioBase64)
                }
            }
            delay(2500L)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(8.dp),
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
                            .clip(RoundedCornerShape(28.dp))
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (active) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                label,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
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

/**
 * Stylized vector map matching the HTML prototype (parks, river, streets, zoom controls, pulsing pins)
 */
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

    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val bg = MaterialTheme.colorScheme.background
    val roadColor = MaterialTheme.colorScheme.surface
    val parkColor = container.copy(alpha = 0.45f)
    val waterColor = Color(0xFF81D4FA).copy(alpha = 0.35f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.65f, 2.5f)
                    offsetX += pan.x
                    offsetY += pan.y
                }
            }
    ) {
        // Vector map canvas (parks, river, arterial roads, blocks)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f + offsetX
            val cy = size.height / 2f + offsetY
            val s = scale

            // Parks
            drawRoundRect(
                color = parkColor,
                topLeft = Offset(cx - 260 * s, cy - 220 * s),
                size = Size(190 * s, 140 * s),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(32 * s, 32 * s)
            )
            drawRoundRect(
                color = parkColor,
                topLeft = Offset(cx + 80 * s, cy + 70 * s),
                size = Size(210 * s, 160 * s),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(36 * s, 36 * s)
            )

            // Stylized river
            val river = Path().apply {
                moveTo(cx - 480 * s, cy + 160 * s)
                cubicTo(cx - 160 * s, cy + 20 * s, cx + 100 * s, cy - 20 * s, cx + 480 * s, cy - 190 * s)
            }
            drawPath(river, color = waterColor, style = Stroke(width = 48f * s, cap = StrokeCap.Round))

            // Arterial roads
            val step = 120f * s
            for (i in -4..4) {
                drawLine(
                    color = roadColor,
                    start = Offset(cx - 600 * s, cy + i * step),
                    end = Offset(cx + 600 * s, cy + i * step),
                    strokeWidth = if (i % 2 == 0) 14f * s else 7f * s
                )
                drawLine(
                    color = roadColor,
                    start = Offset(cx + i * step, cy - 700 * s),
                    end = Offset(cx + i * step, cy + 700 * s),
                    strokeWidth = if (i % 2 == 0) 14f * s else 7f * s
                )
            }
        }

        // View-only user pin
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (status == "online") primary else Color.Gray),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = prefs.displayName.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (status == "online") "@${prefs.username}" else "@${prefs.username} (Invisible)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // View-only friend pins
        locations.filter { it.username != prefs.username }.forEachIndexed { idx, loc ->
            val dx = ((idx + 1) * 115 * (if (idx % 2 == 0) 1 else -1)).toFloat() * scale
            val dy = ((idx + 1) * 95 * (if (idx % 2 == 0) -1 else 1)).toFloat() * scale
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset((offsetX + dx).roundToInt(), (offsetY + dy).roundToInt()) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(container),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = loc.displayName.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = primary
                    )
                }
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(loc.displayName, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Top-left Online / Invisible pill dropdown
        Box(modifier = Modifier.align(Alignment.TopStart).padding(16.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { menuExpanded = true }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (status == "online") Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = if (status == "online") Color(0xFF2E7D32) else Color.Gray,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (status == "online") "Online" else "Invisible", fontWeight = FontWeight.Bold)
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

        // Zoom buttons on right side
        Column(
            modifier = Modifier.align(Alignment.CenterEnd).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(44.dp).clickable { scale = (scale * 1.25f).coerceAtMost(2.5f) }
            ) {
                Box(contentAlignment = Alignment.Center) { Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(44.dp).clickable { scale = (scale * 0.8f).coerceAtLeast(0.65f) }
            ) {
                Box(contentAlignment = Alignment.Center) { Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/**
 * Walkie-Talkie with real MediaRecorder voice clip encoding + base64 upload + layered scalloped button
 */
@Composable
fun TalkTab(api: SupabaseApi, friends: List<Friend>) {
    val context = LocalContext.current
    var recipient by remember { mutableStateOf("ALL") }
    var isTalking by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Hold to Talk") }
    val scope = rememberCoroutineScope()

    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var audioFile by remember { mutableStateOf<File?>(null) }

    val infinite = rememberInfiniteTransition(label = "wt")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    val wavePulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "wave"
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

        // 3-layer Hold to Talk button: wave rings + rotating scalloped SVG + upright stationary mic/label
        Box(
            modifier = Modifier
                .size(230.dp)
                .pointerInput(recipient) {
                    detectTapGestures(
                        onPress = {
                            isTalking = true
                            statusText = "Recording..."
                            val f = File(context.cacheDir, "wt_clip.m4a")
                            audioFile = f
                            try {
                                val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    MediaRecorder(context)
                                } else {
                                    @Suppress("DEPRECATION")
                                    MediaRecorder()
                                }
                                r.apply {
                                    setAudioSource(MediaRecorder.AudioSource.MIC)
                                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                    setAudioEncodingBitRate(32000)
                                    setAudioSamplingRate(16000)
                                    setOutputFile(f.absolutePath)
                                    prepare()
                                    start()
                                }
                                recorder = r
                            } catch (_: Exception) {
                                statusText = "Mic unavailable"
                            }

                            tryAwaitRelease()

                            isTalking = false
                            var b64: String? = null
                            try {
                                recorder?.stop()
                                recorder?.release()
                                recorder = null
                                if (f.exists() && f.length() > 0) {
                                    b64 = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
                                }
                            } catch (_: Exception) {
                                recorder?.release()
                                recorder = null
                            }

                            statusText = if (b64 != null) "Sent!" else "Hold to Talk"
                            scope.launch {
                                api.sendWalkieEvent(recipient, b64)
                                delay(900L)
                                statusText = "Hold to Talk"
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val primary = MaterialTheme.colorScheme.primary
            val container = MaterialTheme.colorScheme.primaryContainer

            // Layer 1: outward waves when talking
            if (isTalking) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = primary.copy(alpha = (1f - wavePulse) * 0.45f),
                        radius = 75.dp.toPx() + wavePulse * 40.dp.toPx(),
                        center = c,
                        style = Stroke(width = 4f)
                    )
                }
            }

            // Layer 2: scalloped badge (only this rotates)
            Canvas(
                modifier = Modifier
                    .size(200.dp)
                    .rotate(if (isTalking) spin else 0f)
                    .scale(if (isTalking) 0.92f else 1f)
            ) {
                val r = size.minDimension / 2.2f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val path = Path()
                for (i in 0..72) {
                    val angle = i * 5.0 * PI / 180.0
                    val wobble = sin(angle * 12).toFloat() * 10.dp.toPx()
                    val rad = r + wobble
                    val x = cx + cos(angle).toFloat() * rad
                    val y = cy + sin(angle).toFloat() * rad
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color = if (isTalking) primary else container)
            }

            // Layer 3: stationary upright icon + text
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = "Hold to Talk",
                    modifier = Modifier.size(46.dp),
                    tint = if (isTalking) Color.White else primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    statusText,
                    fontWeight = FontWeight.Bold,
                    color = if (isTalking) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Text(
                "Sending to: $recipient",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun playBase64Audio(context: Context, base64: String) {
    try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val tmp = File(context.cacheDir, "wt_play_${System.currentTimeMillis()}.m4a")
        FileOutputStream(tmp).use { it.write(bytes) }
        val mp = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
            )
            setDataSource(tmp.absolutePath)
            prepare()
            setOnCompletionListener {
                it.release()
                tmp.delete()
            }
            start()
        }
    } catch (_: Exception) {}
}

@Composable
fun ChatTab(api: SupabaseApi, prefs: PrefsManager, messages: MutableList<ChatMessage>) {
    var draft by remember { mutableStateOf("") }
    var selectedProfile by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages) { msg ->
                val isMe = msg.senderUsername.equals(prefs.username, true)
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isMe) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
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
        Spacer(Modifier.height(8.dp))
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
                Icon(Icons.Rounded.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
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
                    shape = RoundedCornerShape(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    prefs.username = username
                    scope.launch { api.upsertProfile(prefs.displayName, username, prefs.status) }
                }, shape = RoundedCornerShape(22.dp)) { Text("Save") }
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dark Mode", fontWeight = FontWeight.SemiBold)
                    Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
                }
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
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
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
