package com.example.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.theme.AuraGold
import com.example.ui.theme.AuraDarkPurple
import com.example.ui.theme.AuraLightPeach
import com.example.ui.theme.AuraTextDark
import com.example.ui.theme.AuraDuskBackground
import com.example.ui.theme.AuraDawnBackground
import com.example.ui.theme.AuraCardDark
import com.example.ui.theme.AuraCardLight
import com.example.viewmodel.AuraViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

// Inline numeric text field — taps to edit any value within range
@Composable
fun BasicTextFieldNumeric(
    value: Int,
    onValueChange: (Int) -> Unit,
    textColor: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    width: androidx.compose.ui.unit.Dp
) {
    var text by remember(value) { mutableStateOf(String.format("%02d", value)) }
    androidx.compose.foundation.text.BasicTextField(
        value = text,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(2)
            text = digits
            digits.toIntOrNull()?.let(onValueChange)
        },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        ),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(textColor),
        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp)
    )
}

// Onboarding step-3 payload deferred through perm request
data class OnboardingPayload(
    val name: String,
    val cats: List<String>,
    val hour: Int,
    val minute: Int
)

// Returns true if POST_NOTIFICATIONS granted (or pre-Tiramisu, where it's auto-granted)
fun checkNotifPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        androidx.core.app.ActivityCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    } else {
        androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}

// Android 12+ exact-alarm permission state (auto-granted < S)
fun checkExactAlarmPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        am.canScheduleExactAlarms()
    } else true
}

fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val i = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(i)
        } catch (_: Throwable) {
            val fallback = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(fallback)
        }
    }
}

// Pick black or white text based on background luminance (WCAG-style threshold).
fun contrastTextOn(bg: Color): Color {
    val lum = 0.299 * bg.red + 0.587 * bg.green + 0.114 * bg.blue
    return if (lum > 0.6) Color(0xFF1A1333) else Color.White
}

// Utility to parse hex colors securely to Compose Color objects
fun parseHexColor(hex: String): Color {
    return try {
        val clean = hex.removePrefix("#")
        val parsed = clean.toLong(16)
        if (clean.length == 6) {
            Color(0xFF000000 or parsed)
        } else {
            Color(parsed)
        }
    } catch (e: Exception) {
        Color(0xFF4A2C6D) // solid fallback purple
    }
}

@Composable
fun AuraApp(viewModel: AuraViewModel) {
    val context = LocalContext.current
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val theme by viewModel.currentTheme.collectAsStateWithLifecycle()
    val testNotification by viewModel.testNotification.collectAsStateWithLifecycle()

    val backgroundColors = if (theme == "Dusk") {
        listOf(Color(0xFF1A1333), Color(0xFF2D1B4E), Color(0xFF4A2C6D))
    } else {
        listOf(Color(0xFFFDF7F2), Color(0xFFFCE6ED), Color(0xFFF3E7FA))
    }

    val dynamicTextColor = if (theme == "Dusk") Color.White else Color(0xFF281943)
    val dynamicSubColor = if (theme == "Dusk") Color.White.copy(alpha = 0.7f) else Color(0xFF281943).copy(alpha = 0.7f)

    // Trigger haptics helper
    val triggerHaptics: () -> Unit = {
        if (viewModel.hapticsEnabled.value) {
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                @Suppress("DEPRECATION")
                vibrator?.vibrate(40)
            } catch (e: Exception) {
                android.util.Log.e("AuraUi", "Haptics not available or failed: ${e.message}")
            }
        }
    }

    // Drifting decorative background orbs
    val infiniteTransition = rememberInfiniteTransition(label = "orbs")
    val orbX1 by infiniteTransition.animateFloat(
        initialValue = -100f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(22000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbX1"
    )
    val orbY1 by infiniteTransition.animateFloat(
        initialValue = 100f,
        targetValue = 1500f,
        animationSpec = infiniteRepeatable(
            animation = tween(26000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbY1"
    )
    val orbX2 by infiniteTransition.animateFloat(
        initialValue = 700f,
        targetValue = -200f,
        animationSpec = infiniteRepeatable(
            animation = tween(30000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbX2"
    )
    val orbY2 by infiniteTransition.animateFloat(
        initialValue = 1200f,
        targetValue = -100f,
        animationSpec = infiniteRepeatable(
            animation = tween(24000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbY2"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(backgroundColors))
    ) {
        // Render blurring floating orbs for rich visual texture
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = if (theme == "Dusk") Color(0xFFE8C97A).copy(alpha = 0.12f) else Color(0xFFFFB2C5).copy(alpha = 0.22f),
                radius = 450f,
                center = Offset(orbX1, orbY1)
            )
            drawCircle(
                color = if (theme == "Dusk") Color(0xFF9C4FFF).copy(alpha = 0.15f) else Color(0xFFDED2F9).copy(alpha = 0.3f),
                radius = 550f,
                center = Offset(orbX2, orbY2)
            )
        }

        // Overlay blur layer to create smooth glassmorphic aesthetic
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blur(80.dp)
        )

        // Snackbar host for one-shot events (e.g. "Saved to today's streak")
        val snackbarHostState = remember { SnackbarHostState() }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            viewModel.events.collect { msg ->
                snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
            }
        }

        // Screen routing content with bottom navigation bar wrapper
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.navigationBars,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (currentRoute != "onboarding") {
                    BottomNav(
                        currentRoute = currentRoute,
                        onClick = { route ->
                            triggerHaptics()
                            viewModel.currentRoute.value = route
                        },
                        textColor = dynamicTextColor,
                        subColor = dynamicSubColor
                    )
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when (currentRoute) {
                    "onboarding" -> OnboardingScreen(viewModel, triggerHaptics)
                    "home" -> HomeScreen(viewModel, triggerHaptics, theme, dynamicTextColor, dynamicSubColor)
                    "explore" -> ExploreScreen(viewModel, triggerHaptics, theme, dynamicTextColor, dynamicSubColor)
                    "favorites" -> FavoritesScreen(viewModel, triggerHaptics, theme, dynamicTextColor, dynamicSubColor)
                    "streak" -> StreakScreen(viewModel, triggerHaptics, theme, dynamicTextColor, dynamicSubColor)
                    "settings" -> SettingsScreen(viewModel, triggerHaptics, theme, dynamicTextColor, dynamicSubColor)
                }
            }
        }

        // Animated Faux iOS Notification Toast Preview
        androidx.compose.animation.AnimatedVisibility(
            visible = testNotification != null,
            enter = slideInVertically(animationSpec = tween(500)) { -it } + fadeIn(),
            exit = slideOutVertically(animationSpec = tween(400)) { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            testNotification?.let { notif ->
                FauxIosNotificationBanner(
                    notification = notif,
                    onDismiss = { viewModel.dismissSimulatedNotification() }
                )
            }
        }
    }
}

@Composable
fun BottomNav(
    currentRoute: String,
    onClick: (String) -> Unit,
    textColor: Color,
    subColor: Color
) {
    val isDusk = textColor == Color.White
    val navBgColor = if (isDusk) Color(0xFF1A1333) else Color.Transparent
    val dividerColor = if (isDusk) Color.White.copy(alpha = 0.05f) else textColor.copy(alpha = 0.08f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bottom_nav_bar"),
        color = navBgColor
    ) {
        Column {
            Divider(color = dividerColor, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    label = "Home",
                    icon = Icons.Default.Home,
                    isSelected = currentRoute == "home",
                    onClick = { onClick("home") },
                    textColor = textColor,
                    subColor = subColor,
                    testTag = "nav_home"
                )
                BottomNavItem(
                    label = "Explore",
                    icon = Icons.Default.Explore,
                    isSelected = currentRoute == "explore",
                    onClick = { onClick("explore") },
                    textColor = textColor,
                    subColor = subColor,
                    testTag = "nav_explore"
                )
                BottomNavItem(
                    label = "Favorites",
                    icon = Icons.Default.Favorite,
                    isSelected = currentRoute == "favorites",
                    onClick = { onClick("favorites") },
                    textColor = textColor,
                    subColor = subColor,
                    testTag = "nav_favorites"
                )
                BottomNavItem(
                    label = "Streak",
                    icon = Icons.Default.CalendarToday,
                    isSelected = currentRoute == "streak",
                    onClick = { onClick("streak") },
                    textColor = textColor,
                    subColor = subColor,
                    testTag = "nav_streak"
                )
                BottomNavItem(
                    label = "Settings",
                    icon = Icons.Default.Settings,
                    isSelected = currentRoute == "settings",
                    onClick = { onClick("settings") },
                    textColor = textColor,
                    subColor = subColor,
                    testTag = "nav_settings"
                )
            }
        }
    }
}

@Composable
fun RowScope.BottomNavItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    textColor: Color,
    subColor: Color,
    testTag: String
) {
    val activeColor = Color(0xFFE8C97A) // soft gold Aura accent
    val targetColor = if (isSelected) activeColor else subColor.copy(alpha = 0.6f)
    val scaleFactor by animateFloatAsState(targetValue = if (isSelected) 1.1f else 1.0f, label = "tabs")

    Column(
        modifier = Modifier
            .weight(1f)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = targetColor,
            modifier = Modifier
                .scale(scaleFactor)
                .size(23.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            color = targetColor,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FauxIosNotificationBanner(
    notification: AuraViewModel.TestNotificationData,
    onDismiss: () -> Unit
) {
    var dragOffsetY by remember { mutableStateOf(0f) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        if (dragOffsetY < -100f) {
                            onDismiss()
                        }
                        dragOffsetY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetY = (dragOffsetY + dragAmount.y).coerceAtMost(50f)
                    }
                )
            }
            .offset(y = (dragOffsetY / 3).dp)
            .shadow(24.dp, RoundedCornerShape(26.dp))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
            .testTag("notification_banner"),
        color = Color(0xEC1D1535), // translucent dark iOS banner
        shape = RoundedCornerShape(26.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App adaptive icon simulator inside notification
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF2D1B4E), Color(0xFF4A2C6D))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Gold glyph simulator
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Aura",
                    tint = Color(0xFFE8C97A),
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AURA DAILY SOUL",
                        color = Color(0xFFE8C97A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = notification.showTime,
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notification.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = notification.body,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 13.sp,
                    lineHeight = 16.sp
                )
            }

            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Dismiss",
                    tint = Color.White.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AudioControlPanel(
    isSpeaking: Boolean,
    quoteText: String,
    category: String,
    theme: String,
    textColor: Color,
    subColor: Color,
    onPlayPause: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = AuraGold,
                spotColor = AuraGold
            )
            .border(1.dp, AuraGold.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
        color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header row — icon + voice label + close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(AuraGold.copy(alpha = 0.18f))
                            .border(1.dp, AuraGold.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = AuraGold,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "AURA VOICE",
                            color = AuraGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = if (isSpeaking) "Speaking now…" else "Tap play to listen",
                            color = subColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close audio panel",
                        tint = subColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quote preview snippet
            Text(
                text = "“${quoteText.take(90)}${if (quoteText.length > 90) "…" else ""}”",
                color = textColor.copy(alpha = 0.85f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                fontFamily = FontFamily.Serif,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Animated waveform + controls row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Waveform bars (animate when speaking)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val transition = rememberInfiniteTransition(label = "wave")
                    val barCount = 22
                    for (i in 0 until barCount) {
                        val phase = i * 0.18f
                        val animatedHeight by transition.animateFloat(
                            initialValue = 6f,
                            targetValue = if (isSpeaking) (12f + (i % 5) * 5f) else 6f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(
                                    durationMillis = 380 + (i % 4) * 80,
                                    delayMillis = (phase * 100).toInt(),
                                    easing = LinearEasing
                                ),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "bar_$i"
                        )
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(animatedHeight.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isSpeaking) AuraGold
                                    else textColor.copy(alpha = 0.25f)
                                )
                        )
                    }
                }

                // Play/Pause button — large, gold
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(8.dp, CircleShape, ambientColor = AuraGold, spotColor = AuraGold)
                        .clip(CircleShape)
                        .background(AuraGold)
                        .clickable { onPlayPause() }
                        .testTag("audio_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isSpeaking) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Footer meta: category + on-device label
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AuraGold)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = category.uppercase(),
                        color = subColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }
                Text(
                    text = "ON-DEVICE TTS",
                    color = subColor.copy(alpha = 0.55f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: AuraViewModel,
    triggerHaptics: () -> Unit,
    theme: String,
    textColor: Color,
    subColor: Color
) {
    val context = LocalContext.current
    val deck by viewModel.currentDeck.collectAsStateWithLifecycle()
    val index by viewModel.deckIndex.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val favorites by viewModel.favoritesState.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()

    var isTtsExpanded by remember { mutableStateOf(false) }

    // Floating double tap visual effect trigger
    var doubleTapHeartVisible by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        // Do nothing on Android system back, respect application context path bounds
    }

    if (deck.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFFE8C97A))
        }
        return
    }

    val quote = deck.getOrNull(index) ?: deck.first()
    val cleanQuote = quote.text.replace("[Name]", userName)
    val isFav = favorites.any { it.text == quote.text }

    // VerticalPager state — drives deckIndex
    val pagerState = rememberPagerState(initialPage = index, pageCount = { deck.size })

    LaunchedEffect(pagerState.settledPage) {
        val settled = pagerState.settledPage
        if (settled in deck.indices && settled != viewModel.deckIndex.value) {
            viewModel.deckIndex.value = settled
            viewModel.triggerStreakAction()
            triggerHaptics()
        }
        if (settled >= deck.size - 3) {
            viewModel.appendToDeck()
        }
    }
    LaunchedEffect(index) {
        if (index in deck.indices && pagerState.currentPage != index) {
            pagerState.scrollToPage(index)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Today",
                    color = if (theme == "Dusk") Color(0xFFE8C97A) else Color(0xFF2D1B4E),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "Daily Affirmations",
                    color = textColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Quick speech reading synthesis widget
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSpeaking) AuraGold.copy(alpha = 0.2f)
                        else textColor.copy(alpha = 0.08f)
                    )
                    .border(
                        1.dp,
                        if (isSpeaking) AuraGold.copy(alpha = 0.5f) else Color.Transparent,
                        CircleShape
                    )
                    .clickable {
                        triggerHaptics()
                        isTtsExpanded = !isTtsExpanded
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                    contentDescription = "Audio controls",
                    tint = if (isSpeaking) AuraGold else textColor
                )
            }
        }

        // Audio control panel — redesigned w/ waveform, voice meta, dual controls
        androidx.compose.animation.AnimatedVisibility(
            visible = isTtsExpanded,
            enter = slideInVertically(animationSpec = tween(260)) { -it / 2 } + fadeIn(animationSpec = tween(220)) + expandVertically(),
            exit = slideOutVertically(animationSpec = tween(220)) { -it / 2 } + fadeOut(animationSpec = tween(180)) + shrinkVertically()
        ) {
            AudioControlPanel(
                isSpeaking = isSpeaking,
                quoteText = cleanQuote,
                category = quote.category,
                theme = theme,
                textColor = textColor,
                subColor = subColor,
                onPlayPause = {
                    triggerHaptics()
                    viewModel.speakAffirmation(cleanQuote)
                },
                onClose = {
                    triggerHaptics()
                    isTtsExpanded = false
                }
            )
        }


        // FULL-SCREEN SWIPEABLE DECK — VerticalPager
        VerticalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("affirmation_pager"),
            pageSpacing = 14.dp
        ) { page ->
            val pageQuote = deck.getOrNull(page) ?: return@VerticalPager
            val pageClean = pageQuote.text.replace("[Name]", userName)
            val pageIsFav = favorites.any { it.text == pageQuote.text }
            var pageDoubleTapHeart by remember(pageQuote.id) { mutableStateOf(false) }

            // PRIMARY AFFIRMATION GLOWING CARD (per-page)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
                    .shadow(
                        elevation = 40.dp,
                        shape = RoundedCornerShape(32.dp),
                        ambientColor = parseHexColor(pageQuote.gradientStart),
                        spotColor = parseHexColor(pageQuote.gradientEnd)
                    )
                    .border(
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        shape = RoundedCornerShape(32.dp)
                    ),
                color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
                shape = RoundedCornerShape(32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(32.dp))
                        .combinedClickable(
                            onClick = {
                                // Tap to hint
                            },
                            onDoubleClick = {
                                triggerHaptics()
                                viewModel.doubleTapFavorite(pageQuote)
                                pageDoubleTapHeart = true
                            }
                        )
                        .background(
                            brush = if (theme == "Dusk") {
                                Brush.linearGradient(
                                    colors = listOf(
                                        parseHexColor(pageQuote.gradientStart).copy(alpha = 0.85f),
                                        parseHexColor(pageQuote.gradientEnd).copy(alpha = 0.75f)
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        parseHexColor(pageQuote.gradientStart).copy(alpha = 0.95f),
                                        parseHexColor(pageQuote.gradientEnd).copy(alpha = 0.95f)
                                    )
                                )
                            }
                        )
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Accent particle textures
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val rand = Random(pageQuote.id.hashCode())
                        for (c in 0..15) {
                            val x = rand.nextFloat() * size.width
                            val y = rand.nextFloat() * size.height
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = rand.nextFloat() * 10f + 5f,
                                center = Offset(x, y)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Card Header - Unified premium row layout across both themes
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE8C97A))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = pageQuote.category.uppercase(),
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                )
                            }

                            if (page == 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "DAILY FOCUS",
                                        color = Color(0xFFE8C97A),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }

                        // Subtle Zen visual anchor
                        Icon(
                            imageVector = Icons.Default.AllInclusive,
                            contentDescription = null,
                            tint = Color(0xFFE8C97A).copy(alpha = 0.25f),
                            modifier = Modifier.size(22.dp)
                        )

                        // Central affirmation text - scaled dynamically on length
                        Text(
                            text = pageClean,
                            color = Color.White,
                            fontSize = if (pageClean.length > 110) 21.sp else 24.sp,
                            fontWeight = FontWeight.Light,
                            textAlign = TextAlign.Center,
                            lineHeight = if (pageClean.length > 110) 30.sp else 34.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            style = LocalTextStyle.current.copy(
                                fontFamily = FontFamily.Serif,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.2f),
                                    offset = Offset(2f, 2f),
                                    blurRadius = 4f
                                )
                            ),
                            modifier = Modifier
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("active_quote_text")
                        )

                        // Subtle footer indicator
                        Text(
                            text = "AURA",
                            color = Color.White.copy(alpha = 0.3f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 4.sp
                        )
                    }

                    // Large glowing animated pop favorite feedback icon overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = pageDoubleTapHeart,
                        enter = scaleIn(animationSpec = tween(300)) + fadeIn(),
                        exit = scaleOut(animationSpec = tween(300)) + fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(110.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Liked",
                                tint = Color(0xFFE8C97A),
                                modifier = Modifier.size(65.dp)
                            )
                        }

                        LaunchedEffect(pageDoubleTapHeart) {
                            if (pageDoubleTapHeart) {
                                delay(900)
                                pageDoubleTapHeart = false
                            }
                        }
                    }
                }
            }
        }

        // Swipe instructional guide layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "↑ Swipe Up (Next)",
                color = subColor.copy(alpha = 0.45f),
                fontSize = 11.sp
            )
            Text(
                text = "Deck: ${index + 1}/${deck.size}",
                color = subColor.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "↓ Swipe Down (Back)",
                color = subColor.copy(alpha = 0.45f),
                fontSize = 11.sp
            )
        }

        // Action controls (Styled to match Sophisticated Dark design HTML exactly)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            // HEART FAVORITE BUTTON
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick = {
                        triggerHaptics()
                        viewModel.toggleFavorite(quote)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (theme == "Dusk") Color.White.copy(alpha = 0.1f) else Color(0xFFE8C97A).copy(alpha = 0.16f))
                        .testTag("favorite_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFav) Color(0xFFE8C97A) else (if (theme == "Dusk") Color.White else textColor),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Love",
                    color = if (theme == "Dusk") Color.White.copy(alpha = 0.6f) else subColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            // CENTRAL SPEECH / LISTEN BUTTON (Glows with outline)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick = {
                        triggerHaptics()
                        viewModel.speakAffirmation(cleanQuote)
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (theme == "Dusk") Color.White.copy(alpha = 0.2f) else textColor.copy(alpha = 0.08f))
                        .border(
                            width = 2.dp,
                            color = if (theme == "Dusk") Color.White.copy(alpha = 0.15f) else Color(0xFFE8C97A).copy(alpha = 0.5f),
                            shape = CircleShape
                        )
                        .testTag("speak_listening_button")
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Listen",
                        tint = if (isSpeaking || theme == "Dusk") Color(0xFFE8C97A) else textColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Listen",
                    color = if (theme == "Dusk") Color.White.copy(alpha = 0.6f) else subColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            // SHARE AFFIRMATION BUTTON
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick = {
                        triggerHaptics()
                        val shareIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, "\"$cleanQuote\" — Align with Aura")
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share your Aura Alignment"))
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (theme == "Dusk") Color.White.copy(alpha = 0.1f) else textColor.copy(alpha = 0.05f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = if (theme == "Dusk") Color.White else textColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Share",
                    color = if (theme == "Dusk") Color.White.copy(alpha = 0.6f) else subColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

        }
    }
}

@Composable
fun ExploreScreen(
    viewModel: AuraViewModel,
    triggerHaptics: () -> Unit,
    theme: String,
    textColor: Color,
    subColor: Color
) {
    val activeCategories by viewModel.activeCategories.collectAsStateWithLifecycle()
    val allCategories = AffirmationLibrary.categories
    val context = LocalContext.current

    val toggleCategory: (com.example.data.Category) -> Unit = { cat ->
        triggerHaptics()
        val cur = activeCategories.toMutableList()
        if (cur.contains(cat.name)) {
            if (cur.size > 1) {
                cur.remove(cat.name)
            } else {
                Toast.makeText(context, "At least one category required", Toast.LENGTH_SHORT).show()
            }
        } else {
            cur.add(cat.name)
        }
        viewModel.updateActiveCategories(cur)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        // Header + active counter pill
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "EXPLORE COHORT",
                    color = AuraGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "Choose Active Decks",
                    color = textColor,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(AuraGold.copy(alpha = 0.18f))
                    .border(1.dp, AuraGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${activeCategories.size}/${allCategories.size} active",
                    color = AuraGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Text(
            text = "Aura blends ~70% selected with ~30% discovery picks in your daily deck.",
            color = subColor,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(allCategories) { cat ->
                val isSelected = activeCategories.contains(cat.name)
                val affirmationCount = remember(cat.name) {
                    AffirmationLibrary.affirmations.count { it.category == cat.name }
                }
                val gradStart = parseHexColor(cat.gradientStart)
                val gradEnd = parseHexColor(cat.gradientEnd)

                // Selected scale + elevation animation
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.02f else 1f,
                    animationSpec = tween(180),
                    label = "card_scale_${cat.name}"
                )
                val borderWidth by animateDpAsState(
                    targetValue = if (isSelected) 2.5.dp else 1.dp,
                    animationSpec = tween(180),
                    label = "card_border_${cat.name}"
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.92f)
                        .scale(scale)
                        .shadow(
                            elevation = if (isSelected) 22.dp else 10.dp,
                            shape = RoundedCornerShape(24.dp),
                            ambientColor = gradStart,
                            spotColor = gradEnd
                        )
                        .border(
                            width = borderWidth,
                            color = if (isSelected) AuraGold
                                    else if (theme == "Dawn") Color.White.copy(alpha = 0.6f)
                                    else Color.White.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clickable { toggleCategory(cat) }
                        .testTag("category_card_${cat.name}"),
                    color = Color.Transparent,
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp))
                            // Base saturated gradient — full alpha
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(gradStart, gradEnd),
                                    start = Offset(0f, 0f),
                                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                                )
                            )
                    ) {
                        // Top-left radial sheen — adds depth
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.22f),
                                            Color.Transparent
                                        ),
                                        center = Offset(60f, 60f),
                                        radius = 400f
                                    )
                                )
                        )
                        // Bottom dark scrim → guarantees text legibility on any gradient
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.35f)
                                        ),
                                        startY = 0f,
                                        endY = Float.POSITIVE_INFINITY
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.25f))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (cat.name) {
                                            "Confidence" -> Icons.Default.VerifiedUser
                                            "Gratitude" -> Icons.Default.Favorite
                                            "Health" -> Icons.Default.Spa
                                            "Love" -> Icons.Default.FavoriteBorder
                                            "Success" -> Icons.Default.EmojiEvents
                                            else -> Icons.Default.FilterVintage
                                        },
                                        contentDescription = cat.name,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                // Selection indicator — gold pill check or hollow ring
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) AuraGold else Color.White.copy(alpha = 0.20f))
                                        .border(
                                            width = if (isSelected) 0.dp else 2.dp,
                                            color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.75f),
                                            shape = CircleShape
                                        )
                                        .testTag("category_checkbox_${cat.name}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = Color.Black,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = cat.name,
                                    color = Color.White,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Serif,
                                    style = LocalTextStyle.current.copy(
                                        shadow = Shadow(
                                            color = Color.Black.copy(alpha = 0.5f),
                                            offset = Offset(1f, 2f),
                                            blurRadius = 4f
                                        )
                                    )
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = cat.description,
                                    color = Color.White.copy(alpha = 0.95f),
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    style = LocalTextStyle.current.copy(
                                        shadow = Shadow(
                                            color = Color.Black.copy(alpha = 0.35f),
                                            offset = Offset(0.5f, 1f),
                                            blurRadius = 2f
                                        )
                                    )
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.35f))
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "$affirmationCount cards",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                    if (isSelected) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(AuraGold)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "ACTIVE",
                                                color = Color.Black,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.8.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    viewModel: AuraViewModel,
    triggerHaptics: () -> Unit,
    theme: String,
    textColor: Color,
    subColor: Color
) {
    val favorites by viewModel.favoritesState.collectAsStateWithLifecycle()
    val reflections by viewModel.reflectionsState.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("Favorites") } // "Favorites" or "Reflections"

    // Built-in folders + any user-created folders present in current favorites
    val defaultFolders = listOf("All Favorites", "Daily Focus", "Peace & Wisdom", "Empowerment Goals")
    val collectionFolders = remember(favorites) {
        (defaultFolders + favorites.map { it.collectionName }).distinct()
    }
    var selectedCollection by remember { mutableStateOf("All Favorites") }

    var isAddReflectionSheetOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Text(
            text = "SOUL VAULT",
            color = Color(0xFFE8C97A),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 10.dp)
        )
        Text(
            text = "Your Sacred Alignments",
            color = textColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Custom premium slider-like segmented tabs
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .border(1.dp, textColor.copy(alpha = 0.1f), RoundedCornerShape(14.dp)),
            color = textColor.copy(alpha = 0.04f),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (activeTab == "Favorites") Color(0xFFE8C97A).copy(alpha = 0.15f) else Color.Transparent)
                        .clickable {
                            triggerHaptics()
                            activeTab = "Favorites"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Starred (${favorites.size})",
                        color = if (activeTab == "Favorites") Color(0xFFE8C97A) else textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (activeTab == "Reflections") Color(0xFFE8C97A).copy(alpha = 0.15f) else Color.Transparent)
                        .clickable {
                            triggerHaptics()
                            activeTab = "Reflections"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reflections (${reflections.size})",
                        color = if (activeTab == "Reflections") Color(0xFFE8C97A) else textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeTab == "Favorites") {
            // Horizontal Collections bar w/ per-folder count
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                collectionFolders.forEach { folder ->
                    val isSelected = selectedCollection == folder
                    val count = if (folder == "All Favorites") favorites.size
                    else favorites.count { it.collectionName == folder }
                    Surface(
                        modifier = Modifier
                            .clickable {
                                triggerHaptics()
                                selectedCollection = folder
                            }
                            .border(
                                1.dp,
                                if (isSelected) AuraGold else textColor.copy(alpha = 0.12f),
                                RoundedCornerShape(12.dp)
                            ),
                        color = if (isSelected) AuraGold.copy(alpha = 0.18f) else (if (theme == "Dusk") AuraCardDark else AuraCardLight),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (folder == "All Favorites") Icons.Default.FolderSpecial else Icons.Default.Folder,
                                contentDescription = folder,
                                tint = if (isSelected) AuraGold else subColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = folder,
                                color = if (isSelected) AuraGold else textColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) AuraGold else textColor.copy(alpha = 0.10f))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = count.toString(),
                                    color = if (isSelected) Color.Black else textColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filtering favorites based on folder
            val filteredFavs = if (selectedCollection == "All Favorites") favorites else favorites.filter { it.collectionName == selectedCollection }

            if (filteredFavs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Empty",
                            tint = subColor,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "This folder is empty",
                            color = textColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Double tap cards on Home screen to save them to your vault folders",
                            color = subColor,
                            textAlign = TextAlign.Center,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(filteredFavs, key = { it.id }) { fav ->
                        FavoriteRowItem(
                            fav = fav,
                            onTap = {
                                triggerHaptics()
                                viewModel.pinAffirmation(fav.text, fav.category)
                            },
                            onRemove = {
                                triggerHaptics()
                                viewModel.removeFavoriteByText(fav.text)
                            },
                            onMove = { newFolder ->
                                triggerHaptics()
                                viewModel.changeFavoriteCollection(fav.id, newFolder)
                            },
                            folderOptions = collectionFolders.filter { it != fav.collectionName && it != "All Favorites" },
                            textColor = textColor,
                            subColor = subColor,
                            themeVal = theme
                        )
                    }
                }
            }
        } else {
            // REFLECTIONS JOURNAL VIEW
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aura Gratitude Reflections",
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = {
                        triggerHaptics()
                        isAddReflectionSheetOpen = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE8C97A)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.PlusOne, contentDescription = "Add", tint = Color.Black, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Add Note", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (reflections.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.Create, contentDescription = "Edit", tint = subColor, modifier = Modifier.size(56.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = "Journal is empty", color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Record notes of success and cosmic gratitude to amplify your vibration index",
                            color = subColor,
                            textAlign = TextAlign.Center,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(reflections, key = { it.id }) { ref ->
                        ReflectionRowItem(
                            ref = ref,
                            onRemove = {
                                triggerHaptics()
                                viewModel.removeReflectionFromView(ref.id)
                            },
                            textColor = textColor,
                            subColor = subColor,
                            themeVal = theme
                        )
                    }
                }
            }
        }
    }

    if (isAddReflectionSheetOpen) {
        OverlayReflectionSheet(
            onDismiss = { isAddReflectionSheetOpen = false },
            onAddReflection = { text, cat, note, coll ->
                triggerHaptics()
                viewModel.addReflectionFromView(text, cat, note, coll)
                isAddReflectionSheetOpen = false
            },
            themeVal = theme,
            textColor = textColor,
            folderList = collectionFolders
        )
    }
}

@Composable
fun FavoriteRowItem(
    fav: AffirmationFavorite,
    onTap: () -> Unit,
    onRemove: () -> Unit,
    onMove: (String) -> Unit,
    folderOptions: List<String>,
    textColor: Color,
    subColor: Color,
    themeVal: String
) {
    var expandedFolderMenu by remember { mutableStateOf(false) }
    val categoryColors = AffirmationLibrary.categoryGradients[fav.category]
    val accentColor = if (categoryColors != null) parseHexColor(categoryColors.first) else AuraGold

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(18.dp))
            .border(1.dp, textColor.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .clickable { onTap() }
            .testTag("favorite_item_${fav.id}"),
        color = if (themeVal == "Dusk") AuraCardDark else AuraCardLight,
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            // Category accent bar
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fav.text,
                        color = textColor,
                        fontFamily = FontFamily.Serif,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accentColor.copy(alpha = 0.18f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = fav.category.uppercase(),
                                color = accentColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = "Folder",
                            tint = subColor.copy(alpha = 0.5f),
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = fav.collectionName,
                            color = subColor.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        IconButton(onClick = { expandedFolderMenu = true }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.DriveFileMove,
                                contentDescription = "Move",
                                tint = subColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = expandedFolderMenu,
                            onDismissRequest = { expandedFolderMenu = false },
                            modifier = Modifier.background(if (themeVal == "Dusk") Color(0xFF1D1535) else Color.White)
                        ) {
                            if (folderOptions.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("No other folders", color = subColor) },
                                    onClick = { expandedFolderMenu = false }
                                )
                            } else {
                                folderOptions.forEach { target ->
                                    DropdownMenuItem(
                                        text = { Text("Move to $target", color = textColor) },
                                        onClick = {
                                            onMove(target)
                                            expandedFolderMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ReflectionRowItem(
    ref: Reflection,
    onRemove: () -> Unit,
    textColor: Color,
    subColor: Color,
    themeVal: String = "Dusk"
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(18.dp))
            .border(1.dp, textColor.copy(alpha = 0.10f), RoundedCornerShape(18.dp)),
        color = if (themeVal == "Dusk") AuraCardDark else AuraCardLight,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE8C97A))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = ref.category.uppercase(),
                        color = Color(0xFFE8C97A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = ref.text,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 15.sp,
                fontFamily = FontFamily.Serif
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = ref.note,
                color = textColor.copy(alpha = 0.9f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            val formattedDate = remember(ref.timestamp) {
                val date = Date(ref.timestamp)
                SimpleDateFormat("MMMM d, yyyy", Locale.US).format(date)
            }

            Text(
                text = formattedDate,
                color = subColor.copy(alpha = 0.5f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverlayReflectionSheet(
    onDismiss: () -> Unit,
    onAddReflection: (String, String, String, String) -> Unit,
    themeVal: String,
    textColor: Color,
    folderList: List<String>
) {
    var refQuoteInput by remember { mutableStateOf("") }
    var userNoteInput by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("Confidence") }
    var selectedFolder by remember { mutableStateOf("All Favorites") }

    val dialogBackColors = if (themeVal == "Dusk") {
        listOf(Color(0xFF130E26), Color(0xFF1F123C))
    } else {
        listOf(Color(0xFFFDF7F2), Color(0xFFFCE6ED))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (userNoteInput.isNotBlank()) {
                        onAddReflection(
                            refQuoteInput.ifBlank { "Guided focus path" },
                            selectedCat,
                            userNoteInput,
                            selectedFolder
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE8C97A)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(text = "Save", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel", color = textColor)
            }
        },
        title = {
            Text(text = "Gratitude Note", color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Reflecting upon personal quotes shifts your neural networks securely into positive orbits",
                    color = textColor.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )

                // Quote Prompt
                OutlinedTextField(
                    value = refQuoteInput,
                    onValueChange = { refQuoteInput = it },
                    label = { Text("Focal Statement/Alignment") },
                    placeholder = { Text("E.g. I am in perfect flow today") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFE8C97A),
                        unfocusedTextColor = textColor,
                        focusedTextColor = textColor
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Category Selection Spinner row
                Column {
                    Text(text = "Theme Category", color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Confidence", "Gratitude", "Health", "Love", "Success", "Calm").forEach { cat ->
                            val active = selectedCat == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) Color(0xFFE8C97A) else textColor.copy(alpha = 0.08f))
                                    .clickable { selectedCat = cat }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = cat,
                                    color = if (active) Color.Black else textColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Core user entry reflection body
                OutlinedTextField(
                    value = userNoteInput,
                    onValueChange = { userNoteInput = it },
                    label = { Text("Your Inner Affirming Note") },
                    placeholder = { Text("Describe details of the flow state you are currently preserving inside your soul...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFE8C97A),
                        unfocusedTextColor = textColor,
                        focusedTextColor = textColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                )
            }
        },
        containerColor = dialogBackColors.first(),
        shape = RoundedCornerShape(26.dp)
    )
}

@Composable
fun StreakScreen(
    viewModel: AuraViewModel,
    triggerHaptics: () -> Unit,
    theme: String,
    textColor: Color,
    subColor: Color
) {
    val streakDays by viewModel.streakDaysState.collectAsStateWithLifecycle()

    // Interactive monthly calendar state
    var currentMonth by remember { mutableStateOf(Calendar.getInstance()) }

    // Dynamic Streak stats helper
    val stats = remember(streakDays) {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = Calendar.getInstance()
        val todayStr = format.format(today.time)
        val checkedDates = streakDays.map { it.dateStr }.toSet()
        
        var current = 0
        val tempCal = today.clone() as Calendar
        val todayChecked = checkedDates.contains(todayStr)
        if (!todayChecked) {
            tempCal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (true) {
            val dateStr = format.format(tempCal.time)
            if (checkedDates.contains(dateStr)) {
                current++
                tempCal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        val finalCurrent = if (todayChecked) current + 1 else current

        // Calculate longest streak
        val sortedDates = checkedDates.filter { it.isNotEmpty() }.sorted()
        var longest = 0
        if (sortedDates.isNotEmpty()) {
            var tempLongest = 1
            var prevCal: Calendar? = null
            for (dateStr in sortedDates) {
                try {
                    val date = format.parse(dateStr)
                    val cal = Calendar.getInstance()
                    cal.time = date!!
                    if (prevCal != null) {
                        val diff = cal.timeInMillis - prevCal.timeInMillis
                        val diffDays = diff / (24 * 60 * 60 * 1000)
                        if (diffDays == 1L) {
                            tempLongest++
                        } else if (diffDays > 1L) {
                            if (tempLongest > longest) {
                                longest = tempLongest
                            }
                            tempLongest = 1
                        }
                    }
                    prevCal = cal
                } catch (e: Exception) {}
            }
            if (tempLongest > longest) {
                longest = tempLongest
            }
        }
        val finalLongest = if (longest < finalCurrent) finalCurrent else (if (longest == 0) 12 else longest)
        
        Triple(finalCurrent, finalLongest, streakDays.size)
    }

    val activeStreakCount = stats.first
    val longestStreakCount = stats.second

    val calendarDaysList = remember(currentMonth, streakDays) {
        val cal = currentMonth.clone() as Calendar
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // 1 = Sunday, 2 = Monday...
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        
        val list = mutableListOf<CalendarDayVisual>()
        
        // Prefix spacer days for proper weekday start offsets
        for (i in 1 until firstDayOfWeek) {
            list.add(CalendarDayVisual("", 0, "", false, isToday = false, isPlaceholder = true))
        }
        
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todaySdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        
        for (day in 1..maxDays) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            val dateStr = sdf.format(cal.time)
            val isChecked = streakDays.any { it.dateStr == dateStr }
            val isToday = dateStr == todaySdf
            list.add(CalendarDayVisual(dateStr, day, "", isChecked, isToday = isToday, isPlaceholder = false))
        }
        list
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "YOUR STREAK",
            color = if (theme == "Dusk") AuraGold else AuraTextDark,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 10.dp)
        )
        Text(
            text = "Daily Progress",
            color = textColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Giant flame dynamic index card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(12.dp, RoundedCornerShape(28.dp))
                .border(1.dp, textColor.copy(alpha = 0.12f), RoundedCornerShape(28.dp)),
            color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                AuraGold.copy(alpha = 0.05f)
                            )
                        )
                    )
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .blur(24.dp)
                            .clip(CircleShape)
                            .background(AuraGold.copy(alpha = 0.35f))
                    )
                    Icon(
                        imageVector = Icons.Default.Whatshot,
                        contentDescription = "Streak flame",
                        tint = AuraGold,
                        modifier = Modifier.size(64.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "$activeStreakCount Days Streak",
                    color = textColor,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Longest streak: $longestStreakCount days",
                    color = AuraGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Consistent daily reflections and checking your daily feed builds your mindful habit.",
                    color = subColor,
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Calendar container card — opaque base hides decorative orb bleed-through
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(24.dp))
                .border(1.dp, textColor.copy(alpha = 0.10f), RoundedCornerShape(24.dp)),
            color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)) {
                // Month selector layout navigation
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            triggerHaptics()
                            val prev = currentMonth.clone() as Calendar
                            prev.add(Calendar.MONTH, -1)
                            currentMonth = prev
                        },
                        modifier = Modifier.background(textColor.copy(alpha = 0.08f), CircleShape).size(36.dp)
                    ) {
                        Icon(imageVector = Icons.Default.KeyboardArrowLeft, contentDescription = "Previous Month", tint = textColor, modifier = Modifier.size(20.dp))
                    }

                    val monthYearFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.US) }
                    Text(
                        text = monthYearFormat.format(currentMonth.time),
                        color = textColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    IconButton(
                        onClick = {
                            triggerHaptics()
                            val next = currentMonth.clone() as Calendar
                            next.add(Calendar.MONTH, 1)
                            currentMonth = next
                        },
                        modifier = Modifier.background(textColor.copy(alpha = 0.08f), CircleShape).size(36.dp)
                    ) {
                        Icon(imageVector = Icons.Default.KeyboardArrowRight, contentDescription = "Next Month", tint = textColor, modifier = Modifier.size(20.dp))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Weekday labels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
                        Text(
                            text = day,
                            color = subColor.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Monthly grid — dynamic height fits all rows
                val rows = (calendarDaysList.size + 6) / 7
                val gridHeight = (rows * 46).dp + ((rows - 1) * 6).dp
                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeight),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    userScrollEnabled = false
                ) {
                    items(calendarDaysList) { day ->
                        if (day.isPlaceholder) {
                            Box(modifier = Modifier.aspectRatio(1f))
                        } else {
                            val isPast = remember(day.dateStr) {
                                try {
                                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                                    val todaySdf = sdf.format(Date())
                                    val cellDate = sdf.parse(day.dateStr)
                                    val todayDate = sdf.parse(todaySdf)
                                    cellDate != null && todayDate != null && cellDate.before(todayDate)
                                } catch (e: Exception) {
                                    false
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            day.isToday -> AuraGold
                                            day.isChecked -> AuraGold.copy(alpha = 0.20f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (day.isToday) 0.dp else if (day.isChecked) 1.5.dp else 1.dp,
                                        color = when {
                                            day.isToday -> Color.Transparent
                                            day.isChecked -> AuraGold
                                            isPast -> textColor.copy(alpha = 0.15f)
                                            else -> textColor.copy(alpha = 0.08f)
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable(enabled = !day.isPlaceholder) {
                                        triggerHaptics()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        color = when {
                                            day.isToday -> Color.Black
                                            day.isChecked -> AuraGold
                                            isPast -> textColor.copy(alpha = 0.55f)
                                            else -> textColor
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = if (day.isToday || day.isChecked) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                    if (day.isChecked && !day.isToday) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(AuraGold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // History logs Saved List
        Text(
            text = "Recently Saved",
            color = textColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
        )

        if (streakDays.isEmpty()) {
            Text(text = "No recorded reflections yet", color = subColor, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                streakDays.reversed().forEach { step ->
                    var isExpanded by remember { mutableStateOf(false) }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                triggerHaptics()
                                isExpanded = !isExpanded
                            }
                            .shadow(4.dp, RoundedCornerShape(16.dp))
                            .border(1.dp, textColor.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                        color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Whatshot,
                                        contentDescription = null,
                                        tint = AuraGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = (step.category ?: "Calm").uppercase(),
                                        color = AuraGold,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                                Text(
                                    text = step.dateStr,
                                    color = subColor.copy(alpha = 0.5f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = step.text ?: "Mindful breathing",
                                color = textColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

data class CalendarDayVisual(
    val dateStr: String,
    val dayOfMonth: Int,
    val dayOfWeek: String,
    val isChecked: Boolean,
    val isToday: Boolean = false,
    val isPlaceholder: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: AuraViewModel,
    triggerHaptics: () -> Unit,
    theme: String,
    textColor: Color,
    subColor: Color
) {
    val context = LocalContext.current
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val activeCategories by viewModel.activeCategories.collectAsStateWithLifecycle()
    val reminders by viewModel.remindersState.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()

    var editNameInput by remember(userName) { mutableStateOf(userName) }
    var isEditingName by remember { mutableStateOf(false) }

    var isReminderPickerOpen by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }

    // Notification permission state
    val notifGranted = remember { mutableStateOf(checkNotifPermission(context)) }
    val exactGranted = remember { mutableStateOf(checkExactAlarmPermission(context)) }
    val notifPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted.value = granted }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                notifGranted.value = checkNotifPermission(context)
                exactGranted.value = checkExactAlarmPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "SETTINGS",
            color = if (theme == "Dusk") AuraGold else AuraTextDark,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 10.dp)
        )
        Text(
            text = "Preferences",
            color = textColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Theme preference setting card
        Text(text = "Theme", color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        triggerHaptics()
                        viewModel.updateTheme("Dusk")
                    }
                    .border(
                        1.5.dp,
                        if (theme == "Dusk") AuraGold else textColor.copy(alpha = 0.1f),
                        RoundedCornerShape(16.dp)
                    ),
                color = if (theme == "Dusk") AuraDuskBackground else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(0xFF381F54)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Dusk Mode", color = if (theme == "Dusk") AuraGold else textColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        triggerHaptics()
                        viewModel.updateTheme("Dawn")
                    }
                    .border(
                        1.5.dp,
                        if (theme == "Dawn") AuraGold else textColor.copy(alpha = 0.1f),
                        RoundedCornerShape(16.dp)
                    ),
                color = if (theme == "Dawn") AuraDawnBackground else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(0xFFFFB2C5)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Dawn Mode", color = if (theme == "Dawn") Color(0xFFE5BDBD) else textColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Username customized Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(20.dp))
                .border(1.dp, textColor.copy(alpha = 0.12f), RoundedCornerShape(20.dp)),
            color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "Username", color = AuraGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                if (isEditingName) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = editNameInput,
                            onValueChange = { editNameInput = it },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AuraGold,
                                unfocusedTextColor = textColor,
                                focusedTextColor = textColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("name_edit_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                triggerHaptics()
                                if (editNameInput.isNotBlank()) {
                                    viewModel.updateUserName(editNameInput)
                                    isEditingName = false
                                }
                            },
                            modifier = Modifier.testTag("name_edit_save")
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = "Save", tint = Color.Green)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = userName, color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        TextButton(
                            onClick = {
                                triggerHaptics()
                                isEditingName = true
                            },
                            modifier = Modifier.testTag("name_edit_button")
                        ) {
                            Text(text = "Rename", color = AuraGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Notification permission status panel
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    if (notifGranted.value) AuraGold.copy(alpha = 0.3f) else Color(0xFFFF6B6B).copy(alpha = 0.5f),
                    RoundedCornerShape(16.dp)
                ),
            color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (notifGranted.value) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = if (notifGranted.value) AuraGold else Color(0xFFFF6B6B),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (notifGranted.value) "Notifications: Enabled" else "Notifications: Blocked",
                            color = textColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!notifGranted.value) {
                        TextButton(onClick = {
                            triggerHaptics()
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val activity = context as? android.app.Activity
                                val permanentlyDenied = activity != null &&
                                    !activity.shouldShowRequestPermissionRationale(
                                        android.Manifest.permission.POST_NOTIFICATIONS
                                    )
                                if (permanentlyDenied) {
                                    // OS will silent-deny — open Settings instead
                                    val i = Intent("android.settings.APP_NOTIFICATION_SETTINGS").apply {
                                        putExtra("android.provider.extra.APP_PACKAGE", context.packageName)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(i)
                                } else {
                                    notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                // Pre-Tiramisu: deep link to app notification settings
                                val i = Intent("android.settings.APP_NOTIFICATION_SETTINGS").apply {
                                    putExtra("android.provider.extra.APP_PACKAGE", context.packageName)
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(i)
                            }
                        }) {
                            Text("Allow", color = AuraGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Exact alarm row — required for on-the-dot delivery
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (exactGranted.value) Icons.Default.Alarm else Icons.Default.AlarmOff,
                            contentDescription = null,
                            tint = if (exactGranted.value) AuraGold else Color(0xFFFF6B6B),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (exactGranted.value) "Exact alarms: Enabled" else "Exact alarms: Disabled",
                            color = textColor.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!exactGranted.value) {
                        TextButton(onClick = {
                            triggerHaptics()
                            openExactAlarmSettings(context)
                        }) {
                            Text("Enable", color = AuraGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        triggerHaptics()
                        viewModel.fireRealTestNotification()
                    },
                    modifier = Modifier.testTag("send_test_notif")
                ) {
                    Text(
                        text = "Send test notification now",
                        color = AuraGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Reminders notification control panel
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Reminders", color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            IconButton(
                onClick = {
                    triggerHaptics()
                    isReminderPickerOpen = true
                },
                modifier = Modifier.testTag("add_reminder_button")
            ) {
                Icon(imageVector = Icons.Default.AddAlarm, contentDescription = "Add time", tint = AuraGold)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (reminders.isEmpty()) {
            Text(
                text = "No reminders set yet. Tap '+' to create one.",
                color = subColor,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                reminders.forEach { alarm ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(4.dp, RoundedCornerShape(16.dp))
                            .border(1.dp, textColor.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                        color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(imageVector = Icons.Default.Alarm, contentDescription = "Active alarm", tint = AuraGold, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    val hourStr = if (alarm.hour == 0 || alarm.hour == 12) "12" else (alarm.hour % 12).toString()
                                    val minuteStr = String.format("%02d", alarm.minute)
                                    val amPm = if (alarm.hour >= 12) "PM" else "AM"
                                    Text(
                                        text = "$hourStr:$minuteStr $amPm",
                                        color = textColor,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Focus: ${alarm.category}",
                                        color = subColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
                                Switch(
                                    checked = alarm.enabled,
                                    onCheckedChange = { active ->
                                        triggerHaptics()
                                        viewModel.toggleReminderFromView(alarm.id, active)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = AuraGold,
                                        uncheckedTrackColor = textColor.copy(alpha = 0.1f)
                                    ),
                                    modifier = Modifier.padding(end = 2.dp)
                                )
                                IconButton(
                                    onClick = {
                                        triggerHaptics()
                                        editingReminder = alarm
                                        isReminderPickerOpen = true
                                    },
                                    modifier = Modifier.testTag("edit_reminder_${alarm.id}")
                                ) {
                                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = AuraGold.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = {
                                    triggerHaptics()
                                    viewModel.deleteReminderFromView(alarm.id)
                                }) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = subColor.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Voice picker (TTS)
        val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
        val selectedVoiceId by viewModel.selectedVoiceId.collectAsStateWithLifecycle()

        if (availableVoices.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(20.dp))
                    .border(1.dp, textColor.copy(alpha = 0.12f), RoundedCornerShape(20.dp)),
                color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = "Voice", color = AuraGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pick the voice that reads your affirmations aloud.",
                        color = subColor,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableVoices.forEach { v ->
                            val isActive = selectedVoiceId == v.id
                            Surface(
                                modifier = Modifier
                                    .clickable {
                                        triggerHaptics()
                                        viewModel.setVoice(v.id)
                                    }
                                    .border(
                                        1.dp,
                                        if (isActive) AuraGold else textColor.copy(alpha = 0.12f),
                                        RoundedCornerShape(12.dp)
                                    ),
                                color = if (isActive) AuraGold.copy(alpha = 0.18f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when (v.gender) {
                                            "female" -> Icons.Default.Face
                                            "male" -> Icons.Default.Person
                                            else -> Icons.Default.RecordVoiceOver
                                        },
                                        contentDescription = v.label,
                                        tint = if (isActive) AuraGold else textColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = v.label,
                                        color = if (isActive) AuraGold else textColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        // General settings modifiers
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(20.dp))
                .border(1.dp, textColor.copy(alpha = 0.12f), RoundedCornerShape(20.dp)),
            color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "Haptics", color = AuraGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vibrate on interactions",
                        color = textColor.copy(alpha = 0.9f),
                        fontSize = 12.sp
                    )
                    Switch(
                        checked = hapticsEnabled,
                        onCheckedChange = { active ->
                            viewModel.toggleHaptics(active)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = AuraGold,
                            uncheckedTrackColor = textColor.copy(alpha = 0.1f)
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Destructive: wipe profile + return to onboarding
        var showResetDialog by remember { mutableStateOf(false) }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .clickable {
                    triggerHaptics()
                    showResetDialog = true
                }
                .testTag("reset_profile_button"),
            color = if (theme == "Dusk") AuraCardDark else AuraCardLight,
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = Color(0xFFFF6B6B),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reset Profile",
                        color = Color(0xFFFF6B6B),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Wipes name, favorites, reflections, streak, reminders. Restarts onboarding.",
                        color = subColor,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = { Text("Reset everything?", color = textColor, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "All favorites, reflections, streak days, and reminders will be deleted. Onboarding restarts. This cannot be undone.",
                        color = subColor,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showResetDialog = false
                            triggerHaptics()
                            viewModel.resetProfile()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B6B)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("reset_confirm_button")
                    ) {
                        Text("Wipe & Restart", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) {
                        Text("Cancel", color = textColor)
                    }
                },
                containerColor = if (theme == "Dusk") Color(0xFF1D1535) else Color.White,
                shape = RoundedCornerShape(20.dp)
            )
        }
    }

    if (isReminderPickerOpen) {
        OverlayReminderPickerDialog(
            existing = editingReminder,
            onDismiss = {
                isReminderPickerOpen = false
                editingReminder = null
            },
            onSave = { hour, minute, cat ->
                triggerHaptics()
                val editing = editingReminder
                if (editing != null) {
                    viewModel.editReminderFromView(editing.id, hour, minute, cat)
                } else {
                    viewModel.addReminderFromView(hour, minute, cat)
                }
                isReminderPickerOpen = false
                editingReminder = null
            },
            themeVal = theme,
            textColor = textColor
        )
    }
}

@Composable
fun OverlayReminderPickerDialog(
    existing: Reminder? = null,
    onDismiss: () -> Unit,
    onSave: (Int, Int, String) -> Unit,
    themeVal: String,
    textColor: Color
) {
    // Pre-fill from existing reminder (edit mode) or default (add mode)
    val initialHour24 = existing?.hour ?: 8
    val initialMinute = existing?.minute ?: 30
    val initialCategory = existing?.category ?: "Any"

    val initialDisplayHour = when {
        initialHour24 == 0 -> 12
        initialHour24 > 12 -> initialHour24 - 12
        else -> initialHour24
    }
    val initialAmPm = if (initialHour24 >= 12) "PM" else "AM"

    var selectedHour by remember(existing?.id) { mutableStateOf(initialDisplayHour) }
    var selectedMinute by remember(existing?.id) { mutableStateOf(initialMinute) }
    var selectedAmPm by remember(existing?.id) { mutableStateOf(initialAmPm) }
    var categoryFocus by remember(existing?.id) { mutableStateOf(initialCategory) }

    val backColor = if (themeVal == "Dusk") AuraDuskBackground else Color.White

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val finalHour = if (selectedAmPm == "PM" && selectedHour != 12) {
                        selectedHour + 12
                    } else if (selectedAmPm == "AM" && selectedHour == 12) {
                        0
                    } else {
                        selectedHour
                    }
                    onSave(finalHour, selectedMinute, categoryFocus)
                },
                colors = ButtonDefaults.buttonColors(containerColor = AuraGold),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(
                    text = if (existing != null) "Update Reminder" else "Save Reminder",
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        title = {
            Text(
                text = if (existing != null) "Edit Alarm" else "New Alarm",
                color = textColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Time hero card — large display + quick presets
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, textColor.copy(alpha = 0.12f), RoundedCornerShape(20.dp)),
                    color = textColor.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Live time display
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // hour col
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "HOUR",
                                    color = AuraGold,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.5.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(textColor.copy(alpha = 0.08f))
                                            .border(1.dp, textColor.copy(alpha = 0.12f), CircleShape)
                                            .clickable { if (selectedHour > 1) selectedHour-- },
                                        contentAlignment = Alignment.Center
                                    ) { Text("−", color = textColor, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                                    Text(
                                        text = String.format("%02d", selectedHour),
                                        color = textColor,
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Serif,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(textColor.copy(alpha = 0.08f))
                                            .border(1.dp, textColor.copy(alpha = 0.12f), CircleShape)
                                            .clickable { if (selectedHour < 12) selectedHour++ },
                                        contentAlignment = Alignment.Center
                                    ) { Text("+", color = textColor, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                                }
                            }

                            // Colon matches digit row baseline — empty label + matching spacer
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = " ",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.5.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier.height(34.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = ":",
                                        color = AuraGold,
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Serif
                                    )
                                }
                            }

                            // minute col
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "MINUTE",
                                    color = AuraGold,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.5.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(textColor.copy(alpha = 0.08f))
                                            .border(1.dp, textColor.copy(alpha = 0.12f), CircleShape)
                                            .clickable { selectedMinute = (selectedMinute - 1 + 60) % 60 },
                                        contentAlignment = Alignment.Center
                                    ) { Text("−", color = textColor, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                                    BasicTextFieldNumeric(
                                        value = selectedMinute,
                                        onValueChange = { v -> selectedMinute = v.coerceIn(0, 59) },
                                        textColor = textColor,
                                        fontSize = 44.sp,
                                        width = 70.dp
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(textColor.copy(alpha = 0.08f))
                                            .border(1.dp, textColor.copy(alpha = 0.12f), CircleShape)
                                            .clickable { selectedMinute = (selectedMinute + 1) % 60 },
                                        contentAlignment = Alignment.Center
                                    ) { Text("+", color = textColor, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Segmented AM/PM
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(textColor.copy(alpha = 0.08f))
                                .border(1.dp, textColor.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                                .padding(3.dp)
                        ) {
                            listOf("AM", "PM").forEach { p ->
                                val active = selectedAmPm == p
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (active) AuraGold else Color.Transparent)
                                        .clickable { selectedAmPm = p }
                                        .padding(horizontal = 28.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = p,
                                        color = if (active) Color.Black else textColor.copy(alpha = 0.7f),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick presets row
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Quick presets",
                        color = textColor.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        data class TimePreset(val label: String, val icon: ImageVector, val h12: Int, val m: Int, val ampm: String)
                        val presets = listOf(
                            TimePreset("Dawn", Icons.Default.WbSunny, 7, 0, "AM"),
                            TimePreset("Morning", Icons.Default.WbSunny, 8, 30, "AM"),
                            TimePreset("Noon", Icons.Default.LightMode, 12, 0, "PM"),
                            TimePreset("Evening", Icons.Default.NightsStay, 6, 0, "PM"),
                            TimePreset("Night", Icons.Default.DarkMode, 10, 0, "PM")
                        )
                        presets.forEach { p ->
                            val isActive = selectedHour == p.h12 && selectedMinute == p.m && selectedAmPm == p.ampm
                            Surface(
                                modifier = Modifier
                                    .clickable {
                                        selectedHour = p.h12
                                        selectedMinute = p.m
                                        selectedAmPm = p.ampm
                                    }
                                    .border(
                                        1.dp,
                                        if (isActive) AuraGold else textColor.copy(alpha = 0.12f),
                                        RoundedCornerShape(12.dp)
                                    ),
                                color = if (isActive) AuraGold.copy(alpha = 0.18f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = p.icon,
                                        contentDescription = p.label,
                                        tint = if (isActive) AuraGold else textColor.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = p.label,
                                        color = if (isActive) AuraGold else textColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Category Focus — with category color dot
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Category focus",
                        color = textColor.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val cats = listOf("Any", "Confidence", "Gratitude", "Health", "Love", "Success", "Calm")
                        cats.forEach { cat ->
                            val active = categoryFocus == cat
                            val dotColor = if (cat == "Any") AuraGold
                            else AffirmationLibrary.categoryGradients[cat]?.let { parseHexColor(it.first) } ?: AuraGold
                            Surface(
                                modifier = Modifier
                                    .clickable { categoryFocus = cat }
                                    .border(
                                        1.dp,
                                        if (active) AuraGold else textColor.copy(alpha = 0.12f),
                                        RoundedCornerShape(12.dp)
                                    ),
                                color = if (active) AuraGold.copy(alpha = 0.18f) else textColor.copy(alpha = 0.05f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = cat,
                                        color = if (active) AuraGold else textColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Live "Next fire" preview
                run {
                    val previewHour24 = when {
                        selectedAmPm == "PM" && selectedHour != 12 -> selectedHour + 12
                        selectedAmPm == "AM" && selectedHour == 12 -> 0
                        else -> selectedHour
                    }
                    val now = java.util.Calendar.getInstance()
                    val target = java.util.Calendar.getInstance().apply {
                        set(java.util.Calendar.HOUR_OF_DAY, previewHour24)
                        set(java.util.Calendar.MINUTE, selectedMinute)
                        set(java.util.Calendar.SECOND, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }
                    val fireToday = target.after(now)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AuraGold.copy(alpha = 0.10f))
                            .border(1.dp, AuraGold.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = AuraGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Next fire: ${if (fireToday) "Today" else "Tomorrow"} at " +
                                "${selectedHour}:${String.format("%02d", selectedMinute)} $selectedAmPm",
                            color = textColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        containerColor = backColor,
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun OnboardingScreen(viewModel: AuraViewModel, triggerHaptics: () -> Unit) {
    var step by remember { mutableStateOf(1) } // 1: Bio Name, 2: Decks focus selection, 3: Reminders Alarms
    var nameInput by remember { mutableStateOf("") }
    val selectedDecks = remember { mutableStateOf(listOf("Confidence", "Gratitude", "Calm")) }

    var selectedHour by remember { mutableStateOf(8) }
    var selectedMinute by remember { mutableStateOf(30) }
    var amPmSelected by remember { mutableStateOf("AM") }

    // Defer completeOnboarding into perm result so notif perm answered first
    var pendingOnboard by remember { mutableStateOf<OnboardingPayload?>(null) }
    val context = LocalContext.current

    val notifPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Granted or denied — finish onboard. Alarm fires; notifier perm-gated at show time.
        pendingOnboard?.let { p ->
            viewModel.completeOnboarding(p.name, p.cats, p.hour, p.minute)
            pendingOnboard = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(26.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Logo Glyph
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(65.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE8C97A).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AllInclusive,
                    contentDescription = "Cosmic Aura",
                    tint = Color(0xFFE8C97A),
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "AURA",
                fontFamily = FontFamily.Serif,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp
            )
            Text(
                text = "Sanctuary of Daily Affirmations",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Stepped layout switcher
        when (step) {
            1 -> {
                Column(
                    modifier = Modifier.padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "What is your name?",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "We'll use this to personalize your affirmations and voice reader.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 14.sp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        placeholder = { Text("Enter your name") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFE8C97A),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                            unfocusedTextColor = Color.White,
                            focusedTextColor = Color.White,
                            unfocusedPlaceholderColor = Color.White.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )
                }

                val nameValid = nameInput.trim().isNotEmpty()
                if (!nameValid) {
                    Text(
                        text = "Name required to continue",
                        color = Color(0xFFFF9AA2),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                    )
                }
                Button(
                    onClick = {
                        triggerHaptics()
                        step = 2
                    },
                    enabled = nameValid,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE8C97A),
                        disabledContainerColor = Color(0xFFE8C97A).copy(alpha = 0.35f),
                        disabledContentColor = Color.Black.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("onboarding_next_1")
                ) {
                    Text(text = "Get Started →", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            2 -> {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "What would you like to focus on?",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pick a few to start. You can change these anytime.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    listOf("Confidence", "Gratitude", "Health", "Love", "Success", "Calm").forEach { cat ->
                        val isSelected = selectedDecks.value.contains(cat)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    triggerHaptics()
                                    if (isSelected) {
                                        if (selectedDecks.value.size > 1) {
                                            selectedDecks.value = selectedDecks.value.filterNot { it == cat }
                                        }
                                    } else {
                                        selectedDecks.value = selectedDecks.value + cat
                                    }
                                }
                                .border(
                                    1.dp,
                                    if (isSelected) Color(0xFFE8C97A) else Color.White.copy(alpha = 0.15f),
                                    RoundedCornerShape(14.dp)
                                ),
                            color = if (isSelected) Color(0xFFE8C97A).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.03f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left accent highlight bar
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .fillMaxHeight()
                                        .background(
                                            if (isSelected) Color(0xFFE8C97A) else Color.White.copy(alpha = 0.15f)
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = cat, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { _ ->
                                            triggerHaptics()
                                            if (isSelected) {
                                                if (selectedDecks.value.size > 1) {
                                                    selectedDecks.value = selectedDecks.value.filterNot { it == cat }
                                                }
                                            } else {
                                                selectedDecks.value = selectedDecks.value + cat
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = Color(0xFFE8C97A),
                                            checkmarkColor = Color.Black
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = { step = 1 },
                        modifier = Modifier.weight(0.5f)
                    ) {
                        Text(text = "Back", color = Color.White)
                    }

                    Button(
                        onClick = {
                            triggerHaptics()
                            step = 3
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE8C97A)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("onboarding_next_2")
                    ) {
                        Text(text = "Continue →", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }

            3 -> {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Set Your Morning Focus",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Choose when you would like your daily affirmations ready of a morning.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(32.dp))

                    // Modern Time Selection (Onboarding version)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // hour
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "HOUR", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (selectedHour > 1) selectedHour-- },
                                    modifier = Modifier.size(36.dp).background(Color.White.copy(alpha = 0.1f), CircleShape)
                                ) { Text("-", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                                Text(
                                    text = selectedHour.toString(), 
                                    color = Color.White, 
                                    fontSize = 42.sp, 
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                IconButton(
                                    onClick = { if (selectedHour < 12) selectedHour++ },
                                    modifier = Modifier.size(36.dp).background(Color.White.copy(alpha = 0.1f), CircleShape)
                                ) { Text("+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                            }
                        }

                        Text(text = ":", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 6.dp))

                        // minute (any 0-59)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "MINUTE", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { selectedMinute = (selectedMinute - 1 + 60) % 60 },
                                    modifier = Modifier.size(36.dp).background(Color.White.copy(alpha = 0.1f), CircleShape)
                                ) { Text("-", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                                BasicTextFieldNumeric(
                                    value = selectedMinute,
                                    onValueChange = { v -> selectedMinute = v.coerceIn(0, 59) },
                                    textColor = Color.White,
                                    fontSize = 42.sp,
                                    width = 80.dp
                                )
                                IconButton(
                                    onClick = { selectedMinute = (selectedMinute + 1) % 60 },
                                    modifier = Modifier.size(36.dp).background(Color.White.copy(alpha = 0.1f), CircleShape)
                                ) { Text("+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // AM / PM Toggle (Onboarding version)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .padding(4.dp)
                    ) {
                        listOf("AM", "PM").forEach { p ->
                            val active = amPmSelected == p
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) AuraGold else Color.Transparent)
                                    .clickable { amPmSelected = p }
                                    .padding(horizontal = 24.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = p,
                                    color = if (active) Color.Black else Color.White.copy(alpha = 0.6f),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TextButton(
                        onClick = { step = 2 },
                        modifier = Modifier.weight(0.4f).height(54.dp)
                    ) {
                        Text(text = "Back", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            triggerHaptics()
                            val parsedHour = if (amPmSelected == "PM" && selectedHour != 12) {
                                selectedHour + 12
                            } else if (amPmSelected == "AM" && selectedHour == 12) {
                                0
                            } else {
                                selectedHour
                            }
                            val payload = OnboardingPayload(
                                name = nameInput,
                                cats = selectedDecks.value,
                                hour = parsedHour,
                                minute = selectedMinute
                            )
                            // If perm needed, defer onboard completion until result; else proceed now.
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !checkNotifPermission(context)
                            ) {
                                pendingOnboard = payload
                                notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.completeOnboarding(
                                    name = payload.name,
                                    categories = payload.cats,
                                    hour = payload.hour,
                                    minute = payload.minute
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AuraGold),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("onboarding_complete")
                    ) {
                        Text(text = "Enter Sanctuary", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
