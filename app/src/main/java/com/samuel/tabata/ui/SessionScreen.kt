package com.samuel.tabata.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samuel.tabata.TimerPhase
import androidx.compose.foundation.Canvas

@Composable
fun SessionScreen(phase: TimerPhase, onStop: () -> Unit) {
    val info = phase.toDisplay()
    val bgColor by animateColorAsState(
        targetValue = info.color.copy(alpha = 0.18f),
        animationSpec = tween(400),
        label = "bg",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top: phase label + round counter
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    info.label,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = info.color,
                )
                if (info.subtitle.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        info.subtitle,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                    )
                }
            }

            // Center: huge seconds + ring
            ProgressRing(
                progress = info.progress,
                color = info.color,
                centerText = info.timeText,
            )

            // Bottom: stop button
            Button(
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Text(
                    if (phase is TimerPhase.Finished) "DONE" else "STOP",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ProgressRing(progress: Float, color: Color, centerText: String) {
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 250),
        label = "progress",
    )
    Box(
        modifier = Modifier
            .size(280.dp)
            .clip(RoundedCornerShape(140.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 18.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = color.copy(alpha = 0.18f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Text(
            centerText,
            fontSize = 96.sp,
            fontWeight = FontWeight.Black,
            color = color,
        )
    }
}

private data class PhaseDisplay(
    val label: String,
    val subtitle: String,
    val timeText: String,
    val progress: Float,
    val color: Color,
)

private fun TimerPhase.toDisplay(): PhaseDisplay = when (this) {
    is TimerPhase.Countdown -> PhaseDisplay(
        label = "GET READY",
        subtitle = "",
        timeText = secondsLeft.toString(),
        progress = (5 - secondsLeft + 1) / 5f,
        color = CountdownColor,
    )
    is TimerPhase.Work -> PhaseDisplay(
        label = "WORK",
        subtitle = "Round $round / $totalRounds",
        timeText = secondsLeft.toString(),
        progress = (totalSeconds - secondsLeft + 1).toFloat() / totalSeconds,
        color = WorkColor,
    )
    is TimerPhase.Rest -> PhaseDisplay(
        label = "REST",
        subtitle = "Round $round / $totalRounds",
        timeText = secondsLeft.toString(),
        progress = (totalSeconds - secondsLeft + 1).toFloat() / totalSeconds,
        color = RestColor,
    )
    TimerPhase.Finished -> PhaseDisplay(
        label = "DONE!",
        subtitle = "Nice work",
        timeText = "✓",
        progress = 1f,
        color = DoneColor,
    )
    TimerPhase.Idle -> PhaseDisplay(
        label = "",
        subtitle = "",
        timeText = "",
        progress = 0f,
        color = Color.Gray,
    )
}
