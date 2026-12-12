package com.miferstlab.binauralbeats.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.TextButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miferstlab.binauralbeats.R
import com.miferstlab.binauralbeats.data.Entitlements
import com.miferstlab.binauralbeats.ui.components.billingMessage
import com.miferstlab.binauralbeats.ui.components.PremiumPlanButtons
import com.miferstlab.binauralbeats.billing.PremiumPlan
import com.miferstlab.binauralbeats.data.AmbientSound
import com.miferstlab.binauralbeats.data.BinauralMode
import com.miferstlab.binauralbeats.data.FrequencyMath
import com.miferstlab.binauralbeats.data.PlaybackState
import com.miferstlab.binauralbeats.ui.components.AmbientPicker
import com.miferstlab.binauralbeats.ui.components.BrainWaveVisual
import com.miferstlab.binauralbeats.ui.theme.Accent
import com.miferstlab.binauralbeats.ui.theme.GalaxyBackdrop
import com.miferstlab.binauralbeats.ui.theme.glassSurfaceColor
import com.miferstlab.binauralbeats.ui.theme.NebulaMagenta

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: PlaybackState,
    onModeSelected: (BinauralMode) -> Unit,
    onPlayPause: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVolumeNudge: (Float) -> Unit,
    onAmbientSelected: (AmbientSound) -> Unit,
    onAmbientVolumeChange: (Float) -> Unit,
    onAmbientVolumeNudge: (Float) -> Unit,
    onCustomCarrier: (Float) -> Unit,
    onCustomBeat: (Float) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissFreeLimit: () -> Unit = {},
    onUpgradePremium: (PremiumPlan) -> Unit = {}
) {
    val playPauseLabel = stringResource(
        if (state.isPlaying) R.string.pause else R.string.play
    )
    val glassSurface = glassSurfaceColor()
    val showGalaxy = MaterialTheme.colorScheme.background.luminance() < 0.3f

    Box(Modifier.fillMaxSize()) {
        if (showGalaxy) {
            GalaxyBackdrop(Modifier.fillMaxSize())
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.home_choose_mode),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp)
                )

                // Single scrollable row: on narrow/square screens "Custom" no longer wraps alone.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    BinauralMode.entries.forEach { mode ->
                        val selected = state.mode == mode
                        val accent = modeAccent(mode)
                        FilterChip(
                            selected = selected,
                            onClick = { onModeSelected(mode) },
                            label = {
                                Text(
                                    text = stringResource(modeTitleRes(mode)),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = Accent.chipBorder(selected, accent, MaterialTheme.colorScheme.outline)
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.28f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                containerColor = glassSurface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(modeDescriptionRes(state.mode)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(16.dp))

                BrainWaveVisual(
                    isPlaying = state.isPlaying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                )

                Spacer(Modifier.height(8.dp))

                FloatingActionButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .size(96.dp)
                        .semantics { contentDescription = playPauseLabel },
                    containerColor = Accent.cyan,
                    contentColor = Accent.onCyan,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 8.dp,
                        pressedElevation = 12.dp
                    )
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = Accent.onCyan
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = playPauseLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = Accent.violet
                )

                if (!state.isPremium) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (state.isTrialActive) {
                            pluralStringResource(
                                R.plurals.trial_days_remaining,
                                state.trialDaysRemaining,
                                state.trialDaysRemaining
                            )
                        } else {
                            stringResource(R.string.trial_expired_banner)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(20.dp))

                VolumeCard(
                    title = stringResource(R.string.volume),
                    volume = state.volume,
                    onVolumeChange = onVolumeChange,
                    onNudge = onVolumeNudge,
                    glassSurface = glassSurface,
                    accent = Accent.cyan,
                    decreaseCd = stringResource(R.string.volume_decrease),
                    increaseCd = stringResource(R.string.volume_increase)
                )

                Spacer(Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = glassSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, Accent.cardBorder(Accent.teal, 0.28f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = Accent.teal
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.ambient_section),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        AmbientPicker(
                            selected = state.ambient,
                            accent = Accent.teal,
                            onAmbientSelected = onAmbientSelected,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (state.ambient != AmbientSound.OFF) {
                            Spacer(Modifier.height(12.dp))
                            VolumeSliderRow(
                                volume = state.ambientVolume,
                                onVolumeChange = onAmbientVolumeChange,
                                onNudge = onAmbientVolumeNudge,
                                accent = Accent.teal,
                                decreaseCd = stringResource(R.string.ambient_volume_decrease),
                                increaseCd = stringResource(R.string.ambient_volume_increase),
                                showTitle = true,
                                title = stringResource(R.string.ambient_volume)
                            )
                        }
                    }
                }

                if (state.mode == BinauralMode.CUSTOM) {
                    Spacer(Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = glassSurface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, Accent.cardBorder(Accent.violet, 0.22f))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text(
                                text = stringResource(R.string.carrier_freq) +
                                    ": ${state.customCarrierHz.toInt()} Hz",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Slider(
                                value = state.customCarrierHz,
                                onValueChange = onCustomCarrier,
                                valueRange = FrequencyMath.CARRIER_MIN..FrequencyMath.CARRIER_MAX,
                                colors = SliderDefaults.colors(
                                    thumbColor = Accent.violet,
                                    activeTrackColor = Accent.violet.copy(alpha = if (Accent.dark) 0.85f else 1f),
                                    inactiveTrackColor = Accent.inactiveTrack
                                )
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.beat_freq) +
                                    ": ${"%.1f".format(state.customBeatHz)} Hz",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Slider(
                                value = state.customBeatHz,
                                onValueChange = onCustomBeat,
                                valueRange = FrequencyMath.BEAT_MIN..FrequencyMath.BEAT_MAX,
                                colors = SliderDefaults.colors(
                                    thumbColor = Accent.magenta,
                                    activeTrackColor = Accent.magenta.copy(alpha = if (Accent.dark) 0.85f else 1f),
                                    inactiveTrackColor = Accent.inactiveTrack
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Accent.teal.copy(alpha = 0.14f)
                    ),
                    border = BorderStroke(1.dp, Accent.cardBorder(Accent.teal, 0.4f))
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Headset,
                            contentDescription = null,
                            tint = Accent.teal,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.headphones_tip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                val left = state.mode.leftHz(state.customCarrierHz, state.customBeatHz)
                val right = state.mode.rightHz(state.customCarrierHz, state.customBeatHz)
                val delta = FrequencyMath.beatFromEars(left, right)
                Text(
                    text = stringResource(
                        R.string.freq_summary,
                        "%.1f".format(left),
                        "%.1f".format(right),
                        "%.1f".format(delta)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(32.dp))
            }
        }

        if (state.showTrialExpiredDialog) {
            AlertDialog(
                onDismissRequest = onDismissFreeLimit,
                title = { Text(stringResource(R.string.trial_expired_title)) },
                text = {
                    Column {
                        Text(stringResource(R.string.trial_expired_message, Entitlements.TRIAL_DAYS))
                        billingMessage(state)?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(12.dp))
                        PremiumPlanButtons(state, onUpgradePremium)
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismissFreeLimit) {
                        Text(stringResource(R.string.trial_expired_ok))
                    }
                }
            )
        }
    }
}

@Composable
private fun VolumeCard(
    title: String,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onNudge: (Float) -> Unit,
    glassSurface: Color,
    accent: Color,
    decreaseCd: String,
    increaseCd: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = glassSurface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, Accent.cardBorder(accent, 0.18f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = accent
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${(volume * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            VolumeSliderRow(
                volume = volume,
                onVolumeChange = onVolumeChange,
                onNudge = onNudge,
                accent = accent,
                decreaseCd = decreaseCd,
                increaseCd = increaseCd,
                showTitle = false,
                title = title
            )
        }
    }
}

@Composable
private fun VolumeSliderRow(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onNudge: (Float) -> Unit,
    accent: Color,
    decreaseCd: String,
    increaseCd: String,
    showTitle: Boolean,
    title: String
) {
    if (showTitle) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${(volume * 100).toInt()}%",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        IconButton(
            onClick = { onNudge(-0.01f) },
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = decreaseCd }
        ) {
            Icon(
                Icons.Default.Remove,
                contentDescription = null,
                tint = accent
            )
        }
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent.copy(alpha = if (Accent.dark) 0.85f else 1f),
                inactiveTrackColor = Accent.inactiveTrack
            )
        )
        IconButton(
            onClick = { onNudge(0.01f) },
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = increaseCd }
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = accent
            )
        }
    }
}

private fun modeTitleRes(mode: BinauralMode): Int = when (mode) {
    BinauralMode.RELAX -> R.string.mode_relax
    BinauralMode.FOCUS -> R.string.mode_focus
    BinauralMode.READING -> R.string.mode_reading
    BinauralMode.ENERGY -> R.string.mode_energy
    BinauralMode.SLEEP -> R.string.mode_sleep
    BinauralMode.MEDITATION -> R.string.mode_meditation
    BinauralMode.CUSTOM -> R.string.mode_custom
}

private fun modeDescriptionRes(mode: BinauralMode): Int = when (mode) {
    BinauralMode.RELAX -> R.string.mode_relax_desc
    BinauralMode.FOCUS -> R.string.mode_focus_desc
    BinauralMode.READING -> R.string.mode_reading_desc
    BinauralMode.ENERGY -> R.string.mode_energy_desc
    BinauralMode.SLEEP -> R.string.mode_sleep_desc
    BinauralMode.MEDITATION -> R.string.mode_meditation_desc
    BinauralMode.CUSTOM -> R.string.mode_custom_desc
}

@Composable
private fun modeAccent(mode: BinauralMode): Color = when (mode) {
    BinauralMode.RELAX -> Accent.cyan
    BinauralMode.FOCUS -> Accent.amber
    BinauralMode.READING -> Accent.sky
    BinauralMode.ENERGY -> Accent.ember
    BinauralMode.SLEEP -> Accent.violet
    BinauralMode.MEDITATION -> Accent.teal
    BinauralMode.CUSTOM -> Accent.magenta
}
