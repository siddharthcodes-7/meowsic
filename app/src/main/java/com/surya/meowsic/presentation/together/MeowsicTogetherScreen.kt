package com.surya.meowsic.presentation.together

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import com.surya.meowsic.ui.theme.liquidGlassPill

/**
 * Clean, minimal, high-contrast Play Together / Listen Together screen:
 * Inspired by Nothing-style monochrome translucent cards, auto-connect on open,
 * QR invite matrix on Canvas, participant music controls, and live sync dashboard.
 */
@Composable
fun MeowsicTogetherScreen(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val state by MeowsicTogetherEngine.state.collectAsState()
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    // Auto-connect immediately on launch
    LaunchedEffect(Unit) {
        MeowsicTogetherEngine.ensureConnected(context)
    }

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
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(screenBackdrop)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 74.dp, bottom = 16.dp)
            ) {
                // Content View Switcher: Live Room Dashboard vs. Lobby
                if (state.inRoom) {
                    LiveRoomDashboard(state = state)
                } else {
                    TogetherLobby(state = state)
                }

                Spacer(modifier = Modifier.height(24.dp))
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
                    .padding(horizontal = 20.dp, vertical = 16.dp)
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

// ===========================================================================
// TOP BAR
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
    val isDarkTheme = LocalMeowsicDarkTheme.current
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Floating 42.dp Liquid Glass Back Button
        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlassIconButton(
                    backdrop = screenBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDarkTheme,
                )
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = onSurface,
                modifier = Modifier.size(20.dp)
            )
        }

        // Center Live Status Pill
        Box(
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .liquidGlassPill(
                    backdrop = screenBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDarkTheme,
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (val status = state.connectionState) {
                    is TogetherConnectionState.Connected -> {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4CAF50).copy(alpha = pulseAlpha))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (status.latencyMs > 0L) "Online · ${status.latencyMs} ms" else "Online",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = onSurface
                        )
                    }
                    is TogetherConnectionState.Connecting -> {
                        val connectingTint = if (isDarkTheme) Color(0xFFFFB74D) else Color(0xFFB26A00)
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(connectingTint.copy(alpha = pulseAlpha))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Connecting...",
                            style = MaterialTheme.typography.labelMedium,
                            color = onSurface.copy(alpha = 0.85f)
                        )
                    }
                    is TogetherConnectionState.Error -> {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onRetryConnect() }
                        )
                    }
                    TogetherConnectionState.Disconnected -> {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(onSurfaceVariant)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Connect",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onRetryConnect() }
                        )
                    }
                }
            }
        }

        // Settings Button
        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlassIconButton(
                    backdrop = screenBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDarkTheme,
                )
                .clip(CircleShape)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Settings",
                tint = onSurface,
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

    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val cardColor = MaterialTheme.colorScheme.surfaceContainer
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxWidth()) {
        // Hero Header
        Text(
            text = "Listen Together",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Stream in perfect sync with friends anywhere in the world.",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Your Display Name Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = cardColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "YOUR DISPLAY NAME",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = displayNameInput,
                    onValueChange = { raw ->
                        // Allow deleting all the way to empty "" cleanly — NEVER force a default value mid-typing!
                        displayNameInput = raw.take(30)
                    },
                    placeholder = { Text("Enter your name", color = onSurfaceVariant.copy(alpha = 0.7f)) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = borderColor,
                        focusedTextColor = onSurface,
                        unfocusedTextColor = onSurface,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Segmented Pill Switcher (Host a Room | Join a Room)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            color = cardColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
            ) {
                // Host Tab Pill
                Surface(
                    onClick = { selectedTab = 0 },
                    shape = CircleShape,
                    color = if (selectedTab == 0) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Host a Room",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (selectedTab == 0) MaterialTheme.colorScheme.onPrimary else onSurfaceVariant
                        )
                    }
                }

                // Join Tab Pill
                Surface(
                    onClick = { selectedTab = 1 },
                    shape = CircleShape,
                    color = if (selectedTab == 1) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Join a Room",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (selectedTab == 1) MaterialTheme.colorScheme.onPrimary else onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Tab Content
        if (selectedTab == 0) {
            // HOST CARD
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = onSurface,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Start a Live Listening Room",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Everyone hears the same track at the exact same moment. You stay in control of playback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            MeowsicTogetherEngine.createRoom(displayNameInput.trim())
                        },
                        enabled = displayNameInput.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = onSurface.copy(alpha = 0.12f),
                            disabledContentColor = onSurface.copy(alpha = 0.38f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Text(
                            text = "Create Room",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        } else {
            // JOIN CARD
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "ROOM CODE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // 8-character input with inline Paste button
                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = { input ->
                            joinCodeInput = input.filter { it.isLetterOrDigit() }.take(8).uppercase()
                        },
                        placeholder = {
                            Text(
                                "8-character code",
                                color = onSurfaceVariant.copy(alpha = 0.7f),
                                fontFamily = FontFamily.Monospace
                            )
                        },
                        singleLine = true,
                        trailingIcon = {
                            Surface(
                                onClick = {
                                    val text = clipboardManager.getText()?.text.orEmpty()
                                    val extracted = text.filter { it.isLetterOrDigit() }.take(8).uppercase()
                                    if (extracted.isNotBlank()) {
                                        joinCodeInput = extracted
                                    }
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = "Paste",
                                        tint = onSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Paste",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = onSurface
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        ),
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = borderColor,
                            focusedTextColor = onSurface,
                            unfocusedTextColor = onSurface,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    val canJoin = displayNameInput.isNotBlank() && joinCodeInput.length == 8
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            MeowsicTogetherEngine.joinRoom(joinCodeInput, displayNameInput.trim())
                        },
                        enabled = canJoin,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = onSurface.copy(alpha = 0.12f),
                            disabledContentColor = onSurface.copy(alpha = 0.38f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Text(
                            text = "Join Room",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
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
    val isDarkTheme = LocalMeowsicDarkTheme.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val cardColor = MaterialTheme.colorScheme.surfaceContainer
    val pillColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val liveGreen = if (isDarkTheme) Color(0xFF4CAF50) else Color(0xFF2E7D32)
    val liveGreenLabel = if (isDarkTheme) Color(0xFF81C784) else Color(0xFF1B5E20)
    val warningAmber = if (isDarkTheme) Color(0xFFFFB74D) else Color(0xFFB26A00)
    var codeCopied by remember { mutableStateOf(false) }
    var showQrInvite by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(codeCopied) {
        if (codeCopied) {
            kotlinx.coroutines.delay(2000L)
            codeCopied = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // 1. HERO ROOM CODE & INVITE CARD
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = cardColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top row badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Pulsing LIVE badge
                    Surface(
                        shape = CircleShape,
                        color = liveGreen.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, liveGreen.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(liveGreen)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = liveGreenLabel
                            )
                        }
                    }

                    // Role Badge
                    Surface(
                        shape = CircleShape,
                        color = pillColor
                    ) {
                        Text(
                            text = if (state.isHost) "HOST" else "LISTENER",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Big Spaced Monospace Room Code
                Text(
                    text = state.roomCode.chunked(4).joinToString("   "),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp,
                        letterSpacing = 4.sp
                    ),
                    color = onSurface
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Action Pills (Copy, Share, QR)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Copy Pill
                    Surface(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(state.roomCode))
                            codeCopied = true
                        },
                        shape = CircleShape,
                        color = pillColor,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (codeCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (codeCopied) liveGreen else onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (codeCopied) "Copied!" else "Copy",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (codeCopied) liveGreenLabel else onSurface
                            )
                        }
                    }

                    // Share Pill
                    Surface(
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
                        shape = CircleShape,
                        color = pillColor,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = onSurface
                            )
                        }
                    }

                    // QR Pill
                    Surface(
                        onClick = { showQrInvite = !showQrInvite },
                        shape = CircleShape,
                        color = if (showQrInvite) MaterialTheme.colorScheme.primary else pillColor,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode,
                                contentDescription = null,
                                tint = if (showQrInvite) MaterialTheme.colorScheme.onPrimary else onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "QR Code",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (showQrInvite) MaterialTheme.colorScheme.onPrimary else onSurface
                            )
                        }
                    }
                }

                // QR Code Animated Drawer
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
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
                            modifier = Modifier.size(180.dp)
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
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. NOW PLAYING SYNC CARD
        state.currentTrack?.let { track ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = pillColor
                        ) {
                            if (track.thumbnail.isNotBlank()) {
                                AsyncImage(
                                    model = track.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title.ifEmpty { "Syncing track..." },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = track.artist.ifEmpty { "Live Sync" },
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // In Sync badge
                        Surface(
                            shape = CircleShape,
                            color = pillColor
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = liveGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "In Sync",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = onSurface
                                )
                            }
                        }

                        // Guest Resync Pill Button
                        if (!state.isHost) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = { MeowsicTogetherEngine.requestSync() },
                                shape = CircleShape,
                                color = pillColor
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = "Resync",
                                        tint = onSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Resync",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Buffering Indicator
                    if (state.bufferingUsers.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 2.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = warningAmber
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Waiting for friends to buffer...",
                                style = MaterialTheme.typography.labelSmall,
                                color = warningAmber
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 3. PENDING JOIN REQUESTS (Host Only)
        if (state.isHost && state.pendingJoinRequests.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "JOIN REQUESTS (${state.pendingJoinRequests.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    state.pendingJoinRequests.forEach { req ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = req.username,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { MeowsicTogetherEngine.rejectJoin(req.userId) },
                                    shape = CircleShape
                                ) {
                                    Text("Decline", color = MaterialTheme.colorScheme.error)
                                }
                                Button(
                                    onClick = { MeowsicTogetherEngine.approveJoin(req.userId) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text("Accept", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // PENDING SONG SUGGESTIONS (Host Only, when allowParticipantControl == false)
        if (state.isHost && state.pendingSuggestions.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, warningAmber.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(warningAmber)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SONG REQUESTS (${state.pendingSuggestions.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = warningAmber
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    state.pendingSuggestions.forEach { suggestion ->
                        val track = suggestion.trackInfo
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track?.title?.ifEmpty { "Suggested song" } ?: "Suggested song",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${suggestion.fromUsername} · ${track?.artist.orEmpty().ifEmpty { "Artist" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { MeowsicTogetherEngine.rejectSuggestion(suggestion.suggestionId) },
                                    shape = CircleShape
                                ) {
                                    Text("Decline", color = MaterialTheme.colorScheme.error)
                                }
                                Button(
                                    onClick = { MeowsicTogetherEngine.acceptAndPlaySuggestion(suggestion) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text("Play", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 4. HOST CONTROLS CARD (Host Only)
        if (state.isHost) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "HOST CONTROLS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Auto-approve joins
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-approve joins",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onSurface
                            )
                            Text(
                                text = "Anyone with the code enters without asking",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.autoApproveJoins,
                            onCheckedChange = { MeowsicTogetherEngine.updateAutoApprove(it) }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Participant music control
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Participant music control",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onSurface
                            )
                            Text(
                                text = "Auto-play songs picked by listeners in the room",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.allowParticipantControl,
                            onCheckedChange = { MeowsicTogetherEngine.updateAllowParticipantControl(it) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 5. LISTENERS LIST CARD
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = cardColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "LISTENING NOW (${state.users.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                state.users.forEach { user ->
                    ListenerRow(
                        user = user,
                        isHostViewer = state.isHost,
                        isMe = (user.userId == state.myUserId),
                        onKick = { MeowsicTogetherEngine.kickUser(user.userId) },
                        onBlock = { MeowsicTogetherEngine.blockUser(user.username) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 6. LEAVE ROOM BUTTON
        Button(
            onClick = { MeowsicTogetherEngine.leaveRoom() },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = "Leave Room",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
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
    val isDarkTheme = LocalMeowsicDarkTheme.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val hostGreen = if (isDarkTheme) Color(0xFF4CAF50) else Color(0xFF2E7D32)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val initial = user.username.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        Surface(
            shape = CircleShape,
            color = if (user.isHost) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initial,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (user.isHost) MaterialTheme.colorScheme.onPrimary else onSurface
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user.username.ifEmpty { "Guest" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = onSurface
                )
                if (isMe) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "(You)",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant
                    )
                }
            }
            if (user.isHost) {
                Text(
                    text = "Host",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = hostGreen
                )
            }
        }

        if (isHostViewer && !isMe) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = { MeowsicTogetherEngine.transferHost(user.userId) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Make Host",
                            tint = onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Make Host",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = onSurface
                        )
                    }
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.PersonRemove,
                            contentDescription = "Manage user",
                            tint = onSurfaceVariant,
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
                            leadingIcon = {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Kick from room") },
                            onClick = {
                                showMenu = false
                                onKick()
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Delete, contentDescription = null)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Block user") },
                            onClick = {
                                showMenu = false
                                onBlock()
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Block, contentDescription = null)
                            }
                        )
                    }
                }
            }
        }
    }
}

// ===========================================================================
// SETTINGS BOTTOM SHEET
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
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val optionCardColor = MaterialTheme.colorScheme.surfaceContainer

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text(
                text = "Together Settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = onSurface
            )

            Spacer(modifier = Modifier.height(20.dp))

            // SERVER SELECTION
            Text(
                text = "RELAY SERVER",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Default Community Server
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        useDefaultServer = true
                        customUrlInput = ""
                        MeowsicTogetherEngine.updateCustomServerUrl("")
                    },
                shape = RoundedCornerShape(18.dp),
                color = optionCardColor
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (useDefaultServer) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (useDefaultServer) MaterialTheme.colorScheme.primary else onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = MeowsicTogetherEngine.DEFAULT_SERVER_LABEL,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = onSurface
                        )
                        Text(
                            text = "Standard open community relay",
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Custom Server
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { useDefaultServer = false },
                shape = RoundedCornerShape(18.dp),
                color = optionCardColor
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (!useDefaultServer) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (!useDefaultServer) MaterialTheme.colorScheme.primary else onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Custom Server",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = onSurface
                            )
                            Text(
                                text = "Enter custom wss:// address",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariant
                            )
                        }
                    }

                    if (!useDefaultServer) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = customUrlInput,
                            onValueChange = {
                                customUrlInput = it
                                MeowsicTogetherEngine.updateCustomServerUrl(it)
                            },
                            placeholder = { Text("wss://...", color = onSurfaceVariant.copy(alpha = 0.7f)) },
                            singleLine = true,
                            shape = CircleShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = onSurface,
                                unfocusedTextColor = onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // PLAYBACK SETTINGS
            Text(
                text = "PLAYBACK",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = optionCardColor
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Follow host volume",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = onSurface
                        )
                        Text(
                            text = "Sync device volume with host adjustments",
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.followHostVolume,
                        onCheckedChange = { MeowsicTogetherEngine.updateFollowHostVolume(it) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // BLOCKED USERS
            Text(
                text = "BLOCKED USERS (${state.blockedUsers.size})",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (state.blockedUsers.isEmpty()) {
                Text(
                    text = "Nobody is blocked",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurfaceVariant
                )
            } else {
                state.blockedUsers.forEach { blockedName ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = blockedName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = onSurface
                        )
                        TextButton(onClick = { MeowsicTogetherEngine.unblockUser(blockedName) }) {
                            Text("Unblock", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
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
