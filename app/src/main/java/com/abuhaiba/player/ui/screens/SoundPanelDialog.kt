package com.abuhaiba.player.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.abuhaiba.player.audio.AudioPlayerManager
import com.abuhaiba.player.audio.AudioUiState
import com.abuhaiba.player.data.EqualizerState
import com.abuhaiba.player.ui.components.Spectrum16BandView
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundPanelDialog(
    state: AudioUiState,
    onDismiss: () -> Unit,
    onApplyEq: (EqualizerState) -> Unit,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    onSetReverb: (Boolean, Int) -> Unit,
    onToggleSlowedReverb: () -> Unit,
    onReattachVisualizer: () -> Unit
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    var eq by remember(state.equalizer) { mutableStateOf(state.equalizer) }

    // Manual Tap Tempo
    val tapTimes = remember { mutableStateListOf<Long>() }
    var tapBpm by remember { mutableIntStateOf(0) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onReattachVisualizer()
    }

    val pulseScale by animateFloatAsState(
        targetValue = 1.0f + state.beatPulse * 0.24f,
        label = "beatScale"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0B1120), Color(0xFF030712))))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = primary)
                    Text("لوحة الصوت والـ Equalizer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Switch(
                    checked = eq.enabled,
                    onCheckedChange = {
                        eq = eq.copy(enabled = it)
                        onApplyEq(eq)
                    }
                )
            }

            // 1) 16-Band Real-Time Spectrum
            Spectrum16BandView(
                bands16 = state.spectrumBands16,
                isRealFftActive = state.isRealFftActive,
                primaryColor = primary,
                secondaryColor = secondary,
                onRequestRealFft = {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) {
                        onReattachVisualizer()
                    } else {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            )

            // 2) Beat / BPM & Tempo Display
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.05f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                primary.copy(alpha = 0.85f),
                                                secondary.copy(alpha = 0.25f)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (tapBpm > 0) "$tapBpm" else if (state.estimatedBpm > 0) "${state.estimatedBpm}" else "--",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                            }
                            Column {
                                Text("عرض الإيقاع (Beat & BPM)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = when {
                                        tapBpm > 0 -> "القياس اليدوي: $tapBpm BPM"
                                        state.estimatedBpm > 0 -> "الإيقاع المباشر: ${state.estimatedBpm} نبضة/دقيقة"
                                        else -> "شغّل مقطعاً لعرض الإيقاع المباشر"
                                    },
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val now = System.currentTimeMillis()
                                if (tapTimes.isNotEmpty() && now - tapTimes.last() > 2200L) {
                                    tapTimes.clear()
                                }
                                tapTimes.add(now)
                                if (tapTimes.size > 6) tapTimes.removeAt(0)
                                if (tapTimes.size >= 2) {
                                    val diffs = (1 until tapTimes.size).map { tapTimes[it] - tapTimes[it - 1] }
                                    val avg = diffs.average()
                                    if (avg > 150.0) {
                                        tapBpm = (60_000.0 / avg).roundToInt().coerceIn(40, 220)
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, primary)
                        ) {
                            Icon(Icons.Rounded.TouchApp, null, tint = primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("قياس", color = Color.White, fontSize = 12.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("السرعة: ${"%.2fx".format(state.playbackSpeed)} • الباتش: ${"%.2fx".format(state.playbackPitch)}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                        FilterChip(
                            selected = state.playbackSpeed < 0.95f && state.reverbEnabled,
                            onClick = onToggleSlowedReverb,
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Slowed+Reverb", fontSize = 11.sp) }
                        )
                    }
                    Slider(
                        value = state.playbackSpeed,
                        onValueChange = { onSetSpeedAndPitch((it * 20).roundToInt() / 20f, state.playbackPitch) },
                        valueRange = 0.5f..1.8f
                    )
                }
            }

            // 3) Full Equalizer with Ready Presets
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.05f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Equalizer, null, tint = primary)
                            Text("الإيكولايزر والبريسِت الجاهزة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        TextButton(onClick = {
                            eq = EqualizerState(enabled = true, presetName = "عادي")
                            onApplyEq(eq)
                        }) {
                            Text("إعادة ضبط", color = primary, fontSize = 12.sp)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AudioPlayerManager.EQ_PRESETS.forEach { (name, levels) ->
                            FilterChip(
                                selected = eq.presetName == name,
                                onClick = {
                                    eq = eq.copy(presetName = name, bandLevels = levels, enabled = true)
                                    onApplyEq(eq)
                                },
                                label = { Text(name, fontSize = 11.sp) }
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                    val freqLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                    freqLabels.forEachIndexed { idx, label ->
                        val valMb = eq.bandLevels.getOrElse(idx) { 0 }
                        val dbStr = "${if (valMb > 0) "+" else ""}${valMb / 100} dB"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, modifier = Modifier.width(50.dp), color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                            Slider(
                                value = valMb.toFloat(),
                                onValueChange = { v ->
                                    val updated = eq.bandLevels.toMutableList()
                                    while (updated.size < 5) updated.add(0)
                                    updated[idx] = v.toInt()
                                    eq = eq.copy(bandLevels = updated, presetName = "مخصص", enabled = true)
                                    onApplyEq(eq)
                                },
                                valueRange = -1500f..1500f,
                                modifier = Modifier.weight(1f)
                            )
                            Text(dbStr, modifier = Modifier.width(44.dp), color = primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                    Text("تعزيز الباس (Bass Boost): ${eq.bassBoostStrength / 10}%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = eq.bassBoostStrength.toFloat(),
                        onValueChange = { eq = eq.copy(bassBoostStrength = it.toInt(), enabled = true); onApplyEq(eq) },
                        valueRange = 0f..1000f
                    )

                    Text("محيطي ثلاثي الأبعاد (3D Virtualizer): ${eq.virtualizerStrength / 10}%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = eq.virtualizerStrength.toFloat(),
                        onValueChange = { eq = eq.copy(virtualizerStrength = it.toInt(), enabled = true); onApplyEq(eq) },
                        valueRange = 0f..1000f
                    )

                    Text("تضخيم الصوت (Loudness Pre-Amp): +${eq.loudnessGainMb / 100} dB", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    Slider(
                        value = eq.loudnessGainMb.toFloat(),
                        onValueChange = { eq = eq.copy(loudnessGainMb = it.toInt(), enabled = true); onApplyEq(eq) },
                        valueRange = 0f..2000f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الصدى المحيطي (Reverb)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(checked = state.reverbEnabled, onCheckedChange = { onSetReverb(it, state.reverbPreset) })
                    }
                    if (state.reverbEnabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AudioPlayerManager.REVERB_PRESETS.forEach { (presetId, label) ->
                                FilterChip(
                                    selected = state.reverbPreset == presetId,
                                    onClick = { onSetReverb(true, presetId) },
                                    label = { Text(label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
