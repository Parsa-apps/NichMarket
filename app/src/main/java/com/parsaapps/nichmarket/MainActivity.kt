package com.parsaapps.nichmarket

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.parsaapps.nichmarket.data.model.AppSettings
import com.parsaapps.nichmarket.data.model.AppTheme
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.parsaapps.nichmarket.ui.navigation.AppRoot
import com.parsaapps.nichmarket.ui.theme.NichMarketTheme

class MainActivity : ComponentActivity() {
    // A route-only deep link; no credentials, token or account data are accepted.
    private var accountLoginRequest by mutableStateOf(0)

    private fun handleAccountLink(incoming: Intent?) {
        val uri = incoming?.data
        if (incoming?.action == Intent.ACTION_VIEW &&
            uri?.scheme == "nichmarket" && uri.host == "account" &&
            uri.path == "/login" && uri.query == null && uri.fragment == null) {
            accountLoginRequest++
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAccountLink(intent)
    }

    override fun onResume() {
        super.onResume()
        // Myket may complete checkout in its own UI and return without recreating this Activity.
        // Re-query owned products on every foreground return so a missed activity result cannot
        // leave a successfully purchased non-consumable pack locked.
        runCatching { Graph.billing.onForeground(this) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAccountLink(intent)
        enableEdgeToEdge()
        setContent {
            val settings by Graph.userStore.settings.collectAsState(initial = AppSettings())
            val density = LocalDensity.current
            val dark = when (settings.theme) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density.density, density.fontScale * if (settings.largeText) 1.15f else 1f)
            ) {
                NichMarketTheme(darkTheme = dark) {
                    // Play the cinematic brand intro on normal fresh launches, never on a login link.
                    // This state is intentionally in-memory only; it is never persisted.
                    var showWelcome by remember { mutableStateOf(true) }
                    LaunchedEffect(accountLoginRequest) {
                        if (accountLoginRequest > 0) showWelcome = false
                    }
                    if (showWelcome && accountLoginRequest == 0) {
                        CinematicWelcomeScreen(onFinished = { showWelcome = false })
                    } else {
                        AppRoot(reduceMotion = settings.reduceMotion, accountLoginRequest = accountLoginRequest)
                    }
                }
            }
        }
    }
}


@Composable
private fun CinematicWelcomeScreen(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
        kotlinx.coroutines.delay(4_600)
        onFinished()
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(1_100, easing = FastOutSlowInEasing),
        label = "welcomeAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else .72f,
        animationSpec = tween(1_350, easing = FastOutSlowInEasing),
        label = "welcomeScale"
    )
    val glowTransition = rememberInfiniteTransition(label = "welcomeGlow")
    val glow by glowTransition.animateFloat(
        initialValue = .22f,
        targetValue = .62f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "welcomeGlowAlpha"
    )
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.radialGradient(
                colors = listOf(Color(0xFF142B50), Color(0xFF081321), Color(0xFF03070D))
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Box(
                modifier = Modifier.size(270.dp).clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFD36A).copy(alpha = glow * alpha),
                                Color(0xFF167BFF).copy(alpha = glow * .32f * alpha),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.parsa_apps_logo),
                    contentDescription = "لوگوی پارسا اپس",
                    modifier = Modifier.size(238.dp).graphicsLayer {
                        this.alpha = alpha
                        this.scaleX = scale
                        this.scaleY = scale
                    }
                )
            }
            Spacer(Modifier.size(22.dp))
            Text(
                text = "پارسا اپس",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFFFD36A),
                modifier = Modifier.graphicsLayer { this.alpha = alpha }
            )
            Spacer(Modifier.size(14.dp))
            Text(
                text = "پارسا اپس ورود شما را به دنیای نیچ‌مارکت خوش آمد می‌گوید",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFF4F6FA),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { this.alpha = alpha }
            )
            Spacer(Modifier.size(12.dp))
            Text(
                text = "NICH MARKET",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF9DBCEB),
                modifier = Modifier.graphicsLayer { this.alpha = alpha }
            )
        }
    }
}
