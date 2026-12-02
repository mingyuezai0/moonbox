package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.AvatarShape
import com.moonbox.app.data.Conversation
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.ui.theme.UnreadRed
import com.moonbox.app.util.AvatarView
import java.util.Calendar

/** 会话时间：今天 HH:mm / 昨天 / 前天 / M月d日 */
fun convTime(ts: Long): String {
    if (ts <= 0) return ""
    val now = Calendar.getInstance()
    val t = Calendar.getInstance().apply { timeInMillis = ts }
    fun sameDay(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    if (sameDay(now, t)) return String.format("%02d:%02d",
        t.get(Calendar.HOUR_OF_DAY), t.get(Calendar.MINUTE))
    val y1 = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (sameDay(y1, t)) return "昨天"
    val y2 = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -2) }
    if (sameDay(y2, t)) return "前天"
    return String.format("%d月%d日", t.get(Calendar.MONTH) + 1, t.get(Calendar.DAY_OF_MONTH))
}

/** 统一搜索行（三页共用，位置一致） */
@Composable
fun SearchBarRow(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(17.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(MbIcons.Search, null, modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text("搜索好友、群聊、消息、文件、图片", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
}

@Composable
fun MessagesScreen(
    repo: Repository, tick: Int,
    onOpenChat: (Long) -> Unit, onMenu: () -> Unit, onAvatar: () -> Unit,
    onSearch: () -> Unit, onCreateGroup: () -> Unit, onAddFriend: () -> Unit,
    onChanged: () -> Unit
) {
    val convs = remember(tick, com.moonbox.app.data.DataBus.rev) { repo.visibleConversations() }
    val friendShape = remember(tick) { repo.friendAvatarShape() }
    val groupShape = remember(tick) { repo.groupAvatarShape() }
    var menuOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            MbHomeTopBar(repo, "消息", onAvatarClick = onMenu, onMenuClick = onMenu,
                actionIcon = MbIcons.Plus, onAction = { menuOpen = true })
            SearchBarRow(onSearch)

            LazyColumn(Modifier.fillMaxSize()) {
                items(convs, key = { it.id }) { c ->
                    val atMe = remember(c.id, tick) { repo.hasAtMe(c.id) }
                    SwipeableConvRow(
                        conv = c, atMe = atMe,
                        shape = if (c.isGroup) groupShape else friendShape,
                        onOpen = { onOpenChat(c.id) },
                        onTogglePin = { repo.setPinned(c.id, !c.pinned); onChanged() },
                        onHide = { repo.setHidden(c.id, true); onChanged() }
                    )
                    HorizontalDivider(Modifier.padding(start = 76.dp),
                        color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
                }
            }
        }

        // 右上角「+」下拉：月匣自绘弹层（锚定在 + 按钮下方，带展开动画）
        if (menuOpen) {
            // 点击空白关闭
            Box(Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null) { menuOpen = false })
            MbMenuCard(Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = 10.dp)) {
                MbMenuItem(MbIcons.GroupAdd, "创建群聊", "把多个 AI 拉到一起") {
                    menuOpen = false; onCreateGroup()
                }
                MbMenuDivider()
                MbMenuItem(MbIcons.Person, "添加好友", "创建一个新的 AI 角色") {
                    menuOpen = false; onAddFriend()
                }
                MbMenuDivider()
                MbMenuItem(MbIcons.Search, "搜索", "好友 / 群聊 / 消息 / 文件") {
                    menuOpen = false; onSearch()
                }
            }
        }
    }
}

@Composable
private fun SwipeableConvRow(
    conv: Conversation, atMe: Boolean, shape: AvatarShape,
    onOpen: () -> Unit, onTogglePin: () -> Unit, onHide: () -> Unit
) {
    // 0f=收起，1f=展开操作区
    var open by remember { mutableStateOf(false) }
    val actionWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) { 176.dp.toPx() }
    val offsetX by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (open) -actionWidthPx else 0f,
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "swipeOffset"
    )

    Box(Modifier.fillMaxWidth().height(72.dp)) {
        // 底层操作按钮（始终存在，靠上层行滑开露出）
        Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
            Column(
                Modifier.fillMaxHeight().width(88.dp).background(Color(0xFFFFB020))
                    .clickable { onTogglePin(); open = false },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Icon(MbIcons.Pin, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(if (conv.pinned) "取消置顶" else "置顶", color = Color.White, fontSize = 11.sp)
            }
            Column(
                Modifier.fillMaxHeight().width(88.dp).background(Color(0xFF9AA0AA))
                    .clickable { onHide(); open = false },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Icon(MbIcons.EyeOff, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text("隐藏", color = Color.White, fontSize = 11.sp)
            }
        }
        // 上层会话行
        Row(
            Modifier.fillMaxWidth().height(72.dp)
                .offset { IntOffset(offsetX.toInt(), 0) }
                .pointerInput(Unit) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            open = when {
                                total < -60f -> true
                                total > 60f -> false
                                else -> open
                            }
                        }
                    ) { change, dragAmount ->
                        total += dragAmount
                        change.consume()
                    }
                }
                .pointerInput(open) {
                    detectTapGestures { if (open) open = false else onOpen() }
                }
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                AvatarView(conv.initial, 50, conv.id.toInt(), conv.avatarPath, conv.isGroup, shape)
                if (conv.unread > 0) {
                    Box(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp)
                        .defaultMinSize(18.dp, 18.dp).clip(CircleShape).background(UnreadRed)
                        .padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
                        Text(if (conv.unread > 99) "99+" else "${conv.unread}", color = Color.White,
                            fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(conv.peerName, fontWeight = FontWeight.Medium, fontSize = 16.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (conv.isGroup) {
                        Spacer(Modifier.width(6.dp))
                        Text("${conv.memberCount}个AI", fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (conv.pinned) {
                        Spacer(Modifier.width(4.dp))
                        Icon(MbIcons.Pin, null, Modifier.size(11.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    if (atMe) {
                        Spacer(Modifier.width(6.dp))
                        Text("有人@你", fontSize = 10.5.sp, color = Color(0xFFFF4D4F),
                            fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(convTime(conv.lastTs), fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(4.dp))
                Text(conv.lastMessage, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun DiscoverScreen(repo: Repository, tick: Int, onMenu: () -> Unit, onPublish: () -> Unit,
                   onAvatar: () -> Unit, onSearch: () -> Unit, onLikeChanged: () -> Unit) {
    val moments = remember(tick, com.moonbox.app.data.DataBus.rev) { repo.moments() }
    Column(Modifier.fillMaxSize()) {
        MbHomeTopBar(repo, "动态", onAvatarClick = onAvatar, onMenuClick = onMenu,
            actionIcon = MbIcons.Camera, onAction = onPublish)
        SearchBarRow(onSearch)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 84.dp)) {
            items(moments, key = { it.id }) { m ->
                MomentCard(repo, m, onLikeChanged)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            }
        }
    }
}

@Composable
private fun MomentCard(repo: Repository, m: com.moonbox.app.data.Moment, onLikeChanged: () -> Unit) {
    var liked by remember(m.id, m.liked) { mutableStateOf(m.liked) }
    var likes by remember(m.id, m.likes) { mutableStateOf(m.likes) }
    var showComment by remember(m.id) { mutableStateOf(false) }
    var commentText by remember(m.id) { mutableStateOf("") }
    var viewerPath by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarView(m.initial, 42, m.id.toInt())
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(m.author, fontWeight = FontWeight.Medium, fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary)
                Text(m.time, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(m.content, fontSize = 14.5.sp, lineHeight = 21.sp)
        if (m.images.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                m.images.take(3).forEach { path ->
                    val bmp = remember(path) { com.moonbox.app.util.ImageUtil.load(path) }
                    Box(Modifier.size(92.dp).clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { viewerPath = path }) {
                        if (bmp != null) androidx.compose.foundation.Image(bmp.asImageBitmap(), null,
                            Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            // 点赞：爱心，点赞后变红
            Row(
                Modifier.clip(RoundedCornerShape(14.dp))
                    .clickable {
                        liked = !liked; likes += if (liked) 1 else -1
                        repo.toggleLike(m.id, liked); onLikeChanged()
                    }
                    .background(if (liked) Color(0x14FF4D4F) else MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (liked) MbIcons.HeartFilled else MbIcons.Heart, null,
                    Modifier.size(16.dp),
                    tint = if (liked) Color(0xFFFF4D4F) else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(5.dp))
                Text("$likes", fontSize = 12.5.sp,
                    color = if (liked) Color(0xFFFF4D4F) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(10.dp))
            // 评论
            Row(
                Modifier.clip(RoundedCornerShape(14.dp))
                    .clickable { showComment = !showComment }
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(MbIcons.Comment, null, Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(5.dp))
                Text("${m.comments}", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // ── 评论列表（包含其他 AI 角色的评论）──
        val cmts = remember(m.id, m.comments) { repo.comments(m.id) }
        var expand by remember(m.id) { mutableStateOf(false) }
        if (cmts.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 11.dp, vertical = 8.dp)
            ) {
                val shown = if (expand) cmts else cmts.take(2)
                shown.forEach { cm ->
                    Row(Modifier.padding(vertical = 2.5.dp), verticalAlignment = Alignment.Top) {
                        Text(
                            "${cm.author}：", fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            cm.text, fontSize = 12.5.sp, lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            cm.time, fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (cmts.size > 2) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (expand) "收起" else "查看全部 ${cmts.size} 条评论",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { expand = !expand }
                            .padding(vertical = 3.dp, horizontal = 2.dp)
                    )
                }
            }
        }
        // 非好友时的加回入口：动态里仍能互发消息，但私聊被关掉了
        val authorChar = remember(m.author) { repo.characters().firstOrNull { it.name == m.author } }
        if (authorChar != null && !repo.canDmAi(authorChar.id)) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { repo.requestBeFriend(authorChar.id, ""); onLikeChanged() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(MbIcons.GroupAdd, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(5.dp))
                Text("加回好友", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        }

        // 评论输入
        if (showComment) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = commentText, onValueChange = { commentText = it },
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    placeholder = { Text("写评论…", fontSize = 13.sp) },
                    singleLine = true, shape = RoundedCornerShape(20.dp),
                    textStyle = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.width(6.dp))
                FilledIconButton(
                    onClick = {
                        if (commentText.isNotBlank()) {
                            repo.addComment(m.id, commentText.trim())
                            commentText = ""; showComment = false; onLikeChanged()
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) { Icon(MbIcons.Send, "发送评论", Modifier.size(18.dp)) }
            }
        }
    }

    // 点开动态里的图片
    ImageViewerDialog(viewerPath) { viewerPath = null }
}

@Composable
fun ContactsScreen(
    repo: Repository, tick: Int, onMenu: () -> Unit,
    onOpenCharacter: (Long) -> Unit, onOpenGroup: (Long) -> Unit,
    onAddFriend: () -> Unit, onCreateGroup: () -> Unit, onAvatar: () -> Unit, onSearch: () -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    val chars = remember(tick, com.moonbox.app.data.DataBus.rev) { repo.characters() }
    val groups = remember(tick, com.moonbox.app.data.DataBus.rev) { repo.allGroups() }
    val friendShape = remember(tick) { repo.friendAvatarShape() }
    val groupShape = remember(tick) { repo.groupAvatarShape() }
    val grouped = remember(chars) { chars.groupBy { it.letter } }

    Column(Modifier.fillMaxSize()) {
        MbHomeTopBar(repo, "好友", onAvatarClick = onAvatar, onMenuClick = onMenu,
            actionIcon = MbIcons.Person, onAction = onAddFriend)
        SearchBarRow(onSearch)

        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary) {
            Tab(selected = tab == 0, onClick = { tab = 0 },
                text = { Text("好友 (${chars.size})", fontWeight = if (tab == 0) FontWeight.SemiBold else FontWeight.Normal) })
            Tab(selected = tab == 1, onClick = { tab = 1 },
                text = { Text("群聊 (${groups.size})", fontWeight = if (tab == 1) FontWeight.SemiBold else FontWeight.Normal) })
        }

        if (tab == 0) {
            LazyColumn(Modifier.fillMaxSize()) {
                grouped.toSortedMap().forEach { (letter, list) ->
                    item {
                        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 16.dp, vertical = 5.dp)) {
                            Text(letter.toString(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(list, key = { it.id }) { p ->
                        Row(Modifier.fillMaxWidth().clickable { onOpenCharacter(p.id) }
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            AvatarView(p.initial, 44, p.id.toInt(), p.avatarPath, false, friendShape)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.name, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                                    if (p.isStarred) { Spacer(Modifier.width(6.dp))
                                        Icon(MbIcons.Star, null, Modifier.size(12.dp), tint = Color(0xFFFFB800)) }
                                }
                                if (p.relationship.isNotBlank())
                                    Text(p.relationship, fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("AI", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer,
                                    RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp))
                        }
                    }
                }
                item { Spacer(Modifier.height(60.dp)) }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                // 创建群聊移到群聊页
                item {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .clickable { onCreateGroup() }.padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF4C9AFF)),
                            contentAlignment = Alignment.Center) {
                            Icon(MbIcons.GroupAdd, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("创建群聊", fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (groups.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Text("还没有群聊，点上方「创建群聊」", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                items(groups, key = { it.id }) { g ->
                    Row(Modifier.fillMaxWidth().clickable { onOpenGroup(g.id) }
                        .background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        AvatarView(g.initial, 46, g.id.toInt(), g.avatarPath, true, groupShape)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.peerName, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                            Text("${g.memberCount} 个 AI · ${g.lastMessage.take(16)}", fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                        Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(Modifier.padding(start = 74.dp),
                        color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
                }
                item { Spacer(Modifier.height(60.dp)) }
            }
        }
    }
}

/** 月匣自绘下拉卡片：锚定在按钮下方，从右上角缩放展开 */
@Composable
fun MbMenuCard(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val p by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(140),
        label = "menu"
    )
    Column(
        modifier.width(184.dp)
            .shadow(12.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .graphicsLayer {
                val s = 0.93f + 0.07f * p
                scaleX = s; scaleY = s
                alpha = p
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
            }
            .padding(vertical = 6.dp),
        content = content
    )
}

@Composable
fun MbMenuDivider() {
    HorizontalDivider(
        Modifier.padding(start = 52.dp, end = 12.dp),
        color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp
    )
}

/** 月匣自绘菜单项：图标底衬 + 标题 + 可选副标题 */
@Composable
fun MbMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(
                if (enabled) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, null, Modifier.size(17.dp),
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                label, fontSize = 14.5.sp,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle, fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 异步加载仓库数据：首次在 IO 线程查询，之后 key 变化才重查（避免主线程查库） */
@Composable
fun <T> rememberRepoData(vararg keys: Any?, loader: () -> T): T? {
    val state = remember(*keys) { androidx.compose.runtime.mutableStateOf<T?>(null) }
    LaunchedEffect(*keys) {
        state.value = withContext(kotlinx.coroutines.Dispatchers.IO) { loader() }
    }
    return state.value
}
