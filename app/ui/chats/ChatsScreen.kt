package com.messenger.app.ui.chats

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.messenger.app.data.local.SessionManager
import com.messenger.app.data.remote.ApiFactory
import com.messenger.app.data.remote.ApiService
import com.messenger.app.data.remote.SocketManager
import com.messenger.app.data.remote.dto.ChatDto
import com.messenger.app.data.remote.dto.StoryFeedDto
import com.messenger.app.ui.common.CaduceiBottomNav
import com.messenger.app.ui.common.CaduceiTab
import com.messenger.app.ui.components.BrandMark
import com.messenger.app.ui.components.CaduceiAvatar
import com.messenger.app.ui.components.VerifiedBadge
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(
    api: ApiService,
    socket: SocketManager,
    session: SessionManager,
    onOpenChat: (Int) -> Unit,
    onOpenFolders: () -> Unit = {},
    onOpenBots: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    onOpenReports: () -> Unit = {},
    onOpenVerification: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    var chats by remember { mutableStateOf<List<ChatDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Все") }
    var showSearchDialog by remember { mutableStateOf(false) }
    var searchQ by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf(emptyList<com.messenger.app.data.remote.dto.UserDto>()) }
    var stories by remember { mutableStateOf<List<StoryFeedDto>>(emptyList()) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        try { chats = api.chats() } catch (_: Exception) {} finally { loading = false }
        try { stories = api.storiesFeed() } catch (_: Exception) {}
    }
    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(Unit) { socket.chatUpdated.collect { refresh() } }
    LaunchedEffect(searchQ) {
        if (searchQ.length >= 2) try { searchResults = api.searchUsers(searchQ) } catch (_: Exception) {} else searchResults = emptyList()
    }

    val filters = listOf("Все", "Личные", "Группы", "Непрочитанные")
    val filtered = remember(chats, query, filter) {
        var list = chats
        if (query.isNotBlank()) {
            list = list.filter { (it.title ?: "").contains(query, true) || (it.lastText ?: "").contains(query, true) }
        } else {
            list = when (filter) {
                "Личные" -> list.filter { it.type == "direct" }
                "Группы" -> list.filter { it.type == "group" || it.type == "channel" }
                "Непрочитанные" -> list.filter { it.unread > 0 }
                else -> list
            }
        }
        list.sortedWith(compareByDescending<ChatDto> { pinnedIds.contains(it.id) }.thenByDescending { it.lastAt ?: 0 })
    }
    // локальный пин
    var pinnedIds by remember { mutableStateOf(setOf<Int>()) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrandMark(30.dp)
                        Spacer(Modifier.width(9.dp))
                        Text("Caducei", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { /* focus search */ }) {
                            Icon(Icons.Default.Search, null, tint = Color(0xFF655E6D))
                        }
                        IconButton(onClick = { onOpenProfile() }) {
                            Icon(Icons.Default.Person, null, tint = Color(0xFF655E6D))
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showSearchDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(19.dp),
                modifier = Modifier.size(54.dp)
            ) { Icon(Icons.Default.Add, null) }
        },
        bottomBar = {
            Column {
                Divider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                CaduceiBottomNav(current = CaduceiTab.Chats, onSelect = {
                    when (it) {
                        CaduceiTab.Calls -> onOpenFolders()
                        CaduceiTab.Contacts -> onOpenBots()
                        CaduceiTab.Settings -> onOpenProfile()
                        else -> {}
                    }
                })
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            // headline
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text("Сообщения", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    Text("Ваши разговоры — в одном месте", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
                FilledTonalButton(
                    onClick = { showSearchDialog = true },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)
                ) { Text("+ Новый чат", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
            // search
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF0EEF2)).padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, null, tint = Color(0xFF8E8995), modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(9.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Поиск по чатам и сообщениям", color = Color(0xFF8E8995), fontSize = 13.sp)
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = {},
                        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent, focusedTextColor = MaterialTheme.colorScheme.onSurface, unfocusedTextColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                if (query.isNotEmpty()) Icon(Icons.Default.Close, null, tint = Color(0xFF8E8995), modifier = Modifier.size(16.dp).clickable { query = "" })
            }
            Spacer(Modifier.height(12.dp))
            // chips
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                filters.forEach { f ->
                    val sel = filter == f
                    FilterChip(
                        selected = sel,
                        onClick = { filter = f },
                        label = { Text(f, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = Color(0xFF716B77)
                        ),
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = sel, borderColor = MaterialTheme.colorScheme.outlineVariant, selectedBorderColor = MaterialTheme.colorScheme.primary)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // chat list card
            Surface(shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
                    filtered.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Пока нет чатов", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Нажмите + чтобы начать", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filtered, key = { it.id }) { chat ->
                            ChatRowCaducei(chat = chat, isPinned = chat.id in pinnedIds, onClick = { onOpenChat(chat.id) })
                            Divider(color = Color(0xFFF2F0F3), thickness = 1.dp, modifier = Modifier.padding(start = 68.dp))
                        }
                    }
                }
            }
        }
    }

    if (showSearchDialog) {
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Новый чат") },
            text = {
                Column {
                    OutlinedTextField(value = searchQ, onValueChange = { searchQ = it }, placeholder = { Text("Поиск пользователей...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    if (searchResults.isNotEmpty()) {
                        Column {
                            searchResults.take(6).forEach { u ->
                                ListItem(
                                    headlineContent = { Text(u.displayName) },
                                    supportingContent = { Text("@${u.username}") },
                                    leadingContent = { CaduceiAvatar(url = u.avatarUrl?.let { ApiFactory.fileUrl(it) }, fallback = u.displayName.take(1), size = 40.dp) },
                                    trailingContent = {
                                        FilledTonalButton(onClick = {
                                            scope.launch {
                                                try {
                                                    val r = api.createDirect(mapOf("userId" to u.id))
                                                    showSearchDialog = false; searchQ = ""; searchResults = emptyList()
                                                    refresh()
                                                    onOpenChat(r["id"]!!)
                                                } catch (_: Exception) {}
                                            }
                                        }) { Text("Чат") }
                                    },
                                    modifier = Modifier.clickable {}
                                )
                            }
                        }
                    } else if (searchQ.length >= 2) Text("Ничего не найдено", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showSearchDialog = false }) { Text("Закрыть") } }
        )
    }
}

@Composable
private fun ChatRowCaducei(chat: ChatDto, isPinned: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            CaduceiAvatar(url = chat.avatarUrl?.let { ApiFactory.fileUrl(it) }, fallback = (chat.title?.take(1) ?: "#").uppercase(), size = 48.dp, showOnline = chat.otherUser?.online == true)
            if (chat.otherUser?.online == true) {
                // online dot already in avatar component but keep
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(chat.title ?: "Чат #${chat.id}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false), color = MaterialTheme.colorScheme.onSurface)
                if (chat.otherUser?.isVerified == true) { Spacer(Modifier.width(4.dp)); VerifiedBadge(badge = chat.otherUser.verifiedBadge, size = 13.dp) }
                if (chat.isEncrypted) { Spacer(Modifier.width(4.dp)); Icon(Icons.Default.Lock, null, tint = Color(0xFF7561A8), modifier = Modifier.size(13.dp)) }
                Spacer(Modifier.width(6.dp))
                Text(chat.lastAt?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it)) } ?: "", fontSize = 10.sp, color = Color(0xFF9B96A0))
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = chat.lastText ?: when (chat.lastType) {
                        "voice" -> "Голосовое сообщение · 0:18"
                        "image" -> "Фото · изображение"
                        "file" -> "Файл"
                        else -> "Начните общение"
                    },
                    fontSize = 11.5.sp, color = Color(0xFF8C8791), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                if (chat.unread > 0) {
                    Box(modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 5.dp, vertical = 2.dp), contentAlignment = Alignment.Center) {
                        Text(if (chat.unread > 99) "99+" else chat.unread.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (isPinned) {
                    Text("⌖", fontSize = 12.sp, color = Color(0xFF9F9AA5))
                }
            }
        }
    }
}
