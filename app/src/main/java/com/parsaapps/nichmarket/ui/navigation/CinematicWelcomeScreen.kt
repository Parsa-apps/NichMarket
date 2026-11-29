package com.parsaapps.nichmarket.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parsaapps.nichmarket.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Uses the bundled Vazirmatn family from the app-wide Compose typography.

@Composable
internal fun CinematicWelcomeScreen(
    reduceMotion: Boolean,
    onFinished: () -> Unit
) {
    val logoAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val logoScale = remember { Animatable(if (reduceMotion) 1f else 0.72f) }
    val textAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val auraAlpha = remember { Animatable(if (reduceMotion) 0.32f else 0f) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            delay(900)
            onFinished()
        } else {
            launch { logoAlpha.animateTo(1f, tween(1050, easing = FastOutSlowInEasing)) }
            launch { logoScale.animateTo(1f, tween(1450, easing = FastOutSlowInEasing)) }
            launch { auraAlpha.animateTo(0.9f, tween(1250)) }
            delay(1050)
            textAlpha.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
            delay(1750)
            onFinished()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(Color(0xFF03070E), Color(0xFF071426), Color(0xFF02050B))
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.39f)
            val radius = size.minDimension * 0.34f
            drawCircle(Color(0xFFFFC45B).copy(alpha = 0.10f * auraAlpha.value),
                radius = radius * 1.55f, center = center, style = Stroke(width = 2.dp.toPx()))
            drawCircle(Color(0xFF2C7DFF).copy(alpha = 0.12f * auraAlpha.value),
                radius = radius * 1.28f, center = center, style = Stroke(width = 1.dp.toPx()))
            drawCircle(Color(0xFFFFD17A).copy(alpha = 0.22f * auraAlpha.value),
                radius = radius * 1.08f, center = center, style = Stroke(width = 1.dp.toPx()))
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.parsa_apps_logo),
                contentDescription = "لوگوی رسمی پارسا اپس",
                modifier = Modifier.size(280.dp).scale(logoScale.value).alpha(logoAlpha.value)
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "پارسا اپس ورود شما را به دنیای نیچ‌مارکت خوش آمد می‌گوید",
                modifier = Modifier.alpha(textAlpha.value).padding(horizontal = 8.dp),
                color = Color(0xFFFFE5AE),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 21.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = "N I C H   M A R K E T",
                modifier = Modifier.alpha(textAlpha.value),
                color = Color(0xFF86B9FF),
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 2.sp
            )
        }
    }
}
