package com.messenger.app.ui.chats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.messenger.app.data.remote.ApiFactory

@Composable
fun Avatar(url: String?, fallback: String, size: Int = 36) {
    if (url != null) {
        AsyncImage(
            model = ApiFactory.fileUrl(url),
            contentDescription = null,
            modifier = Modifier.size(size.dp).clip(CircleShape).background(Color(0xFF1E1C2E))
        )
    } else {
        val colors = when (fallback.uppercase().firstOrNull()) {
            'D' -> listOf(Color(0xFFFF6B35), Color(0xFFFF3B30))
            'S' -> listOf(Color(0xFF4ADE80), Color(0xFF22C55E))
            'W' -> listOf(Color(0xFF0EA5E9), Color(0xFF0284C7))
            '[' -> listOf(Color(0xFF6C5CE7), Color(0xFFA78BFA))
            else -> listOf(Color(0xFF2A2650), Color(0xFF6C5CE7))
        }
        Box(modifier = Modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(colors)), contentAlignment = Alignment.Center) {
            Text(fallback.uppercase().take(1), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size * 0.42).sp)
        }
    }
}
