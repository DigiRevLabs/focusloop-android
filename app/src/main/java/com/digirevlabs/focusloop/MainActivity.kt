package com.digirevlabs.focusloop

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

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
    val accent = when (state.phase) {
        TimerPhase.FOCUS -> CyanFocus
        TimerPhase.SHORT_BREAK -> EmeraldBreak
        TimerPhase.LONG_BREAK -> AmberRest
    }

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
                    fontSize = 12.sp,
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
                            .size(width = if (idx < state.completedInCycle) 16.dp else 7.dp, height = 7.dp)
                            .clip(CircleShape)
                            .background(if (idx < state.completedInCycle) accent else BorderSubtle)
                    )
                }
            }
        }

        // Precision Ring
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(256.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 10.dp.toPx()
                drawArc(
                    color = Color(0x18FFFFFF),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke)
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * state.progress,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.phase.label,
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.formattedTime,
                    color = TextPrimary,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (state.isRunning) "Stay in the flow" else "${state.preset.name} • Ready",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            }
        }

        // Controls + Presets
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionButton("Reset", SurfaceCard, TextPrimary, Modifier.weight(1f)) { vm.reset() }
                ActionButton(
                    label = if (state.isRunning) "Pause" else "Start",
                    bg = accent,
                    fg = Color.Black,
                    modifier = Modifier.weight(2f)
                ) { vm.toggleStartPause() }
                ActionButton("Skip", SurfaceCard, TextPrimary, Modifier.weight(1f)) { vm.skip() }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimerPreset.ALL.forEach { preset ->
                    val selected = state.preset.id == preset.id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) accent.copy(alpha = 0.14f) else SurfaceCard)
                            .border(1.dp, if (selected) accent.copy(alpha = 0.5f) else BorderSubtle, RoundedCornerShape(10.dp))
                            .clickable { vm.selectPreset(preset) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(preset.name, color = if (selected) TextPrimary else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(preset.summary, color = if (selected) accent else TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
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
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}
