package com.pulse.locator

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.location.LocationManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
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
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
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
        Configuration.getInstance().userAgentValue = packageName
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
                            api = api,
                            onFinished = {
                                prefs.isSetupDone = true
                                palette = prefs.themePalette
                                darkMode = prefs.darkMode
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
                primary = Color(0xFFD0BCFF), onPrimary = Color(0xFF381E72),
                primaryContainer = Color(0xFF4F378B), onPrimaryContainer = Color(0xFFEADDFF),
                background = Color(0xFF141218), surface = Color(0xFF1D1B20), surfaceVariant = Color(0xFF2B2930)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF6750A4), onPrimary = Color.White,
                primaryContainer = Color(0xFFEADDFF), onPrimaryContainer = Color(0xFF21005D),
                background = Color(0xFFFEF7FF), surface = Color(0xFFF3EDF7), surfaceVariant = Color(0xFFE7E0EC)
            )
        }
        "peach" -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFFFFB59D), onPrimary = Color(0xFF5A1D06),
                primaryContainer = Color(0xFF7D3418), onPrimaryContainer = Color(0xFFFFDBCF),
                background = Color(0xFF1A110E), surface = Color(0xFF231916), surfaceVariant = Color(0xFF352824)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFB55A30), onPrimary = Color.White,
                primaryContainer = Color(0xFFFFDBCC), onPrimaryContainer = Color(0xFF3B1200),
                background = Color(0xFFFFF8F6), surface = Color(0xFFFCEEE8), surfaceVariant = Color(0xFFF2DFD7)
            )
        }
        "ocean" -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFF7BD0FF), onPrimary = Color(0xFF00354A),
                primaryContainer = Color(0xFF004C69), onPrimaryContainer = Color(0xFFC4E7FF),
                background = Color(0xFF0E1417), surface = Color(0xFF161E23), surfaceVariant = Color(0xFF242F36)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF006782), onPrimary = Color.White,
                primaryContainer = Color(0xFFBBE9FF), onPrimaryContainer = Color(0xFF001F29),
                background = Color(0xFFF6FAFD), surface = Color(0xFFEAF3F8), surfaceVariant = Color(0xFFDCE7EE)
            )
        }
        else -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFF8FD8B0), onPrimary = Color(0xFF003920),
                primaryContainer = Color(0xFF0E5233), onPrimaryContainer = Color(0xFFB4F1CE),
                background = Color(0xFF0F1512), surface = Color(0xFF171F1B), surfaceVariant = Color(0xFF24302A)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF2E6B4E), onPrimary = Color.White,
                primaryContainer = Color(0xFFB4F1CE), onPrimaryContainer = Color(0xFF002111),
                background = Color(0xFFF6FBF7), surface = Color(0xFFEBF3EE), surfaceVariant = Color(0xFFDDE8E1)
            )
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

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
        launch { scale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 210f)) }
        launch { ringRotation.animateTo(0f, tween(1350, easing = FastOutSlowInEasing)) }
        launch {
            needleRotation.animateTo(18f, tween(900, easing = FastOutSlowInEasing))
            needleRotation.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 360f))
        }
        launch { delay(250L); wave1.animateTo(1f, tween(1100, easing = LinearEasing)) }
        launch { delay(500L); wave2.animateTo(1f, tween(1100, easing = LinearEasing)) }
        launch { delay(750L); wave3.animateTo(1f, tween(1100, easing = LinearEasing)) }
        launch { delay(900L); titleAlpha.animateTo(1f, tween(500)) }
        delay(2250L)
        overlayAlpha.animateTo(0f, tween(380))
        onFinished()
    }

    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val bg = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier.fillMaxSize().alpha(overlayAlpha.value).background(bg),
        contentAlignment = Alignment.Center
    ) {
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
            Box(modifier = Modifier.size(180.dp).scale(scale.value), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize().rotate(ringRotation.value)) {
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
                Canvas(modifier = Modifier.fillMaxSize().rotate(needleRotation.value)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val north = Path().apply {
                        moveTo(cx, cy - 48.dp.toPx()); lineTo(cx - 13.dp.toPx(), cy)
                        lineTo(cx, cy - 6.dp.toPx()); lineTo(cx + 13.dp.toPx(), cy); close()
                    }
                    val south = Path().apply {
                        moveTo(cx, cy + 48.dp.toPx()); lineTo(cx - 13.dp.toPx(), cy)
                        lineTo(cx, cy + 6.dp.toPx()); lineTo(cx + 13.dp.toPx(), cy); close()
                    }
                    drawPath(north, color = primary)
                    drawPath(south, color = primary.copy(alpha = 0.4f))
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = primary, radius = 3.dp.toPx(), center = Offset(cx, cy))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Pulse",
                modifier = Modifier.alpha(titleAlpha.value),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = primary
            )
        }
    }
}

/**
 * First-time setup with Create Account (with Password) AND Log In option for reinstalls.
 */
@Composable
fun SetupScreen(api: SupabaseApi, onFinished: () -> Unit) {
    var isLoginMode by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (isLoginMode) "Log In to Pulse" else "Welcome to Pulse",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (isLoginMode) "Enter your username & password to restore your profile."
            else "Create your profile with a password so you can log back in anytime.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !isLoginMode,
                onClick = { isLoginMode = false; errorMsg = null },
                label = { Text("Create Account") }
            )
            FilterChip(
                selected = isLoginMode,
                onClick = { isLoginMode = true; errorMsg = null },
                label = { Text("Log In") }
            )
        }
        Spacer(Modifier.height(16.dp))

        if (!isLoginMode) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text("Your Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            )
            Spacer(Modifier.height(12.dp))
        }
        OutlinedTextField(
            value = username,
            onValueChange = { username = it.lowercase().replace(" ", ""); errorMsg = null },
            label = { Text("Username (no @)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp)
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMsg = null },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp)
        )
        errorMsg?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            enabled = !loading,
            onClick = {
                loading = true
                errorMsg = null
                scope.launch {
                    val result = if (isLoginMode) {
                        api.loginAccount(username, password)
                    } else {
                        api.registerAccount(name, username, password)
                    }
                    loading = false
                    if (result.success) {
                        onFinished()
                    } else {
                        errorMsg = result.error
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(28.dp)
        ) {
            Text(
                when {
                    loading -> "Please wait..."
                    isLoginMode -> "Log In"
                    else -> "Create Account"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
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
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val savedFriends = api.fetchFriends()
        if (savedFriends.isNotEmpty()) {
            friends.clear()
            friends.addAll(savedFriends)
        }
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
                    val pillColor by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                        label = "tabPillColor"
                    )
                    val iconColor by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                        label = "tabIconColor"
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(28.dp))
                            .background(pillColor)
                            .clickable { selectedTab = idx }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = iconColor
                        )
                        AnimatedVisibility(
                            visible = active,
                            enter = expandHorizontally(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                                fadeIn(animationSpec = tween(200)),
                            exit = shrinkHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                                fadeOut(animationSpec = tween(150))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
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
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.padding(innerPadding).fillMaxSize(),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (slideInHorizontally(animationSpec = tween(300, easing = FastOutSlowInEasing)) { fullWidth ->
                    direction * fullWidth / 3
                } + fadeIn(animationSpec = tween(260))) togetherWith
                    (slideOutHorizontally(animationSpec = tween(300, easing = FastOutSlowInEasing)) { fullWidth ->
                        -direction * fullWidth / 3
                    } + fadeOut(animationSpec = tween(200)))
            },
            label = "tabSlideTransition"
        ) { tab ->
            when (tab) {
                0 -> RealOsmMapTab(
                    prefs = prefs,
                    status = status,
                    friends = friends,
                    locations = locations,
                    onStatusChange = { newStatus ->
                        status = newStatus
                        prefs.status = newStatus
                        scope.launch {
                            api.updateStatus(newStatus)
                            if (newStatus == "online" && prefs.hasLocation) {
                                api.pushLocation(prefs.lastLat, prefs.lastLng, "online")
                            }
                        }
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

private fun makeColorCircleDrawable(colorInt: Int, sizePx: Int = 56): GradientDrawable {
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(colorInt)
        setStroke(7, android.graphics.Color.WHITE)
        setSize(sizePx, sizePx)
    }
}

private fun colorForUsername(username: String): Int {
    val palette = listOf(
        android.graphics.Color.parseColor("#E53935"), // Red
        android.graphics.Color.parseColor("#8E24AA"), // Purple
        android.graphics.Color.parseColor("#1E88E5"), // Blue
        android.graphics.Color.parseColor("#FB8C00"), // Orange
        android.graphics.Color.parseColor("#00897B"), // Teal
        android.graphics.Color.parseColor("#D81B60"), // Pink
        android.graphics.Color.parseColor("#FDD835")  // Amber
    )
    return palette[abs(username.hashCode()) % palette.size]
}

@SuppressLint("MissingPermission")
private fun getFreshLastLocation(context: Context, prefs: PrefsManager): GeoPoint? {
    return try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        if (loc != null) {
            prefs.lastLat = loc.latitude
            prefs.lastLng = loc.longitude
            prefs.hasLocation = true
            GeoPoint(loc.latitude, loc.longitude)
        } else if (prefs.hasLocation) {
            GeoPoint(prefs.lastLat, prefs.lastLng)
        } else {
            null
        }
    } catch (_: Exception) {
        if (prefs.hasLocation) GeoPoint(prefs.lastLat, prefs.lastLng) else null
    }
}

@Composable
fun RealOsmMapTab(
    prefs: PrefsManager,
    status: String,
    friends: List<Friend>,
    locations: List<LiveLocation>,
    onStatusChange: (String) -> Unit
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var centeredOnce by remember { mutableStateOf(false) }

    val startPoint = remember { getFreshLastLocation(context, prefs) ?: GeoPoint(47.4979, 19.0402) }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.5)
            controller.setCenter(startPoint)
        }
    }

    LaunchedEffect(prefs.hasLocation, prefs.lastLat, prefs.lastLng) {
        if (!centeredOnce && prefs.hasLocation) {
            mapView.controller.animateTo(GeoPoint(prefs.lastLat, prefs.lastLng), 16.0, 600L)
            centeredOnce = true
        }
    }

    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose { mapView.onPause() }
    }

    val friendUsernames = friends.map { it.username.lowercase() }.toSet()
    val visibleLocations = locations.filter {
        it.username.lowercase() in friendUsernames
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { mv ->
                mv.overlays.clear()

                // Your own live colored circle (gray if Invisible)
                if (prefs.hasLocation) {
                    val myColor = if (status == "online") {
                        android.graphics.Color.parseColor("#2E6B4E")
                    } else {
                        android.graphics.Color.parseColor("#757575")
                    }
                    val meMarker = Marker(mv).apply {
                        position = GeoPoint(prefs.lastLat, prefs.lastLng)
                        icon = makeColorCircleDrawable(myColor, 60)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        title = if (status == "online") "${prefs.displayName} (You)" else "${prefs.displayName} (Invisible)"
                    }
                    mv.overlays.add(meMarker)
                }

                // Verified friends as colored circles (gray + Offline label if offline/invisible)
                visibleLocations.forEach { loc ->
                    val isOnline = loc.status == "online"
                    val markerColor = if (isOnline) {
                        colorForUsername(loc.username)
                    } else {
                        android.graphics.Color.parseColor("#9E9E9E")
                    }
                    val fm = Marker(mv).apply {
                        position = GeoPoint(loc.lat, loc.lng)
                        icon = makeColorCircleDrawable(markerColor, 56)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        title = if (isOnline) {
                            "${loc.displayName} (@${loc.username})"
                        } else {
                            "${loc.displayName} (@${loc.username}) — Offline"
                        }
                    }
                    mv.overlays.add(fm)
                }
                mv.invalidate()
            }
        )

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
                    text = { Text("Online (Sharing GPS)") },
                    onClick = { onStatusChange("online"); menuExpanded = false }
                )
                DropdownMenuItem(
                    text = { Text("Invisible (Hidden from friends)") },
                    onClick = { onStatusChange("invisible"); menuExpanded = false }
                )
            }
        }

        // Bottom-right Center on My Location button
        FloatingActionButton(
            onClick = {
                val gp = getFreshLastLocation(context, prefs)
                if (gp != null) {
                    mapView.controller.animateTo(gp, 16.0, 500L)
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = CircleShape
        ) {
            Icon(Icons.Rounded.MyLocation, contentDescription = "Center on my location")
        }
    }
}

@Composable
fun TalkTab(api: SupabaseApi, friends: List<Friend>) {
    val context = LocalContext.current
    var recipient by remember { mutableStateOf("ALL") }
    var isTalking by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Hold to Talk") }
    val scope = rememberCoroutineScope()
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }

    val infinite = rememberInfiniteTransition(label = "wt")
    val spin by infinite.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    val wavePulse by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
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
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = recipient == "ALL", onClick = { recipient = "ALL" }, label = { Text("All") })
                friends.forEach { f ->
                    FilterChip(selected = recipient == f.username, onClick = { recipient = f.username }, label = { Text(f.name) })
                }
            }
        }

        Box(
            modifier = Modifier.size(230.dp).pointerInput(recipient) {
                detectTapGestures(
                    onPress = {
                        isTalking = true
                        statusText = "Recording..."
                        val f = File(context.cacheDir, "wt_clip.m4a")
                        try {
                            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
                            else { @Suppress("DEPRECATION") MediaRecorder() }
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
                        } catch (_: Exception) { statusText = "Mic error" }

                        tryAwaitRelease()

                        isTalking = false
                        var b64: String? = null
                        try {
                            recorder?.stop(); recorder?.release(); recorder = null
                            if (f.exists() && f.length() > 0) b64 = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
                        } catch (_: Exception) { recorder?.release(); recorder = null }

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
            if (isTalking) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = primary.copy(alpha = (1f - wavePulse) * 0.45f),
                        radius = 75.dp.toPx() + wavePulse * 40.dp.toPx(),
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = Stroke(width = 4f)
                    )
                }
            }
            Canvas(modifier = Modifier.size(200.dp).rotate(if (isTalking) spin else 0f).scale(if (isTalking) 0.92f else 1f)) {
                val r = size.minDimension / 2.2f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val path = Path()
                for (i in 0..72) {
                    val angle = i * 5.0 * PI / 180.0
                    val rad = r + sin(angle * 12).toFloat() * 10.dp.toPx()
                    val x = cx + cos(angle).toFloat() * rad
                    val y = cy + sin(angle).toFloat() * rad
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color = if (isTalking) primary else container)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Mic, contentDescription = "Hold to Talk", modifier = Modifier.size(46.dp), tint = if (isTalking) Color.White else primary)
                Spacer(Modifier.height(6.dp))
                Text(statusText, fontWeight = FontWeight.Bold, color = if (isTalking) Color.White else MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }

        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Text("Sending to: $recipient", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontWeight = FontWeight.SemiBold)
        }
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
                val isMe = msg.senderUsername.equals(prefs.username, true)
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "${msg.senderName} (@${msg.senderUsername})",
                            fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            modifier = Modifier.clickable { selectedProfile = msg.senderName to msg.senderUsername }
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
                value = draft, onValueChange = { draft = it },
                placeholder = { Text("Message...") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(28.dp)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = {
                val text = draft.trim()
                if (text.isNotEmpty()) {
                    draft = ""
                    messages.add(ChatMessage("local", prefs.displayName, prefs.username, text, ""))
                    scope.launch { api.sendMessage(text) }
                }
            }) {
                Icon(Icons.Rounded.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }

    selectedProfile?.let { (name, user) ->
        AlertDialog(
            onDismissRequest = { selectedProfile = null },
            confirmButton = { TextButton(onClick = { selectedProfile = null }) { Text("Close") } },
            title = { Text(name) }, text = { Text("@$user") }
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
    var showAddFriend by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }

        // Read-only "About Me" Profile Card
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = prefs.displayName.take(1).uppercase().ifBlank { "U" },
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ABOUT ME",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                            letterSpacing = 1.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = prefs.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "@${prefs.username}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = "Username locked",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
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
                    FilterChip(selected = palette == p, onClick = { onPaletteChange(p) }, label = { Text(p.replaceFirstChar { it.uppercase() }) })
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Friends (${friends.size})", fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { showAddFriend = true }) { Icon(Icons.Rounded.Add, contentDescription = "Add friend") }
            }
        }
        items(friends) { f ->
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(f.name, fontWeight = FontWeight.Bold)
                    Text("@${f.username}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (showAddFriend) {
        var fUser by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        var checking by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddFriend = false },
            title = { Text("Add Friend") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fUser,
                        onValueChange = { fUser = it.lowercase().replace(" ", ""); errorMsg = null },
                        label = { Text("Friend's Username") },
                        singleLine = true
                    )
                    errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                Button(enabled = !checking, onClick = {
                    val clean = fUser.lowercase().trim().removePrefix("@")
                    if (clean.isBlank()) return@Button
                    checking = true
                    errorMsg = null
                    scope.launch {
                        val found = api.findProfileByUsername(clean)
                        checking = false
                        if (found == null) {
                            errorMsg = "User @$clean does not exist."
                        } else if (friends.any { it.username.equals(found.username, true) }) {
                            errorMsg = "@${found.username} is already your friend."
                        } else {
                            friends.add(found)
                            api.addFriend(found.name, found.username)
                            showAddFriend = false
                        }
                    }
                }) { Text(if (checking) "Checking..." else "Add") }
            },
            dismissButton = { TextButton(onClick = { showAddFriend = false }) { Text("Cancel") } }
        )
    }
}
