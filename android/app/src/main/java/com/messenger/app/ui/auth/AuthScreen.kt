package com.messenger.app.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.messenger.app.data.local.CryptoManager
import com.messenger.app.data.remote.ApiService
import com.messenger.app.ui.theme.CaduceiColors
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

@Composable
fun AuthScreen(api: ApiService, onLoggedIn: (token: String, userId: Int) -> Unit) {
    val ctx = LocalContext.current
    var isLogin by remember { mutableStateOf(true) }
    var login by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        // Логотип Caducei — как на иконке приложения (серебристый кадуцей на Indigo)
        Image(
            painter = androidx.compose.ui.res.painterResource(id = com.messenger.app.R.drawable.caducei_logo),
            contentDescription = "Caducei logo",
            modifier = Modifier.size(84.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        Spacer(Modifier.height(12.dp))
        Text("Caducei", style = MaterialTheme.typography.headlineMedium, color = CaduceiColors.Indigo)
        Text("Твой мир. Твоя связь.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))

        if (isLogin) {
            OutlinedTextField(
                value = login, onValueChange = { login = it },
                label = { Text("Email или username") },
                leadingIcon = { Icon(Icons.Default.Person, null) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )
        } else {
            OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username (латиница, ≥3)") },
                leadingIcon = { Icon(Icons.Default.Badge, null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") },
                leadingIcon = { Icon(Icons.Default.AlternateEmail, null) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Отображаемое имя") },
                leadingIcon = { Icon(Icons.Default.Person, null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            label = { Text("Пароль (≥6)") }, singleLine = true,
            leadingIcon = { Icon(Icons.Default.Lock, null) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Surface(
                color = Color(0xFFFFE9E9),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
                shadowElevation = 0.dp
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = androidx.compose.foundation.shape.CircleShape, color = Color(0xFFFF3B30), modifier = Modifier.size(26.dp)) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text("!", color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(error!!, color = Color(0xFF6B1A1A), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                scope.launch {
                    loading = true; error = null
                    try {
                        val res = if (isLogin) {
                            api.login(mapOf("login" to login.trim(), "username" to login.trim(), "email" to login.trim(), "password" to password))
                        } else {
                            val map = mutableMapOf("username" to username.trim(), "displayName" to displayName.trim().ifEmpty { username.trim() }, "password" to password)
                            if (email.isNotBlank()) map["email"] = email.trim()
                            api.register(map)
                        }
                        try {
                            val crypto = CryptoManager(ctx)
                            val pub = crypto.publicKey()
                            api.uploadPublicKey(mapOf("publicKey" to pub))
                        } catch (_: Exception) {}
                        onLoggedIn(res.token, res.user.id)
                    } catch (e: Exception) {
                        error = prettyAuthError(e)
                    } finally { loading = false }
                }
            },
            enabled = !loading && password.length >= 6 && (if(isLogin) login.length>=3 else username.length>=3),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text(if (loading) "Загрузка..." else if (isLogin) "Войти" else "Создать аккаунт", style = MaterialTheme.typography.titleMedium) }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { isLogin = !isLogin; error = null },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text(if (isLogin) "Зарегистрироваться" else "Уже есть аккаунт? Войти")
        }

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(24.dp))
        Text(
            "Продолжая, вы принимаете Условия использования и Политику конфиденциальности Caducei",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

private fun prettyAuthError(e: Exception): String {
    // пробуем вытащить тело ошибки {error: "..."}
    val msg = (e as? HttpException)?.let { ex ->
        try {
            val body = ex.response()?.errorBody()?.string()
            // body: {"error":"Такой username уже существует"}
            val m = Regex(""""error"\s*:\s*"([^"]+)"""").find(body ?: "")?.groupValues?.get(1)
            m
        } catch (_: Exception) { null }
    } ?: e.message ?: ""

    val low = msg.lowercase()
    return when {
        "already taken" in low || "уже существует" in low || "already exists" in low ->
            "Такой username уже существует. Попробуйте другой, например ${generateSuggestion()}."
        "email уже зарегистрирован" in low ->
            "Этот email уже зарегистрирован. Войдите или используйте другой."
        "username≥3" in low || "username, displayname" in low ->
            "Заполните все поля корректно: username ≥3 символов, пароль ≥6."
        "некорректный email" in low ->
            "Проверьте email — он указан неверно."
        "неверный логин" in low || "401" in msg || "unauthorized" in low ->
            "Неверный логин или пароль. Проверьте данные."
        msg.isBlank() || e is IOException ->
            "Нет соединения с сервером. Проверьте интернет."
        else -> msg
    }
}

private fun generateSuggestion(): String {
    val suffix = (100..999).random()
    return "user$suffix"
}
