package com.messenger.app.ui.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import coil.compose.AsyncImage
import com.messenger.app.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val haptics = LocalHapticFeedback.current

    // вибрация при входе - мягкий приятный пульс
    LaunchedEffect(Unit) {
        // первый мягкий толчок при появлении
        try { haptics.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
        delay(340)
        try { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
        delay(420)
        try { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
    }

    LaunchedEffect(Unit) {
        delay(1750)
        onFinished()
    }

    val infinite = rememberInfiniteTransition(label = "splashAura")

    // медленное движение авроры - два пятна
    val auraX1 by infinite.animateFloat(initialValue = -60f, targetValue = 60f, animationSpec = infiniteRepeatable(tween(3800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "auraX1")
    val auraY1 by infinite.animateFloat(initialValue = -40f, targetValue = 30f, animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "auraY1")
    val auraX2 by infinite.animateFloat(initialValue = 40f, targetValue = -50f, animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "auraX2")

    // появление лого
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val logoScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.88f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "logoScale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "logoAlpha"
    )
    // лёгкое дыхание после появления
    val breathe by infinite.animateFloat(initialValue = 1f, targetValue = 1.03f, animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")

    val titleAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(700, delayMillis = 480, easing = FastOutSlowInEasing),
        label = "titleAlpha"
    )
    val titleOffset by animateFloatAsState(
        targetValue = if (visible) 0f else 14f,
        animationSpec = tween(700, delayMillis = 480, easing = FastOutSlowInEasing),
        label = "titleOffset"
    )
    val taglineAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(700, delayMillis = 680, easing = FastOutSlowInEasing),
        label = "taglineAlpha"
    )

    // тонкая линия прогресса
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(1250, delayMillis = 400, easing = FastOutSlowInEasing),
        label = "progress"
    )

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF070612)),
        contentAlignment = Alignment.Center
    ) {
        // глубокий фон градиент
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF070612), Color(0xFF0A0820), Color(0xFF130E3A), Color(0xFF1B1150)))
            )
        )
        // аврора пятна - мягкие размытые овалы
        Box(
            Modifier.size(420.dp).offset(x = auraX1.dp, y = (-120 + auraY1).dp).background(Color(0xFF6C5CE7).copy(0.18f), CircleShape).blur(70.dp)
        )
        Box(
            Modifier.size(380.dp).offset(x = auraX2.dp, y = 180.dp).background(Color(0xFF3B2EDB).copy(0.14f), CircleShape).blur(80.dp)
        )
        // тонкая светлая вуаль сверху
        Box(
            Modifier.fillMaxWidth().height(220.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.White.copy(0.06f), Color.Transparent)))
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp).statusBarsPadding()
        ) {
            Spacer(Modifier.weight(1f))

            // лого с мягкой тенью и свечением
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
                // мягкое свечение под лого - эллипс
                Box(
                    Modifier.size(150.dp).align(Alignment.BottomCenter).offset(y = 28.dp)
                        .background(Color(0xFF6C5CE7).copy(0.32f), CircleShape).blur(36.dp).alpha(logoAlpha * 0.9f).scale(breathe * 0.98f)
                )
                // тень
                Box(
                    Modifier.size(170.dp).alpha(logoAlpha * 0.35f).background(Color.Black.copy(0.45f), CircleShape).blur(24.dp).offset(y = 10.dp)
                )
                androidx.compose.foundation.Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(176.dp).graphicsLayer { scaleX = logoScale * breathe; scaleY = logoScale * breathe; alpha = logoAlpha }
                )
            }

            Spacer(Modifier.height(22.dp))

            // Название - тонкий премиум шрифт, широкий трекинг
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(titleAlpha).offset(y = titleOffset.dp)) {
                Text(
                    text = "CADUCEI",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 10.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.width(32.dp).height(1.dp).background(Color.White.copy(0.55f), RoundedCornerShape(1.dp)))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "приватный  •  быстрый  •  защищённый",
                    color = Color.White.copy(0.58f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.6.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.alpha(taglineAlpha)
                )
            }

            Spacer(Modifier.weight(1f))

            // элегантный прогресс - тонкая линия
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 36.dp).alpha(titleAlpha)) {
                Box(
                    Modifier.width(120.dp).height(2.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(0.12f))
                ) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(progress).clip(RoundedCornerShape(2.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF6C5CE7), Color(0xFFA78BFA))))
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("загрузка…", color = Color.White.copy(0.45f), fontSize = 11.sp, letterSpacing = 1.sp)
            }
        }
    }
}
