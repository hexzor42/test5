package com.messenger.app.ui.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.messenger.app.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    // авто-переход через 1.6с
    LaunchedEffect(Unit) {
        delay(1650)
        onFinished()
    }

    val infinite = rememberInfiniteTransition(label = "splash")

    // лого: появление пружиной
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val logoScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.78f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 220f),
        label = "logoScale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "logoAlpha"
    )
    // мягкий пульс свечения
    val glowScale by infinite.animateFloat(
        initialValue = 1f, targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glowScale"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.55f, targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glowAlpha"
    )
    // точки загрузки
    val dot1 by infinite.animateFloat(initialValue = 0.3f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "d1")
    val dot2 by infinite.animateFloat(initialValue = 0.3f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(600, delayMillis = 200), RepeatMode.Reverse), label = "d2")
    val dot3 by infinite.animateFloat(initialValue = 0.3f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(600, delayMillis = 400), RepeatMode.Reverse), label = "d3")

    // заголовок появляется с задержкой
    val titleAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(700, delayMillis = 500, easing = FastOutSlowInEasing),
        label = "titleAlpha"
    )
    val titleOffset by animateFloatAsState(
        targetValue = if (visible) 0f else 16f,
        animationSpec = tween(700, delayMillis = 500, easing = FastOutSlowInEasing),
        label = "titleOffset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0820),
                        Color(0xFF130E3A),
                        Color(0xFF1B0F4A),
                        Color(0xFF2A0F6B)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // тонкий жидкий блик сверху
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x33FFFFFF), Color.Transparent)
                    )
                )
                .alpha(0.12f)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp)
        ) {
            Spacer(Modifier.weight(1f))

            // лого с ореолом
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(240.dp)) {
                // фиолетовый ореол сзади
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .scale(glowScale)
                        .alpha(glowAlpha * 0.9f)
                        .background(Color(0xFF6C5CE7), CircleShape)
                        .blur(42.dp)
                )
                // второй ореол поменьше, ярче
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .scale(glowScale * 0.92f)
                        .alpha(0.35f)
                        .background(Color(0xFFA78BFA), CircleShape)
                        .blur(28.dp)
                )
                // сам кадуцей
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Caducei",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(220.dp)
                        .scale(logoScale)
                        .alpha(logoAlpha)
                )
            }

            Spacer(Modifier.height(28.dp))

            // название
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(titleAlpha).offset(y = titleOffset.dp)) {
                Text(
                    text = "CADUCEI",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(2.dp)
                        .background(Color(0xFF6C5CE7).copy(alpha = 0.9f), CircleShape)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "приватный • быстрый • защищённый",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.2.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.weight(1f))

            // индикатор загрузки - три точки
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 48.dp).alpha(titleAlpha)
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = dot1)))
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = dot2)))
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = dot3)))
            }
        }
    }
}
