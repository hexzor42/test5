package com.messenger.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.messenger.app.data.remote.ApiFactory
import com.messenger.app.data.remote.ApiService
import com.messenger.app.data.remote.dto.UserDto
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(api: ApiService, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var me by remember { mutableStateOf<UserDto?>(null) }
    var displayName by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        try {
            val u = api.me()
            me = u; displayName = u.displayName; avatarUrl = u.avatarUrl
        } catch (_: Exception) {}
    }
    LaunchedEffect(Unit) { load() }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val bytes = ctx.contentResolver.openInputStream(uri)?.readBytes() ?: return@launch
                val mime = ctx.contentResolver.getType(uri) ?: "image/jpeg"
                val part = MultipartBody.Part.createFormData("file", "avatar_${System.currentTimeMillis()}.jpg", bytes.toRequestBody(mime.toMediaTypeOrNull()))
                val res = api.upload(part)
                val url = res["url"]!!
                // сразу сохраняем профиль
                saving = true
                api.updateMe(mapOf("displayName" to displayName, "avatarUrl" to url))
                avatarUrl = url
                me = api.me()
                msg = "Аватар обновлён ✓"
            } catch (e: Exception) {
                msg = "Ошибка загрузки: ${e.message}"
            } finally { saving = false }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Профиль", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0A0820), titleContentColor = Color.White, navigationIconContentColor = Color.White)
            )
        },
        containerColor = Color(0xFF0A0820)
    ) { pad ->
        Column(
            modifier = Modifier.padding(pad).fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF0A0820), Color(0xFF130E3A), Color(0xFF1B0F4A)))
            ).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))
            Box(contentAlignment = Alignment.BottomEnd, modifier = Modifier.size(132.dp).clickable { pickImage.launch("image/*") }) {
                if (avatarUrl != null) {
                    AsyncImage(model = ApiFactory.fileUrl(avatarUrl), contentDescription = null, modifier = Modifier.size(132.dp).clip(CircleShape).background(Color(0xFF2A2640)))
                } else {
                    Box(modifier = Modifier.size(132.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF6C5CE7), Color(0xFFA78BFA)))), contentAlignment = Alignment.Center) {
                        Text((me?.displayName?.take(1) ?: "C").uppercase(), color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Black)
                    }
                }
                Surface(shape = CircleShape, color = Color(0xFF6C5CE7), shadowElevation = 6.dp, modifier = Modifier.size(36.dp).align(Alignment.BottomEnd)) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(me?.displayName ?: displayName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("@${me?.username ?: ""}", color = Color.White.copy(0.65f), fontSize = 14.sp)
            if (me?.isVerified == true) {
                Spacer(Modifier.height(6.dp))
                Surface(color = Color(0xFF6C5CE7), shape = RoundedCornerShape(8.dp)) { Text("✓ Верифицирован", color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), fontSize = 12.sp) }
            }
            Spacer(Modifier.height(28.dp))
            OutlinedTextField(
                value = displayName, onValueChange = { displayName = it },
                label = { Text("Имя", color = Color.White.copy(0.7f)) },
                leadingIcon = { Icon(Icons.Default.Edit, null, tint = Color(0xFF6C5CE7)) },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFF6C5CE7), unfocusedBorderColor = Color.White.copy(0.2f), cursorColor = Color(0xFF6C5CE7)),
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    scope.launch {
                        saving = true; msg = null
                        try {
                            api.updateMe(mapOf("displayName" to displayName, "avatarUrl" to avatarUrl))
                            me = api.me(); msg = "Сохранено ✓"
                        } catch (e: Exception) { msg = "Ошибка: ${e.message}" }
                        finally { saving = false }
                    }
                },
                enabled = !saving && displayName.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6C5CE7)),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (saving) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Сохранить", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            if (msg != null) {
                Spacer(Modifier.height(12.dp))
                Text(msg!!, color = if (msg!!.contains("✓")) Color(0xFF4ADE80) else Color(0xFFFF6B6B), fontSize = 13.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text("Нажми на аватар, чтобы выбрать фото из галереи. Поддерживаются JPG, PNG до 25МБ.", color = Color.White.copy(0.5f), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}
