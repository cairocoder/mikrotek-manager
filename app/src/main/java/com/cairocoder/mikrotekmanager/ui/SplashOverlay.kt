package com.cairocoder.mikrotekmanager.ui

import com.cairocoder.mikrotekmanager.util.LocalAppStrings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cairocoder.mikrotekmanager.R
import kotlinx.coroutines.delay

@Composable
fun SplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val strings = LocalAppStrings.current
    var logoEntered by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            logoEntered = true
            delay(1050L)
            onFinished()
        }
    }

    val logoScale by animateFloatAsState(
        targetValue = if (logoEntered) 1f else 0.84f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "splash_scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (logoEntered) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "splash_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulse1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_1"
    )
    val pulse2 by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_2"
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF101230),
                            Color(0xFF141538),
                            Color(0xFF1B204A)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .alpha(logoAlpha)
                    .padding(horizontal = 32.dp)
            ) {
                Box(
                    modifier = Modifier.size(210.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val minR = size.minDimension * 0.28f
                        val maxR = size.minDimension * 0.49f

                        val p1 = pulse1
                        val r1 = minR + (maxR - minR) * p1
                        drawCircle(
                            color = Color(0xFF38BDF8).copy(alpha = (1f - p1) * 0.45f),
                            radius = r1,
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx())
                        )

                        val p2 = pulse2 % 1f
                        val r2 = minR + (maxR - minR) * p2
                        drawCircle(
                            color = Color(0xFF22D3EE).copy(alpha = (1f - p2) * 0.35f),
                            radius = r2,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )

                        drawCircle(
                            color = Color(0xFF38BDF8).copy(alpha = 0.14f),
                            radius = minR,
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }

                    Image(
                        painter = painterResource(id = R.drawable.ic_mikroguard_logo),
                        contentDescription = "MikroGuard",
                        modifier = Modifier
                            .size(104.dp)
                            .scale(logoScale)
                            .clip(RoundedCornerShape(26.dp))
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "MikroGuard",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (strings.isArabic) "حارس شبكتك الذكي" else "Smart Network Guardian",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF7DD3FC),
                    fontWeight = FontWeight.Medium
                )
            }

            Text(
                text = "by Said Abdul Aziem",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8).copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
            )
        }
    }
}
