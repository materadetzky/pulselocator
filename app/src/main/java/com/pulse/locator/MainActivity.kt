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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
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

private const val MAX_WALKIE_SECONDS = 15

private fun tr(lang: String, en: String, hu: String): String = if (lang == "hu") hu else en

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
            var language by remember { mutableStateOf(prefs.language) }
            var setupDone by remember { mutableStateOf(prefs.isSetupDone) }
            var showIntro by remember { mutableStateOf(true) }

            PulseExpressiveTheme(palette = palette, darkMode = darkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (!setupDone) {
                        SetupScreen(
                            api = api,
                            language = language,
                            onLanguageChange = {
                                language = it
                                prefs.language = it
                            },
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
                                language = language,
                                onPaletteChange = {
                                    palette = it
                                    prefs.themePalette = it
                                },
                                onDarkModeChange = {
                                    darkMode = it
                                    prefs.darkMode = it
                                },
                                onLanguageChange = {
                                    language = it
                                    prefs.language = it
                                    startLocatorService()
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

/**
 * Official Material 3 Expressive inspired tonal palettes (Lavender, Sage, Peach, Ocean)
 * with high-contrast expressive primary/tertiary accents and soft surface containers.
 */
@Composable
fun PulseExpressiveTheme(palette: String, darkMode: Boolean, content: @Composable () -> Unit) {
    val scheme = when (palette) {
        "sage" -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFF93E2B5), onPrimary = Color(0xFF00391F),
                primaryContainer = Color(0xFF145335), onPrimaryContainer = Color(0xFFB6F7CE),
                secondary = Color(0xFFB5CCBC), secondaryContainer = Color(0xFF283A2F),
                tertiary = Color(0xFFFFB4A8), tertiaryContainer = Color(0xFF6B2D24),
                background = Color(0xFF0E1511), surface = Color(0xFF161F1A), surfaceVariant = Color(0xFF233028),
                surfaceContainerLowest = Color(0xFF090F0C), surfaceContainerLow = Color(0xFF121A15),
                surfaceContainer = Color(0xFF18221C), surfaceContainerHigh = Color(0xFF202C25),
                surfaceContainerHighest = Color(0xFF2B3830)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF206A4A), onPrimary = Color.White,
                primaryContainer = Color(0xFFA7F4C6), onPrimaryContainer = Color(0xFF002111),
                secondary = Color(0xFF4D6356), secondaryContainer = Color(0xFFD0E8D7),
                tertiary = Color(0xFFD95B4A), tertiaryContainer = Color(0xFFFFDAD4),
                background = Color(0xFFF3FBF5), surface = Color(0xFFE7F2EA), surfaceVariant = Color(0xFFD7E6DC),
                surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEDF6F0),
                surfaceContainer = Color(0xFFE4EFE7), surfaceContainerHigh = Color(0xFFDCE9E0),
                surfaceContainerHighest = Color(0xFFD3E2D8)
            )
        }
        "peach" -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFFFFB59D), onPrimary = Color(0xFF5A1D06),
                primaryContainer = Color(0xFF7D3418), onPrimaryContainer = Color(0xFFFFDBCF),
                secondary = Color(0xFFE7BDB0), secondaryContainer = Color(0xFF422C25),
                tertiary = Color(0xFFDEC56E), tertiaryContainer = Color(0xFF554500),
                background = Color(0xFF19110E), surface = Color(0xFF221815), surfaceVariant = Color(0xFF332622),
                surfaceContainerLowest = Color(0xFF120C0A), surfaceContainerLow = Color(0xFF1D1411),
                surfaceContainer = Color(0xFF251B18), surfaceContainerHigh = Color(0xFF302420),
                surfaceContainerHighest = Color(0xFF3C2E29)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFC24D2C), onPrimary = Color.White,
                primaryContainer = Color(0xFFFFDAD0), onPrimaryContainer = Color(0xFF3B0E00),
                secondary = Color(0xFF77574C), secondaryContainer = Color(0xFFFFDBD0),
                tertiary = Color(0xFF6E5D0E), tertiaryContainer = Color(0xFFF9E287),
                background = Color(0xFFFFF6F3), surface = Color(0xFFFCEBE5), surfaceVariant = Color(0xFFF0DCD5),
                surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFF1EC),
                surfaceContainer = Color(0xFFF8E7E1), surfaceContainerHigh = Color(0xFFF2DDD6),
                surfaceContainerHighest = Color(0xFFECD4CB)
            )
        }
        "ocean" -> if (darkMode) {
            darkColorScheme(
                primary = Color(0xFF64D3FF), onPrimary = Color(0xFF003547),
                primaryContainer = Color(0xFF004D65), onPrimaryContainer = Color(0xFFC0EAFF),
                secondary = Color(0xFFB3CAD5), secondaryContainer = Color(0xFF24343D),
                tertiary = Color(0xFFD0BCFF), tertiaryContainer = Color(0xFF4F378B),
                background = Color(0xFF0C1418), surface = Color(0xFF141E23), surfaceVariant = Color(0xFF202E35),
                surfaceContainerLowest = Color(0xFF080E11), surfaceContainerLow = Color(0xFF10191E),
                surfaceContainer = Color(0xFF172228), surfaceContainerHigh = Color(0xFF1E2B32),
                surfaceContainerHighest = Color(0xFF27363E)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF006A8E), onPrimary = Color.White,
                primaryContainer = Color(0xFFBEE9FF), onPrimaryContainer = Color(0xFF001F2B),
                secondary = Color(0xFF4C616B), secondaryContainer = Color(0xFFCFE6F2),
                tertiary = Color(0xFF6750A4), tertiaryContainer = Color(0xFFEADDFF),
                background = Color(0xFFF2F9FD), surface = Color(0xFFE6F2F8), surfaceVariant = Color(0xFFD5E5EE),
                surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFECF5FA),
                surfaceContainer = Color(0xFFE2EEF5), surfaceContainerHigh = Color(0xFFD9E7EF),
                surfaceContainerHighest = Color(0xFFCFE0EA)
            )
        }
        else -> if (darkMode) { // M3 Expressive Signature Lavender (default!)
            darkColorScheme(
                primary = Color(0xFFD2BCFF), onPrimary = Color(0xFF391E72),
                primaryContainer = Color(0xFF50388A), onPrimaryContainer = Color(0xFFEBDCFF),
                secondary = Color(0xFFCDC2DC), secondaryContainer = Color(0xFF362E44),
                tertiary = Color(0xFFFFB2BE), tertiaryContainer = Color(0xFF7D2A3C),
                background = Color(0xFF14121A), surface = Color(0xFF1E1A26), surfaceVariant = Color(0xFF2C2636),
                surfaceContainerLowest = Color(0xFF0E0C12), surfaceContainerLow = Color(0xFF181520),
                surfaceContainer = Color(0xFF211D2B), surfaceContainerHigh = Color(0xFF2B2637),
                surfaceContainerHighest = Color(0xFF363044)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF6750A4), onPrimary = Color.White,
                primaryContainer = Color(0xFFEADDFF), onPrimaryContainer = Color(0xFF21005D),
                secondary = Color(0xFF625B71), secondaryContainer = Color(0xFFE8DEF8),
                tertiary = Color(0xFFEF7C8E), tertiaryContainer = Color(0xFFFFD9DF),
                background = Color(0xFFF7F2FF), surface = Color(0xFFEDE6F8), surfaceVariant = Color(0xFFE2D8F2),
                surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3ECFC),
                surfaceContainer = Color(0xFFECE3F7), surfaceContainerHigh = Color(0xFFE5DAF2),
                surfaceContainerHighest = Color(0xFFDDD0EC)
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
        launch { scale.animateTo(1f, spring(dampingRatio = 0.50f, stiffness = 210f)) }
        launch { ringRotation.animateTo(0f, tween(1300, easing = FastOutSlowInEasing)) }
        launch {
            needleRotation.animateTo(20f, tween(850, easing = FastOutSlowInEasing))
            needleRotation.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 360f))
        }
        launch { delay(220L); wave1.animateTo(1f, tween(1050, easing = LinearEasing)) }
        launch { delay(460L); wave2.animateTo(1f, tween(1050, easing = LinearEasing)) }
        launch { delay(700L); wave3.animateTo(1f, tween(1050, easing = LinearEasing)) }
        launch { delay(850L); titleAlpha.animateTo(1f, tween(450)) }
        delay(2150L)
        overlayAlpha.animateTo(0f, tween(360))
        onFinished()
    }

    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val bg = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier.fillMaxSize().alpha(overlayAlpha.value).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(340.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            listOf(wave1.value, wave2.value, wave3.value).forEach { progress ->
                if (progress > 0f && progress < 1f) {
                    drawCircle(
                        color = primary.copy(alpha = (1f - progress) * 0.45f),
                        radius = 42.dp.toPx() + progress * 125.dp.toPx(),
                        center = c,
                        style = Stroke(width = 5f)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(190.dp).scale(scale.value), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize().rotate(ringRotation.value)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension / 2.25f
                    val path = Path()
                    for (i in 0..72) {
                        val angle = i * 5.0 * PI / 180.0
                        val rad = r + sin(angle * 12).toFloat() * 9.dp.toPx()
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
                        moveTo(cx, cy - 50.dp.toPx()); lineTo(cx - 14.dp.toPx(), cy)
                        lineTo(cx, cy - 6.dp.toPx()); lineTo(cx + 14.dp.toPx(), cy); close()
                    }
                    val south = Path().apply {
                        moveTo(cx, cy + 50.dp.toPx()); lineTo(cx - 14.dp.toPx(), cy)
                        lineTo(cx, cy + 6.dp.toPx()); lineTo(cx + 14.dp.toPx(), cy); close()
                    }
                    drawPath(north, color = primary)
                    drawPath(south, color = primary.copy(alpha = 0.4f))
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = primary, radius = 3.dp.toPx(), center = Offset(cx, cy))
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Pulse",
                modifier = Modifier.alpha(titleAlpha.value),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
                color = primary
            )
        }
    }
}

@Composable
fun SetupScreen(
    api: SupabaseApi,
    language: String,
    onLanguageChange: (String) -> Unit,
    onFinished: () -> Unit
) {
    var isLoginMode by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            // Connected pill language selector
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("en" to "ENG", "hu" to "HUN").forEach { (code, label) ->
                        val active = language == code
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(28.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { onLanguageChange(code) }
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            Text(
                                label,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                if (isLoginMode) tr(language, "Welcome back", "Üdv újra")
                else tr(language, "Pulse", "Pulse"),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (isLoginMode) tr(language, "Sign in with your account to sync friends & GPS.", "Lépj be a fiókoddal a barátok és a GPS szinkronizálásához.")
                else tr(language, "Expressive live locator, voice & chat.", "Élő helymegosztás, adóvevő és csevegés."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(22.dp))

            Card(
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // M3 Expressive Connected Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(4.dp)
                    ) {
                        val tabs = listOf(
                            false to tr(language, "Create Account", "Regisztráció"),
                            true to tr(language, "Log In", "Belépés")
                        )
                        tabs.forEach { (login, label) ->
                            val selected = isLoginMode == login
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .clickable { isLoginMode = login; errorMsg = null }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (!isLoginMode) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; errorMsg = null },
                            label = { Text(tr(language, "Your Name", "Neved")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp)
                        )
                    }
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.lowercase().replace(" ", ""); errorMsg = null },
                        label = { Text(tr(language, "Username (no @)", "Felhasználónév (@ nélkül)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp)
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null },
                        label = { Text(tr(language, "Password", "Jelszó")) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp)
                    )
                    errorMsg?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(4.dp))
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
                                if (result.success) onFinished() else errorMsg = result.error
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Text(
                            when {
                                loading -> tr(language, "Please wait...", "Kérlek várj...")
                                isLoginMode -> tr(language, "Log In", "Belépés")
                                else -> tr(language, "Get Started", "Kezdés")
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating M3 Expressive Dock Toolbar with a distinct rounded-square action accent button on the side.
 */
@Composable
fun MainApp(
    prefs: PrefsManager,
    api: SupabaseApi,
    palette: String,
    darkMode: Boolean,
    language: String,
    onPaletteChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onLanguageChange: (String) -> Unit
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
            if (remoteLocs.isNotEmpty() && remoteLocs != locations.toList()) {
                locations.clear()
                locations.addAll(remoteLocs)
            }
            val remoteMsgs = api.fetchMessages()
            if (remoteMsgs.isNotEmpty() && remoteMsgs != messages.toList()) {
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // M3 Expressive Floating Pill Dock
                Surface(
                    shape = RoundedCornerShape(36.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 6.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val tabs = listOf(
                            Triple(0, tr(language, "Map", "Térkép"), Icons.Rounded.LocationOn),
                            Triple(1, tr(language, "Talk", "Beszéd"), Icons.Rounded.Mic),
                            Triple(2, tr(language, "Chat", "Chat"), Icons.Rounded.ChatBubble),
                            Triple(3, tr(language, "Me", "Én"), Icons.Rounded.Settings)
                        )
                        tabs.forEach { (idx, label, icon) ->
                            val active = selectedTab == idx
                            val pillColor by animateColorAsState(
                                targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                                label = "dockPill"
                            )
                            val iconTint by animateColorAsState(
                                targetValue = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                                label = "dockTint"
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(pillColor)
                                    .clickable { selectedTab = idx }
                                    .padding(horizontal = if (active) 16.dp else 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(21.dp))
                                AnimatedVisibility(
                                    visible = active,
                                    enter = expandHorizontally(tween(160, easing = FastOutSlowInEasing)) + fadeIn(tween(140)),
                                    exit = shrinkHorizontally(tween(130, easing = FastOutSlowInEasing)) + fadeOut(tween(100))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            label,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // M3 Expressive Detached Squircle Quick-Status Toggle Button
                val isOnline = status == "online"
                val quickBg by animateColorAsState(
                    if (isOnline) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    tween(200),
                    label = "quickBg"
                )
                val quickTint by animateColorAsState(
                    if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onTertiaryContainer,
                    tween(200),
                    label = "quickTint"
                )
                val cornerRadius by animateDpAsState(
                    if (isOnline) 18.dp else 28.dp,
                    spring(dampingRatio = 0.6f, stiffness = 320f),
                    label = "quickCorner"
                )
                Surface(
                    shape = RoundedCornerShape(cornerRadius),
                    color = quickBg,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(54.dp)
                        .clickable {
                            val newStatus = if (isOnline) "invisible" else "online"
                            status = newStatus
                            prefs.status = newStatus
                            scope.launch {
                                api.updateStatus(newStatus)
                                if (newStatus == "online" && prefs.hasLocation) {
                                    api.pushLocation(prefs.lastLat, prefs.lastLng, "online")
                                }
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isOnline) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Toggle Online/Invisible",
                            tint = quickTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            val mapAlpha by animateFloatAsState(if (selectedTab == 0) 1f else 0f, tween(160, easing = FastOutSlowInEasing), label = "mapAlpha")
            val talkAlpha by animateFloatAsState(if (selectedTab == 1) 1f else 0f, tween(160, easing = FastOutSlowInEasing), label = "talkAlpha")
            val chatAlpha by animateFloatAsState(if (selectedTab == 2) 1f else 0f, tween(160, easing = FastOutSlowInEasing), label = "chatAlpha")
            val settingsAlpha by animateFloatAsState(if (selectedTab == 3) 1f else 0f, tween(160, easing = FastOutSlowInEasing), label = "settingsAlpha")

            Box(
                modifier = Modifier.fillMaxSize().zIndex(if (selectedTab == 0) 1f else 0f).graphicsLayer { alpha = mapAlpha }
            ) {
                RealOsmMapTab(
                    prefs = prefs,
                    status = status,
                    language = language,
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
            }

            if (selectedTab == 1 || talkAlpha > 0f) {
                Box(
                    modifier = Modifier.fillMaxSize().zIndex(if (selectedTab == 1) 1f else 0f)
                        .graphicsLayer { alpha = talkAlpha; translationX = (1f - talkAlpha) * 20f }
                ) {
                    TalkTab(api = api, language = language, friends = friends)
                }
            }

            if (selectedTab == 2 || chatAlpha > 0f) {
                Box(
                    modifier = Modifier.fillMaxSize().zIndex(if (selectedTab == 2) 1f else 0f)
                        .graphicsLayer { alpha = chatAlpha; translationX = (1f - chatAlpha) * 20f }
                ) {
                    ChatTab(api = api, prefs = prefs, language = language, friends = friends, messages = messages)
                }
            }

            if (selectedTab == 3 || settingsAlpha > 0f) {
                Box(
                    modifier = Modifier.fillMaxSize().zIndex(if (selectedTab == 3) 1f else 0f)
                        .graphicsLayer { alpha = settingsAlpha; translationX = (1f - settingsAlpha) * 20f }
                ) {
                    SettingsTab(
                        prefs = prefs,
                        api = api,
                        friends = friends,
                        palette = palette,
                        darkMode = darkMode,
                        language = language,
                        onPaletteChange = onPaletteChange,
                        onDarkModeChange = onDarkModeChange,
                        onLanguageChange = onLanguageChange
                    )
                }
            }
        }
    }
}

private fun makeColorCircleDrawable(colorInt: Int, sizePx: Int = 58): GradientDrawable {
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(colorInt)
        setStroke(8, android.graphics.Color.WHITE)
        setSize(sizePx, sizePx)
    }
}

private fun colorForUsername(username: String): Int {
    val palette = listOf(
        android.graphics.Color.parseColor("#E53935"),
        android.graphics.Color.parseColor("#8E24AA"),
        android.graphics.Color.parseColor("#1E88E5"),
        android.graphics.Color.parseColor("#FB8C00"),
        android.graphics.Color.parseColor("#00897B"),
        android.graphics.Color.parseColor("#D81B60"),
        android.graphics.Color.parseColor("#FDD835")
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
    language: String,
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
    val visibleLocations = locations.filter { it.username.lowercase() in friendUsernames }
    val onlineCount = visibleLocations.count { it.status == "online" }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { mv ->
                mv.overlays.clear()

                if (prefs.hasLocation) {
                    val myColor = if (status == "online") {
                        android.graphics.Color.parseColor("#6750A4")
                    } else {
                        android.graphics.Color.parseColor("#757575")
                    }
                    val meMarker = Marker(mv).apply {
                        position = GeoPoint(prefs.lastLat, prefs.lastLng)
                        icon = makeColorCircleDrawable(myColor, 62)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        title = if (status == "online") {
                            "${prefs.displayName} (${tr(language, "You", "Te")})"
                        } else {
                            "${prefs.displayName} (${tr(language, "Invisible", "Láthatatlan")})"
                        }
                    }
                    mv.overlays.add(meMarker)
                }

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
                            "${loc.displayName} (@${loc.username}) — ${tr(language, "Offline", "Offline")}"
                        }
                    }
                    mv.overlays.add(fm)
                }
                mv.invalidate()
            }
        )

        // M3 Expressive Floating Top Bar
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 4.dp,
                    modifier = Modifier.clickable { menuExpanded = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (status == "online") Color(0xFF2E9E5B) else Color(0xFF9E9E9E))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (status == "online") "Online" else tr(language, "Invisible", "Láthatatlan"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(tr(language, "Online (Sharing GPS)", "Online (GPS megosztás)")) },
                        onClick = { onStatusChange("online"); menuExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text(tr(language, "Invisible (Hidden from friends)", "Láthatatlan (Elrejtve)")) },
                        onClick = { onStatusChange("invisible"); menuExpanded = false }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 4.dp
            ) {
                Text(
                    tr(language, "$onlineCount active", "$onlineCount aktív"),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        // M3 Expressive Squircle Recenter Button
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .size(56.dp)
                .clickable {
                    val gp = getFreshLastLocation(context, prefs)
                    if (gp != null) {
                        mapView.controller.animateTo(gp, 16.0, 500L)
                    }
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.MyLocation,
                    contentDescription = tr(language, "Center on my location", "Ugrás a helyzetemre"),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

/**
 * M3 Expressive Walkie-Talkie with giant tabular countdown, wavy progress ring,
 * rotating scalloped shape, and 15-second auto-send cap.
 */
@Composable
fun TalkTab(api: SupabaseApi, language: String, friends: List<Friend>) {
    val context = LocalContext.current
    var recipient by remember { mutableStateOf("ALL") }
    var isTalking by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(MAX_WALKIE_SECONDS) }
    var statusText by remember { mutableStateOf(tr(language, "Hold to Talk", "Tartsd lenyomva")) }
    val scope = rememberCoroutineScope()
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var timerJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(language, isTalking) {
        if (!isTalking) {
            statusText = tr(language, "Hold to Talk", "Tartsd lenyomva")
        }
    }

    fun finishAndSend(file: File, recipientUser: String) {
        if (!isTalking) return
        isTalking = false
        timerJob?.cancel()
        timerJob = null
        var b64: String? = null
        try {
            recorder?.stop()
            recorder?.release()
            recorder = null
            if (file.exists() && file.length() > 0) {
                b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            }
        } catch (_: Exception) {
            recorder?.release()
            recorder = null
        }

        statusText = if (b64 != null) tr(language, "Sent!", "Elküldve!") else tr(language, "Hold to Talk", "Tartsd lenyomva")
        secondsLeft = MAX_WALKIE_SECONDS
        scope.launch {
            if (b64 != null) api.sendWalkieEvent(recipientUser, b64)
            delay(900L)
            if (!isTalking) statusText = tr(language, "Hold to Talk", "Tartsd lenyomva")
        }
    }

    val infinite = rememberInfiniteTransition(label = "wt")
    val spin by infinite.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "wave"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                tr(language, "Walkie-Talkie", "Adóvevő"),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr(language, "Hold to record · max ${MAX_WALKIE_SECONDS}s auto-send", "Tartsd nyomva · max ${MAX_WALKIE_SECONDS} mp"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val allSelected = recipient == "ALL"
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.clickable { recipient = "ALL" }
                ) {
                    Text(
                        tr(language, "All Friends", "Mindenki"),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        fontWeight = FontWeight.Bold,
                        color = if (allSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
                friends.forEach { f ->
                    val sel = recipient == f.username
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.clickable { recipient = f.username }
                    ) {
                        Text(
                            f.name,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            fontWeight = FontWeight.Bold,
                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Giant Expressive Timer Display (inspired by M3 Expressive Clock/Timer)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "00:${secondsLeft.toString().padStart(2, '0')}",
                fontSize = 54.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp,
                color = if (isTalking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f)
            )
            Spacer(Modifier.height(12.dp))

            // 3-layer expressive scalloped button
            Box(
                modifier = Modifier
                    .size(230.dp)
                    .pointerInput(recipient, language) {
                        detectTapGestures(
                            onPress = {
                                val f = File(context.cacheDir, "wt_clip.m4a")
                                isTalking = true
                                secondsLeft = MAX_WALKIE_SECONDS
                                statusText = tr(language, "Recording", "Felvétel")
                                try {
                                    val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
                                    else { @Suppress("DEPRECATION") MediaRecorder() }
                                    r.apply {
                                        setAudioSource(MediaRecorder.AudioSource.MIC)
                                        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                        setAudioEncodingBitRate(32000)
                                        setAudioSamplingRate(16000)
                                        setMaxDuration(MAX_WALKIE_SECONDS * 1000)
                                        setOutputFile(f.absolutePath)
                                        setOnInfoListener { _, what, _ ->
                                            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                                                finishAndSend(f, recipient)
                                            }
                                        }
                                        prepare()
                                        start()
                                    }
                                    recorder = r
                                } catch (_: Exception) {
                                    statusText = tr(language, "Mic error", "Mikrofon hiba")
                                }

                                timerJob?.cancel()
                                timerJob = scope.launch {
                                    for (sec in MAX_WALKIE_SECONDS downTo 1) {
                                        if (!isTalking) break
                                        secondsLeft = sec
                                        delay(1000L)
                                    }
                                    if (isTalking) finishAndSend(f, recipient)
                                }

                                tryAwaitRelease()
                                finishAndSend(f, recipient)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val primary = MaterialTheme.colorScheme.primary
                val container = MaterialTheme.colorScheme.primaryContainer
                val tertiary = MaterialTheme.colorScheme.tertiary

                if (isTalking) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = tertiary.copy(alpha = (1f - wavePhase) * 0.5f),
                            radius = 82.dp.toPx() + wavePhase * 36.dp.toPx(),
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = Stroke(width = 6f)
                        )
                    }
                }

                Canvas(
                    modifier = Modifier
                        .size(204.dp)
                        .rotate(if (isTalking) spin else 0f)
                        .scale(if (isTalking) 0.94f else 1f)
                ) {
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
                    Icon(
                        Icons.Rounded.Mic,
                        contentDescription = "Hold to Talk",
                        modifier = Modifier.size(48.dp),
                        tint = if (isTalking) MaterialTheme.colorScheme.onPrimary else primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        statusText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (isTalking) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Expressive bottom wavy bar when talking + target pill
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isTalking) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
                )
                val targetLabel = if (recipient == "ALL") tr(language, "All Friends", "Mindenki") else "@$recipient"
                Text(
                    tr(language, "Channel: $targetLabel", "Csatorna: $targetLabel"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

/**
 * M3 Expressive Chat screen with clustered avatar header, colorful asymmetric bubbles,
 * and smooth preserved scroll state.
 */
@Composable
fun ChatTab(
    api: SupabaseApi,
    prefs: PrefsManager,
    language: String,
    friends: List<Friend>,
    messages: MutableList<ChatMessage>
) {
    var draft by remember { mutableStateOf("") }
    var selectedProfile by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        // M3 Expressive Clustered Group Header
        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-10).dp), verticalAlignment = Alignment.CenterVertically) {
                val previewUsers = (listOf(Friend(prefs.displayName, prefs.username)) + friends).take(4)
                previewUsers.forEachIndexed { idx, user ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                            .background(Color(colorForUsername(user.username))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            user.name.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                tr(language, "Group Chat", "Csoportos csevegés"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            items(
                items = messages,
                key = { msg -> msg.id.ifBlank { "${msg.senderUsername}_${msg.createdAt}_${msg.body}" } }
            ) { msg ->
                val isMe = msg.senderUsername.equals(prefs.username, true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (!isMe) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(colorForUsername(msg.senderUsername)))
                                .clickable { selectedProfile = msg.senderName to msg.senderUsername },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                msg.senderName.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }

                    Surface(
                        shape = if (isMe) {
                            RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 6.dp)
                        } else {
                            RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 24.dp)
                        },
                        color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = if (isMe) 0.dp else 1.dp
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            if (!isMe) {
                                Text(
                                    msg.senderName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { selectedProfile = msg.senderName to msg.senderUsername }
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            Text(
                                msg.body,
                                color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Floating Expressive Pill Composer
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(tr(language, "Message...", "Üzenet...")) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(46.dp)
                        .clickable {
                            val text = draft.trim()
                            if (text.isNotEmpty()) {
                                draft = ""
                                messages.add(
                                    ChatMessage(
                                        id = "local_${System.currentTimeMillis()}",
                                        senderName = prefs.displayName,
                                        senderUsername = prefs.username,
                                        body = text,
                                        createdAt = ""
                                    )
                                )
                                scope.launch {
                                    if (messages.isNotEmpty()) {
                                        listState.animateScrollToItem(messages.lastIndex)
                                    }
                                    api.sendMessage(text)
                                }
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Send,
                            contentDescription = tr(language, "Send", "Küldés"),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    selectedProfile?.let { (name, user) ->
        AlertDialog(
            onDismissRequest = { selectedProfile = null },
            confirmButton = {
                TextButton(onClick = { selectedProfile = null }) { Text(tr(language, "Close", "Bezárás")) }
            },
            title = { Text(name, fontWeight = FontWeight.Bold) },
            text = { Text("@$user") }
        )
    }
}

/**
 * M3 Expressive Settings & "About Me" screen with grouped surface cards,
 * expressive color swatches, ENG/HUN selector, and Add/Remove Friends.
 */
@Composable
fun SettingsTab(
    prefs: PrefsManager,
    api: SupabaseApi,
    friends: MutableList<Friend>,
    palette: String,
    darkMode: Boolean,
    language: String,
    onPaletteChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onLanguageChange: (String) -> Unit
) {
    var showAddFriend by remember { mutableStateOf(false) }
    var friendToRemove by remember { mutableStateOf<Friend?>(null) }
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp)
    ) {
        item {
            Text(
                tr(language, "Settings", "Beállítások"),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp
            )
        }

        // Read-only "About Me" Expressive Hero Card
        item {
            Card(
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = prefs.displayName.take(1).uppercase().ifBlank { "U" },
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(language, "ABOUT ME", "RÓLAM"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                            letterSpacing = 1.2.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = prefs.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "@${prefs.username}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.75f)
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = tr(language, "Username locked", "Felhasználónév zárolva"),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Grouped Expressive Preferences Card
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Language Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(tr(language, "Language", "Nyelv"), fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                listOf("en" to "ENG", "hu" to "HUN").forEach { (code, label) ->
                                    val active = language == code
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                            .clickable { onLanguageChange(code) }
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            label,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Dark Mode Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr(language, "Dark Mode", "Sötét mód"), fontWeight = FontWeight.Bold)
                        Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
                    }

                    // Theme Swatches
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr(language, "Theme Color", "Témaszín"), fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val swatches = listOf(
                                Triple("lavender", "Lavender", Color(0xFF6750A4)),
                                Triple("sage", "Sage", Color(0xFF206A4A)),
                                Triple("peach", "Peach", Color(0xFFC24D2C)),
                                Triple("ocean", "Ocean", Color(0xFF006A8E))
                            )
                            swatches.forEach { (id, _, color) ->
                                val selected = palette == id
                                val radius by animateDpAsState(if (selected) 16.dp else 24.dp, label = "swatchR")
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(radius))
                                        .background(color)
                                        .border(
                                            width = if (selected) 3.dp else 0.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                            shape = RoundedCornerShape(radius)
                                        )
                                        .clickable { onPaletteChange(id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Friends Header + Add Button (M3 Expressive Coral-tinted button)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr(language, "Friends (${friends.size})", "Barátok (${friends.size})"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Button(
                    onClick = { showAddFriend = true },
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr(language, "Add", "Hozzáadás"), fontWeight = FontWeight.Bold)
                }
            }
        }

        items(friends, key = { it.username }) { f ->
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(colorForUsername(f.username))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                f.name.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(f.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("@${f.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { friendToRemove = f }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = tr(language, "Remove friend", "Barát törlése"),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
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
            shape = RoundedCornerShape(28.dp),
            title = { Text(tr(language, "Add Friend", "Barát hozzáadása"), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fUser,
                        onValueChange = { fUser = it.lowercase().replace(" ", ""); errorMsg = null },
                        label = { Text(tr(language, "Friend's Username", "Barát felhasználóneve")) },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp)
                    )
                    errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                Button(
                    enabled = !checking,
                    shape = RoundedCornerShape(20.dp),
                    onClick = {
                        val clean = fUser.lowercase().trim().removePrefix("@")
                        if (clean.isBlank()) return@Button
                        checking = true
                        errorMsg = null
                        scope.launch {
                            val found = api.findProfileByUsername(clean)
                            checking = false
                            if (found == null) {
                                errorMsg = tr(language, "User @$clean does not exist.", "A(z) @$clean felhasználó nem létezik.")
                            } else if (friends.any { it.username.equals(found.username, true) }) {
                                errorMsg = tr(language, "@${found.username} is already your friend.", "@${found.username} már a barátod.")
                            } else {
                                friends.add(found)
                                api.addFriend(found.name, found.username)
                                showAddFriend = false
                            }
                        }
                    }
                ) {
                    Text(if (checking) tr(language, "Checking...", "Ellenőrzés...") else tr(language, "Add", "Hozzáadás"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFriend = false }) { Text(tr(language, "Cancel", "Mégse")) }
            }
        )
    }

    friendToRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { friendToRemove = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text(tr(language, "Remove Friend", "Barát törlése"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    tr(
                        language,
                        "Remove ${target.name} (@${target.username}) from your friends list?",
                        "Biztosan törlöd ${target.name} (@${target.username}) profilját a barátlistádról?"
                    )
                )
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        friends.removeAll { it.username.equals(target.username, true) }
                        friendToRemove = null
                        scope.launch { api.removeFriend(target.username) }
                    }
                ) {
                    Text(tr(language, "Remove", "Törlés"))
                }
            },
            dismissButton = {
                TextButton(onClick = { friendToRemove = null }) {
                    Text(tr(language, "Cancel", "Mégse"))
                }
            }
        )
    }
}
