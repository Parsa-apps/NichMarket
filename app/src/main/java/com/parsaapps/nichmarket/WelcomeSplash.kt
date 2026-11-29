package com.parsaapps.nichmarket

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun WelcomeSplash(reduceMotion: Boolean) {
    val enterScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(if (reduceMotion) 180 else 1100, easing = FastOutSlowInEasing),
        label = "welcomeLogoScale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(if (reduceMotion) 180 else 900),
        label = "welcomeLogoAlpha"
    )
    val transition = rememberInfiniteTransition(label = "welcomeCinematic")
    val glow by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "welcomeGlow"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF102B48), Color(0xFF07111F), Color(0xFF03070D)),
                    radius = 1050f
                )
            )
            .drawBehind {
                val center = this.center
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x66F5B83D), Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.48f
                    ),
                    radius = size.minDimension * 0.48f
                )
                drawCircle(
                    color = Color(0xFFFFC85A).copy(alpha = glow * 0.55f),
                    radius = size.minDimension * 0.34f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFF248BFF).copy(alpha = glow * 0.30f),
                    radius = size.minDimension * 0.39f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.parsa_apps_logo),
                contentDescription = "لوگوی پارسا اپس",
                modifier = Modifier
                    .size(280.dp)
                    .graphicsLayer {
                        scaleX = enterScale
                        scaleY = enterScale
                        alpha = enterAlpha
                    }
                    .alpha(enterAlpha)
            )
            Spacer(Modifier.height(28.dp))
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(850, delayMillis = if (reduceMotion) 0 else 450)) +
                    slideInVertically(
                        animationSpec = tween(850, delayMillis = if (reduceMotion) 0 else 450),
                        initialOffsetY = { it / 3 }
                    ) + scaleIn(initialScale = 0.94f, animationSpec = tween(850))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "پارسا اپس",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFFFD477),
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "پارسا اپس ورود شما را به دنیای نیچ‌مارکت خوش آمد می‌گوید",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFF5F1E8),
                        textAlign = TextAlign.Center,
                        lineHeight = 31.sp
                    )
                    Spacer(Modifier.height(22.dp))
                    Box(
                        Modifier
                            .size(width = 76.dp, height = 3.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF1479E8), Color(0xFFFFD477), Color(0xFF1479E8))
                                )
                            )
                    )
                }
            }
        }
    }
}
