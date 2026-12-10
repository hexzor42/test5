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
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.messenger.app.R
import com.messenger.app.data.local.SessionManager
import com.messenger.app.data.remote.ApiFactory
import com.messenger.app.data.remote.ApiService
import com.messenger.app.data.remote.SocketManager
import com.messenger.app.data.remote.dto.ChatDto
import com.messenger.app.data.remote.dto.StoryFeedDto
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
    onOpenFolders: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenPremium: () -> Unit = {},
    onOpenReports: () -> Unit = {},
    onOpenVerification: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onLogout: () -> Unit
) {
    var chats by remember { mutableStateOf<List<ChatDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf(emptyList<com.messenger.app.data.remote.dto.UserDto>()) }
    var filter by remember { mutableStateOf("Все") }
    var pinnedIds by remember { mutableStateOf(setOf<Int>()) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var chatMenuId by remember { mutableStateOf<Int?>(null) }
    var selectedTab by remember { mutableStateOf(2) } // 0 Звонки, 1 Новости, 2 Чаты, 3 Настройки
    var editMode by remember { mutableStateOf(false) }
    var stories by remember { mutableStateOf<List<StoryFeedDto>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    suspend fun refresh() {
        try { chats = api.chats() } catch (_: Exception) {} finally { loading = false }
        try { stories = api.storiesFeed() } catch (_: Exception) {}
    }
    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(Unit) { socket.chatUpdated.collect { refresh() } }
    LaunchedEffect(query) {
        if (query.length >= 2) try { searchResults = api.searchUsers(query) } catch (_: Exception) {} else searchResults = emptyList()
    }

    // фильтры как на скрине: Все, Клан, Проект стрим, MT INF...
    val allFilters = listOf("Все" to null, "Клан" to "group", "Проект стрим" to "channel", "MT INF" to "direct", "Непрочитаные" to "unread")
    val filteredChats = remember(chats, query, filter, pinnedIds) {
        var list = chats
        if (query.isNotBlank()) {
            list = list.filter { (it.title ?: "").contains(query, ignoreCase = true) || (it.lastText ?: "").contains(query, ignoreCase = true) }
        } else {
            val f = allFilters.find { it.first == filter }?.second
            list = when (f) {
                "unread" -> list.filter { it.unread > 0 }
                "group" -> list.filter { it.type == "group" }
                "channel" -> list.filter { it.type == "channel" }
                "direct" -> list.filter { it.type == "direct" }
                else -> list
            }
        }
        list.sortedWith(compareByDescending<ChatDto> { it.id in pinnedIds }.thenByDescending { it.lastAt ?: 0 })
    }

    Scaffold(
        containerColor = Color(0xFF090814),
        topBar = {
            // Верхняя панель как на скрине - темная, с Изм. слева, Чаты по центру, иконки справа
            Column(Modifier.background(Color(0xFF0A0820))) {
                // status-like TopBar
                Row(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { editMode = !editMode }) {
                        Text(if (editMode) "Готово" else "Изм.", color = Color(0xFF6C5CE7), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                    // центр - пилюля с логотипом
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1E1C2E),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF6C5CE7), Color(0xFFA78BFA)))), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.ChatBubble, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Чаты", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(Modifier.width(6.dp))
                            Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Color(0xFFFF3B30)), contentAlignment = Alignment.Center) {
                                Text("3", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = { onOpenFolders() }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.PowerSettingsNew, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { showSearchDialog = true }, modifier = Modifier.size(34.dp)) {
                            Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(0.12f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        // голубая кнопка как на скрине - только в наших цветах (фиолет)
                        FilledIconButton(
                            onClick = { showSearchDialog = true },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF6C5CE7))
                        ) {
                            Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        bottomBar = {
            // Нижняя панель как на скрине: 4 вкладки
            NavigationBar(
                containerColor = Color(0xFF130E2F),
                contentColor = Color.White
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0; onOpenFolders() },
                    icon = { Icon(Icons.Default.Call, null) },
                    label = { Text("Звонки", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2A2650), unselectedIconColor = Color.White.copy(0.6f), unselectedTextColor = Color.White.copy(0.6f))
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; onOpenBots() },
                    icon = { Icon(Icons.Default.Article, null) },
                    label = { Text("Новости", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2A2650), unselectedIconColor = Color.White.copy(0.6f), unselectedTextColor = Color.White.copy(0.6f))
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        BadgedBox(badge = { Badge(containerColor = Color(0xFFFF3B30)) { Text("2,1K", color = Color.White, fontSize = 9.sp) } }) {
                            Icon(Icons.Default.ChatBubble, null)
                        }
                    },
                    label = { Text("Чаты", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Color(0xFF6C5CE7), selectedTextColor = Color(0xFF6C5CE7), indicatorColor = Color(0xFF2A2650).copy(0.6f), unselectedIconColor = Color.White.copy(0.6f), unselectedTextColor = Color.White.copy(0.6f))
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3; onOpenProfile() },
                    icon = {
                        BadgedBox(badge = { Badge(containerColor = Color(0xFFFF3B30)) { Text("2", color = Color.White, fontSize = 10.sp) } }) {
                            Icon(Icons.Default.Settings, null)
                        }
                    },
                    label = { Text("Настройки", fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2A2650), unselectedIconColor = Color.White.copy(0.6f), unselectedTextColor = Color.White.copy(0.6f))
                )
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(Color(0xFF090814))) {
            // Поиск как на скрине
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp)).background(Color(0xFF1E1C2E)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, null, tint = Color.White.copy(0.5f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                if (query.isEmpty()) {
                    Text("Поиск", color = Color.White.copy(0.5f), fontSize = 15.sp, modifier = Modifier.weight(1f))
                } else {
                    // когда вводится - показываем TextField прозрачный
                    Box(modifier = Modifier.weight(1f)) {
                        // используем BasicTextField имитацию через clickable + Text? Проще TextField
                    }
                }
                // Для ввода используем невидимый TextField поверх
                Box(modifier = Modifier.weight(1f).height(22.dp)) {
                    // Прозрачный ввод - костыль но рабочий
                    androidx.compose.material3.TextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text("") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color(0xFF6C5CE7)
                        ),
                        modifier = Modifier.fillMaxWidth().height(22.dp),
                        singleLine = true
                    )
                    if (query.isEmpty()) {
                        // поверх показываем placeholder уже выше, но TextField пустой
                    }
                }
                if (query.isNotEmpty()) {
                    Icon(Icons.Default.Close, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(16.dp).clickable { query = "" })
                }
            }

            // Фильтры пилюли как на скрине: Все Клан 1 Проект стрим MT INF
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allFilters.forEach { (name, _) ->
                    val selected = filter == name
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) Color(0xFF2B2A3D) else Color(0xFF1A1930),
                        modifier = Modifier.clickable { filter = name }
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, color = if (selected) Color.White else Color.White.copy(0.72f), fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                            if (name == "Клан") {
                                Spacer(Modifier.width(6.dp))
                                Box(modifier = Modifier.clip(CircleShape).background(Color(0xFF6C5CE7)).padding(horizontal = 6.dp, vertical = 2.dp), contentAlignment = Alignment.Center) {
                                    Text("1", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Сторис свернутый красиво как на скрине - тонкая лента
            if (stories.isNotEmpty()) {
                StoriesCollapsedBar(stories = stories, onAddStory = { /* TODO */ })
            } else {
                // placeholder свернутый - маленькая подсказка
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF14132A).copy(0.7f)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF6C5CE7), Color(0xFFFF6B9E)))), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Истории", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Нажми + чтобы добавить сторис на 24 часа", color = Color.White.copy(0.6f), fontSize = 11.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(0.4f), modifier = Modifier.size(16.dp))
                }
            }

            // Список чатов
            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFF6C5CE7)) }
            } else if (filteredChats.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.size(64.dp).clip(CircleShape).background(Color(0xFF1E1C2E)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.ChatBubbleOutline, null, tint = Color(0xFF6C5CE7), modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.height(12.dp)); Text("Пока нет чатов", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Нажми ✎ чтобы найти пользователя", color = Color.White.copy(0.6f), fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize().background(Color(0xFF090814))) {
                    items(filteredChats, key = { it.id }) { chat ->
                        ChatRowPremium(chat = chat, isPinned = chat.id in pinnedIds, editMode = editMode, onClick = { onOpenChat(chat.id) }, onLongClick = { chatMenuId = chat.id })
                        Box {
                            DropdownMenu(expanded = chatMenuId == chat.id, onDismissRequest = { chatMenuId = null }) {
                                DropdownMenuItem(text = { Text(if (chat.id in pinnedIds) "📌 Открепить" else "📌 Закрепить") }, onClick = {
                                    pinnedIds = if (chat.id in pinnedIds) pinnedIds - chat.id else pinnedIds + chat.id
                                    chatMenuId = null
                                })
                                DropdownMenuItem(text = { Text("🗑 Удалить чат") }, onClick = { chatMenuId = null })
                            }
                        }
                        Divider(color = Color.White.copy(0.06f), thickness = 0.5.dp, modifier = Modifier.padding(start = 72.dp))
                    }
                }
            }
        }
    }

    if (showSearchDialog) {
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Новый чат", color = Color.White) },
            containerColor = Color(0xFF1E1C2E),
            text = {
                Column(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text("Поиск пользователей...", color = Color.White.copy(0.5f)) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = Color(0xFF6C5CE7)) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFF6C5CE7), unfocusedBorderColor = Color.White.copy(0.2f)),
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    if (searchResults.isNotEmpty()) {
                        LazyColumn(Modifier.heightIn(max = 300.dp)) {
                            items(searchResults, key = { it.id }) { u ->
                                ListItem(
                                    headlineContent = { Row(verticalAlignment = Alignment.CenterVertically) { Text(u.displayName, color = Color.White); if (u.isVerified) { Spacer(Modifier.width(4.dp)); VerifiedBadge(badge = u.verifiedBadge, size = 14.dp) } } },
                                    supportingContent = { Text("@${u.username} • ${if (u.online) "в сети" else "был(а) недавно"}", color = Color.White.copy(0.6f)) },
                                    leadingContent = { Avatar(url = ApiFactory.fileUrl(u.avatarUrl), fallback = u.displayName.take(1).uppercase()) },
                                    trailingContent = {
                                        FilledTonalButton(onClick = {
                                            scope.launch {
                                                try {
                                                    val r = api.createDirect(mapOf("userId" to u.id)); showSearchDialog = false; query = ""; searchResults = emptyList()
                                                    // refresh handled by socket, but force
                                                    try { chats = api.chats() } catch (_: Exception) {}
                                                    onOpenChat(r["id"]!!)
                                                } catch (_: Exception) {}
                                            }
                                        }, colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFF6C5CE7), contentColor = Color.White)) { Text("Чат") }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                )
                            }
                        }
                    } else if (query.length >= 2) {
                        Text("Ничего не найдено", color = Color.White.copy(0.6f), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSearchDialog = false }) { Text("Закрыть", color = Color(0xFF6C5CE7)) } },
            dismissButton = {}
        )
    }
}

@Composable
private fun StoriesCollapsedBar(stories: List<StoryFeedDto>, onAddStory: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Add story
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onAddStory() }) {
            Box(modifier = Modifier.size(58.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF6C5CE7), Color(0xFFFF6B9E))), contentAlignment = Alignment.Center).padding(2.dp)) {
                Box(modifier = Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF1E1C2E)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(4.dp)); Text("История", color = Color.White.copy(0.7f), fontSize = 10.sp)
        }
        stories.take(8).forEach { feed ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(58.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF6C5CE7), Color(0xFFA78BFA), Color(0xFFFF6B9E))), contentAlignment = Alignment.Center).padding(2.dp)) {
                    AsyncImage(model = ApiFactory.fileUrl(feed.user.avatarUrl) ?: feed.stories.firstOrNull()?.fileUrl?.let { ApiFactory.fileUrl(it) }, contentDescription = null, modifier = Modifier.size(54.dp).clip(CircleShape).background(Color(0xFF2A2640)))
                }
                Spacer(Modifier.height(4.dp)); Text(feed.user.displayName.take(8), color = Color.White, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ChatRowPremium(chat: ChatDto, isPinned: Boolean, editMode: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF090814)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (editMode) {
            Icon(Icons.Default.RadioButtonUnchecked, null, tint = Color.White.copy(0.4f), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        // аватар 52dp как на скрине, с градиентом fallback
        Box(contentAlignment = Alignment.Center) {
            AvatarPremium(url = chat.avatarUrl, fallback = (chat.title?.take(1) ?: "#").uppercase(), size = 54)
            // онлайн индикатор
            if (chat.otherUser?.online == true) {
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(0xFF0A0820)).padding(2.dp).align(Alignment.BottomEnd)) {
                    Box(modifier = Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF4ADE80)))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(chat.title ?: "Чат #${chat.id}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f, false), overflow = TextOverflow.Ellipsis)
                if (chat.otherUser?.isVerified == true) { Spacer(Modifier.width(4.dp)); VerifiedBadge(badge = chat.otherUser.verifiedBadge, size = 13.dp) }
                if (chat.isEncrypted) { Spacer(Modifier.width(4.dp)); Icon(Icons.Default.Lock, null, tint = Color(0xFF2AABEE), modifier = Modifier.size(13.dp)) }
                if (isPinned) { Spacer(Modifier.width(4.dp)); Icon(Icons.Outlined.PushPin, null, tint = Color.White.copy(0.5f), modifier = Modifier.size(13.dp)) }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // иконка типа сообщения
                when (chat.lastType) {
                    "voice" -> { Icon(Icons.Default.Mic, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)) }
                    "image" -> { Icon(Icons.Default.Image, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)) }
                    "file" -> { Icon(Icons.Default.AttachFile, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(13.dp)); Spacer(Modifier.width(4.dp)) }
                }
                Text(
                    text = chat.lastText ?: when (chat.lastType) {
                        "voice" -> "Голосовое сообщение"
                        "image" -> "Фотография"
                        "file" -> "Файл"
                        "poll" -> "📊 Опрос"
                        else -> if (chat.type == "group") "Группа" else "Начните общение"
                    },
                    color = Color.White.copy(0.62f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (chat.lastAt != null) Text(formatTime(chat.lastAt), color = Color.White.copy(0.55f), fontSize = 12.sp)
                Spacer(Modifier.width(4.dp))
                // галочки как на скрине: одна ✓ серая, две ✓✓ синие
                if (chat.unread == 0 && chat.lastText != null) {
                    // для примера показываем одну галочку если сообщение отправлено
                    Icon(Icons.Default.Done, null, tint = Color.White.copy(0.5f), modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (chat.otherUser != null && !chat.otherUser.online) {
                    // заглушка: если не в сети показываем без значка
                }
                // пин справа как на скрине серый
                if (isPinned) {
                    Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Color.White.copy(0.12f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PushPin, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(10.dp))
                    }
                }
                if (chat.unread > 0) {
                    // синий бейдж как на скрине справа
                    val text = if (chat.unread > 99) "99+" else chat.unread.toString()
                    Box(modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF2AABEE)).padding(horizontal = 6.dp, vertical = 2.dp), contentAlignment = Alignment.Center) {
                        Text(text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    // если на скрине было 12K серый
                    if (chat.unread > 1000) {
                        Spacer(Modifier.width(4.dp))
                        Box(modifier = Modifier.clip(CircleShape).background(Color(0xFF2E2E2E)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("12K", color = Color.White.copy(0.7f), fontSize = 10.sp)
                        }
                    }
                } else if (chat.pinnedCount > 0) {
                    // для каналов с большим количеством
                    Box(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(0.12f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text(chat.pinnedCount.toString(), color = Color.White.copy(0.7f), fontSize = 10.sp)
                    }
                } else {
                    // если закреплен показываем пин
                    if (isPinned) {
                        // already shown
                    }
                }
            }
        }
    }
}

@Composable
fun AvatarPremium(url: String?, fallback: String, size: Int = 54) {
    if (url != null) {
        AsyncImage(model = ApiFactory.fileUrl(url), contentDescription = null, modifier = Modifier.size(size.dp).clip(CircleShape).background(Color(0xFF1E1C2E)))
    } else {
        // градиент как в экране: DiMa D оранжевый - делаем рандом градиент по букве
        val colors = when (fallback.uppercase().firstOrNull()) {
            'D' -> listOf(Color(0xFFFF6B35), Color(0xFFFF3B30))
            'S' -> listOf(Color(0xFF4ADE80), Color(0xFF22C55E))
            'W' -> listOf(Color(0xFF0EA5E9), Color(0xFF0284C7))
            'Л' -> listOf(Color(0xFF6C5CE7), Color(0xFFA78BFA))
            else -> listOf(Color(0xFF2A2650), Color(0xFF6C5CE7))
        }
        Box(modifier = Modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(colors)), contentAlignment = Alignment.Center) {
            Text(fallback.uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size * 0.38).sp)
        }
    }
}

private fun formatTime(ms: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = ms }; val now = Calendar.getInstance()
    return if (cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) && cal.get(Calendar.YEAR) == now.get(Calendar.YEAR)) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
    else if (cal.get(Calendar.WEEK_OF_YEAR) == now.get(Calendar.WEEK_OF_YEAR) && cal.get(Calendar.YEAR) == now.get(Calendar.YEAR)) SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ms))
    else SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(Date(ms))
}
