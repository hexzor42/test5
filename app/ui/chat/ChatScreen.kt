package com.messenger.app.ui.chat

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.messenger.app.data.local.CryptoManager
import com.messenger.app.data.local.SoundManager
import com.messenger.app.data.local.VoicePlayer
import com.messenger.app.data.local.VoiceRecorder
import com.messenger.app.data.remote.ApiFactory
import com.messenger.app.data.remote.ApiService
import com.messenger.app.data.remote.SocketManager
import com.messenger.app.data.remote.dto.MessageDto
import com.messenger.app.ui.components.CaduceiAvatar
import com.messenger.app.ui.theme.CaduceiColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreenNew(chatId: Int, api: ApiService, socket: SocketManager, crypto: CryptoManager, onBack: () -> Unit, onCall: (Int, Int, Boolean) -> Unit = { _, _, _ -> }) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<MessageDto>>(emptyList()) }
    var detail by remember { mutableStateOf<com.messenger.app.data.remote.dto.ChatDetailDto?>(null) }
    var input by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<MessageDto?>(null) }
    var typingUser by remember { mutableStateOf<Int?>(null) }
    var searchMode by remember { mutableStateOf(false) }
    var searchQ by remember { mutableStateOf("") }
    var searchRes by remember { mutableStateOf<List<MessageDto>>(emptyList()) }
    val listState = rememberLazyListState()
    var meId by remember { mutableStateOf<Int?>(null) }
    val soundManager = remember { SoundManager(ctx) }
    val recorder = remember { VoiceRecorder(ctx) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSec by remember { mutableStateOf(0) }

    // load
    LaunchedEffect(chatId) {
        try { meId = api.me().id } catch (_: Exception) {}
        try { detail = api.chatDetail(chatId) } catch (_: Exception) {}
        try {
            val msgs = api.messages(chatId, limit = 50)
            val dec = if (detail?.isEncrypted == true) {
                var k = crypto.getChatKey(chatId)
                if (k == null) try { k = ensureChatKey(api, crypto, chatId, detail!!) } catch (_: Exception) {}
                msgs.map { m -> if (m.isEncrypted && m.text != null && k != null) try { m.copy(text = crypto.aesDecrypt(m.text, k)) } catch (_: Exception) { m } else m }
            } else msgs
            messages = dec
        } catch (_: Exception) {}
    }
    // socket listeners
    LaunchedEffect(chatId) {
        launch { socket.newMessage.collect { m ->
            var msg = m; if (detail?.isEncrypted == true && msg.isEncrypted) {
                val txt = msg.text; if (txt != null) {
                    var k = crypto.getChatKey(chatId); if (k == null) k = try { ensureChatKey(api, crypto, chatId, detail!!) } catch (_: Exception) { null }
                    if (k != null) try { msg = msg.copy(text = crypto.aesDecrypt(txt, k)) } catch (_: Exception) {}
                }
            }
            if (msg.chatId == chatId) { messages = messages + msg; try { soundManager.playReceived() } catch (_: Exception) {} }
        }}
        launch { socket.deleted.collect { e -> if (e.chatId == chatId) messages = messages.map { if (it.id == e.id) it.copy(deleted = true, text = null, fileUrl = null) else it } } }
        launch { socket.pinned.collect { e -> if (e.chatId == chatId) detail = detail?.copy(pinnedMessageIds = if (e.pinned) detail!!.pinnedMessageIds + e.messageId else detail!!.pinnedMessageIds - e.messageId) } }
        launch { socket.typing.collect { e -> if (e.chatId == chatId) { typingUser = if (e.isTyping) e.userId else null; if (e.isTyping) { delay(3000); typingUser = null } } } }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }
    LaunchedEffect(searchQ) { if (searchQ.length >= 2) try { searchRes = api.searchMessages(chatId, searchQ) } catch (_: Exception) {} else searchRes = emptyList() }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val bytes = ctx.contentResolver.openInputStream(uri)?.readBytes() ?: return@launch
                val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
                val part = MultipartBody.Part.createFormData("file", "file_${System.currentTimeMillis()}", bytes.toRequestBody(mime.toMediaTypeOrNull()))
                val res = api.upload(part)
                val url = res["url"]!!
                val type = when { mime.startsWith("image") -> "image"; mime.startsWith("video") -> "video"; mime.startsWith("audio") -> "voice"; else -> "file" }
                var toSend = input.trim().takeIf { it.isNotEmpty() }
                var enc = false
                if (toSend != null && detail?.isEncrypted == true) {
                    val k = crypto.getChatKey(chatId) ?: ensureChatKey(api, crypto, chatId, detail!!)
                    if (k != null) try { toSend = crypto.aesEncrypt(toSend, k); enc = true } catch (_: Exception) {}
                }
                socket.sendMessage(chatId, text = toSend, type = type, fileUrl = url, isEncrypted = enc)
                if (toSend != null) { input = ""; replyTo = null }
            } catch (_: Exception) {}
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().height(62.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.ArrowBack, null, tint = MaterialTheme.colorScheme.onSurface) }
                        val title = when {
                            detail?.type == "direct" -> detail?.members?.firstOrNull { it.id != meId }?.displayName ?: detail?.title ?: "Чат #$chatId"
                            else -> detail?.title ?: "Чат #$chatId"
                        }
                        val avatarUrl = detail?.members?.firstOrNull { it.id != meId }?.avatarUrl ?: detail?.avatarUrl
                        CaduceiAvatar(url = avatarUrl?.let { ApiFactory.fileUrl(it) }, fallback = title.take(1).uppercase(), size = 40.dp, showOnline = detail?.members?.firstOrNull { it.id != meId }?.online == true)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                when {
                                    typingUser != null -> "печатает..."
                                    detail?.type == "direct" -> if (detail?.members?.firstOrNull { it.id != meId }?.online == true) "в сети" else "был(а) недавно"
                                    else -> "${detail?.members?.size ?: 0} участников"
                                }, fontSize = 10.sp, color = if (typingUser != null) CaduceiColors.Success else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            val peer = detail?.members?.firstOrNull { it.id != meId }?.id
                            if (peer != null) onCall(chatId, peer, false)
                        }) { Icon(Icons.Default.Call, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        IconButton(onClick = {
                            val peer = detail?.members?.firstOrNull { it.id != meId }?.id
                            if (peer != null) onCall(chatId, peer, true)
                        }) { Icon(Icons.Default.Videocam, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        IconButton(onClick = { searchMode = !searchMode }) { Icon(Icons.Default.MoreVert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    // pinned
                    detail?.pinnedMessageIds?.firstOrNull()?.let { pid ->
                        val pinnedMsg = messages.firstOrNull { it.id == pid }
                        Row(modifier = Modifier.fillMaxWidth().background(Color(0xFFF1EDF6)).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.width(2.dp).height(36.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Закреплённое сообщение", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(pinnedMsg?.text ?: "Сообщение", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (searchMode) {
                        Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = searchQ, onValueChange = { searchQ = it }, placeholder = { Text("Поиск в чате", fontSize = 13.sp) }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                            IconButton(onClick = { searchMode = false; searchQ = "" }) { Icon(Icons.Default.Close, null) }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface).imePadding().navigationBarsPadding()) {
                if (replyTo != null) {
                    Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width(3.dp).height(24.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) { Text("Ответ", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary); Text(replyTo?.text ?: "Сообщение", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp) }
                        IconButton(onClick = { replyTo = null }) { Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp)) }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { filePicker.launch("*/*") }) { Icon(Icons.Default.AttachFile, null, tint = Color(0xFF837C89)) }
                    Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(Color(0xFFF3F1F5)).padding(horizontal = 11.dp, vertical = 8.dp)) {
                        OutlinedTextField(value = input, onValueChange = { input = it; if (it.isNotEmpty()) scope.launch { socket.sendTyping(chatId, true) } else scope.launch { socket.sendTyping(chatId, false) } }, placeholder = { Text("Сообщение…", fontSize = 12.sp, color = Color(0xFF8E8995)) }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent), singleLine = false)
                    }
                    IconButton(onClick = {
                        // voice
                        if (input.isBlank()) {
                            scope.launch {
                                try {
                                    val perm = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (!perm) return@launch
                                    recorder.start(); isRecording = true
                                    kotlinx.coroutines.delay(1000)
                                    // simple demo: stop after 1 sec handled elsewhere
                                } catch (_: Exception) {}
                            }
                        }
                    }) { Icon(Icons.Default.Mic, null, tint = Color(0xFF837C89)) }
                    FilledIconButton(onClick = {
                        if (input.isBlank()) return@FilledIconButton
                        scope.launch {
                            var toSend: String? = input.trim()
                            var enc = false
                            if (detail?.isEncrypted == true && toSend != null) {
                                val k = crypto.getChatKey(chatId) ?: ensureChatKey(api, crypto, chatId, detail!!)
                                if (k != null) try { toSend = crypto.aesEncrypt(toSend, k); enc = true } catch (_: Exception) {}
                            }
                            socket.sendMessage(chatId, text = toSend, type = "text", replyTo = replyTo?.id, isEncrypted = enc)
                            input = ""; replyTo = null; scope.launch { socket.sendTyping(chatId, false) }
                        }
                    }, shape = CircleShape, colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                        Icon(Icons.Default.Send, null, tint = Color.White)
                    }
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(Color(0xFFF8F6F9))) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), contentPadding = PaddingValues(vertical = 15.dp)) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(0.7f)) { Text("Сегодня", fontSize = 10.sp, color = Color(0xFF8F8997), modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == meId
                    MessageBubbleCaducei(msg = msg, isMine = isMine, onReply = { replyTo = msg }, onReact = { emoji -> scope.launch { try { api.react(msg.id, mapOf("emoji" to emoji)) } catch (_: Exception) {} } })
                    Spacer(Modifier.height(7.dp))
                }
                if (typingUser != null) {
                    item { Text("печатает...", fontSize = 10.sp, color = Color(0xFF8D8793), modifier = Modifier.padding(8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleCaducei(msg: MessageDto, isMine: Boolean, onReply: () -> Unit, onReact: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
        if (msg.replyTo != null) {
            Surface(color = if (isMine) Color.White.copy(0.2f) else Color(0xFFF0EDF4), shape = RoundedCornerShape(8.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.width(2.dp).height(18.dp).background(Color(0xFF7561A8), RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(6.dp))
                    Text("Ответ", fontSize = 10.sp, color = Color(0xFF7561A8))
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(17.dp).let { if (isMine) RoundedCornerShape(17.dp, 17.dp, 5.dp, 17.dp) else RoundedCornerShape(17.dp, 17.dp, 17.dp, 5.dp) },
            color = if (isMine) Color(0xFFEAE4F2) else Color.White,
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 320.dp).clickable { onReply() }
        ) {
            Column(Modifier.padding(10.dp)) {
                if (msg.type == "image" && msg.fileUrl != null) {
                    AsyncImage(model = ApiFactory.fileUrl(msg.fileUrl), contentDescription = null, modifier = Modifier.widthIn(max = 210.dp).heightIn(min = 80.dp, max = 240.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE7D6C3)))
                    Spacer(Modifier.height(6.dp))
                }
                if (!msg.text.isNullOrBlank() && !msg.deleted) {
                    Text(msg.text!!, fontSize = 12.sp, lineHeight = 17.sp, color = Color(0xFF2D2934))
                }
                if (msg.deleted) Text("Сообщение удалено", fontSize = 11.sp, color = Color(0xFF9B96A0))
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.createdAt)), fontSize = 9.sp, color = Color(0xFF99929F))
                    if (isMine) { Spacer(Modifier.width(4.dp)); Text("✓✓", fontSize = 9.sp, color = Color(0xFF7561A8)) }
                }
            }
        }
        if (msg.reactions.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color.White, shadowElevation = 1.dp, modifier = Modifier.offset(y = (-6).dp).padding(start = if (isMine) 0.dp else 8.dp, end = if (isMine) 8.dp else 0.dp).clickable { msg.reactions.firstOrNull()?.let { onReact(it.emoji) } }) {
                Row(Modifier.padding(horizontal = 7.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    msg.reactions.forEachIndexed { idx, r ->
                        if (idx > 0) Spacer(Modifier.width(4.dp))
                        Text(r.emoji, fontSize = 11.sp)
                        if (r.count > 1) { Spacer(Modifier.width(2.dp)); Text(r.count.toString(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}

private suspend fun ensureChatKey(api: ApiService, crypto: CryptoManager, chatId: Int, detail: com.messenger.app.data.remote.dto.ChatDetailDto): String? {
    return try {
        val existing = crypto.getChatKey(chatId)
        if (existing != null) return existing
        // try fetch from server
        val remote = try { api.getChatKey(chatId)["key"] } catch (_: Exception) { null }
        if (remote != null) { crypto.saveChatKey(chatId, remote); return remote }
        // generate new
        val newKey = crypto.generateAesKey()
        crypto.saveChatKey(chatId, newKey)
        // distribute to members (simplified: store own pubkey wrapped)
        try { api.putChatKey(chatId, mapOf("key" to newKey)) } catch (_: Exception) {}
        newKey
    } catch (_: Exception) { null }
}
