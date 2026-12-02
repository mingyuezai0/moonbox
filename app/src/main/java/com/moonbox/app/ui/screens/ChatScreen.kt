package com.moonbox.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.ai.ChatEngine
import com.moonbox.app.data.ChatMessage
import com.moonbox.app.data.DataBus
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView
import com.moonbox.app.util.ImageUtil
import kotlinx.coroutines.launch
import java.util.Calendar

private const val FIVE_MIN = 5 * 60 * 1000L

/** 输入框里把 @名字 染成蓝色（只影响显示，不改文本） */
private class AtHighlight : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString):
            androidx.compose.ui.text.input.TransformedText {
        val raw = text.text
        val b = androidx.compose.ui.text.AnnotatedString.Builder(text)
        var i = 0
        while (i < raw.length) {
            if (raw[i] == '@') {
                var j = i + 1
                while (j < raw.length && !raw[j].isWhitespace()) j++
                b.addStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFF2B7FFF)), i, j)
                i = j
            } else i++
        }
        return androidx.compose.ui.text.input.TransformedText(
            b.toAnnotatedString(), androidx.compose.ui.text.input.OffsetMapping.Identity
        )
    }
}

fun formatTime(ts: Long): String {
    val now = Calendar.getInstance()
    val t = Calendar.getInstance().apply { timeInMillis = ts }
    val hm = String.format("%02d:%02d", t.get(Calendar.HOUR_OF_DAY), t.get(Calendar.MINUTE))
    if (now.get(Calendar.YEAR) == t.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == t.get(Calendar.DAY_OF_YEAR)) return hm
    val y = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (y.get(Calendar.YEAR) == t.get(Calendar.YEAR) && y.get(Calendar.DAY_OF_YEAR) == t.get(Calendar.DAY_OF_YEAR)) return "昨天 $hm"
    return String.format("%d月%d日 %s", t.get(Calendar.MONTH) + 1, t.get(Calendar.DAY_OF_MONTH), hm)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    repo: Repository, convId: Long,
    onBack: () -> Unit, onOpenSettings: () -> Unit, animOn: Boolean, onChanged: () -> Unit,
    onOpenContext: () -> Unit = {}
) {
    var tick by remember { mutableStateOf(0) }
    val conv = remember(convId, tick) { repo.conversation(convId) }
    var messages by remember(convId) { mutableStateOf(repo.messages(convId)) }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var errMsg by remember { mutableStateOf<String?>(null) }
    var moreOpen by remember { mutableStateOf(false) }
    var actionMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var quote by remember { mutableStateOf<ChatMessage?>(null) }
    var streamText by remember { mutableStateOf("") }
    var showReFriend by remember { mutableStateOf(false) }
    var reFriendMsg by remember { mutableStateOf<String?>(null) }
    var viewerPath by remember { mutableStateOf<String?>(null) }
    var docPath by remember { mutableStateOf<String?>(null) }
    var pendingBmp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var pendingImg by remember { mutableStateOf<String?>(null) }
    var pendingFile by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var pendingDice by remember { mutableStateOf<Int?>(null) }
    var waitingReply by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val dur = if (animOn) 200 else 0
    val isGroup = conv?.isGroup == true
    val bgBmp = remember(conv?.chatBgPath) { ImageUtil.load(conv?.chatBgPath ?: "") }
    val friendShape = remember { repo.friendAvatarShape() }
    val groupShape = remember { repo.groupAvatarShape() }

    LaunchedEffect(convId) {
        repo.clearUnread(convId); onChanged()
        repo.setActiveConv(convId)
        repo.clearAtMe(convId)          // 看过了，「有人@你」消失
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }
    // 键盘弹出时把最新一条顶上来
    val imeBottom = androidx.compose.foundation.layout.WindowInsets.ime
        .getBottom(androidx.compose.ui.platform.LocalDensity.current)
    LaunchedEffect(imeBottom) {
        if (imeBottom > 0) {
            kotlinx.coroutines.delay(120)
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
        }
    }
    // 离开会话：清掉"正在看"，之后的新消息才会记未读
    androidx.compose.runtime.DisposableEffect(convId) {
        onDispose {
            repo.setActiveConv(0)
            repo.clearUnread(convId)
        }
    }

    fun scrollBottom() = scope.launch { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }
    fun reload() { messages = repo.messages(convId) }

    // 图片 / 文件 选择器（真发出去，不再只发一行文字）
    val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val b = ImageUtil.loadFromUri(ctx, it)
            if (b != null) pendingBmp = b
        }
    }
    val pickFile = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri?.let { u ->
            val p = ImageUtil.copyAnyFile(ctx, u, "file_${convId}")
            if (p != null) {
                pendingFile = Triple(p, p.substringAfterLast('/'), ImageUtil.humanSize(p))
            } else errMsg = "文件读取失败"
        }
    }

    // 实时：AI 在后台产生的新消息立刻出现在当前会话
    val busRev = DataBus.rev
    LaunchedEffect(convId, busRev) {
        val fresh = repo.messages(convId)
        if (fresh.size != messages.size) {
            messages = fresh
            if (sending) scrollBottom()
        }
    }

    // 稍后回复用的延迟任务
    var replyJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // ── 流式打字机：逐字出现，每条之间间隔 0.5 秒 ──
    val streamingOn = remember(convId) { repo.streamingEnabled() }
    var knownMaxId by remember(convId) { mutableStateOf(repo.messages(convId).maxOfOrNull { it.id } ?: 0L) }
    var typingQueue by remember(convId) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var typingNow by remember(convId) { mutableStateOf<ChatMessage?>(null) }
    var typedText by remember(convId) { mutableStateOf("") }

    LaunchedEffect(messages) {
        val maxId = messages.maxOfOrNull { it.id } ?: knownMaxId
        if (!streamingOn) { knownMaxId = maxId; return@LaunchedEffect }
        val fresh = messages.filter { it.id > knownMaxId && !it.fromMe && !it.isSystem }
        if (fresh.isNotEmpty()) {
            knownMaxId = maxId
            typingQueue = typingQueue + fresh
        }
    }

    LaunchedEffect(typingQueue) {
        while (typingQueue.isNotEmpty()) {
            val m = typingQueue.first()
            typingNow = m
            val full = m.text
            var i = 0
            while (i <= full.length) {
                typedText = full.substring(0, i)
                kotlinx.coroutines.delay(28)
                i++
            }
            kotlinx.coroutines.delay(500)   // 每条消息之间停 0.5 秒
            typingQueue = typingQueue.drop(1)
        }
        typingNow = null
        typedText = ""
    }

    // 还没"打完"的消息先藏起来，由打字机逐条揭示
    val hiddenIds = typingQueue.map { it.id }.toSet()
    val displayMessages = messages.filter { it.id !in hiddenIds }

    fun launchReply() {
        if (sending) return
        sending = true; errMsg = null; streamText = ""
        scope.launch {
            val characterId = conv?.characterId ?: 0L
            val r = if (isGroup) ChatEngine.replyToGroup(repo, convId).map { Unit }
            else ChatEngine.replyToCharacter(repo, convId, characterId) { delta ->
                streamText += delta
            }.map { Unit }
            sending = false
            streamText = ""
            if (r.isFailure) errMsg = r.exceptionOrNull()?.message ?: "请求失败"
            reload(); onChanged(); scrollBottom()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.moonbox.app.ai.AutonomyEngine.tick(repo) }
            }
        }
    }

    fun sendAttachment(setter: () -> Unit) { setter(); scrollBottom() }

    fun doSend(textOverride: String? = null) {
        val text = (textOverride ?: input).trim()
        val img = pendingImg
        val file = pendingFile
        val dice = pendingDice
        val hasAttach = img != null || file != null || dice != null
        if ((text.isBlank() && !hasAttach) || sending) return
        val cid = conv?.characterId ?: 0L
        if (!isGroup && cid > 0 && !repo.canDmAi(cid)) { showReFriend = true; return }
        val q = quote
        val me = repo.nickname()
        when {
            img != null -> repo.addMessage(convId, true, me, "月", "", text, imagePath = img)
            file != null -> repo.addMessage(convId, true, me, "月", "", text,
                filePath = file.first, fileName = file.second, fileSize = file.third)
            dice != null -> repo.addMessage(convId, true, me, "月", "",
                if (text.isBlank()) "🎲 $dice" else "$text 🎲 $dice")
            else -> repo.addMessage(convId, true, me, "月", "", text,
                quoteText = q?.text ?: "", quoteName = q?.senderName ?: "")
        }
        pendingImg = null; pendingFile = null; pendingDice = null
        if (!isGroup && cid > 0) {
            repo.markUserSpoke(cid)
            com.moonbox.app.ai.ProactiveEngine.onUserSpoke(repo, cid)
        }
        reload(); input = ""; quote = null
        scrollBottom()
        // 只发附件、没写文字 → 不触发 AI 回复
        if (text.isBlank() && hasAttach) { onChanged(); return }
        if (!isGroup && repo.replyDelayed()) {
            // 稍后回复：等 6 秒，你还能补几句，一起进上下文
            waitingReply = true
            replyJob?.cancel()
            replyJob = scope.launch {
                kotlinx.coroutines.delay(6000)
                if (waitingReply) { waitingReply = false; launchReply() }
            }
        } else {
            launchReply()
        }
    }

    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        var acc = 0f
        detectHorizontalDragGestures(
            onDragStart = { acc = 0f },
            onDragEnd = { if (acc > 120f) onBack() },
            onDragCancel = { acc = 0f }
        ) { change, dragAmount ->
            if (dragAmount > 0) acc += dragAmount else acc = 0f
        }
    }) {
        if (bgBmp != null) {
            Image(bgBmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0x99FFFFFF)))
        } else Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))

        Column(Modifier.fillMaxSize().imePadding()) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Column {
                    Row(Modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(MbIcons.ArrowBack, "返回", Modifier.size(22.dp)) }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(conv?.peerName ?: "聊天", fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold)
                                val affCid = conv?.characterId ?: 0L
                                if (!isGroup && affCid > 0 && repo.affinityEnabled()) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(MbIcons.HeartFilled, "好感度", Modifier.size(13.dp),
                                        tint = Color(0xFFFF4D4F))
                                    Spacer(Modifier.width(2.dp))
                                    Text("${repo.affinity(affCid)}", fontSize = 12.sp,
                                        color = Color(0xFFFF4D4F))
                                }
                            }
                            if (isGroup) Text("${conv?.memberCount} 个 AI", fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onOpenSettings) { Icon(MbIcons.More, "设置", Modifier.size(22.dp)) }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
                }
            }

            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(displayMessages, key = { _, m -> m.id }) { index, m ->
                    val prev = displayMessages.getOrNull(index - 1)
                    val isNewGroup = prev == null || (m.ts - prev.ts) > FIVE_MIN
                    if (isNewGroup) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(formatTime(m.ts), fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                        }
                    }
                    val showHeader = prev == null || prev.senderName != m.senderName ||
                            prev.fromMe != m.fromMe || (m.ts - prev.ts) > 180_000L
                    MessageRow(
                        m = m, isGroup = isGroup, showHeader = showHeader,
                        shape = if (isGroup) groupShape else friendShape,
                        onLongPress = { actionMsg = m },
                        onImageClick = { viewerPath = it },
                        onFileClick = { docPath = it },
                        onAvatarLongPress = {
                            if (!m.fromMe && m.senderName.isNotBlank()) {
                                input = (input + "@${m.senderName} ").trimStart()
                            }
                        },
                        onSwipeQuote = { quote = m }
                    )
                }
                // 流式输出：边生成边显示（标记行不显示）
                if (sending && typingQueue.isEmpty() && streamText.isNotBlank()) {
                    item {
                        val shown = streamText.substringBefore("[[").trimEnd()
                        if (shown.isNotBlank()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                AvatarView(conv?.initial ?: "?", 38, 0,
                                    conv?.avatarPath ?: "", isGroup, friendShape)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    shown, fontSize = 14.5.sp, lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.widthIn(max = 262.dp)
                                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp,
                                            bottomStart = 4.dp, bottomEnd = 14.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
                // 正在逐字打字的那条
                typingNow?.let { tm ->
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                            AvatarView(tm.senderInitial.ifBlank { "?" }, 38, tm.senderName.hashCode(),
                                tm.senderAvatarPath, isGroup, if (isGroup) groupShape else friendShape)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                typedText + if (typedText.length % 4 != 0) "" else "▍",
                                fontSize = 14.5.sp, lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.widthIn(max = 262.dp)
                                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp,
                                        bottomStart = 4.dp, bottomEnd = 14.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
                if (sending && typingNow == null && streamText.isBlank()) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(6.dp))
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.8.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("正在输入…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // 被动状态提示（被动只影响「主动找你」，仍然会回话）
            val dmCharId = conv?.characterId ?: 0L
            if (!isGroup && dmCharId > 0 && repo.isPassive(dmCharId)) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text("TA 现在是被动状态：不会主动找你，但你说话 TA 会回。可在「编辑 → 自主性」里恢复。",
                        fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp))
                }
            }

            errMsg?.let { e ->
                Surface(color = MaterialTheme.colorScheme.errorContainer) {
                    Text("⚠ $e", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp))
                }
            }

            // 引用条
            quote?.let { q ->
                Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).height(30.dp).background(MaterialTheme.colorScheme.primary))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("引用 ${q.senderName}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            Text(q.text, fontSize = 12.5.sp, maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { quote = null }, modifier = Modifier.size(28.dp)) {
                            Icon(MbIcons.Close, "取消引用", Modifier.size(16.dp))
                        }
                    }
                }
            }

            // 待发送的附件（挂在输入框上方，可再写一句话一起发）
            if (pendingImg != null || pendingFile != null || pendingDice != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val label = when {
                            pendingImg != null -> "待发送图片"
                            pendingFile != null -> pendingFile!!.second
                            else -> "待发送骰子 ${pendingDice}"
                        }
                        Icon(
                            if (pendingImg != null) MbIcons.Photo
                            else if (pendingFile != null) MbIcons.Doc else MbIcons.Dice,
                            null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(label, fontSize = 12.5.sp, maxLines = 1,
                            modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                        Text("只发附件不会触发回复", fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        IconButton(onClick = { pendingImg = null; pendingFile = null; pendingDice = null },
                            modifier = Modifier.size(28.dp)) {
                            Icon(MbIcons.Close, "移除附件", Modifier.size(15.dp))
                        }
                    }
                }
            }

            // 输入栏 + 更多按钮
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Column {
                    // 更多面板（向上展开）
                    AnimatedVisibility(visible = moreOpen,
                        enter = expandVertically(tween(dur)) + fadeIn(tween(dur)),
                        exit = shrinkVertically(tween(dur)) + fadeOut(tween(dur))) {
                        MorePanel(isGroup = isGroup,
                            onContext = { moreOpen = false; onOpenContext() },
                            onImage = { moreOpen = false; pickImage.launch("image/*") },
                            onFile = { moreOpen = false; pickFile.launch("*/*") },
                            onDice = { moreOpen = false; pendingDice = (1..6).random() },
                            onVoice = { moreOpen = false })
                    }
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom) {
                        OutlinedTextField(
                            value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                            placeholder = { Text("发消息…", fontSize = 14.sp) },
                            shape = RoundedCornerShape(20.dp), maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            visualTransformation = AtHighlight(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { doSend() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.width(8.dp))
                        // 更多按钮：+ / x
                        FilledTonalIconButton(onClick = { moreOpen = !moreOpen }, modifier = Modifier.size(44.dp)) {
                            Icon(if (moreOpen) MbIcons.Close else MbIcons.Plus, "更多", Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        FilledIconButton(onClick = { doSend() }, enabled = !sending, modifier = Modifier.size(44.dp)) {
                            Icon(MbIcons.Send, "发送", Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    // 已取消好友关系时的提示与申请
    if (showReFriend) {
        var explain by remember { mutableStateOf("") }
        var result by remember { mutableStateOf<String?>(null) }
        MbDialog(onDismiss = { showReFriend = false }, title = "你们已不是好友",
            content = {
                Text("取消好友后不能私聊，但仍能在群聊和动态里说话。想恢复需要 TA 同意——你可以解释一下原因。",
                    fontSize = 13.sp, lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = explain, onValueChange = { explain = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp),
                    placeholder = { Text("比如：那天是我不好，对不起…", fontSize = 13.sp) },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyMedium
                )
                result?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
            },
            buttons = {
                MbTextButton("算了") { showReFriend = false }
                MbTextButton("发送申请", primary = true) {
                    val cid = conv?.characterId ?: 0L
                    val ok = repo.requestBeFriend(cid, explain)
                    result = if (ok) "TA 通过了好友申请" else "TA 暂时没有通过。过一阵再试试，或者解释得更真诚一些。"
                    if (ok) { onChanged(); reFriendMsg = "已恢复好友关系" }
                }
            })
    }

    // 图片编辑后再发送
    pendingBmp?.let { bmp ->
        ImageEditDialog(bmp, aspect = 4f / 3f,
            onDismiss = { pendingBmp = null },
            onDone = { cropped ->
                val saved = ImageUtil.saveEditedDedup(ctx, cropped, "chat_${convId}")
                pendingImg = saved
                pendingBmp = null
            })
    }

    // 点图看大图（可缩放）
    ImageViewerDialog(viewerPath) { viewerPath = null }
    // 点文件用内置查看器（只读）
    DocViewerDialog(docPath) { docPath = null }

    // 长按菜单
    actionMsg?.let { m ->        MessageActionSheet(
            message = m,
            onDismiss = { actionMsg = null },
            onCopy = {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("msg", m.text))
                actionMsg = null
            },
            onQuote = { quote = m; actionMsg = null },
            onRevoke = { repo.revokeMessage(m.id, convId); reload(); onChanged(); actionMsg = null },
            onReset = { repo.resetFromMessage(m.id, convId); reload(); onChanged(); actionMsg = null },
            onFavorite = {
                val title = when {
                    m.imagePath.isNotBlank() -> "图片 · ${conv?.peerName ?: "聊天"}"
                    m.filePath.isNotBlank() -> m.fileName.ifBlank { "文件" }
                    else -> "消息 · ${conv?.peerName ?: "聊天"}"
                }
                val summary = when {
                    m.imagePath.isNotBlank() -> m.imagePath
                    m.filePath.isNotBlank() -> m.filePath
                    else -> m.text
                }
                repo.addFavorite(title, summary)
                actionMsg = null
                reFriendMsg = "已收藏"
            }
        )
    }
}

@Composable
private fun MorePanel(isGroup: Boolean, onContext: () -> Unit, onImage: () -> Unit,
                      onFile: () -> Unit, onDice: () -> Unit, onVoice: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)
        .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        MoreItem(MbIcons.Photo, "图片", Modifier.weight(1f), onImage)
        MoreItem(MbIcons.Doc, "文件", Modifier.weight(1f), onFile)
        MoreItem(MbIcons.Dice, "骰子", Modifier.weight(1f), onDice)
        if (!isGroup) {
            MoreItem(MbIcons.Mic, "语音聊天", Modifier.weight(1f), onVoice)
            MoreItem(MbIcons.Book, "上下文", Modifier.weight(1f), onContext)
        }
    }
}

@Composable
private fun MoreItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String, mod: Modifier, onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = mod.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
            .padding(vertical = 4.dp)) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 长按消息操作（复制/引用/撤回/重置） */
@Composable
private fun MessageActionSheet(
    message: ChatMessage,
    onDismiss: () -> Unit,
    onCopy: () -> Unit, onQuote: () -> Unit, onRevoke: () -> Unit, onReset: () -> Unit,
    onFavorite: () -> Unit
) {
    MbDialog(onDismiss = onDismiss, title = null,
        content = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                ActionChip(MbIcons.Copy, "复制", onCopy)
                ActionChip(MbIcons.Quote, "引用", onQuote)
                ActionChip(MbIcons.Star, "收藏", onFavorite)
                ActionChip(MbIcons.Undo, "撤回", onRevoke)
                ActionChip(MbIcons.Refresh, "重置", onReset)
            }
        },
        buttons = { MbTextButton("取消") { onDismiss() } }
    )
}

@Composable
private fun ActionChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 10.5.sp)
    }
}

@Composable
private fun Modifier.graphicsLayerCompat(dx: Float): Modifier =
    this.graphicsLayer { translationX = dx }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(m: ChatMessage, isGroup: Boolean, shape: com.moonbox.app.data.AvatarShape,
                       onLongPress: () -> Unit, onImageClick: (String) -> Unit = {},
                       onFileClick: (String) -> Unit = {},
                       showHeader: Boolean = true,
                       onAvatarLongPress: () -> Unit = {},
                       onSwipeQuote: () -> Unit = {}) {
    if (m.isSystem) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(m.text, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp))
        }
        return
    }
    var dragX by remember(m.id) { mutableStateOf(0f) }
    val swipeSettle by androidx.compose.animation.core.animateFloatAsState(
        targetValue = dragX,
        animationSpec = androidx.compose.animation.core.tween(170),
        label = "swipeQuote"
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromMe) Arrangement.End else Arrangement.Start) {
        if (!m.fromMe) {
            if (showHeader) {
                Box(Modifier.pointerInput(m.id) {
                    detectTapGestures(onLongPress = { onAvatarLongPress() })
                }) {
                    AvatarView(m.senderInitial.ifBlank { "?" }, 38, m.senderName.hashCode(),
                        m.senderAvatarPath, isGroup, shape)
                }
                Spacer(Modifier.width(8.dp))
            } else {
                Spacer(Modifier.width(46.dp))   // 连续消息：留出与头像等宽的空位
            }
        }
        Column(horizontalAlignment = if (m.fromMe) Alignment.End else Alignment.Start) {
            if (isGroup && !m.fromMe && showHeader) {
                Text(m.senderName, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
            }
            Column(
                Modifier.widthIn(max = 262.dp)
                    .clip(RoundedCornerShape(topStart = if (showHeader || m.fromMe) 14.dp else 4.dp,
                        topEnd = if (showHeader || !m.fromMe) 14.dp else 4.dp,
                        bottomStart = if (m.fromMe) 14.dp else 4.dp, bottomEnd = if (m.fromMe) 4.dp else 14.dp))
                    .background(if (m.fromMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .pointerInput(m.id) {
                        var acc = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { acc = 0f },
                            onDragEnd = {
                                if (acc < -70f) onSwipeQuote()
                                dragX = 0f      // 松手回弹（有动画）
                            },
                            onDragCancel = { dragX = 0f }
                        ) { _, drag ->
                            acc += drag
                            dragX = acc.coerceIn(-80f, 0f)
                        }
                    }
                    .graphicsLayerCompat(swipeSettle)
                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                if (m.quoteText.isNotBlank()) {
                    Column(Modifier.fillMaxWidth().background(
                        (if (m.fromMe) Color(0x22FFFFFF) else Color(0x11000000)),
                        RoundedCornerShape(6.dp)).padding(6.dp)) {
                        Text(m.quoteName, fontSize = 10.5.sp,
                            color = if (m.fromMe) Color(0xCCFFFFFF) else MaterialTheme.colorScheme.primary)
                        Text(m.quoteText, fontSize = 12.sp, maxLines = 1,
                            color = if (m.fromMe) Color(0xAAFFFFFF) else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(5.dp))
                }
                Text(
                    if (m.revoked) "此消息已撤回" else m.text,
                    fontSize = 14.5.sp, lineHeight = 20.sp,
                    color = when {
                        m.revoked -> if (m.fromMe) Color(0xAAFFFFFF) else MaterialTheme.colorScheme.onSurfaceVariant
                        m.fromMe -> Color.White
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                // 图片消息（AI 生成的图 / 用户发的图）：点击看大图
                if (!m.revoked && m.imagePath.isNotBlank()) {
                    val img = remember(m.imagePath) { ImageUtil.load(m.imagePath) }
                    if (img != null) {
                        Spacer(Modifier.height(if (m.text.isBlank()) 0.dp else 6.dp))
                        Image(
                            img.asImageBitmap(), contentDescription = "图片",
                            modifier = Modifier.widthIn(max = 180.dp).heightIn(max = 240.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onImageClick(m.imagePath) },
                            contentScale = ContentScale.Fit
                        )
                    }
                }
                // 文件消息
                if (!m.revoked && m.filePath.isNotBlank()) {
                    Spacer(Modifier.height(if (m.text.isBlank()) 0.dp else 6.dp))
                    Row(
                        Modifier.fillMaxWidth().widthIn(max = 220.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (m.fromMe) Color(0x22FFFFFF) else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onFileClick(m.filePath) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(MbIcons.Doc, null, Modifier.size(26.dp),
                            tint = if (m.fromMe) Color.White else MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.fileName.ifBlank { "文件" }, fontSize = 12.5.sp, maxLines = 1,
                                color = if (m.fromMe) Color.White else MaterialTheme.colorScheme.onSurface)
                            Text(m.fileSize, fontSize = 10.5.sp,
                                color = if (m.fromMe) Color(0xCCFFFFFF) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (m.fromMe) {
            Spacer(Modifier.width(8.dp))
            AvatarView("月", 38, 0, "")
        }
    }
}
