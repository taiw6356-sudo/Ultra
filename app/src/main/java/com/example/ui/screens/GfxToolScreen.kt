package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.GlBenchmark
import com.example.data.GameEntity
import com.example.ui.components.BottomActionBar
import com.example.ui.components.LocalEffectsConfig
import com.example.ui.components.MetricChip
import com.example.ui.components.SectionLabel
import com.example.ui.components.TestPageHeader
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.components.UltraSecondaryButton
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sin

private data class GfxPreset(
    val name: String,
    val quality: String,
    val fps: Int,
    val scale: Int,
    val shadows: Boolean,
    val aa: Boolean,
    val hdr: Boolean
)

@Composable
fun GfxToolScreen(
    games: List<GameEntity>,
    initialGamePkg: String?,
    onSaveProfile: (GameEntity) -> Unit,
    onBack: () -> Unit
) {
    val pal = LocalUltraPalette.current
    val fx = LocalEffectsConfig.current
    val scope = rememberCoroutineScope()
    var selectedPkg by remember(initialGamePkg, games) {
        mutableStateOf(
            initialGamePkg?.takeIf { pkg -> games.any { it.packageName == pkg } }
                ?: games.firstOrNull()?.packageName
        )
    }
    val game = remember(selectedPkg, games) {
        games.firstOrNull { it.packageName == selectedPkg }
    }

    val presets = remember {
        listOf(
            GfxPreset("Esports Smooth", "Smooth", 90, 75, false, false, false),
            GfxPreset("Balanced", "Balanced", 60, 85, true, false, false),
            GfxPreset("Cinema HDR", "HDR", 60, 100, true, true, true)
        )
    }
    val qualityOptions = remember { listOf("Low", "Smooth", "Balanced", "HD", "HDR", "Ultra HD") }
    val fpsOptions = remember { listOf(20, 30, 40, 60, 90, 120) }

    var quality by remember(game?.packageName) { mutableStateOf(game?.gfxQuality ?: "Balanced") }
    var fps by remember(game?.packageName) { mutableIntStateOf(game?.gfxFps?.let { cur -> fpsOptions.minByOrNull { kotlin.math.abs(it - cur) } ?: 60 } ?: 60) }
    var scalePct by remember(game?.packageName) { mutableIntStateOf(game?.gfxScalePct ?: 85) }
    var shadows by remember(game?.packageName) { mutableStateOf(game?.gfxShadows ?: true) }
    var aa by remember(game?.packageName) { mutableStateOf(game?.gfxAa ?: false) }
    var textures by remember(game?.packageName) { mutableStateOf(game?.gfxTextures ?: "High") }
    var effects by remember(game?.packageName) { mutableStateOf(game?.gfxEffects ?: "Medium") }
    var style by remember(game?.packageName) { mutableStateOf(game?.gfxStyle ?: "Classic") }
    var hdr by remember(game?.packageName) { mutableStateOf(game?.gfxHdr ?: false) }
    var compareTarget by remember { mutableStateOf(presets.first()) }
    var gpuScore by remember { mutableIntStateOf(0) }
    var gpuUnavailable by remember { mutableStateOf(false) }
    var gpuTesting by remember { mutableStateOf(false) }

    fun estimateFps(f: Int, sc: Int, sh: Boolean, anti: Boolean, hd: Boolean): Int {
        val penalty = (if (sh) 12 else 0) + (if (anti) 10 else 0) + (if (hd) 8 else 0) + ((sc - 50) / 3)
        return (f * (1f - (penalty / 130f))).toInt().coerceIn(15, f)
    }

    val estimatedFps = estimateFps(fps, scalePct, shadows, aa, hdr)
    val compareEstFps = estimateFps(compareTarget.fps, compareTarget.scale, compareTarget.shadows, compareTarget.aa, compareTarget.hdr)
    val loadPenalty = (if (shadows) 12 else 0) + (if (aa) 10 else 0) + (if (hdr) 8 else 0) + ((scalePct - 50) / 3)
    val predictedLag = when {
        loadPenalty >= 36 -> "High"
        loadPenalty >= 20 -> "Moderate"
        else -> "Low"
    }
    val lagColor = when (predictedLag) {
        "High" -> pal.fail
        "Moderate" -> pal.warn
        else -> pal.pass
    }

    fun runGpuBench() {
        if (gpuTesting) return
        gpuTesting = true
        scope.launch(Dispatchers.Default) {
            val res = GlBenchmark.runOffscreenBenchmark()
            withContext(Dispatchers.Main) {
                gpuScore = res?.score ?: 0
                gpuUnavailable = (res == null)
                gpuTesting = false
            }
        }
    }

    val animPhase = if (fx.animDurationMs > 0) {
        val inf = rememberInfiniteTransition(label = "gfx_preview")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
            label = "phase"
        )
        p
    } else 0.35f

    ThemeBackdrop(mode = UltraThemeMode.OBSIDIAN_CITADEL) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TestPageHeader(title = "GFX Tool (Simulation)", onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UltraCard(modifier = Modifier.fillMaxWidth(), borderColor = pal.warn.copy(alpha = 0.6f)) {
                    Text(
                        "SIMULATION ONLY — This preview visualizes graphics tradeoffs and saves per-game notes/profiles. It does not edit game files or unlock hidden FPS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pal.warn
                    )
                }

                SectionLabel("Per-Game Profile")
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    if (games.isEmpty()) {
                        Text(
                            "No games added yet. Add games in Game Mode to save separate GFX profiles per game.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = pal.textSecondary
                        )
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            games.forEach { g ->
                                FilterChip(
                                    selected = selectedPkg == g.packageName,
                                    onClick = { selectedPkg = g.packageName },
                                    label = { Text(g.label) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = pal.primaryDim,
                                        selectedLabelColor = pal.secondary
                                    )
                                )
                            }
                        }
                        game?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Editing profile for ${it.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = pal.textSecondary
                            )
                        }
                    }
                }

                // Live animated Obsidian Citadel simulation preview
                UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, archTop = true) {
                    val skyColors = when (style) {
                        "Colorful" -> listOf(Color(0xFF26121A), Color(0xFF5D1D2B), pal.secondary.copy(alpha = 0.35f))
                        "Realistic" -> listOf(Color(0xFF120E13), Color(0xFF211A22), Color(0xFF34272B))
                        else -> listOf(Color(0xFF171218), Color(0xFF2A1D24), Color(0xFF3A282D))
                    }
                    Canvas(modifier = Modifier.fillMaxWidth().height(132.dp).clip(pal.smallShape)) {
                        drawRect(Brush.verticalGradient(skyColors))
                        val hy = size.height * 0.64f
                        drawRect(Color(0xFF0C0A0D), Offset(0f, hy), Size(size.width, size.height - hy))
                        val px = ((animPhase * 1.1f) % 1f) * size.width
                        val py = hy - 22f + sin(animPhase * Math.PI * 2).toFloat() * 4f
                        if (shadows) {
                            drawOval(Color.Black.copy(alpha = 0.6f), Offset(px - 24f, hy + 4f), Size(48f, 11f))
                        }
                        drawRect(if (hdr) pal.secondary else pal.primary, Offset(px - 18f, py - 18f), Size(36f, 36f))
                        if (aa) {
                            drawCircle(pal.text.copy(alpha = 0.22f), 28f, Offset(px, py))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricChip("Est. FPS", "$estimatedFps", pal.secondary, Modifier.weight(1f))
                        MetricChip("Lag Risk", predictedLag, lagColor, Modifier.weight(1f))
                        MetricChip("Scale", "$scalePct%", pal.text, Modifier.weight(1f))
                    }
                }

                SectionLabel("Compare Preset")
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { p ->
                            FilterChip(
                                selected = compareTarget == p,
                                onClick = { compareTarget = p },
                                label = { Text(p.name) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = pal.primaryDim, selectedLabelColor = pal.secondary)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricChip("Current", "$estimatedFps FPS · $scalePct%", pal.secondary, Modifier.weight(1f))
                        MetricChip(compareTarget.name, "$compareEstFps FPS · ${compareTarget.scale}%", pal.text, Modifier.weight(1f))
                    }
                }

                // Real OpenGL ES 2.0 GPU shader benchmark (no proxy fake score)
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("OpenGL ES 2.0 GPU Test", style = MaterialTheme.typography.titleMedium, color = pal.text)
                            Text(
                                when {
                                    gpuUnavailable -> "Unavailable (EGL/GLES2 failed on this device)"
                                    gpuScore > 0 -> "Score: $gpuScore pts (app scale)"
                                    else -> "Runs a real offscreen fragment shader benchmark."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (gpuScore > 0) pal.pass else pal.textSecondary
                            )
                        }
                        UltraSecondaryButton(
                            text = if (gpuTesting) "Running…" else "Run GPU",
                            enabled = !gpuTesting,
                            onClick = { runGpuBench() }
                        )
                    }
                }

                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    ChipGroupRow("Graphics Quality (Simulated)", qualityOptions, quality) { quality = it }
                    Spacer(Modifier.height(10.dp))
                    Text("FRAME RATE TARGET (SIMULATED)", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        fpsOptions.forEach { opt ->
                            FilterChip(
                                selected = fps == opt,
                                onClick = { fps = opt },
                                label = { Text("$opt FPS") },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = pal.primaryDim,
                                    selectedLabelColor = pal.secondary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Resolution Scale: $scalePct%", style = MaterialTheme.typography.titleMedium, color = pal.text)
                    Slider(
                        value = scalePct.toFloat(),
                        onValueChange = { scalePct = it.toInt() },
                        valueRange = 50f..100f,
                        colors = SliderDefaults.colors(thumbColor = pal.secondary, activeTrackColor = pal.secondary)
                    )
                    Spacer(Modifier.height(8.dp))
                    ChipGroupRow("Textures", listOf("Low", "Medium", "High", "Ultra"), textures) { textures = it }
                    Spacer(Modifier.height(8.dp))
                    ChipGroupRow("Effects", listOf("Low", "Medium", "High"), effects) { effects = it }
                    Spacer(Modifier.height(8.dp))
                    ChipGroupRow("Visual Style", listOf("Classic", "Colorful", "Realistic"), style) { style = it }
                    Spacer(Modifier.height(8.dp))
                    GfxToggle("Shadows", shadows) { shadows = it }
                    GfxToggle("Anti-Aliasing", aa) { aa = it }
                    GfxToggle("HDR Lighting", hdr) { hdr = it }
                }
                Spacer(Modifier.height(8.dp))
            }

            BottomActionBar {
                UltraSecondaryButton(
                    text = "Auto-Tune",
                    onClick = { quality = "Smooth"; fps = 90; scalePct = 75; shadows = false; aa = false; textures = "Medium"; effects = "Low"; hdr = false },
                    modifier = Modifier.weight(0.45f)
                )
                UltraPrimaryButton(
                    text = if (game != null) "Save Profile" else "Done",
                    onClick = {
                        if (game != null) {
                            onSaveProfile(
                                game.copy(gfxQuality = quality, gfxFps = fps, gfxScalePct = scalePct, gfxShadows = shadows, gfxAa = aa, gfxTextures = textures, gfxEffects = effects, gfxStyle = style, gfxHdr = hdr)
                            )
                        }
                        onBack()
                    },
                    modifier = Modifier.weight(0.55f)
                )
            }
        }
    }
}

@Composable
private fun ChipGroupRow(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val pal = LocalUltraPalette.current
    Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
    Spacer(Modifier.height(4.dp))
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { opt ->
            FilterChip(
                selected = selected == opt,
                onClick = { onSelect(opt) },
                label = { Text(opt) },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = pal.primaryDim, selectedLabelColor = pal.secondary)
            )
        }
    }
}

@Composable
private fun GfxToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val pal = LocalUltraPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = pal.text)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = pal.onPrimary,
                checkedTrackColor = pal.primary,
                uncheckedThumbColor = pal.textSecondary,
                uncheckedTrackColor = pal.background,
                uncheckedBorderColor = pal.border
            )
        )
    }
}
