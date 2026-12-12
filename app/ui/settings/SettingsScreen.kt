package com.messenger.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.messenger.app.data.remote.ApiService
import com.messenger.app.data.remote.dto.UserDto
import com.messenger.app.ui.common.CaduceiBottomNav
import com.messenger.app.ui.common.CaduceiTab
import com.messenger.app.ui.components.BrandMark
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(api: ApiService, onBack: () -> Unit, onProfile: () -> Unit = {}, onLogout: () -> Unit = {}, onAuth: () -> Unit = {}) {
    var me by remember { mutableStateOf<UserDto?>(null) }
    var dark by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { try { me = api.me() } catch (_: Exception) {} }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) { BrandMark(30.dp); Spacer(Modifier.width(9.dp)); Text("Caducei", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                    IconButton(onClick = { dark = !dark }) { Icon(Icons.Default.DarkMode, null, tint = if (dark) MaterialTheme.colorScheme.primary else Color(0xFF655E6D)) }
                }
            }
        },
        bottomBar = {
            Column {
                Divider(color = MaterialTheme.colorScheme.outlineVariant)
                CaduceiBottomNav(current = CaduceiTab.Settings, onSelect = { onBack() })
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column { Text("Настройки", fontSize = 24.sp, fontWeight = FontWeight.Bold); Text("Настройте Caducei под себя", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
            }
            Spacer(Modifier.height(12.dp))
            // profile card
            Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF706092), modifier = Modifier.fillMaxWidth().clickable { onProfile() }) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(58.dp).clip(CircleShape).background(Color.White.copy(0.2f)), contentAlignment = Alignment.Center) {
                        Text((me?.displayName?.take(2) ?: "МВ").uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(me?.displayName ?: "Марина Волкова", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(me?.email ?: "marina.volkova@почта.рф", color = Color.White.copy(0.8f), fontSize = 10.sp)
                    }
                    Text("›", color = Color.White.copy(0.8f), fontSize = 22.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Section("Аккаунт") {
                SettingRow(icon = Icons.Default.Email, title = "Электронная почта", subtitle = "Изменить адрес и способы входа", onClick = onAuth)
                SettingRow(icon = Icons.Default.PhoneAndroid, title = "Устройства", subtitle = "2 активных устройства", onClick = {})
                SettingRow(icon = Icons.Default.Lock, title = "Приватность и безопасность", subtitle = "Шифрование, блокировка, сессии", onClick = {})
            }
            Section("Внешний вид") {
                SettingToggleRow(title = "Тёмная тема", subtitle = "Комфортно вечером и ночью", checked = dark, onToggle = { dark = it })
                SettingRow(icon = Icons.Default.Palette, title = "Оформление чатов", subtitle = "Цвет, фон и размер текста", onClick = {})
            }
            Section("Помощь") {
                SettingRow(icon = Icons.Default.Help, title = "Справочный центр", subtitle = "Ответы и поддержка", onClick = {})
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Icon(Icons.Default.Logout, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text("Выйти")
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF948E9A), modifier = Modifier.padding(horizontal = 5.dp, vertical = 8.dp))
    Surface(shape = RoundedCornerShape(19.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), content = content)
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF1EDF6)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color(0xFF7561A8), modifier = Modifier.size(17.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold); Text(subtitle, fontSize = 10.sp, color = Color(0xFF99939E)) }
        Text("›", color = Color(0xFFB0ABB5), fontSize = 19.sp)
    }
    Divider(color = Color(0xFFF3F1F4), thickness = 1.dp)
}

@Composable
private fun SettingToggleRow(title: String, subtitle: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onToggle(!checked) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF1EDF6)), contentAlignment = Alignment.Center) { Icon(Icons.Default.DarkMode, null, tint = Color(0xFF7561A8), modifier = Modifier.size(17.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold); Text(subtitle, fontSize = 10.sp, color = Color(0xFF99939E)) }
        Switch(checked = checked, onCheckedChange = onToggle, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF7561A8)))
    }
    Divider(color = Color(0xFFF3F1F4))
}
