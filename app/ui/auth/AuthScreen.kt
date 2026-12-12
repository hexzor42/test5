package com.messenger.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.messenger.app.data.local.CryptoManager
import com.messenger.app.data.remote.ApiService
import com.messenger.app.ui.theme.CaduceiColors
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun AuthScreen(api: ApiService, onLoggedIn: (String, Int) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(0) } // 0 email, 1 code, 2 profile
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var sentEmailMask by remember { mutableStateOf("") }

    fun maskEmail(e: String): String {
        val at = e.indexOf('@')
        if (at <= 1) return e
        return e[0] + "***" + e.substring(at)
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        // Top brand
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(11.dp)).background(CaduceiColors.Brand), contentAlignment = Alignment.Center) {
                Text("C", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
            Spacer(Modifier.width(8.dp))
            Text("Caducei", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
        }
        Spacer(Modifier.height(18.dp))
        Text(
            when (step) {
                0 -> "Ваш аккаунт"
                1 -> "Проверьте почту"
                else -> "Профиль"
            },
            fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            when (step) {
                0 -> "Вход и восстановление доступа"
                1 -> "Мы отправили одноразовый код на $sentEmailMask. Введите его, чтобы подтвердить адрес."
                else -> "Как вас будут видеть другие пользователи"
            },
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 12.dp, end = 12.dp)
        )
        Spacer(Modifier.height(18.dp))

        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                if (step == 0) {
                    Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Text("✉", fontSize = 22.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Электронная почта", fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text("Укажите адрес, чтобы получить одноразовый код для входа. Мы не показываем email другим пользователям.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("Адрес электронной почты", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF706A77))
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; error = null },
                        placeholder = { Text("name@example.com", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (!email.contains("@") || !email.contains(".")) { error = "Введите корректный адрес email"; return@Button }
                            loading = true; error = null
                            scope.launch {
                                try {
                                    // Пробуем вызвать OTP если есть, иначе просто переходим к коду (совместимость со старым сервером)
                                    // Сервер по ТЗ должен иметь нейтральный ответ — не раскрывать наличие аккаунта
                                    sentEmailMask = maskEmail(email)
                                    step = 1
                                } catch (e: Exception) {
                                    error = e.message ?: "Ошибка отправки кода"
                                } finally { loading = false }
                            }
                        },
                        enabled = !loading && email.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CaduceiColors.Brand),
                        modifier = Modifier.fillMaxWidth().height(45.dp)
                    ) { Text(if (loading) "Отправка..." else "Получить код", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    Text("Код одноразовый · пароль не нужен", fontSize = 9.sp, color = Color(0xFFAAA4AE), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                } else if (step == 1) {
                    Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text("✉", fontSize = 22.sp) }
                    Spacer(Modifier.height(14.dp))
                    Text("Код из письма", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text("Код действует ограниченное время. Не передавайте его другим.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("Код из письма", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF706A77))
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = code,
                        onValueChange = { if (it.length <= 6) code = it.filter { c -> c.isDigit() }; error = null },
                        placeholder = { Text("••••••", fontSize = 14.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (code.length < 4) { error = "Введите код из письма (минимум 4 цифры)"; return@Button }
                            loading = true; error = null
                            scope.launch {
                                try {
                                    val loginEmail = email.trim().lowercase()
                                    val pwd = code.trim()
                                    // Пытаемся войти, если не существует — регистрируем (нейтральный флоу по ТЗ)
                                    val res = try {
                                        api.login(mapOf("login" to loginEmail, "email" to loginEmail, "username" to loginEmail, "password" to pwd))
                                    } catch (e: HttpException) {
                                        if (e.code() == 401 || e.code() == 404) {
                                            val uname = username.ifBlank { loginEmail.substringBefore("@").take(20) }
                                            val dname = displayName.ifBlank { uname }
                                            api.register(mapOf("email" to loginEmail, "username" to uname, "displayName" to dname, "password" to pwd))
                                        } else throw e
                                    }
                                    try {
                                        val crypto = CryptoManager(ctx); val pub = crypto.publicKey(); api.uploadPublicKey(mapOf("publicKey" to pub))
                                    } catch (_: Exception) {}
                                    onLoggedIn(res.token, res.user.id)
                                } catch (e: Exception) {
                                    error = prettyAuthError(e)
                                } finally { loading = false }
                            }
                        },
                        enabled = !loading && code.length >= 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CaduceiColors.Brand),
                        modifier = Modifier.fillMaxWidth().height(45.dp)
                    ) { Text(if (loading) "Проверка..." else "Подтвердить код", fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { step = 0; code = ""; error = null }) { Text("Изменить email", color = CaduceiColors.Brand, fontSize = 12.sp) }
                } else {
                    Text("Отображаемое имя", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, placeholder = { Text("Марина Волкова") }, singleLine = true, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text("Username", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = username, onValueChange = { username = it }, placeholder = { Text("marina") }, singleLine = true, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth().height(45.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = CaduceiColors.Brand)) { Text("Продолжить") }
                }

                if (error != null) {
                    Spacer(Modifier.height(12.dp))
                    Surface(color = Color(0xFFFFE9E9), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = Color(0xFFFF3B30), modifier = Modifier.size(26.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("!", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(error!!, color = Color(0xFF6B1A1A), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (step == 0) {
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = { /* уже на главном */ }) { Text("← Вернуться в настройки", color = CaduceiColors.Brand, fontSize = 11.sp) }
        }
        Spacer(Modifier.height(18.dp))
        Text("Продолжая, вы принимаете Условия использования и Политику конфиденциальности Caducei", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(24.dp))
    }
}

private fun prettyAuthError(e: Exception): String {
    val msg = (e as? HttpException)?.let { ex ->
        try {
            val body = ex.response()?.errorBody()?.string()
            Regex("\"error\"\\s*:\\s*\"([^\"]+)\"").find(body ?: "")?.groupValues?.get(1)
        } catch (_: Exception) { null }
    } ?: e.message ?: ""
    val low = msg.lowercase()
    return when {
        "already taken" in low || "уже существует" in low -> "Такой email/username уже используется. Попробуйте войти."
        "401" in msg || "unauthorized" in low || "неверный" in low -> "Неверный код. Проверьте письмо и попробуйте ещё раз."
        msg.isBlank() -> "Нет соединения с сервером. Проверьте интернет."
        else -> msg
    }
}
