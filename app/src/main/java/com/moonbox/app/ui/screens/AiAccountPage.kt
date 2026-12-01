package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Character
import com.moonbox.app.data.ChatMessage
import com.moonbox.app.data.Conversation
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView

// ─────────────────────────────────────────────────────────────
// 视角监控 → 查看账号：强行登录某个 AI 的账号。
// 规则：只能以 TA 的身份发消息，不能修改任何设置（页面上明确写出）。
// 第一次发送前弹一次警告，本次进入页面内不再重复提醒。
// ─────────────────────────────────────────────────────────────

/** 只读提示，账号头部与对话视图都会显示。 */
private const val AI_ACCOUNT_READONLY = "只读视角 · 只能以 TA 的身份发消息，不能修改任何设置"

/** 首次发送前的警告正文。 */
private const val AI_ACCOUNT_WARN = "替 TA 发送消息可能会强行干涉 TA 的自主选择。确定要发送吗？"

/**
 * 查看某个 AI 的账号。三段结构：
 * A. 账号头部（头像 / 名字 / 只读提示 / 会话数）
 * B. 会话列表（AI 私聊 / 群聊 / 与用户私聊，标注来源）
 * C. 对话视图（点会话后在本页内整页替换列表，可替 TA 发消息）
 */
@Composable
fun AiAccountPage(
    repo: Repository,
    characterId: Long,
    onBack: () -> Unit,
    onChanged: () -> Unit
) {
    var tick by remember { mutableStateOf(0) }
    val ch = remember(characterId, tick) { repo.character(characterId) }
    val self = ch

    // 页面内部状态：当前打开的会话、输入框、首次发送警告
    var openConv by remember { mutableStateOf<Long?>(null) }
    var input by remember { mutableStateOf("") }
    var warned by remember { mutableStateOf(false) }   // 本次进入页面是否已经警告过
    var showWarn by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf("") }

    val convs = remember(tick) { repo.conversations() }
    // TA 参与的会话：AI 私聊（origin==1）在 aiA/aiB 里，群聊看群成员，用户私聊看 characterId
    val list = remember(tick) {
        convs.filter { c ->
            if (c.origin == 1) (c.aiA == characterId || c.aiB == characterId)
            else if (c.isGroup) repo.groupMembers(c.id).any { it.characterId == characterId }
            else c.characterId == characterId
        }
    }
    // 统计：AI 私聊 + 与用户私聊（没有动态 / AI 好友的接口，就不硬编）
    val convCount = remember(tick) {
        convs.count { it.origin == 1 && (it.aiA == characterId || it.aiB == characterId) } +
            convs.count { it.characterId == characterId && !it.isGroup }
    }

    /** 真正落库：以 TA 的身份发一条（fromMe=true，其他页面看起来是"用户这边"发出的）。 */
    fun push(raw: String) {
        val cid = openConv ?: return
        val c = self ?: return
        val text = raw.trim()
        if (text.isBlank()) return
        repo.addMessage(cid, true, c.name, c.initial, c.avatarPath, text)
        val peer = repo.conversation(cid)?.peerName ?: ""
        repo.logBehavior(characterId, c.name, "force_send", "用户替 TA 在「$peer」发了一条消息")
        input = ""
        tick++
        onChanged()
    }

    /** 点发送：第一次先弹警告，之后直接发。 */
    fun requestSend() {
        val text = input.trim()
        if (text.isBlank()) return
        if (!warned) {
            pending = text
            showWarn = true
        } else {
            push(text)
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("查看账号", onBack)

        if (self == null) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("账号不存在或已被删除", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (openConv == null) {
            // ── A. 账号头部（含「其他 AI 对 TA 的看法」好感卡片）──
            AiAccountHeader(repo, self, convCount, tick)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)

            // ── B. 会话列表 ──
            if (list.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("TA 还没有任何会话", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    items(list, key = { it.id }) { c ->
                        AiAccountConvRow(c) { openConv = c.id }
                    }
                }
            }
        } else {
            // ── C. 对话视图（整页替换列表）──
            AiAccountConvView(
                repo = repo,
                ch = self,
                convId = openConv ?: 0L,
                tick = tick,
                input = input,
                onInputChange = { input = it },
                onSend = { requestSend() },
                onBackList = { openConv = null; input = "" },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // 首次发送警告：同一次进入页面只弹一次
    if (showWarn) {
        MbDialog(
            onDismiss = { showWarn = false; pending = "" },
            title = "强行替 TA 发言",
            content = {
                Text(
                    AI_ACCOUNT_WARN,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            buttons = {
                MbTextButton("取消") { showWarn = false; pending = "" }
                MbTextButton("确定发送", primary = true) {
                    val text = pending
                    warned = true
                    showWarn = false
                    pending = ""
                    push(text)
                }
            }
        )
    }
}

// ── A. 账号头部 ──
@Composable
private fun AiAccountHeader(repo: Repository, ch: Character, convCount: Int, tick: Int) {
    // 单向好感：只算「other 对 ch」，不反向计算；-1 表示 other 不认识 TA
    val affRows = remember(ch.id, tick) {
        repo.characters()
            .filter { it.id != ch.id }
            .map { it to repo.aiAff(it.id, ch.id) }
    }
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarView(ch.initial, 64, ch.id.toInt(), ch.avatarPath)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    ch.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    AI_ACCOUNT_READONLY,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        // 统计小字（横排）：只保留会话数，动态 / AI 好友暂无接口
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AiAccountStat("会话", convCount)
        }
        // 其他 AI 对 TA 的单向好感（固定区域，不进 LazyColumn）
        AiAccountAffinityCard(affRows)
    }
}

/** 好感卡片最多显示多少行。 */
private const val AI_AFF_MAX_ROWS = 8

/** 好感分数对应的颜色：>=70 红，40..69 橙，<40 用 outline。 */
@Composable
private fun aiAffColor(aff: Int): Color = when {
    aff >= 70 -> Color(0xFFFF4D4F)
    aff >= 40 -> Color(0xFFFFB020)
    else -> MaterialTheme.colorScheme.outline
}

/** 好感分数对应的一句话说明。 */
private fun aiAffNote(aff: Int): String = when {
    aff >= 70 -> "很欣赏 TA"
    aff >= 40 -> "印象一般"
    else -> "不太喜欢 TA"
}

/**
 * A 区附加卡片：其他 AI 对当前账号（TA）的好感，单向，只有 other → TA。
 * 没有其他角色时不渲染；最多 8 行，超出显示「还有 N 个…」（不可点）。
 */
@Composable
private fun AiAccountAffinityCard(rows: List<Pair<Character, Int>>) {
    if (rows.isEmpty()) return
    val shown = rows.take(AI_AFF_MAX_ROWS)
    val rest = rows.size - shown.size
    Column(
        Modifier.fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
    ) {
        Text(
            "其他 AI 对 TA 的看法",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        shown.forEach { (other, aff) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarView(other.initial, 30, other.id.toInt(), other.avatarPath)
                Spacer(Modifier.width(8.dp))
                Text(
                    other.name,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                if (aff < 0) {
                    Text(
                        "不认识",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                MbIcons.HeartFilled, null, Modifier.size(12.dp),
                                tint = aiAffColor(aff)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("$aff", fontSize = 13.sp, color = aiAffColor(aff))
                        }
                        Text(
                            aiAffNote(aff),
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (rest > 0) {
            Spacer(Modifier.height(2.dp))
            Text(
                "还有 $rest 个…",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiAccountStat(label: String, value: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(
            "$value",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// ── B. 会话行 ──
@Composable
private fun AiAccountConvRow(c: Conversation, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarView(c.initial, 44, c.id.toInt(), c.avatarPath, c.isGroup)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                c.peerName,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                c.lastMessage.ifBlank { "还没有消息" },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(c.time, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            // 来源标注：AI 私聊 / 群聊 / 与用户私聊
            val label = when {
                c.origin == 1 -> "AI 私聊"
                c.isGroup -> "群聊"
                else -> "与用户私聊"
            }
            val bg = when {
                c.origin == 1 -> MaterialTheme.colorScheme.primaryContainer
                c.isGroup -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val fg = when {
                c.origin == 1 -> MaterialTheme.colorScheme.onPrimaryContainer
                c.isGroup -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Box(
                Modifier.clip(RoundedCornerShape(4.dp)).background(bg)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(label, fontSize = 9.5.sp, color = fg)
            }
        }
    }
    HorizontalDivider(
        Modifier.padding(start = 69.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.6.dp
    )
}

// ── C. 对话视图 ──
@Composable
private fun AiAccountConvView(
    repo: Repository,
    ch: Character,
    convId: Long,
    tick: Int,
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onBackList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val conv = remember(convId, tick) { repo.conversation(convId) }
    val messages = remember(convId, tick) { repo.messages(convId) }
    val listState = rememberLazyListState()

    LaunchedEffect(convId, messages.size) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }

    Column(modifier.fillMaxWidth()) {
        // 返回会话列表 + 对方名字
        Row(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onBackList)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                MbIcons.ArrowBack, "返回会话列表", Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(6.dp))
            Text("返回会话列表", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.weight(1f))
            Text(
                conv?.peerName ?: "会话",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp)
            )
        }
        Text(
            AI_ACCOUNT_READONLY,
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            items(messages, key = { it.id }) { m -> AiAccountBubble(m, ch) }
            item { Spacer(Modifier.height(6.dp)) }
        }

        // 输入栏：只能以 TA 的身份发消息
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("以 ${ch.name} 的身份发消息…", fontSize = 14.sp) },
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(onClick = onSend, modifier = Modifier.size(44.dp)) {
                    Icon(MbIcons.Send, "发送", Modifier.size(20.dp))
                }
            }
        }
    }
}

/**
 * 简化版气泡：系统消息居中灰字。
 * 这是「以该 AI 为视角」的界面，左右方向按发送者判断，不按 fromMe：
 * 该 AI 自己发的（senderName == ch.name，无论是否替发）靠右 primary 气泡 + onPrimary 字；
 * 其他所有消息（用户发的、别的 AI 发的）靠左 surface 灰气泡。
 * 替 TA 发的（fromMe == true 且 senderName == ch.name）同样在右侧，并保留右下角 10sp「替发」小标。
 */
@Composable
private fun AiAccountBubble(m: ChatMessage, ch: Character) {
    if (m.isSystem) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                m.text,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        return
    }

    // 是否「该 AI 自己发的」：用 senderName 判断最稳（替发时 fromMe=true 但 senderName 也是 TA）
    val mine = !m.isSystem && m.senderName == ch.name
    // 替发：数据库里 fromMe=true，且确实是 TA 发的
    val forced = mine && m.fromMe
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!mine) {
            AvatarView(
                m.senderInitial.ifBlank { "?" }, 34,
                m.senderName.hashCode(), m.senderAvatarPath
            )
            Spacer(Modifier.width(7.dp))
        }
        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 250.dp)
        ) {
            if (!mine && m.senderName.isNotBlank()) {
                Text(
                    m.senderName,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }
            Column(
                Modifier
                    .clip(
                        RoundedCornerShape(
                            topStart = 14.dp, topEnd = 14.dp,
                            bottomStart = if (mine) 14.dp else 4.dp,
                            bottomEnd = if (mine) 4.dp else 14.dp
                        )
                    )
                    .background(
                        if (mine) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (m.quoteText.isNotBlank()) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(
                                if (mine) Color(0x22FFFFFF) else Color(0x11000000),
                                RoundedCornerShape(6.dp)
                            )
                            .padding(6.dp)
                    ) {
                        Text(
                            m.quoteName,
                            fontSize = 10.5.sp,
                            color = if (mine) Color(0xCCFFFFFF) else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            m.quoteText,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (mine) Color(0xAAFFFFFF) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                }
                Text(
                    when {
                        m.revoked -> "此消息已撤回"
                        m.text.isBlank() && m.imagePath.isNotBlank() -> "［图片］"
                        else -> m.text
                    },
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    color = when {
                        m.revoked && mine -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f)
                        m.revoked -> MaterialTheme.colorScheme.onSurfaceVariant
                        mine -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                if (forced) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "替发",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}
