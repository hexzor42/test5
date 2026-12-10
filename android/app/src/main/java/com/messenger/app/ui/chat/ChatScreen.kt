package com.messenger.app.ui.chat

import android.Manifest
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.messenger.app.data.local.CryptoManager
import com.messenger.app.data.local.SoundManager
import com.messenger.app.data.local.VoicePlayer
import com.messenger.app.data.local.VoiceRecorder
import com.messenger.app.data.remote.ApiFactory
import com.messenger.app.data.remote.ApiService
import com.messenger.app.data.remote.SocketManager
import com.messenger.app.data.remote.dto.InlineKeyboardDto
import com.messenger.app.data.remote.dto.MessageDto
import com.messenger.app.ui.chats.Avatar
import com.messenger.app.ui.components.VerifiedBadge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(chatId: Int, api: ApiService, socket: SocketManager, crypto: CryptoManager, onBack: () -> Unit, onCall: (chatId:Int, peerId:Int, isVideo:Boolean)->Unit = { _,_,_->}) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var messages by remember { mutableStateOf<List<MessageDto>>(emptyList()) }
    var detail by remember { mutableStateOf<com.messenger.app.data.remote.dto.ChatDetailDto?>(null) }
    var input by remember { mutableStateOf("") }
    var typingUser by remember { mutableStateOf<Int?>(null) }
    var replyTo by remember { mutableStateOf<MessageDto?>(null) }
    var editing by remember { mutableStateOf<MessageDto?>(null) }
    var showEmoji by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<MessageDto>>(emptyList()) }
    var reportMsg by remember { mutableStateOf<MessageDto?>(null) }
    var reportUserId by remember { mutableStateOf<Int?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSec by remember { mutableStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var showForwardSheet by remember { mutableStateOf<MessageDto?>(null) }
    var forwardTarget by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val recorder = remember { VoiceRecorder(ctx) }
    val player = remember { VoicePlayer(ctx) }
    val soundManager = remember { SoundManager(ctx) }
    val haptics = LocalHapticFeedback.current
    var playingUrl by remember { mutableStateOf<String?>(null) }
    var showTopMenu by remember { mutableStateOf(false) }
    var initialLoadDone by remember { mutableStateOf(false) }
    // id самых свежих сообщений после первой загрузки — только они анимируются при старте каскадом
    var animatableIds by remember { mutableStateOf(setOf<Int>()) }
    DisposableEffect(Unit){ onDispose{ player.release(); soundManager.release() } }
    var forwardMode by remember { mutableStateOf(false) }
    var selectedForForward by remember { mutableStateOf(setOf<Int>()) }
    var meId by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit){ try{ meId = api.me().id } catch(e: Exception) {} }

    suspend fun ensureChatKey(): String? {
        val local = crypto.getChatKey(chatId)
        if (local != null) return local
        if (detail?.isEncrypted != true) return null
        return try {
            val res = api.getChatKey(chatId)
            val enc = res["encryptedKey"] ?: return null
            val plain = crypto.rsaDecrypt(enc)
            crypto.saveChatKey(chatId, plain)
            plain
        } catch (e: Exception) { null }
    }

    suspend fun load(initial: Boolean = true) {
        try {
            detail = api.chatDetail(chatId)
            // E2E: если чат зашифрован, но ключа нет — тянем с сервера
            if (detail?.isEncrypted == true) ensureChatKey()
            val first = api.messages(chatId, limit = 40)
            messages = if (initial) first else messages
            // E2E: расшифровать если чат зашифрован
            if (detail?.isEncrypted == true) {
                val key = crypto.getChatKey(chatId) ?: ensureChatKey()
                if (key != null) messages = messages.map { m -> if (m.isEncrypted && m.text != null) try { m.copy(text = crypto.aesDecrypt(m.text, key)) } catch(e: Exception) {m} else m }
            }
            if (first.isNotEmpty()) { try{ api.markRead(chatId, mapOf("lastId" to first.last().id)); detail = detail?.copy(unread = 0) } catch(_:Exception){} }
            hasMore = first.size >= 40
            if (initial) {
                // каскадная анимация только для последних 8 сообщений при первом открытии
                val tail = first.takeLast(8).map { it.id }.toSet()
                animatableIds = tail
                initialLoadDone = true
                // через 800мс снимаем флаг чтобы старые не анимировались при скролле
                kotlinx.coroutines.delay(900)
                animatableIds = emptySet()
            }
        } catch (_: Exception) {}
    }
    LaunchedEffect(chatId) { load(); socket.joinChat(chatId) }
    LaunchedEffect(Unit) {
        launch { socket.newMessage.collect { raw ->
            if (raw.chatId != chatId) return@collect
            var m = raw
            if (detail?.isEncrypted == true && m.isEncrypted) {
                val txt = m.text
                if (txt != null) {
                    var key = crypto.getChatKey(chatId)
                    if (key == null) key = try { ensureChatKey() } catch(e: Exception) { null }
                    if (key != null) try { m = m.copy(text = crypto.aesDecrypt(txt, key)) } catch(e: Exception) {}
                }
            }
            val isMine = meId != null && m.senderId == meId
            messages = messages + m
            // звук: только для свежих сообщений после первой загрузки
            if (initialLoadDone) {
                if (isMine) {
                    // своё уже проиграли оптимистично при нажатии Send; эхо не дублируем
                } else {
                    try { soundManager.playReceived() } catch(_: Exception) {}
                    try { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch(_: Exception) {}
                }
            }
            try { api.markRead(chatId, mapOf("lastId" to m.id)); detail = detail?.copy(unread = 0) } catch(e: Exception) {}
        }}
        launch { socket.updated.collect { u -> var m=u; if (detail?.isEncrypted==true && m.isEncrypted) { val txt=m.text; if(txt!=null){ var k=crypto.getChatKey(chatId); if(k==null) k=try{ ensureChatKey()}catch(e:Exception){null}; if(k!=null) try{m=m.copy(text=crypto.aesDecrypt(txt,k))}catch(e: Exception) {} } }; messages = messages.map{ n -> if(n.id==m.id) m else n } } }
        launch { socket.deleted.collect { e -> if (e.chatId==chatId) messages = messages.map{ if(it.id==e.id) it.copy(deleted=true, text=null, fileUrl=null) else it } } }
        launch { socket.pinned.collect { e -> if(e.chatId==chatId) { detail = detail?.copy(pinnedMessageIds = if(e.pinned) detail!!.pinnedMessageIds + e.messageId else detail!!.pinnedMessageIds - e.messageId); messages = messages.map{ if(it.id==e.messageId) it.copy(isPinned=e.pinned) else it } } } }
        launch { socket.poll.collect { e -> messages = messages.map{ if(it.id==e.messageId) it.copy(poll=e.votes) else it } } }
        launch { socket.reaction.collect { upd -> var m=upd; if(detail?.isEncrypted==true && m.isEncrypted){ val txt=m.text; if(txt!=null){ var k=crypto.getChatKey(chatId); if(k==null) k=try{ ensureChatKey()}catch(e:Exception){null}; val k0=k; if(k0!=null) try{m=m.copy(text=crypto.aesDecrypt(txt,k0))}catch(e: Exception) {}} }; messages = messages.map{ if(it.id==m.id) m else it } } }
        launch { socket.typing.collect { e -> if(e.chatId==chatId){ typingUser = if(e.isTyping) e.userId else null; if(e.isTyping){ delay(3000); typingUser=null } } } }
        launch { socket.chatUpdated.collect { if(it==chatId) { detail = try{ api.chatDetail(chatId) } catch(e: Exception) { detail }; if(detail?.isEncrypted==true) try{ ensureChatKey() } catch(_:Exception){} } } }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size-1) }
    LaunchedEffect(isRecording) { recordSec=0; while(isRecording){ delay(1000); recordSec++ } }

    // пагинация — тяга вверх
    LaunchedEffect(listState.firstVisibleItemIndex) {
        if (listState.firstVisibleItemIndex==0 && hasMore && !loadingMore && messages.isNotEmpty()) {
            loadingMore=true
            try {
                val before = messages.first().id
                val older = api.messages(chatId, before=before, limit=30)
                if (older.isNotEmpty()) {
                    val dec = if (detail?.isEncrypted==true) {
                        var k=crypto.getChatKey(chatId)
                        if(k==null) k=try{ ensureChatKey()}catch(e:Exception){null}
                        val k0=k
                        older.map{ m -> if(m.isEncrypted && m.text!=null && k0!=null) try{ m.copy(text=crypto.aesDecrypt(m.text,k0)) } catch(e: Exception) {m} else m }
                    } else older
                    messages = dec + messages
                    hasMore = older.size >= 30
                } else hasMore=false
            } catch(e: Exception) {} finally{ loadingMore=false }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri==null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val bytes = ctx.contentResolver.openInputStream(uri)?.readBytes() ?: return@launch
                val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
                val part = MultipartBody.Part.createFormData("file", "file_${System.currentTimeMillis()}", bytes.toRequestBody(mime.toMediaTypeOrNull()))
                val res = api.upload(part)
                val url = res["url"]!!
                val type = when { mime.startsWith("image") -> "image"; mime.startsWith("video")->"video"; mime.startsWith("audio")->"voice"; else->"file" }
                try { soundManager.playSent() } catch(_: Exception) {}
                // если есть подпись в поле ввода — отправляем как caption, с E2E шифрованием если нужно
                val caption = input.trim().takeIf { it.isNotEmpty() }
                var toSendText: String? = caption
                var encFlag = false
                if (caption != null && detail?.isEncrypted == true) {
                    val k = crypto.getChatKey(chatId) ?: ensureChatKey()
                    if (k != null) try { toSendText = crypto.aesEncrypt(caption, k); encFlag = true } catch(e: Exception) {}
                }
                socket.sendMessage(chatId, text=toSendText, type=type, fileUrl=url, isEncrypted=encFlag)
                if (caption != null) { input = ""; replyTo = null }
            } catch(e: Exception) {}
        }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { g -> if(g){ try{ recorder.start(); isRecording=true } catch(e: Exception) {} } }
    fun startRecord(){ permLauncher.launch(Manifest.permission.RECORD_AUDIO) }
    fun stopRecord(cancel:Boolean){
        if(!isRecording) return; isRecording=false
        val (file, dur)=recorder.stop(cancel); if(cancel||file==null) return
        scope.launch{
            try{
                val part = MultipartBody.Part.createFormData("file", file.name, file.readBytes().toRequestBody("audio/mp4".toMediaTypeOrNull()))
                val res = api.upload(part)
                try { soundManager.playSent() } catch(_: Exception) {}
                socket.sendMessage(chatId, text=null, type="voice", fileUrl=res["url"]!!, duration=dur)
            } catch(e: Exception) {}
        }
    }
    var isTypingSent by remember { mutableStateOf(false) }
    LaunchedEffect(input){ if(input.isNotEmpty()&&!isTypingSent){ socket.sendTyping(chatId,true); isTypingSent=true }; if(input.isEmpty()&&isTypingSent){ socket.sendTyping(chatId,false); isTypingSent=false } }

    // поиск
    LaunchedEffect(searchQuery){
        if(searchQuery.length>=2){
            try{ searchResults = api.searchMessages(chatId, searchQuery) } catch(e: Exception) {}
        } else searchResults = emptyList()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color(0xFF0A0820),
        topBar = {
            Surface(color = Color(0xFF0A0820), shadowElevation = 0.dp) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Стрелка назад с бейджем непрочитанных как на скрине
                        Box {
                            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
                            val unreadCnt = detail?.unread ?: 0
                            if (unreadCnt > 0) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x=4.dp, y=2.dp)
                                ) {
                                    Text(
                                        text = if (unreadCnt > 999) "999+" else unreadCnt.toString(),
                                        color = Color(0xFF0A0820),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        // маленький отступ после стрелки
                        Spacer(Modifier.width(2.dp))
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                val titleText = when {
                                    detail?.type == "direct" -> detail?.members?.firstOrNull{ it.id != meId }?.displayName ?: detail?.members?.firstOrNull{ it.id != meId }?.username ?: detail?.title ?: "Чат #$chatId"
                                    else -> detail?.title ?: "Чат #$chatId"
                                }
                                Text(titleText, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                val otherVerified = detail?.members?.firstOrNull{ it.id != meId }?.isVerified == true
                                val otherBadge = detail?.members?.firstOrNull{ it.id != meId }?.verifiedBadge ?: "blue"
                                if (otherVerified) { Spacer(Modifier.width(4.dp)); VerifiedBadge(badge = otherBadge, size = 14.dp) }
                                if (detail?.isEncrypted == true) { Spacer(Modifier.width(6.dp)); Icon(Icons.Default.Lock, null, modifier = Modifier.size(14.dp), tint = Color(0xFF2AABEE)) }
                            }
                            Text(
                                when {
                                    typingUser != null -> "печатает..."
                                    detail?.type == "direct" -> {
                                        val other = detail?.members?.firstOrNull{ it.id != meId } ?: detail?.members?.firstOrNull()
                                        if (other?.online == true) "в сети" else "был(а) 2 часа назад"
                                    }
                                    else -> "${detail?.members?.size ?: 0} участников"
                                },
                                color = Color.White.copy(0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            IconButton(onClick = { showTopMenu = true }) { Icon(Icons.Default.MoreVert, null, tint = Color.White.copy(0.85f)) }
                            DropdownMenu(expanded = showTopMenu, onDismissRequest = { showTopMenu = false }) {
                                DropdownMenuItem(text = { Text("🔍 Поиск") }, onClick = { showTopMenu = false; showSearch = !showSearch })
                                DropdownMenuItem(text = { Text("📎 Файл") }, onClick = { showTopMenu = false; filePicker.launch("*/*") })
                                DropdownMenuItem(text = { Text("📊 Опрос") }, onClick = { showTopMenu = false; showPollDialog = true })
                                DropdownMenuItem(text = { Text(if (detail?.isEncrypted == true) "🔓 Выкл E2E" else "🔒 Вкл E2E") }, onClick = {
                                    showTopMenu = false
                                    scope.launch {
                                        val en = detail?.isEncrypted != true
                                        try {
                                            if (en) {
                                                val aes = crypto.generateAesKey()
                                                crypto.saveChatKey(chatId, aes)
                                                detail?.members?.forEach { m ->
                                                    try {
                                                        val pub = api.getPublicKey(m.id)["publicKey"]
                                                        if (pub != null) {
                                                            val enc = crypto.rsaEncrypt(aes, pub)
                                                            api.putChatKey(chatId, mapOf("userId" to m.id, "encryptedKey" to enc))
                                                        }
                                                    } catch (_: Exception) {}
                                                }
                                                try {
                                                    val me = meId ?: api.me().id
                                                    val pubMe = api.getPublicKey(me)["publicKey"]
                                                    if (pubMe != null) {
                                                        val encMe = crypto.rsaEncrypt(aes, pubMe)
                                                        api.putChatKey(chatId, mapOf("userId" to me, "encryptedKey" to encMe))
                                                    }
                                                } catch(_:Exception){}
                                            }
                                            api.setEncrypted(chatId, mapOf("enabled" to en))
                                            detail = api.chatDetail(chatId)
                                            Toast.makeText(ctx, if(en) "🔒 E2E включено — ключи розданы" else "🔓 E2E выключено", Toast.LENGTH_SHORT).show()
                                        } catch (e: Exception) { Toast.makeText(ctx, e.message ?: "Ошибка E2E", Toast.LENGTH_SHORT).show() }
                                    }
                                })
                                DropdownMenuItem(text = { Text("👥 SFU комната") }, onClick = {
                                    showTopMenu = false
                                    scope.launch {
                                        try { val room = api.createSfuRoom(mapOf("chatId" to chatId, "title" to (detail?.title ?: "Групповой"))); Toast.makeText(ctx, "SFU ${room.id}", Toast.LENGTH_SHORT).show() } catch (e: Exception) { Toast.makeText(ctx, e.message ?: "Ошибка", Toast.LENGTH_SHORT).show() }
                                    }
                                })
                                DropdownMenuItem(text = { Text("📞 Звонок") }, onClick = {
                                    showTopMenu = false
                                    val peerId = detail?.members?.firstOrNull{ it.id != meId }?.id ?: 0
                                    if (peerId != 0) onCall(chatId, peerId, false)
                                })
                                DropdownMenuItem(text = { Text("🎥 Видео") }, onClick = {
                                    showTopMenu = false
                                    val peerId = detail?.members?.firstOrNull{ it.id != meId }?.id ?: 0
                                    if (peerId != 0) onCall(chatId, peerId, true)
                                })
                                DropdownMenuItem(text = { Text("🚩 Жалоба") }, onClick = {
                                    showTopMenu = false
                                    val pid = detail?.members?.firstOrNull{ it.id != meId }?.id
                                    if (pid != null) reportUserId = pid
                                })
                            }
                        }
                        Spacer(Modifier.width(2.dp))
                        val avatarFallback = when {
                            detail?.type == "direct" -> (detail?.members?.firstOrNull{ it.id != meId }?.displayName?.take(1) ?: detail?.title?.take(1) ?: "C")
                            else -> (detail?.title?.take(1) ?: "C")
                        }
                        val avatarUrl = if (detail?.type == "direct") detail?.members?.firstOrNull{ it.id != meId }?.avatarUrl ?: detail?.avatarUrl else detail?.avatarUrl
                        Box {
                            Avatar(url = ApiFactory.fileUrl(avatarUrl), fallback = avatarFallback.uppercase(), size = 36)
                            // онлайн точка как на скрине
                            val isOnline = detail?.members?.firstOrNull{ it.id != meId }?.online == true && detail?.type == "direct"
                            if (isOnline) {
                                Box(
                                    modifier = Modifier.align(Alignment.BottomEnd)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0A0820))
                                        .padding(1.5.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF2ECC71))
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    if (detail?.pinnedMessageIds?.isNotEmpty() == true) {
                        // Прозрачный закреп как на скрине
                        val pinnedMsg = (detail?.pinnedMessages?.firstOrNull()
                            ?: messages.firstOrNull{ it.id in detail!!.pinnedMessageIds })
                        val pinnedText = pinnedMsg?.text?.takeIf{ it.isNotBlank() }
                            ?: pinnedMsg?.let { when(it.type){ "image"->"📷 Фото"; "voice"->"🎙 Голосовое"; "file"->"📎 Файл"; else-> it.type } }
                            ?: "Закреплено"
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(Color(0xFF2B2342).copy(alpha = 0.78f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // пунктирная линия как на скрине
                            Box(
                                modifier = Modifier.width(2.dp).height(36.dp)
                                    .background(Color.White.copy(alpha=0.55f), RoundedCornerShape(2.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Закреплённое сообщение", color = Color(0xFFA78BFA), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(pinnedText, color = Color.White.copy(0.92f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Default.PushPin, null, tint = Color.White.copy(0.55f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(Modifier.background(Color(0xFF0A0820))) {
                if (showSearch) {
                    OutlinedTextField(value=searchQuery, onValueChange={ searchQuery=it }, placeholder={ Text("Поиск в чате...") }, leadingIcon={ Icon(Icons.Default.Search,null) },
                        trailingIcon={ IconButton(onClick={ showSearch=false; searchQuery="" }){ Icon(Icons.Default.Close,null)} }, modifier=Modifier.fillMaxWidth().padding(8.dp), singleLine=true)
                    if (searchResults.isNotEmpty()) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max=160.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            items(searchResults, key={it.id}) { m ->
                                ListItem(headlineContent={ Text(m.text ?: m.type, maxLines=1) }, supportingContent={ Text(SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(m.createdAt))) },
                                    modifier=Modifier.combinedClickable(onClick={
                                        scope.launch{ listState.scrollToItem(messages.indexOfFirst{ it.id==m.id }.coerceAtLeast(0)) }
                                    }))
                                Divider()
                            }
                        }
                    }
                }
                if (editing != null) {
                    Surface(color=MaterialTheme.colorScheme.tertiaryContainer){
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Default.Edit, null); Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)){ Text("Редактирование", style=MaterialTheme.typography.labelMedium); Text(editing!!.text ?: "", maxLines=1, style=MaterialTheme.typography.bodySmall) }
                            IconButton(onClick={ editing=null; input="" }){ Icon(Icons.Default.Close,null) }
                        }
                    }
                }
                if (replyTo != null) {
                    Surface(color=MaterialTheme.colorScheme.secondaryContainer){
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){ Text("Ответ на", style=MaterialTheme.typography.labelSmall); Text(replyTo!!.text ?: replyTo!!.type, maxLines=1, style=MaterialTheme.typography.bodySmall) }
                            IconButton(onClick={ replyTo=null }){ Icon(Icons.Default.Close,null) }
                        }
                    }
                }
                if (showEmoji) EmojiBar(onPick={ e -> input += e })
                if (isRecording) {
                    RecordingBar(recordSec=recordSec, onCancel={ stopRecord(true) }, onSend={ stopRecord(false) })
                } else {
                    Row(Modifier.fillMaxWidth().background(Color(0xFF0A0820)).padding(8.dp).imePadding(), verticalAlignment=Alignment.Bottom){
                        IconButton(onClick={ showEmoji=!showEmoji }){ Icon(Icons.Default.Mood,null) }
                        OutlinedTextField(
                            value=input, onValueChange={ input=it }, placeholder={ Text(if(editing!=null) "Новое сообщение..." else "Сообщение") },
                            modifier=Modifier.weight(1f), maxLines=5
                        )
                        Spacer(Modifier.width(8.dp))
                        if (input.isBlank() && editing==null) {
                            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primary)
                                .pointerInput(Unit){ detectTapGestures(onPress={ startRecord(); tryAwaitRelease(); stopRecord(false) }) }, contentAlignment=Alignment.Center){
                                Icon(Icons.Default.Mic, contentDescription="Удерживайте для голосового", tint=Color.White)
                            }
                        } else {
                            FilledIconButton(onClick={
                                val txt=input.trim(); if(txt.isEmpty()) return@FilledIconButton
                                scope.launch{
                                    if(editing!=null){
                                        try{
                                            if(editing!!.isEncrypted){
                                                val key=crypto.getChatKey(chatId)
                                                val enc = if(key!=null) crypto.aesEncrypt(txt,key) else txt
                                                api.editMessage(editing!!.id, mapOf("text" to enc))
                                            } else api.editMessage(editing!!.id, mapOf("text" to txt))
                                        } catch(e: Exception) {}
                                        editing=null
                                    } else {
                                        var toSend = txt
                                        var encFlag=false
                                        if(detail?.isEncrypted==true){
                                            val key=crypto.getChatKey(chatId) ?: crypto.generateAesKey().also{ scope.launch{ crypto.saveChatKey(chatId,it) } }
                                            try{ toSend=crypto.aesEncrypt(txt,key); encFlag=true } catch(e: Exception) {}
                                        }
                                        // фирменный звук отправки — мягкий стеклянный пузырь, не WhatsApp/Telegram
                                        try { soundManager.playSent(); haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch(_: Exception) {}
                                        socket.sendMessage(chatId, text=toSend, isEncrypted=encFlag, replyTo=replyTo?.id)
                                        // fallback REST если сокет не дошел (опционально)
                                    }
                                    input=""; replyTo=null; socket.sendTyping(chatId,false); isTypingSent=false
                                }
                            }, modifier=Modifier.size(48.dp)){ Icon(Icons.Default.Send, contentDescription="Отправить") }
                        }
                    }
                }
                if (forwardMode && selectedForForward.isNotEmpty()) {
                    Surface(color=MaterialTheme.colorScheme.primaryContainer){
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment=Alignment.CenterVertically){
                            Text("Выбрано: ${selectedForForward.size}", modifier=Modifier.weight(1f))
                            OutlinedTextField(value=forwardTarget, onValueChange={ forwardTarget=it }, label={ Text("ID чата") }, singleLine=true, modifier=Modifier.width(110.dp))
                            Spacer(Modifier.width(8.dp))
                            Button(onClick={
                                scope.launch{
                                    for(id in selectedForForward) try{ api.forwardMessage(id, mapOf("targetChatId" to forwardTarget.toInt())) } catch(e: Exception) {}
                                    forwardMode=false; selectedForForward=emptySet(); forwardTarget=""
                                    Toast.makeText(ctx,"Переслано в #$forwardTarget",Toast.LENGTH_SHORT).show()
                                }
                            }){ Text("Переслать") }
                        }
                    }
                }
            }
        }
    ) { pad ->
        Box(
            Modifier.padding(pad).fillMaxSize().background(Color(0xFF070612))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { focusManager.clearFocus(); keyboardController?.hide() }
        ){
            LazyColumn(state=listState, modifier=Modifier.fillMaxSize().padding(horizontal=8.dp).pointerInput(Unit){
                detectTapGestures(onTap = { focusManager.clearFocus(); keyboardController?.hide() })
            }, contentPadding=PaddingValues(vertical=8.dp)){
                if (loadingMore) item{ Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment=Alignment.Center){ CircularProgressIndicator(modifier=Modifier.size(20.dp)) } }
                if (detail?.pinnedMessageIds?.isNotEmpty()==true) {
                    item{
                        Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer), modifier=Modifier.fillMaxWidth().padding(bottom=8.dp)){
                            Column(Modifier.padding(10.dp)){
                                Text("📌 Закреплённые: ${detail!!.pinnedMessageIds.size}", style=MaterialTheme.typography.labelMedium)
                                Text("Долгое нажатие на сообщение → Закрепить", style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                itemsIndexed(messages, key={_, it -> it.id}) { idx, msg ->
                    val isMe = meId!=null && msg.senderId==meId
                    val replyPrev = msg.replyTo?.let{ rid -> messages.firstOrNull{ it.id==rid } }
                    // Плавное появление: каждое новое сообщение вылетает с пружиной,
                    // старые при первом открытии — каскадом, история без анимации не прыгает
                    val isNewTail = initialLoadDone && idx >= messages.size - 3
                    val shouldAnimate = msg.id in animatableIds || isNewTail
                    val staggerDelay = if (msg.id in animatableIds) {
                        // каскад при открытии: 55мс между соседними из хвоста
                        val tailStart = messages.size - animatableIds.size
                        ((idx - tailStart).coerceAtLeast(0) * 55L)
                    } else 0L
                    AnimatedMessageContainer(
                        key = msg.id,
                        isMine = isMe,
                        animateIn = shouldAnimate,
                        delayMillis = staggerDelay
                    ) {
                    MessageBubble(
                        msg=msg, isMine=isMe, isPinned=msg.isPinned,
                        isPlaying=playingUrl==ApiFactory.fileUrl(msg.fileUrl),
                        forwardMode=forwardMode, selected=msg.id in selectedForForward,
                        api=api,
                        replyPreview=replyPrev,
                        onTogglePlay={
                            val url=ApiFactory.fileUrl(msg.fileUrl) ?: return@MessageBubble
                            if(playingUrl==url){ player.stop(); playingUrl=null } else { player.toggle(url){ playingUrl=null }; playingUrl=url }
                        },
                        onReply={ replyTo=msg },
                        onEdit={ if(isMe && !msg.deleted){ editing=msg; input=msg.text ?: "" } },
                        onDelete={ if(isMe) scope.launch{ try{ api.deleteMessage(msg.id) } catch(e: Exception) { socket.deleteMessage(msg.id) } } },
                        onForward={ scope.launch{ showForwardSheet=msg } },
                        onToggleForward={ selectedForForward = if(msg.id in selectedForForward) selectedForForward - msg.id else selectedForForward + msg.id },
                        onPin={ scope.launch{ try{ api.pinMessage(msg.id) } catch(e: Exception) { socket.pinMessage(msg.id) } } },
                        onCopy={ clipboard.setText(AnnotatedString(msg.text ?: "")); Toast.makeText(ctx,"Скопировано",Toast.LENGTH_SHORT).show() },
                        onReact={ emoji -> socket.sendReaction(msg.id, emoji) },
                        onVote={ optId -> scope.launch{ try{ val votes=api.votePoll(msg.id, mapOf("optionId" to optId)); messages=messages.map{ if(it.id==msg.id) it.copy(poll=votes) else it } } catch(e: Exception) {} } },
                        onEnterForwardMode={ forwardMode=true; selectedForForward=setOf(msg.id) },
                        onReport={ reportMsg = msg }
                    )
                    } // AnimatedMessageContainer
                    Spacer(Modifier.height(6.dp))
                }
                if(typingUser!=null) item{ Text("печатает...", style=MaterialTheme.typography.labelSmall, color=Color.White.copy(0.7f), modifier=Modifier.padding(8.dp)) }
            }
        }
    }

    // Диалог создания опроса
    if (showPollDialog) {
        var q by remember{ mutableStateOf("") }
        var o1 by remember{ mutableStateOf("") }; var o2 by remember{ mutableStateOf("") }; var o3 by remember{ mutableStateOf("") }; var o4 by remember{ mutableStateOf("") }
        AlertDialog(
            onDismissRequest={ showPollDialog=false },
            title={ Text("Новый опрос 📊") },
            text={
                Column{
                    OutlinedTextField(value=q, onValueChange={q=it}, label={ Text("Вопрос") }, singleLine=true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value=o1, onValueChange={o1=it}, label={ Text("Вариант 1") }, singleLine=true)
                    OutlinedTextField(value=o2, onValueChange={o2=it}, label={ Text("Вариант 2") }, singleLine=true)
                    OutlinedTextField(value=o3, onValueChange={o3=it}, label={ Text("Вариант 3 (опц.)") }, singleLine=true)
                    OutlinedTextField(value=o4, onValueChange={o4=it}, label={ Text("Вариант 4 (опц.)") }, singleLine=true)
                }
            },
            confirmButton={
                TextButton(onClick={
                    val opts = listOf(o1,o2,o3,o4).filter{ it.isNotBlank() }
                    if(q.isBlank() || opts.size<2) return@TextButton
                    scope.launch{
                        try{ api.sendMessage(chatId, mapOf("type" to "poll", "text" to q.trim(), "pollOptions" to opts)) } catch(e: Exception) {}
                        showPollDialog=false
                    }
                }){ Text("Создать") }
            },
            dismissButton={ TextButton(onClick={ showPollDialog=false }){ Text("Отмена") } }
        )
    }
    // Диалог пересылки
    if (showForwardSheet != null) {
        var targetId by remember{ mutableStateOf("") }
        AlertDialog(
            onDismissRequest={ showForwardSheet=null },
            title={ Text("Переслать сообщение") },
            text={ OutlinedTextField(value=targetId, onValueChange={targetId=it}, label={ Text("ID чата получателя") }, singleLine=true, placeholder={ Text("напр. 2") }) },
            confirmButton={
                TextButton(onClick={
                    val tid = targetId.toIntOrNull() ?: return@TextButton
                    scope.launch{
                        try{ api.forwardMessage(showForwardSheet!!.id, mapOf("targetChatId" to tid)); Toast.makeText(ctx,"Переслано ✓",Toast.LENGTH_SHORT).show() } catch(e: Exception){ Toast.makeText(ctx, e.message ?: "Ошибка", Toast.LENGTH_SHORT).show() }
                        showForwardSheet=null
                    }
                }){ Text("Переслать") }
            },
            dismissButton={ TextButton(onClick={ showForwardSheet=null }){ Text("Отмена") } }
        )
    }
    // Жалоба на сообщение
    if(reportMsg != null){
        ReportDialog(
            title="Жалоба на сообщение #${reportMsg!!.id}",
            onDismiss={ reportMsg=null },
            onSend={ reason, desc ->
                scope.launch{
                    try{ api.createReport(mapOf("targetType" to "message", "targetMessageId" to reportMsg!!.id, "reason" to reason, "description" to desc)); Toast.makeText(ctx,"Жалоба отправлена ✓",Toast.LENGTH_SHORT).show() } catch(e: Exception){ Toast.makeText(ctx,"Ошибка: ${e.message}",Toast.LENGTH_SHORT).show() }
                    reportMsg=null
                }
            }
        )
    }
    // Жалоба на пользователя
    if(reportUserId != null){
        ReportDialog(
            title="Жалоба на пользователя #$reportUserId",
            onDismiss={ reportUserId=null },
            onSend={ reason, desc ->
                scope.launch{
                    try{ api.createReport(mapOf("targetType" to "user", "targetUserId" to reportUserId!!, "reason" to reason, "description" to desc)); Toast.makeText(ctx,"Жалоба отправлена ✓",Toast.LENGTH_SHORT).show() } catch(e: Exception){ Toast.makeText(ctx,"Ошибка: ${e.message}",Toast.LENGTH_SHORT).show() }
                    reportUserId=null
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ReportDialog(title:String, onDismiss:()->Unit, onSend:(String,String)->Unit){
    var reason by remember{ mutableStateOf("spam") }
    var desc by remember{ mutableStateOf("") }
    var expanded by remember{ mutableStateOf(false) }
    val reasons = listOf("spam" to "Спам", "scam" to "Мошенничество", "harassment" to "Оскорбления", "fake" to "Фейк", "nsfw" to "18+ контент", "violence" to "Насилие", "other" to "Другое")
    AlertDialog(
        onDismissRequest=onDismiss,
        title={ Text(title) },
        text={
            Column{
                ExposedDropdownMenuBox(expanded=expanded, onExpandedChange={ expanded=!expanded }){
                    OutlinedTextField(value=reasons.find{ it.first==reason }?.second ?: reason, onValueChange={}, readOnly=true, label={ Text("Причина")}, trailingIcon={ ExposedDropdownMenuDefaults.TrailingIcon(expanded=expanded) }, modifier=Modifier.menuAnchor(), singleLine=true)
                    ExposedDropdownMenu(expanded=expanded, onDismissRequest={ expanded=false }){
                        reasons.forEach{ (k,v) -> DropdownMenuItem(text={ Text(v)}, onClick={ reason=k; expanded=false }) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value=desc, onValueChange={desc=it}, label={ Text("Описание (необязательно)")}, minLines=2)
            }
        },
        confirmButton={ TextButton(onClick={ onSend(reason, desc) }){ Text("Отправить") } },
        dismissButton={ TextButton(onClick=onDismiss){ Text("Отмена") } }
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageBubble(
    msg: MessageDto, isMine: Boolean, isPinned: Boolean, isPlaying: Boolean,
    forwardMode: Boolean, selected: Boolean,
    api: com.messenger.app.data.remote.ApiService,
    replyPreview: MessageDto? = null,
    onTogglePlay: ()->Unit, onReply:()->Unit, onEdit:()->Unit, onDelete:()->Unit,
    onForward:()->Unit, onToggleForward:()->Unit, onPin:()->Unit, onCopy:()->Unit, onReact:(String)->Unit,
    onVote:(Int)->Unit, onEnterForwardMode:()->Unit, onReport: ()->Unit = {}
){
    val mine=isMine
    var showMenu by remember{ mutableStateOf(false) }
    // свайп для ответа
    var offsetX by remember { mutableStateOf(0f) }
    Column(
        modifier=Modifier.fillMaxWidth().pointerInput(Unit){
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (offsetX > 120) onReply()
                    offsetX = 0f
                },
                onHorizontalDrag = { _, dragAmount: Float -> offsetX += dragAmount }
            )
        },
        horizontalAlignment=if(mine) Alignment.End else Alignment.Start
    ){
        if(msg.forwardFrom!=null) Text("↪ Переслано", style=MaterialTheme.typography.labelSmall, color=MaterialTheme.colorScheme.primary)
        if(msg.isEncrypted) Text("🔒 E2E", style=MaterialTheme.typography.labelSmall, color=Color(0xFF2AABEE))
        Surface(
            shape=RoundedCornerShape(18.dp,18.dp, if(mine) 4.dp else 18.dp, if(mine) 18.dp else 4.dp),
            color=when { selected -> Color(0xFF3B2EDB); mine -> Color(0xFF6C5CE7); else -> Color(0xFF1E1C2E) },
            tonalElevation=1.dp, shadowElevation=1.dp,
            modifier=Modifier.widthIn(max=300.dp).combinedClickable(
                onClick={
                    if(forwardMode) onToggleForward()
                },
                onLongClick={ showMenu=!showMenu }
            )
        ){
            Column(Modifier.padding(10.dp)){
                // цитата ответа — показывается над сообщением
                if(msg.replyTo != null){
                    val previewText = replyPreview?.let { it.text ?: when(it.type){ "voice"->"🎙 Голосовое"; "image"->"📷 Фото"; "file"->"📎 Файл"; "poll"->"📊 Опрос"; else->it.type } } ?: "сообщение #${msg.replyTo}"
                    Surface(color=if(mine) Color.White.copy(alpha=0.2f) else MaterialTheme.colorScheme.surfaceVariant, shape=RoundedCornerShape(8.dp), modifier=Modifier.fillMaxWidth().padding(bottom=6.dp)){
                        Row(Modifier.padding(6.dp), verticalAlignment=Alignment.CenterVertically){
                            Box(modifier = Modifier.width(3.dp).height(24.dp).background(if(mine) Color.White else MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
                            Spacer(Modifier.width(6.dp))
                            Column{ Text("Ответ", style=MaterialTheme.typography.labelSmall, color=if(mine) Color.White.copy(0.9f) else MaterialTheme.colorScheme.primary); Text(previewText, maxLines=1, overflow=TextOverflow.Ellipsis, style=MaterialTheme.typography.bodySmall, color=if(mine) Color.White.copy(0.85f) else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
                if(msg.deleted){
                    Text("Сообщение удалено", style=MaterialTheme.typography.bodySmall, color=if(mine) Color.White.copy(alpha=0.9f) else MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val isImageType = msg.type == "image" || msg.fileUrl?.lowercase()?.let { it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp") || it.endsWith(".gif") || it.endsWith(".heic") } == true
                    val hasFile = msg.fileUrl != null
                    // Фото — показываем всегда если есть fileUrl и это картинка
                    if(hasFile && isImageType){
                        AsyncImage(
                            model = ApiFactory.fileUrl(msg.fileUrl),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.widthIn(max=280.dp).heightIn(min=120.dp, max=360.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(0.15f))
                        )
                        if(!msg.text.isNullOrBlank()) Spacer(Modifier.height(6.dp))
                    }
                    if(msg.type=="voice" && msg.fileUrl!=null){
                        VoiceBubble(isPlaying=isPlaying, isMine=mine, durationSec=msg.duration ?: 0, onTogglePlay=onTogglePlay, onLongClick={ showMenu=true })
                    }
                    if(msg.type=="poll" && msg.poll!=null){
                        Text(msg.text ?: "Опрос", style=MaterialTheme.typography.titleSmall, color=if(mine) Color.White else Color.Unspecified)
                        Spacer(Modifier.height(8.dp))
                        msg.poll.forEach { opt ->
                            val total = msg.poll.sumOf{ it.votes }.coerceAtLeast(1)
                            val pct = opt.votes * 100 / total
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if(mine) Color.White.copy(alpha=0.15f) else MaterialTheme.colorScheme.surfaceVariant).combinedClickable(onClick={ onVote(opt.optionId) }).padding(8.dp)){
                                Text(opt.text, style=MaterialTheme.typography.bodySmall, color=if(mine) Color.White else Color.Unspecified)
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(progress={ pct/100f }, modifier=Modifier.fillMaxWidth().height(6.dp))
                                Text("$pct% • ${opt.votes} голосов", style=MaterialTheme.typography.labelSmall, color=if(mine) Color.White.copy(0.8f) else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    // Текст — показываем всегда если он есть (и не poll)
                    if(!msg.text.isNullOrBlank() && !(msg.type=="poll" && msg.poll!=null)){
                        Text(msg.text!!, color=if(mine) Color.White else Color.White)
                    }
                    // Файл не-картинка — показываем плашку
                    if(hasFile && !isImageType && msg.type != "voice" && msg.type != "poll") {
                        if(msg.text.isNullOrBlank()) {
                            // если нет текста, но есть файл — показываем имя файла красиво
                            Surface(color=if(mine) Color.White.copy(0.18f) else Color.White.copy(0.08f), shape=RoundedCornerShape(8.dp), modifier=Modifier.padding(top=6.dp)) {
                                Row(Modifier.padding(8.dp), verticalAlignment=Alignment.CenterVertically){
                                    Text("📎 ", fontSize=16.sp)
                                    Text(msg.fileUrl!!.substringAfterLast('/'), style=MaterialTheme.typography.bodySmall, color=if(mine) Color.White else Color.White.copy(0.9f), maxLines=1, overflow=TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Text("📎 ${msg.fileUrl!!.substringAfterLast('/')}", style=MaterialTheme.typography.bodySmall, color=if(mine) Color.White.copy(0.9f) else Color.White.copy(0.7f), modifier=Modifier.padding(top=4.dp))
                        }
                    }
                    // 3.0 inline buttons ботов
                    if(msg.replyMarkup!=null){
                        Spacer(Modifier.height(8.dp))
                        msg.replyMarkup.inline_keyboard.forEach{ row ->
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                row.forEach{ btn ->
                                    OutlinedButton(onClick={
                                        // callback query
                                        kotlinx.coroutines.GlobalScope.let{ scope ->
                                            scope.launch{
                                                try{ api.callbackQuery(msg.id, mapOf("data" to (btn.callback_data ?: btn.text))) } catch(e: Exception) {}
                                            }
                                        }
                                    }, modifier=Modifier.weight(1f), shape=RoundedCornerShape(8.dp), contentPadding=PaddingValues(4.dp)){
                                        Text(btn.text, style=MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.createdAt)), style=MaterialTheme.typography.labelSmall, color=if(mine) Color.White.copy(0.8f) else MaterialTheme.colorScheme.onSurfaceVariant)
                    if(msg.editedAt!=null) Text(" (изм.)", style=MaterialTheme.typography.labelSmall, color=if(mine) Color.White.copy(0.7f) else MaterialTheme.colorScheme.onSurfaceVariant)
                    if(msg.isPinned || isPinned) { Spacer(Modifier.width(6.dp)); Icon(Icons.Default.PushPin, null, modifier=Modifier.size(12.dp), tint=if(mine) Color.White else MaterialTheme.colorScheme.primary) }
                }
            }
        }
        // Реакции — огонёк как на скрине, полупрозрачным бейджем на углу баббла, а не отдельным сообщением
        if(msg.reactions.isNotEmpty() && !msg.deleted){
            Box(modifier = Modifier.offset(y = (-6).dp).padding(start = if(mine) 0.dp else 8.dp, end = if(mine) 8.dp else 0.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF2C2A3A).copy(alpha = 0.92f),
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier.clickable(onClick = { msg.reactions.firstOrNull()?.let { onReact(it.emoji) } })
                ) {
                    Row(Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        msg.reactions.forEachIndexed { idx, r ->
                            if (idx > 0) Spacer(Modifier.width(4.dp))
                            Text(r.emoji, fontSize = 12.sp)
                            if (r.count > 1) {
                                Spacer(Modifier.width(2.dp))
                                Text(r.count.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (r.mine) {
                                Spacer(Modifier.width(2.dp))
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF6C5CE7)))
                            }
                        }
                    }
                }
            }
        }
        if(showMenu && !forwardMode){
            Card(modifier=Modifier.padding(top=4.dp)){
                Column(Modifier.padding(6.dp)){
                    Row{
                        listOf("❤️","👍","😂","🔥","🎉").forEach{ e -> TextButton(onClick={ onReact(e); showMenu=false }){ Text(e) } }
                    }
                    Divider()
                    TextButton(onClick={ onReply(); showMenu=false }){ Icon(Icons.Default.Reply, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Ответить") }
                    TextButton(onClick={ onForward(); showMenu=false }){ Icon(Icons.Default.Forward, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Переслать") }
                    TextButton(onClick={ onPin(); showMenu=false }){ Icon(Icons.Default.PushPin, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(if(msg.isPinned) "Открепить" else "Закрепить") }
                    TextButton(onClick={ onCopy(); showMenu=false }){ Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Копировать") }
                    TextButton(onClick={ onReport(); showMenu=false }, colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){ Icon(Icons.Default.Flag, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Пожаловаться") }
                    TextButton(onClick={ onEnterForwardMode(); showMenu=false }){ Icon(Icons.Default.Checklist, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Выбрать") }
                    if(isMine && !msg.deleted){
                        TextButton(onClick={ onEdit(); showMenu=false }){ Icon(Icons.Default.Edit, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Редактировать") }
                        TextButton(onClick={ onDelete(); showMenu=false }, colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){ Icon(Icons.Default.Delete, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Удалить") }
                    }
                }
            }
        }
        if(forwardMode){
            Row(verticalAlignment=Alignment.CenterVertically, modifier=Modifier.padding(top=4.dp)){
                Checkbox(checked=selected, onCheckedChange={ onToggleForward() })
                Text("Выделить", style=MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Плавный вылет сообщения: fade + slide снизу + пружинный scale.
 * Для истории анимация отключена (animateIn=false) — мгновенно и без прыжков,
 * для хвоста при открытии — каскад с задержкой, для новых — сразу с пружиной.
 * Использует animateItemPlacement для мягкой перестройки списка.
 */
@Composable
private fun AnimatedMessageContainer(
    key: Int,
    isMine: Boolean,
    animateIn: Boolean,
    delayMillis: Long = 0L,
    content: @Composable () -> Unit
) {
    if (!animateIn) {
        Box { content() }
        return
    }
    var visible by remember(key) { mutableStateOf(false) }
    val alpha = remember(key) { Animatable(0f) }
    val scale = remember(key) { Animatable(0.88f) }
    val transY = remember(key) { Animatable(22f) }
    val transX = remember(key) { Animatable(if (isMine) 28f else -28f) }

    LaunchedEffect(key) {
        if (delayMillis > 0) delay(delayMillis)
        visible = true
        launch {
            alpha.animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
        }
        launch {
            scale.animateTo(1f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f))
        }
        launch {
            transY.animateTo(0f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f))
        }
        launch {
            transX.animateTo(0f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f))
        }
    }

    Box(
        modifier = Modifier.graphicsLayer(
            alpha = alpha.value,
            scaleX = scale.value,
            scaleY = scale.value,
            translationX = transX.value,
            translationY = transY.value
        )
    ) {
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmojiBar(onPick:(String)->Unit){
    val emojis=listOf("😀","😂","❤️","🔥","👍","🎉","😍","🤔","😢","🙏","⚡","✅","🌟","🍀","🎈","🚀","💬","📌","😎","🥳","🤩","😇","🫶","👏")
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp)){
        androidx.compose.foundation.layout.FlowRow(modifier=Modifier.fillMaxWidth()){
            emojis.forEach{ e -> TextButton(onClick={ onPick(e) }){ Text(e, style=MaterialTheme.typography.titleMedium) } }
        }
    }
}

@Composable
private fun RecordingBar(recordSec: Int, onCancel: ()->Unit, onSend: ()->Unit){
    val infinite = rememberInfiniteTransition(label="recWave")
    Surface(color=Color(0xFF1A1333), modifier=Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=12.dp), verticalAlignment=Alignment.CenterVertically){
            // пульсирующий микрофон
            val scale by infinite.animateFloat(initialValue=1f, targetValue=1.15f, animationSpec=infiniteRepeatable(tween(500, easing=FastOutSlowInEasing), RepeatMode.Reverse), label="micPulse")
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFFFF5E78)), contentAlignment=Alignment.Center){
                Icon(Icons.Default.Mic, null, tint=Color.White, modifier=Modifier.size(20.dp).let{ if(scale!=1f) it else it })
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)){
                Text(String.format("%02d:%02d", recordSec/60, recordSec%60), style=MaterialTheme.typography.titleMedium, color=Color.White)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(3.dp)){
                    repeat(24){ i ->
                        val h by infinite.animateFloat(initialValue=6f, targetValue=20f + (i%5)*3f, animationSpec=infiniteRepeatable(tween(300 + i*20, easing=LinearEasing), RepeatMode.Reverse), label="bar$i")
                        Box(modifier = Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha=0.7f + 0.3f * (i/24f))))
                    }
                }
                Text("свайп для отмены • отпустите для отправки", style=MaterialTheme.typography.labelSmall, color=Color.White.copy(0.6f))
            }
            TextButton(onClick=onCancel){ Text("Отмена", color=Color.White) }
            Spacer(Modifier.width(4.dp))
            Button(onClick=onSend, colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF6C5CE7)), shape=RoundedCornerShape(20.dp)){ Text("Отправить") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VoiceBubble(isPlaying: Boolean, isMine: Boolean, durationSec: Int, onTogglePlay: ()->Unit, onLongClick: ()->Unit){
    val infinite = rememberInfiniteTransition(label="playWave")
    // плавный прогресс 0..1 за duration
    var prog by remember(durationSec, isPlaying) { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, durationSec){
        if(isPlaying && durationSec>0){
            val start = System.currentTimeMillis()
            while(isPlaying){
                val elapsed = (System.currentTimeMillis()-start)/1000f
                prog = (elapsed / durationSec).coerceIn(0f,1f)
                if(prog>=1f) break
                kotlinx.coroutines.delay(50)
            }
        } else if(!isPlaying) prog = 0f
    }
    Row(verticalAlignment=Alignment.CenterVertically, modifier=Modifier.combinedClickable(onClick=onTogglePlay, onLongClick=onLongClick)){
        Surface(shape=CircleShape, color=if(isMine) Color.White.copy(0.22f) else MaterialTheme.colorScheme.primaryContainer, modifier=Modifier.size(38.dp)){
            Box(contentAlignment=Alignment.Center, modifier=Modifier.fillMaxSize()){
                Icon(if(isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint=if(isMine) Color.White else MaterialTheme.colorScheme.primary, modifier=Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.width(140.dp)){
            // волна 20 столбиков
            Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(2.dp)){
                repeat(20){ i ->
                    val base = 6f + (kotlin.math.abs(kotlin.math.sin(i*0.9f)) * 14f)
                    val h = if(isPlaying){
                        val phase = infinite.animateFloat(initialValue=base*0.6f, targetValue=base, animationSpec=infiniteRepeatable(tween(350 + i*30), RepeatMode.Reverse), label="p$i").value
                        phase
                    } else base
                    val played = i/20f < prog
                    Box(modifier = Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(if(played) (if(isMine) Color.White else MaterialTheme.colorScheme.primary) else (if(isMine) Color.White.copy(0.35f) else MaterialTheme.colorScheme.outlineVariant)))
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween){
                Text(if(isPlaying) String.format("%d:%02d", (durationSec*prog).toInt()/60, (durationSec*prog).toInt()%60) else "Голосовое", style=MaterialTheme.typography.labelSmall, color=if(isMine) Color.White.copy(0.9f) else MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${durationSec}с", style=MaterialTheme.typography.labelSmall, color=if(isMine) Color.White.copy(0.7f) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
