package com.messenger.app.ui.chats

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.messenger.app.R
import com.messenger.app.data.local.SessionManager
import com.messenger.app.data.remote.ApiFactory
import com.messenger.app.data.remote.ApiService
import com.messenger.app.data.remote.SocketManager
import com.messenger.app.data.remote.dto.ChatDto
import com.messenger.app.ui.components.VerifiedBadge
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(api: ApiService, socket: SocketManager, session: SessionManager, onOpenChat: (Int) -> Unit, onOpenFolders: ()->Unit, onOpenBots: ()->Unit, onOpenPremium: ()->Unit = {}, onOpenReports: ()->Unit = {}, onOpenVerification: ()->Unit = {}, onLogout: () -> Unit) {
    var chats by remember { mutableStateOf<List<ChatDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf(emptyList<com.messenger.app.data.remote.dto.UserDto>()) }
    var showNewGroup by remember { mutableStateOf(false) }
    var groupTitle by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    val scope = rememberCoroutineScope()

    // FAB поиск пользователей — диалог
    var showSearchDialog by remember { mutableStateOf(false) }
    var pinnedIds by remember { mutableStateOf(setOf<Int>()) }
    var showDrawer by remember { mutableStateOf(false) }
    var chatMenuId by remember { mutableStateOf<Int?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    suspend fun refresh() { try{ chats = api.chats() } catch(e: Exception){} finally{ loading=false } }
    LaunchedEffect(Unit){ refresh() }
    LaunchedEffect(Unit){ socket.chatUpdated.collect{ refresh() } }
    LaunchedEffect(query){ if(query.length>=2) try{ searchResults = api.searchUsers(query) } catch(e: Exception){} else searchResults=emptyList() }

    // сортировка: закреплённые вверху, внутри по времени
    val sortedFiltered = remember(filtered(chats, filter), pinnedIds) {
        val base = filtered(chats, filter)
        base.sortedWith(compareByDescending<ChatDto> { it.id in pinnedIds }.thenByDescending { it.lastAt ?: 0 })
    }

    var showSfuCreate by remember{ mutableStateOf(false) }
    var sfuChatId by remember{ mutableStateOf("") }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically){
                    Image(painter = painterResource(id = R.drawable.caducei_logo), contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(10.dp))
                    Text("Caducei", style = MaterialTheme.typography.titleLarge)
                }
                Divider()
                NavigationDrawerItem(label={ Text("⭐ Premium") }, selected=false, onClick={ onOpenPremium() }, icon={ Icon(Icons.Default.Star, null, tint=Color(0xFFFFB800)) })
                NavigationDrawerItem(label={ Text("Верификация") }, selected=false, onClick={ onOpenVerification() }, icon={ Icon(Icons.Default.VerifiedUser, null) })
                NavigationDrawerItem(label={ Text("Жалобы") }, selected=false, onClick={ onOpenReports() }, icon={ Icon(Icons.Default.Flag, null) })
                NavigationDrawerItem(label={ Text("SFU звонки") }, selected=false, onClick={ showSfuCreate=true }, icon={ Icon(Icons.Default.VideoCall, null) })
                NavigationDrawerItem(label={ Text("Папки") }, selected=false, onClick={ onOpenFolders() }, icon={ Icon(Icons.Default.Folder, null) })
                NavigationDrawerItem(label={ Text("Боты") }, selected=false, onClick={ onOpenBots() }, icon={ Icon(Icons.Default.SmartToy, null) })
                Divider(Modifier.padding(vertical=8.dp))
                NavigationDrawerItem(label={ Text("Выйти") }, selected=false, onClick={ scope.launch{ session.clear(); onLogout() } }, icon={ Icon(Icons.Default.Logout, null) })
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title={
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Image(painter = painterResource(id = R.drawable.caducei_logo), contentDescription="Caducei", modifier=Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
                            Spacer(Modifier.width(8.dp))
                            Text("Caducei")
                            Spacer(Modifier.width(4.dp))
                            VerifiedBadge(size=14.dp)
                        }
                    },
                    navigationIcon = {
                        // бургер меню
                        IconButton(onClick={ scope.launch{ drawerState.open() } }){ Icon(Icons.Default.Menu, contentDescription="Меню") }
                    },
                    actions = {
                        // убрали все иконки — оставил только бургер
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick={ showSearchDialog=true; query=""; searchResults=emptyList() }, containerColor = MaterialTheme.colorScheme.tertiary){
                    Icon(Icons.Default.Add, contentDescription="Новый чат / поиск")
                }
            }
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()){
                // Stories убраны — ранее была надпись Stories 24ч
                // фильтры как в Telegram
                ScrollableTabRow(selectedTabIndex = listOf("all","unread","direct","group","channel").indexOf(filter), edgePadding=8.dp){
                    Tab(selected=filter=="all", onClick={ filter="all" }, text={ Text("Все") })
                    Tab(selected=filter=="unread", onClick={ filter=="unread" }, text={ Text("Непрочитанные") })
                    Tab(selected=filter=="direct", onClick={ filter=="direct" }, text={ Text("Личные") })
                    Tab(selected=filter=="group", onClick={ filter=="group" }, text={ Text("Группы") })
                    Tab(selected=filter=="channel", onClick={ filter=="channel" }, text={ Text("Каналы") })
                }
                if(loading) Box(Modifier.fillMaxSize(), contentAlignment=Alignment.Center){ CircularProgressIndicator() }
                else if(sortedFiltered.isEmpty()) Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment=Alignment.Center){
                    Column(horizontalAlignment=Alignment.CenterHorizontally){
                        Icon(Icons.Default.Forum, null, modifier=Modifier.size(56.dp), tint=MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp)); Text("Пока нет чатов", style=MaterialTheme.typography.titleMedium)
                        Text("Нажмите + чтобы найти пользователя или создать группу.", style=MaterialTheme.typography.bodySmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(modifier=Modifier.fillMaxSize()){
                        items(sortedFiltered, key={it.id}){ chat ->
                            Box {
                                val isPinned = chat.id in pinnedIds
                                ChatRow(chat, isPinned=isPinned, onClick={ onOpenChat(chat.id) }, onLongClick={ chatMenuId = chat.id })
                                DropdownMenu(expanded=chatMenuId==chat.id, onDismissRequest={ chatMenuId=null }){
                                    DropdownMenuItem(text={ Text(if(isPinned) "📌 Открепить" else "📌 Закрепить") }, onClick={
                                        pinnedIds = if(isPinned) pinnedIds - chat.id else pinnedIds + chat.id
                                        chatMenuId=null
                                    })
                                }
                                Divider()
                            }
                        }
                    }
                }
            }
        }
    }

    // Диалог поиска пользователей — вызывается по + внизу справа
    if(showSearchDialog){
        AlertDialog(
            onDismissRequest={ showSearchDialog=false },
            title={ Text("Новый чат") },
            text={
                Column(Modifier.fillMaxWidth()){
                    OutlinedTextField(value=query, onValueChange={ query=it }, placeholder={ Text("Поиск пользователей...") }, leadingIcon={ Icon(Icons.Default.Search,null) }, modifier=Modifier.fillMaxWidth(), singleLine=true)
                    Spacer(Modifier.height(8.dp))
                    if(searchResults.isNotEmpty()){
                        LazyColumn(Modifier.heightIn(max=300.dp)){
                            items(searchResults, key={it.id}){ u ->
                                ListItem(
                                    headlineContent={ Row(verticalAlignment=Alignment.CenterVertically){ Text(u.displayName); if(u.isVerified){ Spacer(Modifier.width(4.dp)); VerifiedBadge(badge=u.verifiedBadge, size=14.dp) } } },
                                    supportingContent={ Text("@${u.username} • ${if(u.online) "в сети" else "был(а) недавно"}") },
                                    leadingContent={ Avatar(url=ApiFactory.fileUrl(u.avatarUrl), fallback=u.displayName.take(1).uppercase()) },
                                    trailingContent={
                                        TextButton(onClick={
                                            scope.launch{
                                                try{ val r=api.createDirect(mapOf("userId" to u.id)); showSearchDialog=false; query=""; searchResults=emptyList(); refresh(); onOpenChat(r["id"]!!) } catch(e: Exception){}
                                            }
                                        }){ Text("Чат") }
                                    }
                                )
                            }
                        }
                    } else if(query.length>=2){
                        Text("Ничего не найдено", style=MaterialTheme.typography.bodySmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton={ TextButton(onClick={ showSearchDialog=false }){ Text("Закрыть") } },
            dismissButton={}
        )
    }

    if(showSfuCreate){
        AlertDialog(onDismissRequest={ showSfuCreate=false }, title={ Text("Групповой звонок SFU") },
            text={ Column{
                OutlinedTextField(value=sfuChatId, onValueChange={sfuChatId=it}, label={Text("ID чата (группа)")}, placeholder={Text("напр. 1")})
                Text("Создаст SFU-комнату, все участники войдут.", style=MaterialTheme.typography.bodySmall)
            }},
            confirmButton={ TextButton(onClick={ val cid=sfuChatId.toIntOrNull() ?: return@TextButton; scope.launch{ try{ val r=api.createSfuRoom(mapOf("chatId" to cid, "title" to "Групповой")); showSfuCreate=false; } catch(e: Exception){} } }){ Text("Создать") } },
            dismissButton={ TextButton(onClick={ showSfuCreate=false }){ Text("Отмена") } })
    }
    if(showNewGroup){
        var type by remember{ mutableStateOf("group") }
        AlertDialog(
            onDismissRequest={ showNewGroup=false },
            title={ Text("Создать чат") },
            text={
                Column{
                    Row{ FilterChip(selected=type=="group", onClick={ type="group" }, label={ Text("Группа") }); Spacer(Modifier.width(8.dp)); FilterChip(selected=type=="channel", onClick={ type=="channel" }, label={ Text("Канал") }) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value=groupTitle, onValueChange={ groupTitle=it }, label={ Text("Название") }, singleLine=true)
                    Spacer(Modifier.height(8.dp)); Text("Участников добавите после создания из чата.", style=MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton={
                TextButton(onClick={
                    if(groupTitle.isBlank()) return@TextButton
                    scope.launch{
                        try{
                            val r = if(type=="group") api.createGroup(mapOf("title" to groupTitle.trim(), "memberIds" to emptyList<Int>()))
                                    else api.createChannel(mapOf("title" to groupTitle.trim(), "memberIds" to emptyList<Int>()))
                            showNewGroup=false; groupTitle=""; refresh(); onOpenChat(r["id"]!!)
                        } catch(e: Exception){}
                    }
                }){ Text("Создать") }
            },
            dismissButton={ TextButton(onClick={ showNewGroup=false }){ Text("Отмена") } }
        )
    }
}

private fun filtered(chats: List<ChatDto>, filter: String) = when(filter){
    "unread" -> chats.filter{ it.unread>0 }
    "direct" -> chats.filter{ it.type=="direct" }
    "group" -> chats.filter{ it.type=="group" }
    "channel" -> chats.filter{ it.type=="channel" }
    else -> chats
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(chat: ChatDto, isPinned: Boolean, onClick: () -> Unit, onLongClick: ()->Unit){
    val subtitle = when {
        chat.lastText != null -> chat.lastText
        chat.lastType == "poll" -> "📊 Опрос"
        chat.lastType == "image" -> "📷 Фото"
        chat.lastType == "voice" -> "🎙 Голосовое"
        chat.lastType == "file" -> "📎 Файл"
        else -> if(chat.type=="group") "Группа" else if(chat.type=="channel") "Канал" else "Начните общение"
    }
    ListItem(
        headlineContent={ Row(verticalAlignment=Alignment.CenterVertically){
            Text(chat.title ?: "Чат #${chat.id}", maxLines=1, overflow=TextOverflow.Ellipsis, modifier=Modifier.weight(1f, false))
            if(chat.otherUser?.isVerified==true){ Spacer(Modifier.width(4.dp)); VerifiedBadge(badge=chat.otherUser.verifiedBadge, size=14.dp) }
            if(chat.isEncrypted){ Spacer(Modifier.width(4.dp)); Icon(Icons.Default.Lock, contentDescription="E2E", modifier=Modifier.size(14.dp), tint=Color(0xFF2AABEE)) }
            if(isPinned){ Spacer(Modifier.width(4.dp)); Icon(Icons.Default.PushPin, contentDescription="Закреп", modifier=Modifier.size(14.dp), tint=Color(0xFF6C5CE7)) }
            else if(chat.pinnedCount>0){ Spacer(Modifier.width(4.dp)); Icon(Icons.Default.PushPin, contentDescription="Закреп", modifier=Modifier.size(14.dp), tint=MaterialTheme.colorScheme.primary) }
        }},
        supportingContent={ Text(subtitle ?: "", maxLines=1, overflow=TextOverflow.Ellipsis, color=MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingContent={ Avatar(url=ApiFactory.fileUrl(chat.avatarUrl), fallback=(chat.title?.take(1) ?: "#").uppercase()) },
        trailingContent={
            Column(horizontalAlignment=Alignment.End){
                if(chat.lastAt!=null) Text(formatTime(chat.lastAt), style=MaterialTheme.typography.labelSmall)
                if(chat.unread>0){ Spacer(Modifier.height(4.dp)); Badge(containerColor=MaterialTheme.colorScheme.primary){ Text(chat.unread.toString(), color=MaterialTheme.colorScheme.onPrimary) } }
            }
        },
        modifier=Modifier.combinedClickable(onClick=onClick, onLongClick=onLongClick)
    )
}

@Composable
fun Avatar(url: String?, fallback: String, isGroup:Boolean=false, size:Int=48){
    if(url!=null) AsyncImage(model=url, contentDescription=null, modifier=Modifier.size(size.dp).clip(CircleShape))
    else Surface(shape=CircleShape, color=MaterialTheme.colorScheme.primaryContainer, modifier=Modifier.size(size.dp)){
        Box(contentAlignment=Alignment.Center){ Text(fallback, style=MaterialTheme.typography.titleMedium, color=MaterialTheme.colorScheme.onPrimaryContainer) }
    }
}
private fun formatTime(ms:Long): String{
    val cal=Calendar.getInstance().apply{ timeInMillis=ms }; val now=Calendar.getInstance()
    return if(cal.get(Calendar.DAY_OF_YEAR)==now.get(Calendar.DAY_OF_YEAR) && cal.get(Calendar.YEAR)==now.get(Calendar.YEAR)) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
    else SimpleDateFormat("dd.MM", Locale.getDefault()).format(Date(ms))
}
