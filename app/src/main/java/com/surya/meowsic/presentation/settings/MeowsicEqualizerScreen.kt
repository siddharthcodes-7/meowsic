package com.surya.meowsic.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.surya.meowsic.data.audio.MeowsicAutoEqProfile
import com.surya.meowsic.data.audio.MeowsicEqPresets
import com.surya.meowsic.data.audio.MeowsicEqualizerEngine
import com.surya.meowsic.ui.glass.LocalMeowsicLiquidGlassEnabled
import com.surya.meowsic.ui.theme.LocalMeowsicDarkTheme
import com.surya.meowsic.ui.theme.liquidGlassIconButton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MeowsicEqualizerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val eqState by MeowsicEqualizerEngine.state.collectAsState()
    var showAutoEqSheet by remember { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalMeowsicDarkTheme.current
    val liquidGlassEnabled = LocalMeowsicLiquidGlassEnabled.current
    val screenBackdrop = rememberLayerBackdrop()
    val bassAvg = remember(eqState.bandsDb) {
        eqState.bandsDb.subList(0, 3).average().toFloat().coerceIn(-10f, 10f)
    }
    val midsAvg = remember(eqState.bandsDb) {
        eqState.bandsDb.subList(3, 7).average().toFloat().coerceIn(-10f, 10f)
    }
    val trebleAvg = remember(eqState.bandsDb) {
        eqState.bandsDb.subList(7, 10).average().toFloat().coerceIn(-10f, 10f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(screenBackdrop)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 128.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp, top = 12.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Equalizer",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = colorScheme.onBackground
                )
            }

            // 1. Master Equalizer Switch Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            MeowsicEqualizerEngine.setEnabled(context, !eqState.enabled)
                        }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Equalizer",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Toggle professional audio processing",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = eqState.enabled,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            MeowsicEqualizerEngine.setEnabled(context, enabled)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. AutoEQ Profiles Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (eqState.activeAutoEqName != null) {
                        colorScheme.primary.copy(alpha = 0.7f)
                    } else {
                        colorScheme.outlineVariant.copy(alpha = 0.45f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showAutoEqSheet = true
                        }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = "AutoEQ Profiles",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AutoEQ Profiles",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = eqState.activeAutoEqName ?: "Find optimal EQ for your headphones",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (eqState.activeAutoEqName != null) {
                                colorScheme.primary
                            } else {
                                colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 3. Simple | Advanced Segmented Pill Selector
            Surface(
                shape = CircleShape,
                color = colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                ) {
                    listOf(false to "Simple", true to "Advanced").forEach { (isAdv, label) ->
                        val selected = eqState.isAdvancedMode == isAdv
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(
                                    if (selected) colorScheme.primary else Color.Transparent
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    MeowsicEqualizerEngine.setAdvancedMode(context, isAdv)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (!eqState.isAdvancedMode) {
                // 4A. Simple View: 240.dp 3-Axis Interactive Radar + Live Readouts + 17 Presets
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Simple3AxisEqRadar(
                            bassDb = bassAvg,
                            midsDb = midsAvg,
                            trebleDb = trebleAvg,
                            enabled = eqState.enabled,
                            primaryColor = colorScheme.primary,
                            gridColor = colorScheme.onSurfaceVariant,
                            onChange3Axis = { bass, mids, treble ->
                                if (!eqState.enabled) {
                                    MeowsicEqualizerEngine.setEnabled(context, true)
                                }
                                MeowsicEqualizerEngine.applySimple3Axis(context, bass, mids, treble)
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            EqReadoutPill("Bass", bassAvg, colorScheme.primary, colorScheme.surfaceContainerHigh, colorScheme.onSurface)
                            EqReadoutPill("Mids", midsAvg, colorScheme.primary, colorScheme.surfaceContainerHigh, colorScheme.onSurface)
                            EqReadoutPill("Treble", trebleAvg, colorScheme.primary, colorScheme.surfaceContainerHigh, colorScheme.onSurface)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "STANDARD PRESETS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MeowsicEqPresets.ALL.filter { it.category == "Standard" }.forEach { preset ->
                        val isSelected = eqState.activePresetId == preset.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!eqState.enabled) {
                                    MeowsicEqualizerEngine.setEnabled(context, true)
                                }
                                MeowsicEqualizerEngine.applyPreset(context, preset)
                            },
                            label = {
                                Text(
                                    text = preset.label,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorScheme.primaryContainer,
                                selectedLabelColor = colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "SPATIAL & TUNING",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MeowsicEqPresets.ALL.filter { it.category != "Standard" }.forEach { preset ->
                        val isSelected = eqState.activePresetId == preset.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!eqState.enabled) {
                                    MeowsicEqualizerEngine.setEnabled(context, true)
                                }
                                MeowsicEqualizerEngine.applyPreset(context, preset)
                            },
                            label = {
                                Text(
                                    text = preset.label,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorScheme.primaryContainer,
                                selectedLabelColor = colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            } else {
                // 4B. Advanced View: 10-Band Vertical Sliders (31..16k Hz, -12..+12 dB) + Reset
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(256.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MeowsicEqualizerEngine.BAND_LABELS.forEachIndexed { index, freqLabel ->
                                val bandGain = eqState.bandsDb.getOrElse(index) { 0f }
                                VerticalEqBandSlider(
                                    freqLabel = freqLabel,
                                    gainDb = bandGain,
                                    enabled = eqState.enabled,
                                    activeColor = colorScheme.primary,
                                    trackColor = colorScheme.surfaceVariant,
                                    textColor = colorScheme.onSurface,
                                    subTextColor = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    onGainChange = { newDb ->
                                        if (!eqState.enabled) {
                                            MeowsicEqualizerEngine.setEnabled(context, true)
                                        }
                                        MeowsicEqualizerEngine.setBandGain(context, index, newDb)
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    MeowsicEqualizerEngine.reset(context)
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.surfaceContainerHigh,
                                    contentColor = colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Reset",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sibling Floating 42.dp Liquid Glass Back Button
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 8.dp)
                .size(42.dp)
                .liquidGlassIconButton(
                    backdrop = screenBackdrop,
                    enabled = liquidGlassEnabled,
                    isDark = isDark,
                )
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showAutoEqSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var searchQuery by remember { mutableStateOf("") }
        val filteredProfiles = remember(searchQuery) {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                MeowsicEqPresets.AUTO_EQ_PROFILES
            } else {
                MeowsicEqPresets.AUTO_EQ_PROFILES.filter {
                    it.name.contains(q, ignoreCase = true) ||
                        it.brand.contains(q, ignoreCase = true)
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showAutoEqSheet = false },
            sheetState = sheetState,
            containerColor = colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AutoEQ Profiles",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSurface
                    )
                    if (eqState.activeAutoEqName != null) {
                        TextButton(
                            onClick = {
                                MeowsicEqualizerEngine.applyAutoEq(context, null)
                                showAutoEqSheet = false
                            }
                        ) {
                            Text("Clear AutoEQ")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search headphones or IEMs...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredProfiles, key = { it.name }) { profile: MeowsicAutoEqProfile ->
                        val isActive = eqState.activeAutoEqName == profile.name
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isActive) {
                                colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        MeowsicEqualizerEngine.applyAutoEq(context, profile)
                                        showAutoEqSheet = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = profile.brand,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = colorScheme.primary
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

@Composable
private fun EqReadoutPill(
    label: String,
    valueDb: Float,
    accentColor: Color,
    containerColor: Color,
    textColor: Color
) {
    val rounded = valueDb.roundToInt()
    val sign = if (rounded > 0) "+" else ""
    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(
            1.dp,
            if (rounded != 0) accentColor.copy(alpha = 0.45f) else Color.Transparent
        )
    ) {
        Text(
            text = "$label $sign$rounded",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (rounded != 0) accentColor else textColor.copy(alpha = 0.85f),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun Simple3AxisEqRadar(
    bassDb: Float,
    midsDb: Float,
    trebleDb: Float,
    enabled: Boolean,
    primaryColor: Color,
    gridColor: Color,
    onChange3Axis: (bass: Float, mids: Float, treble: Float) -> Unit
) {
    // Derive normalized handle position inside unit circle from current 3-axis values
    val midsRad = -PI / 2.0
    val trebleRad = PI / 6.0
    val bassRad = 5.0 * PI / 6.0

    val uMids = Offset(cos(midsRad).toFloat(), sin(midsRad).toFloat())
    val uTreble = Offset(cos(trebleRad).toFloat(), sin(trebleRad).toFloat())
    val uBass = Offset(cos(bassRad).toFloat(), sin(bassRad).toFloat())

    val rawX = (uBass.x * bassDb + uMids.x * midsDb + uTreble.x * trebleDb) / 15f
    val rawY = (uBass.y * bassDb + uMids.y * midsDb + uTreble.y * trebleDb) / 15f
    val rawMag = hypot(rawX, rawY).coerceAtLeast(1f)
    val thumbNorm = if (hypot(rawX, rawY) > 1f) Offset(rawX / rawMag, rawY / rawMag) else Offset(rawX, rawY)

    fun mapOffsetToAxes(offset: Offset, center: Offset, radius: Float) {
        val dx = offset.x - center.x
        val dy = offset.y - center.y
        val dist = hypot(dx, dy)
        val clampedDist = dist.coerceAtMost(radius)
        val nx = if (dist > 0.001f) (dx / dist) * (clampedDist / radius) else 0f
        val ny = if (dist > 0.001f) (dy / dist) * (clampedDist / radius) else 0f
        val newBass = ((nx * uBass.x + ny * uBass.y) * 10f).coerceIn(-10f, 10f)
        val newMids = ((nx * uMids.x + ny * uMids.y) * 10f).coerceIn(-10f, 10f)
        val newTreble = ((nx * uTreble.x + ny * uTreble.y) * 10f).coerceIn(-10f, 10f)
        onChange3Axis(newBass, newMids, newTreble)
    }

    val activeTint = if (enabled) primaryColor else primaryColor.copy(alpha = 0.45f)

    Box(
        modifier = Modifier.size(240.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = minOf(size.width, size.height) * 0.42f
                        mapOffsetToAxes(pos, c, r)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = minOf(size.width, size.height) * 0.42f
                        mapOffsetToAxes(change.position, c, r)
                    }
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(size.width, size.height) * 0.42f

            // Concentric radar rings
            listOf(0.33f, 0.66f, 1.0f).forEach { factor ->
                drawCircle(
                    color = gridColor.copy(alpha = 0.18f),
                    radius = radius * factor,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // 3 Axis spokes (Mids top, Treble bottom-right, Bass bottom-left)
            listOf(uMids, uTreble, uBass).forEach { u ->
                drawLine(
                    color = gridColor.copy(alpha = 0.24f),
                    start = center,
                    end = Offset(center.x + u.x * radius, center.y + u.y * radius),
                    strokeWidth = 1.2.dp.toPx()
                )
            }

            // Translucent filled triangle from Bass / Mids / Treble magnitudes
            fun vertexFor(unit: Offset, db: Float): Offset {
                val frac = (0.5f + (db / 10f) * 0.45f).coerceIn(0.12f, 1f)
                return Offset(
                    center.x + unit.x * radius * frac,
                    center.y + unit.y * radius * frac
                )
            }

            val pMids = vertexFor(uMids, midsDb)
            val pTreble = vertexFor(uTreble, trebleDb)
            val pBass = vertexFor(uBass, bassDb)

            val triangle = Path().apply {
                moveTo(pMids.x, pMids.y)
                lineTo(pTreble.x, pTreble.y)
                lineTo(pBass.x, pBass.y)
                close()
            }

            drawPath(
                path = triangle,
                color = activeTint.copy(alpha = 0.22f)
            )
            drawPath(
                path = triangle,
                color = activeTint.copy(alpha = 0.85f),
                style = Stroke(width = 2.dp.toPx())
            )

            // Draggable radar handle dot
            val handleCenter = Offset(
                center.x + thumbNorm.x * radius,
                center.y + thumbNorm.y * radius
            )
            drawCircle(
                color = activeTint.copy(alpha = 0.28f),
                radius = 16.dp.toPx(),
                center = handleCenter
            )
            drawCircle(
                color = activeTint,
                radius = 9.dp.toPx(),
                center = handleCenter
            )
            drawCircle(
                color = Color.White,
                radius = 4.dp.toPx(),
                center = handleCenter
            )
        }

        Text(
            text = "Mids",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = gridColor,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp)
        )
        Text(
            text = "Bass",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = gridColor,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = 10.dp)
        )
        Text(
            text = "Treble",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = gridColor,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        )
    }
}

@Composable
private fun VerticalEqBandSlider(
    freqLabel: String,
    gainDb: Float,
    enabled: Boolean,
    activeColor: Color,
    trackColor: Color,
    textColor: Color,
    subTextColor: Color,
    modifier: Modifier = Modifier,
    onGainChange: (Float) -> Unit
) {
    val intDb = gainDb.roundToInt()
    val formattedDb = if (intDb > 0) "+$intDb" else "$intDb"
    val barColor = if (enabled) activeColor else activeColor.copy(alpha = 0.42f)

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = formattedDb,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp
            ),
            color = if (intDb != 0 && enabled) activeColor else textColor.copy(alpha = 0.85f),
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val topPad = 10.dp.toPx()
                        val usableH = (size.height - topPad * 2f).coerceAtLeast(1f)
                        val normFromTop = ((pos.y - topPad) / usableH).coerceIn(0f, 1f)
                        val newGain = (1f - 2f * normFromTop) * 12f
                        onGainChange(newGain)
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val topPad = 10.dp.toPx()
                        val usableH = (size.height - topPad * 2f).coerceAtLeast(1f)
                        val normFromTop = ((change.position.y - topPad) / usableH).coerceIn(0f, 1f)
                        val newGain = (1f - 2f * normFromTop) * 12f
                        onGainChange(newGain)
                    }
                }
        ) {
            val centerX = size.width / 2f
            val topPad = 10.dp.toPx()
            val usableH = (size.height - topPad * 2f).coerceAtLeast(1f)
            val centerY = topPad + usableH / 2f
            val trackW = 5.dp.toPx()

            // Background full vertical track
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(centerX - trackW / 2f, topPad),
                size = Size(trackW, usableH),
                cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
            )

            // Subtle 0 dB center notch
            drawLine(
                color = subTextColor.copy(alpha = 0.35f),
                start = Offset(centerX - 6.dp.toPx(), centerY),
                end = Offset(centerX + 6.dp.toPx(), centerY),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Active bar stretching from 0 dB center line to current gain
            val frac = ((12f - gainDb) / 24f).coerceIn(0f, 1f)
            val thumbY = topPad + frac * usableH
            val topY = minOf(centerY, thumbY)
            val fillH = kotlin.math.abs(thumbY - centerY).coerceAtLeast(2.dp.toPx())
            drawRoundRect(
                color = barColor,
                topLeft = Offset(centerX - trackW / 2f, topY),
                size = Size(trackW, fillH),
                cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
            )

            // Thumb circle
            drawCircle(
                color = barColor,
                radius = 7.5.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
            drawCircle(
                color = Color.White,
                radius = 3.2.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = subTextColor,
            maxLines = 1
        )
    }
}
