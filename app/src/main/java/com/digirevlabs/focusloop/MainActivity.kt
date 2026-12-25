package com.digirevlabs.focusloop

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BgObsidian = Color(0xFF0B0E14)
private val SurfaceCard = Color(0xFF141923)
private val BorderSubtle = Color(0x18FFFFFF)
private val TextPrimary = Color(0xFFF2F5FA)
private val TextMuted = Color(0xFF919EB4)
private val CyanFocus = Color(0xFF00E5FF)
private val EmeraldBreak = Color(0xFF10B981)
private val AmberRest = Color(0xFFF59E0B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Surface(modifier = Modifier.fillMaxSize(), color = BgObsidian) {
                FocusLoopScreen()
            }
        }
    }
}

@Composable
fun FocusLoopScreen(vm: FocusTimerViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val uriHandler = LocalUriHandler.current
    val haptic = LocalHapticFeedback.current

    // Request Android 13+ notification permission so live status-bar timer works cleanly
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val accent = when (state.phase) {
        TimerPhase.FOCUS -> CyanFocus
        TimerPhase.SHORT_BREAK -> EmeraldBreak
        TimerPhase.LONG_BREAK -> AmberRest
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (state.isRunning) 0.14f else 0.07f), BgObsidian),
                    center = Offset(540f, 380f),
                    radius = 900f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.clickable { uriHandler.openUri("https://digirevlabs.com") }) {
                    Text(
                        text = "FOCUSLOOP",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "by DigiRevLabs • digirevlabs.com",
                        color = accent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .size(width = if (idx < state.completedInCycle) 18.dp else 7.dp, height = 7.dp)
                                .clip(CircleShape)
                                .background(if (idx < state.completedInCycle) accent else BorderSubtle)
                        )
                    }
                }
            }

            // 60-Tick Precision Instrument Dial
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(286.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension / 2f - 4.dp.toPx()

                    // 60 subtle instrument ticks
                    for (i in 0 until 60) {
                        val isMajor = i % 5 == 0
                        val angleRad = ((i * 6.0) - 90.0) * PI / 180.0
                        val tickLen = if (isMajor) 9.dp.toPx() else 5.dp.toPx()
                        val start = Offset(
                            center.x + (outerRadius - tickLen) * cos(angleRad).toFloat(),
                            center.y + (outerRadius - tickLen) * sin(angleRad).toFloat()
                        )
                        val end = Offset(
                            center.x + outerRadius * cos(angleRad).toFloat(),
                            center.y + outerRadius * sin(angleRad).toFloat()
                        )
                        drawLine(
                            color = Color.White.copy(alpha = if (isMajor) 0.20f else 0.07f),
                            start = start,
                            end = end,
                            strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    val ringInset = 24.dp.toPx()
                    val ringSize = androidx.compose.ui.geometry.Size(
                        size.width - ringInset * 2,
                        size.height - ringInset * 2
                    )
                    val topLeft = Offset(ringInset, ringInset)

                    // Inner dial backing
                    drawCircle(
                        color = SurfaceCard.copy(alpha = 0.8f),
                        radius = ringSize.minDimension / 2f,
                        center = center
                    )

                    // Base ring track
                    val stroke = 10.dp.toPx()
                    drawArc(
                        color = Color(0x18FFFFFF),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = ringSize,
                        style = Stroke(width = stroke)
                    )

                    // Soft glow aura behind progress arc
                    drawArc(
                        color = accent.copy(alpha = 0.25f),
                        startAngle = -90f,
                        sweepAngle = 360f * state.progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = ringSize,
                        style = Stroke(width = stroke * 1.9f, cap = StrokeCap.Round)
                    )

                    // Crisp active progress arc
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * state.progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = ringSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = state.phase.label,
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.formattedTime,
                        color = TextPrimary,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            state.isRunning -> "Stay in the flow"
                            state.isPaused -> "Paused"
                            else -> "${state.preset.name} • Ready"
                        },
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }

            // Controls + Presets
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionButton("Reset", SurfaceCard, TextPrimary, Modifier.weight(1f)) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        vm.reset()
                    }
                    ActionButton(
                        label = if (state.isRunning) "Pause" else if (state.isPaused) "Resume" else "Start Focus",
                        bg = accent,
                        fg = Color.Black,
                        modifier = Modifier.weight(2f)
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        vm.toggleStartPause()
                    }
                    ActionButton("Skip", SurfaceCard, TextPrimary, Modifier.weight(1f)) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        vm.skip()
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimerPreset.ALL.forEach { preset ->
                        val selected = state.preset.id == preset.id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) accent.copy(alpha = 0.14f) else SurfaceCard)
                                .border(
                                    1.dp,
                                    if (selected) accent.copy(alpha = 0.55f) else BorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.selectPreset(preset)
                                }
                                .padding(vertical = 11.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                preset.name,
                                color = if (selected) TextPrimary else TextMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                preset.summary,
                                color = if (selected) accent else TextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Text(
                    text = "${state.todayLoops} ${if (state.todayLoops == 1) "loop" else "loops"} today • Zero tracking • DigiRevLabs",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .border(1.dp, BorderSubtle, RoundedCornerShape(13.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}
