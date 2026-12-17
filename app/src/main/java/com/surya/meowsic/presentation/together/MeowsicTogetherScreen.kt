package com.surya.meowsic.presentation.together

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.auth.YouTubeAccountManager
import com.surya.meowsic.data.together.MeowsicTogetherEngine
import com.surya.meowsic.data.together.TogetherConnectionState
import com.surya.meowsic.data.together.TogetherUiState
import com.surya.meowsic.data.together.UserInfo
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill
import kotlinx.coroutines.delay

private val TogetherCanvas = Color(0xFF000000)
private val TogetherCrimson = Color(0xFFFA243C)
private val TogetherEmerald = Color(0xFF30D158)
private val TogetherAmber = Color(0xFFFF9F0A)
private val TogetherDestructive = Color(0xFFFF453A)
private val TogetherDestructiveFill = Color(0xFFFF3B30).copy(alpha = 0.16f)
private val TogetherGlassFill = Color(0xFF141416).copy(alpha = 0.78f)
private val TogetherInnerPillFill = Color.White.copy(alpha = 0.08f)
private val TogetherSheetBg = Color(0xFF121214)
private val TogetherHairline = Color.White.copy(alpha = 0.08f)
private val TogetherMutedText = Color.White.copy(alpha = 0.62f)
private val TogetherMicroLabel = Color.White.copy(alpha = 0.45f)

private val TogetherTopLitBorderBrush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.04f))
)

internal fun formatTogetherRoomCode(code: String): String =
    code.chunked(4).joinToString("  ·  ")

/**
 * Apple Music / SharePlay-inspired Listen Together screen in pure AMOLED + crimson glass.
 * All WebSocket, room, approval, blocking, and QR logic remains delegated to MeowsicTogetherEngine.
 */
@Composable
fun MeowsicTogetherScreen(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val state by MeowsicTogetherEngine.state.collectAsState()
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        MeowsicTogetherEngine.ensureConnected(context)
    }

    val auroraAlpha by animateFloatAsState(
        targetValue = if (state.inRoom) 0.22f else 0.15f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "togetherAuroraAlpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val screenBackdrop = rememberLayerBackdrop()
        val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TogetherCanvas)
        ) {
            // Subtle top ambient crimson aurora glow
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .align(Alignment.TopCenter)
            ) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(TogetherCrimson.copy(alpha = auroraAlpha), Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 0.92f
                    )
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(screenBackdrop)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 76.dp, bottom = 28.dp)
                ) {
                    AnimatedContent(
                        targetState = state.inRoom,
                        transitionSpec = {
                            fadeIn(tween(240, easing = FastOutSlowInEasing))
                                .togetherWith(fadeOut(tween(160, easing = FastOutSlowInEasing)))
                        },
                        label = "togetherRoomSwitch"
                    ) { inRoom ->
                        if (inRoom) {
                            LiveRoomDashboard(state = state)
                        } else {
                            TogetherLobby(state = state)
                        }
                    }
                }

                // Sibling Floating Top Bar
                TogetherTopBar(
                    state = state,
                    screenBackdrop = screenBackdrop,
                    liquidGlassEnabled = liquidGlassEnabled,
                    onBack = onDismiss,
                    onOpenSettings = { showSettingsSheet = true },
                    onRetryConnect = { MeowsicTogetherEngine.connect() },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                )

                if (showSettingsSheet) {
                    TogetherSettingsBottomSheet(
                        state = state,
                        onDismiss = { showSettingsSheet = false }
                    )
                }
            }
        }
    }
}

// ===========================================================================
// SHARED GLASS PRIMITIVES & MICRO ANIMATIONS
// ===========================================================================

@Composable
private fun TogetherGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderBrush: Brush = TogetherTopLitBorderBrush,
    fillColor: Color = TogetherGlassFill,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillColor, shape)
            .border(0.5.dp, borderBrush, shape),
        content = content
    )
}

@Composable
private fun TogetherMicroLabel(
    text: String,
    color: Color = TogetherMicroLabel,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp
        ),
        color = color,
        modifier = modifier
    )
}

@Composable
private fun TogetherSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = TogetherCrimson,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
    uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
    uncheckedBorderColor = Color.White.copy(alpha = 0.12f)
)

@Composable
private fun TogetherCrimsonCta(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "ctaPressScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (enabled) TogetherCrimson else Color.White.copy(alpha = 0.10f),
        animationSpec = tween(220),
        label = "ctaBgColor"
    )
    val textColor by animateColorAsState(
        targetValue = if (enabled) Color.White else Color.White.copy(alpha = 0.36f),
        animationSpec = tween(220),
        label = "ctaTextColor"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .then(
                if (!enabled) Modifier.border(0.5.dp, TogetherHairline, CircleShape) else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp
        )
    }
}

@Composable
private fun TogetherMonogramAvatar(
    name: String,
    isHostStyle: Boolean = false,
    size: Dp = 40.dp
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val gradient = remember(isHostStyle, initial) {
        if (isHostStyle) {
            Brush.linearGradient(listOf(Color(0xFFFF375F), TogetherCrimson, Color(0xFFB5122B)))
        } else {
            val code = initial.firstOrNull()?.code ?: 0
            when (code % 3) {
                0 -> Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF7C3AED)))
                1 -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF2563EB)))
                else -> Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFF97316)))
            }
        }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(gradient, CircleShape)
            .border(0.5.dp, Color.White.copy(alpha = 0.20f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = Color.White,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TogetherMiniEqualizer(
    color: Color = TogetherEmerald,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "miniEq")
    val bar1 by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(460), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by infinite.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(380), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "eq3"
    )
    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(bar1, bar2, bar3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(fraction)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun TogetherGlassActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean = false,
    accentColor: Color = TogetherCrimson,
    contentTint: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val bgColor = if (active) accentColor.copy(alpha = 0.22f) else TogetherInnerPillFill
    val borderColor = if (active) accentColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f)
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(bgColor, shape)
            .border(0.5.dp, borderColor, shape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentTint,
            maxLines = 1
        )
    }
}

// ===========================================================================
// TOP FLOATING BAR
// ===========================================================================

@Composable
private fun TogetherTopBar(
    state: TogetherUiState,
    screenBackdrop: LayerBackdrop,
    liquidGlassEnabled: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "statusPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "statusPulseAlpha"
    )
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "statusPulseScale"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.liquidGlassIconButton(
                            backdrop = screenBackdrop,
                            enabled = true,
                            isDark = true,
                        )
                    } else {
                        Modifier
                            .background(TogetherGlassFill, CircleShape)
                            .border(0.5.dp, TogetherTopLitBorderBrush, CircleShape)
                    }
                )
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        // Center Live Status Pill
        Box(
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.liquidGlassPill(
                            backdrop = screenBackdrop,
                            enabled = true,
                            isDark = true,
                        )
                    } else {
                        Modifier
                            .background(TogetherGlassFill, CircleShape)
                            .border(0.5.dp, TogetherTopLitBorderBrush, CircleShape)
                    }
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (val status = state.connectionState) {
                    is TogetherConnectionState.Connected -> {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(TogetherEmerald.copy(alpha = pulseAlpha))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (status.latencyMs > 0L) "Online · ${status.latencyMs} ms" else "Online",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    is TogetherConnectionState.Connecting -> {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(TogetherAmber.copy(alpha = pulseAlpha))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reconnecting…",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    is TogetherConnectionState.Error -> {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TogetherDestructive)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Offline",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = TogetherDestructive
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Retry",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TogetherCrimson,
                            modifier = Modifier.clickable { onRetryConnect() }
                        )
                    }
                    TogetherConnectionState.Disconnected -> {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TogetherMicroLabel)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Offline",
                            fontSize = 12.sp,
                            color = TogetherMutedText
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Connect",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TogetherCrimson,
                            modifier = Modifier.clickable { onRetryConnect() }
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(42.dp)
                .then(
                    if (liquidGlassEnabled) {
                        Modifier.liquidGlassIconButton(
                            backdrop = screenBackdrop,
                            enabled = true,
                            isDark = true,
                        )
                    } else {
                        Modifier
                            .background(TogetherGlassFill, CircleShape)
                            .border(0.5.dp, TogetherTopLitBorderBrush, CircleShape)
                    }
                )
                .clip(CircleShape)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Settings",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ===========================================================================
// LOBBY (WHEN NOT IN ROOM)
// ===========================================================================

@Composable
private fun TogetherLobby(state: TogetherUiState) {
    var displayNameInput by rememberSaveable {
        val ytAccount = YouTubeAccountManager.accountState.value
        val accountFallback = if (ytAccount.isLoggedIn && ytAccount.accountName.isNotBlank()) {
            ytAccount.accountName
        } else {
            ""
        }
        mutableStateOf(
            state.myDisplayName
                .ifBlank { accountFallback }
                .take(30)
        )
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Host, 1 = Join
    var joinCodeInput by rememberSaveable { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current

    Column(modifier = Modifier.fillMaxWidth()) {
        // Hero Header
        Text(
            text = "Listen Together",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Stream in perfect sync with friends anywhere in the world.",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = TogetherMutedText
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Identity Pill Card (single compact glass card, zero nested borders)
        TogetherGlassCard(cornerRadius = 22.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TogetherMonogramAvatar(
                    name = displayNameInput,
                    isHostStyle = true,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    TogetherMicroLabel("DISPLAY NAME")
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (displayNameInput.isEmpty()) {
                            Text(
                                text = "Enter your name",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.35f)
                            )
                        }
                        BasicTextField(
                            value = displayNameInput,
                            onValueChange = { raw -> displayNameInput = raw.take(30) },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(TogetherCrimson),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit display name",
                    tint = Color.White.copy(alpha = 0.38f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Animated Sliding Segmented Control (Host a Room | Join a Room)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(CircleShape)
                .background(TogetherGlassFill, CircleShape)
                .border(0.5.dp, TogetherTopLitBorderBrush, CircleShape)
                .padding(4.dp)
        ) {
            val halfWidth = maxWidth / 2f
            val indicatorOffset by animateDpAsState(
                targetValue = if (selectedTab == 0) 0.dp else halfWidth,
                animationSpec = spring(stiffness = 500f),
                label = "togetherSegSlide"
            )

            // Sliding crimson-tinted glass active pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(halfWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                TogetherCrimson.copy(alpha = 0.92f),
                                TogetherCrimson.copy(alpha = 0.78f)
                            )
                        ),
                        CircleShape
                    )
                    .border(0.5.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                listOf("Host a Room", "Join a Room").forEachIndexed { idx, label ->
                    val isSelected = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { selectedTab = idx }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) Color.White else TogetherMutedText
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(tween(200, easing = FastOutSlowInEasing))
                    .togetherWith(fadeOut(tween(150, easing = FastOutSlowInEasing)))
            },
            label = "togetherLobbyMode"
        ) { tab ->
            if (tab == 0) {
                // HOST A ROOM CARD (SharePlay concentric pulsing rings)
                val pulse = rememberInfiniteTransition(label = "sharePlayRings")
                val ring1Scale by pulse.animateFloat(
                    initialValue = 1.0f,
                    targetValue = 1.55f,
                    animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Restart),
                    label = "ring1Scale"
                )
                val ring1Alpha by pulse.animateFloat(
                    initialValue = 0.34f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Restart),
                    label = "ring1Alpha"
                )
                val ring2Scale by pulse.animateFloat(
                    initialValue = 1.0f,
                    targetValue = 1.32f,
                    animationSpec = infiniteRepeatable(tween(2000, delayMillis = 550, easing = FastOutSlowInEasing), RepeatMode.Restart),
                    label = "ring2Scale"
                )
                val ring2Alpha by pulse.animateFloat(
                    initialValue = 0.28f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(tween(2000, delayMillis = 550, easing = FastOutSlowInEasing), RepeatMode.Restart),
                    label = "ring2Alpha"
                )

                TogetherGlassCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .graphicsLayer {
                                        scaleX = ring1Scale
                                        scaleY = ring1Scale
                                        alpha = ring1Alpha
                                    }
                                    .border(1.5.dp, TogetherCrimson, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .graphicsLayer {
                                        scaleX = ring2Scale
                                        scaleY = ring2Scale
                                        alpha = ring2Alpha
                                    }
                                    .border(1.5.dp, TogetherCrimson, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(TogetherCrimson.copy(alpha = 0.20f), CircleShape)
                                    .border(1.dp, TogetherCrimson.copy(alpha = 0.50f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = TogetherCrimson,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Start a Live Session",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Everyone hears the same track at the exact same moment. You stay in control.",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = TogetherMutedText,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        TogetherCrimsonCta(
                            text = "Create Room",
                            enabled = displayNameInput.isNotBlank(),
                            onClick = {
                                focusManager.clearFocus()
                                MeowsicTogetherEngine.createRoom(displayNameInput.trim())
                            }
                        )
                    }
                }
            } else {
                // JOIN A ROOM CARD
                val canJoin = displayNameInput.isNotBlank() && joinCodeInput.length == 8
                val codeShape = RoundedCornerShape(18.dp)

                TogetherGlassCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp)
                    ) {
                        TogetherMicroLabel("ENTER ROOM CODE")
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .clip(codeShape)
                                .background(Color.White.copy(alpha = 0.06f), codeShape)
                                .border(
                                    0.75.dp,
                                    if (joinCodeInput.length == 8) {
                                        TogetherCrimson.copy(alpha = 0.6f)
                                    } else {
                                        Color.White.copy(alpha = 0.14f)
                                    },
                                    codeShape
                                )
                                .padding(start = 18.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (joinCodeInput.isEmpty()) {
                                    Text(
                                        text = "W27B W1N4",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        letterSpacing = 3.sp,
                                        color = Color.White.copy(alpha = 0.25f)
                                    )
                                }
                                BasicTextField(
                                    value = joinCodeInput,
                                    onValueChange = { input ->
                                        joinCodeInput = input.filter { it.isLetterOrDigit() }.take(8).uppercase()
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        letterSpacing = 3.sp
                                    ),
                                    cursorBrush = SolidColor(TogetherCrimson),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TogetherInnerPillFill, RoundedCornerShape(12.dp))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        val text = clipboardManager.getText()?.text.orEmpty()
                                        val extracted = text.filter { it.isLetterOrDigit() }.take(8).uppercase()
                                        if (extracted.isNotBlank()) {
                                            joinCodeInput = extracted
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = "Paste",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Paste",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        TogetherCrimsonCta(
                            text = "Join Room",
                            enabled = canJoin,
                            onClick = {
                                focusManager.clearFocus()
                                MeowsicTogetherEngine.joinRoom(joinCodeInput, displayNameInput.trim())
                            }
                        )
                    }
                }
            }
        }
    }
}

// ===========================================================================
// LIVE ROOM DASHBOARD (WHEN IN ROOM)
// ===========================================================================

@Composable
private fun LiveRoomDashboard(state: TogetherUiState) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var codeCopied by remember { mutableStateOf(false) }
    var showQrInvite by rememberSaveable { mutableStateOf(false) }

    val pulse = rememberInfiniteTransition(label = "liveDotPulse")
    val liveDotAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "liveDotAlpha"
    )

    LaunchedEffect(codeCopied) {
        if (codeCopied) {
            delay(2000L)
            codeCopied = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // 1. LIVE ROOM TICKET CARD
        TogetherGlassCard(cornerRadius = 24.dp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                TogetherCrimson.copy(alpha = 0.14f),
                                TogetherEmerald.copy(alpha = 0.04f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(TogetherEmerald.copy(alpha = 0.16f), CircleShape)
                                .border(0.5.dp, TogetherEmerald.copy(alpha = 0.40f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(TogetherEmerald.copy(alpha = liveDotAlpha))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LIVE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = TogetherEmerald
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(TogetherInnerPillFill, CircleShape)
                                .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (state.isHost) "HOST" else "LISTENER",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = formatTogetherRoomCode(state.roomCode),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        letterSpacing = 2.sp,
                        color = Color.White,
                        maxLines = 1
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TogetherGlassActionPill(
                            label = if (codeCopied) "Copied!" else "Copy",
                            icon = if (codeCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            active = codeCopied,
                            accentColor = TogetherEmerald,
                            contentTint = if (codeCopied) TogetherEmerald else Color.White,
                            onClick = {
                                clipboardManager.setText(AnnotatedString(state.roomCode))
                                codeCopied = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TogetherGlassActionPill(
                            label = "Share",
                            icon = Icons.Rounded.Share,
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my Meowsic Listen Together room!\nRoom Code: ${state.roomCode}"
                                    )
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Room Code"))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TogetherGlassActionPill(
                            label = "QR Code",
                            icon = Icons.Rounded.QrCode,
                            active = showQrInvite,
                            accentColor = TogetherCrimson,
                            contentTint = if (showQrInvite) Color.White else Color.White,
                            onClick = { showQrInvite = !showQrInvite },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AnimatedVisibility(
                        visible = showQrInvite,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White,
                                modifier = Modifier.size(184.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MeowsicQrCanvas(content = state.roomCode)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Scan with phone camera to join room",
                                fontSize = 12.sp,
                                color = TogetherMutedText
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. NOW PLAYING SYNC CARD
        state.currentTrack?.let { track ->
            TogetherGlassCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(TogetherInnerPillFill),
                            contentAlignment = Alignment.Center
                        ) {
                            if (track.thumbnail.isNotBlank()) {
                                AsyncImage(
                                    model = track.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = TogetherMutedText,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title.ifEmpty { "Syncing track…" },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = track.artist.ifEmpty { "Live Sync" },
                                fontSize = 12.sp,
                                color = TogetherMutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(TogetherEmerald.copy(alpha = 0.14f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TogetherMiniEqualizer(color = TogetherEmerald)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Synced",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TogetherEmerald
                            )
                        }

                        if (!state.isHost) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(TogetherInnerPillFill, CircleShape)
                                    .border(0.5.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                    .clickable { MeowsicTogetherEngine.requestSync() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Resync",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (state.bufferingUsers.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 2.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = TogetherAmber
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Waiting for friends to buffer…",
                                fontSize = 11.sp,
                                color = TogetherAmber
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 3. PENDING JOIN REQUESTS (Host Only)
        if (state.isHost && state.pendingJoinRequests.isNotEmpty()) {
            TogetherGlassCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    TogetherMicroLabel("JOIN REQUESTS · ${state.pendingJoinRequests.size}")
                    Spacer(modifier = Modifier.height(12.dp))

                    state.pendingJoinRequests.forEachIndexed { index, req ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(TogetherHairline)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = req.username,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(TogetherDestructiveFill, CircleShape)
                                        .border(0.5.dp, TogetherDestructive.copy(alpha = 0.4f), CircleShape)
                                        .clickable { MeowsicTogetherEngine.rejectJoin(req.userId) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text("Decline", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TogetherDestructive)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(TogetherCrimson, CircleShape)
                                        .clickable { MeowsicTogetherEngine.approveJoin(req.userId) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text("Accept", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // PENDING SONG SUGGESTIONS (Host Only)
        if (state.isHost && state.pendingSuggestions.isNotEmpty()) {
            TogetherGlassCard(
                cornerRadius = 22.dp,
                borderBrush = SolidColor(TogetherAmber.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TogetherAmber)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TogetherMicroLabel("SONG REQUESTS · ${state.pendingSuggestions.size}", color = TogetherAmber)
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    state.pendingSuggestions.forEachIndexed { index, suggestion ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(TogetherHairline)
                            )
                        }
                        val track = suggestion.trackInfo
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track?.title?.ifEmpty { "Suggested song" } ?: "Suggested song",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${suggestion.fromUsername} · ${track?.artist.orEmpty().ifEmpty { "Artist" }}",
                                    fontSize = 12.sp,
                                    color = TogetherMutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(TogetherDestructiveFill, CircleShape)
                                        .border(0.5.dp, TogetherDestructive.copy(alpha = 0.4f), CircleShape)
                                        .clickable { MeowsicTogetherEngine.rejectSuggestion(suggestion.suggestionId) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text("Decline", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TogetherDestructive)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(TogetherCrimson, CircleShape)
                                        .clickable { MeowsicTogetherEngine.acceptAndPlaySuggestion(suggestion) }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text("Play", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 4. HOST CONTROLS (iOS Grouped Inset List)
        if (state.isHost) {
            TogetherMicroLabel("HOST CONTROLS", modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            TogetherGlassCard(cornerRadius = 22.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-approve joins",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Anyone with the code enters without asking",
                            fontSize = 12.sp,
                            color = TogetherMutedText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = state.autoApproveJoins,
                        onCheckedChange = { MeowsicTogetherEngine.updateAutoApprove(it) },
                        colors = TogetherSwitchColors()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp)
                        .height(0.5.dp)
                        .background(TogetherHairline)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Participant music control",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Auto-play songs picked by listeners in the room",
                            fontSize = 12.sp,
                            color = TogetherMutedText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = state.allowParticipantControl,
                        onCheckedChange = { MeowsicTogetherEngine.updateAllowParticipantControl(it) },
                        colors = TogetherSwitchColors()
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        // 5. LISTENING NOW SECTION
        TogetherMicroLabel(
            text = "LISTENING NOW · ${state.users.size}",
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        TogetherGlassCard(cornerRadius = 22.dp) {
            state.users.forEachIndexed { index, user ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 66.dp)
                            .height(0.5.dp)
                            .background(TogetherHairline)
                    )
                }
                ListenerRow(
                    user = user,
                    isHostViewer = state.isHost,
                    isMe = (user.userId == state.myUserId),
                    onKick = { MeowsicTogetherEngine.kickUser(user.userId) },
                    onBlock = { MeowsicTogetherEngine.blockUser(user.username) }
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // 6. LEAVE ROOM (Refined Destructive Glass Pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(CircleShape)
                .background(TogetherDestructiveFill, CircleShape)
                .border(1.dp, TogetherDestructive.copy(alpha = 0.45f), CircleShape)
                .clickable { MeowsicTogetherEngine.leaveRoom() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Logout,
                contentDescription = null,
                tint = TogetherDestructive,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Leave Room",
                color = TogetherDestructive,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ListenerRow(
    user: UserInfo,
    isHostViewer: Boolean,
    isMe: Boolean,
    onKick: () -> Unit,
    onBlock: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TogetherMonogramAvatar(
            name = user.username.ifEmpty { "G" },
            isHostStyle = user.isHost,
            size = 38.dp
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user.username.ifEmpty { "Guest" },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                if (isMe) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f), CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "You",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TogetherMutedText
                        )
                    }
                }
                if (user.isHost) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(TogetherEmerald.copy(alpha = 0.16f), CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Host",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TogetherEmerald
                        )
                    }
                }
            }
        }

        if (isHostViewer && !isMe) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(TogetherInnerPillFill, CircleShape)
                        .border(0.5.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .clickable { MeowsicTogetherEngine.transferHost(user.userId) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Make Host",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Make Host",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.PersonRemove,
                            contentDescription = "Manage user",
                            tint = TogetherMutedText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Make room host") },
                            onClick = {
                                showMenu = false
                                MeowsicTogetherEngine.transferHost(user.userId)
                            },
                            leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Kick from room") },
                            onClick = {
                                showMenu = false
                                onKick()
                            },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Block user") },
                            onClick = {
                                showMenu = false
                                onBlock()
                            },
                            leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null) }
                        )
                    }
                }
            }
        } else {
            TogetherMiniEqualizer(color = TogetherEmerald)
        }
    }
}

// ===========================================================================
// SETTINGS MODAL BOTTOM SHEET
// ===========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TogetherSettingsBottomSheet(
    state: TogetherUiState,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customUrlInput by rememberSaveable(state.customServerUrl) { mutableStateOf(state.customServerUrl) }
    var useDefaultServer by rememberSaveable(state.customServerUrl) { mutableStateOf(state.customServerUrl.isBlank()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = TogetherSheetBg,
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Together Settings",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(22.dp))

            TogetherMicroLabel("RELAY SERVER", modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            TogetherGlassCard(
                cornerRadius = 22.dp,
                fillColor = Color.White.copy(alpha = 0.06f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            useDefaultServer = true
                            customUrlInput = ""
                            MeowsicTogetherEngine.updateCustomServerUrl("")
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TogetherRadioCircle(selected = useDefaultServer)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = MeowsicTogetherEngine.DEFAULT_SERVER_LABEL,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Standard open community relay",
                            fontSize = 12.sp,
                            color = TogetherMutedText
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 52.dp)
                        .height(0.5.dp)
                        .background(TogetherHairline)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { useDefaultServer = false }
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TogetherRadioCircle(selected = !useDefaultServer)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Custom Server",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Text(
                                text = "Enter custom wss:// address",
                                fontSize = 12.sp,
                                color = TogetherMutedText
                            )
                        }
                    }

                    AnimatedVisibility(visible = !useDefaultServer) {
                        Box(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (customUrlInput.isEmpty()) {
                                Text(
                                    text = "wss://...",
                                    fontSize = 14.sp,
                                    color = Color.White.copy(alpha = 0.35f)
                                )
                            }
                            BasicTextField(
                                value = customUrlInput,
                                onValueChange = {
                                    customUrlInput = it
                                    MeowsicTogetherEngine.updateCustomServerUrl(it)
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                                cursorBrush = SolidColor(TogetherCrimson),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            TogetherMicroLabel("PLAYBACK", modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            TogetherGlassCard(
                cornerRadius = 22.dp,
                fillColor = Color.White.copy(alpha = 0.06f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Follow host volume",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Sync device volume with host adjustments",
                            fontSize = 12.sp,
                            color = TogetherMutedText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = state.followHostVolume,
                        onCheckedChange = { MeowsicTogetherEngine.updateFollowHostVolume(it) },
                        colors = TogetherSwitchColors()
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            TogetherMicroLabel(
                text = "BLOCKED USERS · ${state.blockedUsers.size}",
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
            )
            TogetherGlassCard(
                cornerRadius = 22.dp,
                fillColor = Color.White.copy(alpha = 0.06f)
            ) {
                if (state.blockedUsers.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.38f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Nobody is blocked",
                            fontSize = 14.sp,
                            color = TogetherMutedText
                        )
                    }
                } else {
                    state.blockedUsers.forEachIndexed { index, blockedName ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp)
                                    .height(0.5.dp)
                                    .background(TogetherHairline)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = blockedName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                            TextButton(onClick = { MeowsicTogetherEngine.unblockUser(blockedName) }) {
                                Text("Unblock", color = TogetherCrimson, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun TogetherRadioCircle(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) TogetherCrimson else Color.Transparent, CircleShape)
            .border(
                width = if (selected) 0.dp else 1.5.dp,
                color = if (selected) Color.Transparent else Color.White.copy(alpha = 0.32f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

// ===========================================================================
// PURE-KOTLIN QR CODE CANVAS RENDERER (ZERO EXTERNAL DEPENDENCIES)
// ===========================================================================

@Composable
private fun MeowsicQrCanvas(content: String) {
    val modules = remember(content) { generateQrModules(content) }
    val gridSize = modules.size

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cellSize = size.minDimension / gridSize.toFloat()
        val offsetX = (size.width - cellSize * gridSize) / 2f
        val offsetY = (size.height - cellSize * gridSize) / 2f

        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                if (modules[r][c]) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(offsetX + c * cellSize, offsetY + r * cellSize),
                        size = Size(cellSize + 0.5f, cellSize + 0.5f)
                    )
                }
            }
        }
    }
}

/**
 * Standard QR Code Version 2 (25x25) matrix generator in pure Kotlin:
 * Zero ZXing dependency, offline, instant.
 */
private fun generateQrModules(text: String): Array<BooleanArray> {
    val size = 25
    val grid = Array(size) { BooleanArray(size) }
    val reserved = Array(size) { BooleanArray(size) }

    fun setModule(r: Int, c: Int, dark: Boolean) {
        if (r in 0 until size && c in 0 until size) {
            grid[r][c] = dark
            reserved[r][c] = true
        }
    }

    // 1. Finder Patterns (7x7) + Separators (8x8)
    fun placeFinder(top: Int, left: Int) {
        for (r in -1..7) {
            for (c in -1..7) {
                val gr = top + r
                val gc = left + c
                if (gr in 0 until size && gc in 0 until size) {
                    val isOuter = r in 0..6 && c in 0..6
                    val isRing = (r == 0 || r == 6 || c == 0 || c == 6)
                    val isInner = r in 2..4 && c in 2..4
                    val dark = isOuter && (isRing || isInner)
                    setModule(gr, gc, dark)
                }
            }
        }
    }
    placeFinder(0, 0)
    placeFinder(0, size - 7)
    placeFinder(size - 7, 0)

    // 2. Alignment Pattern (5x5) at (18, 18) for Version 2
    for (r in -2..2) {
        for (c in -2..2) {
            val gr = 18 + r
            val gc = 18 + c
            val dark = (r == -2 || r == 2 || c == -2 || c == 2 || (r == 0 && c == 0))
            setModule(gr, gc, dark)
        }
    }

    // 3. Timing Patterns
    for (i in 8 until size - 8) {
        setModule(6, i, i % 2 == 0)
        setModule(i, 6, i % 2 == 0)
    }

    // 4. Dark Module
    setModule(size - 8, 8, true)

    // 5. Format info area reservations around finders
    for (i in 0..8) {
        if (i in 0 until size) {
            reserved[8][i] = true
            reserved[i][8] = true
        }
    }
    for (i in 0..7) {
        reserved[8][size - 1 - i] = true
        reserved[size - 1 - i][8] = true
    }

    // 6. Data Encoding (Version 2 Level L: 34 data bytes, 10 EC bytes = 44 total)
    val inputBytes = text.toByteArray(Charsets.ISO_8859_1)
    val dataBits = StringBuilder()
    dataBits.append("0100") // Byte mode
    val len = inputBytes.size.coerceAtMost(32)
    dataBits.append(len.toString(2).padStart(8, '0'))
    for (i in 0 until len) {
        dataBits.append((inputBytes[i].toInt() and 0xFF).toString(2).padStart(8, '0'))
    }
    dataBits.append("0000") // Terminator
    while (dataBits.length % 8 != 0) dataBits.append("0")

    val dataCodewords = IntArray(34)
    var bitPos = 0
    var cwIdx = 0
    while (bitPos + 8 <= dataBits.length && cwIdx < 34) {
        dataCodewords[cwIdx++] = dataBits.substring(bitPos, bitPos + 8).toInt(2)
        bitPos += 8
    }
    val padBytes = intArrayOf(0xEC, 0x11)
    var padToggle = 0
    while (cwIdx < 34) {
        dataCodewords[cwIdx++] = padBytes[padToggle]
        padToggle = (padToggle + 1) % 2
    }

    // Reed-Solomon EC Codewords (10 bytes)
    val ecCodewords = computeReedSolomon10(dataCodewords)
    val allCodewords = dataCodewords + ecCodewords

    // 7. Place Codewords into matrix (zigzag, skipping column 6)
    var cwBitIdx = 0
    val totalBits = allCodewords.size * 8
    var col = size - 1
    var upwards = true

    while (col > 0) {
        if (col == 6) col-- // skip timing column
        val rows = if (upwards) (size - 1 downTo 0) else (0 until size)
        for (r in rows) {
            for (c in intArrayOf(col, col - 1)) {
                if (!reserved[r][c]) {
                    val bit = if (cwBitIdx < totalBits) {
                        val byteIndex = cwBitIdx / 8
                        val bitInByte = 7 - (cwBitIdx % 8)
                        ((allCodewords[byteIndex] shr bitInByte) and 1) == 1
                    } else false
                    cwBitIdx++

                    // Mask Pattern 0: (r + c) % 2 == 0
                    val mask = (r + c) % 2 == 0
                    grid[r][c] = if (mask) !bit else bit
                }
            }
        }
        upwards = !upwards
        col -= 2
    }

    // 8. Format Information (Mask 0, Error Level L: bits = 010001111010110)
    val formatBits = "010001111010110"
    val formatCoords = arrayOf(
        // top-left horizontal
        0 to 8, 1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8, 7 to 8, 8 to 8, 8 to 7, 8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0
    )
    for (i in 0 until 15) {
        val dark = formatBits[i] == '1'
        val (r, c) = formatCoords[i]
        grid[r][c] = dark
        // mirrors
        if (i < 8) {
            grid[8][size - 1 - i] = dark
        } else {
            grid[size - 15 + i][8] = dark
        }
    }

    return grid
}

private fun computeReedSolomon10(data: IntArray): IntArray {
    val expTable = IntArray(256)
    val logTable = IntArray(256)
    var x = 1
    for (i in 0 until 255) {
        expTable[i] = x
        logTable[x] = i
        x = x shl 1
        if (x >= 256) x = x xor 0x11D
    }
    expTable[255] = expTable[0]

    fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return expTable[(logTable[a] + logTable[b]) % 255]
    }

    val gen10 = intArrayOf(1, 216, 194, 159, 111, 199, 94, 95, 113, 157, 193)
    val ec = IntArray(10)
    for (d in data) {
        val factor = d xor ec[0]
        for (i in 0 until 9) {
            ec[i] = ec[i + 1] xor gfMul(gen10[i + 1], factor)
        }
        ec[9] = gfMul(gen10[10], factor)
    }
    return ec
}
