package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.AiBehavior
import com.moonbox.app.data.Character
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* ───────────────────────── 行为映射 ───────────────────────── */

/** kind -> 中文措辞 */
private fun monitorKindLabel(kind: String): String = when (kind) {
    "view_moment" -> "看了动态"
    "like_moment" -> "点赞了动态"
    "comment_moment" -> "评论了动态"
    "publish_moment" -> "发布了动态"
    "add_friend" -> "添加了 AI 好友"
    "remove_friend" -> "删除了 AI 好友"
    "create_group" -> "建了一个群"
    "invite_group" -> "拉了 AI 进群"
    "dm_ai" -> "私聊了其他 AI"
    else -> "有一个动作：$kind"
}

/** kind -> 图标 */
private fun monitorKindIcon(kind: String): ImageVector = when (kind) {
    "view_moment" -> MbIcons.Compass
    "like_moment" -> MbIcons.HeartFilled
    "comment_moment" -> MbIcons.Comment
    "publish_moment" -> MbIcons.Camera
    "add_friend" -> MbIcons.GroupAdd
    "remove_friend" -> MbIcons.Trash
    "create_group" -> MbIcons.Contacts
    "invite_group" -> MbIcons.Plus
    "dm_ai" -> MbIcons.Chat
    else -> MbIcons.Shape
}

/** 时间戳格式化：MM-dd HH:mm */
private fun monitorTime(ts: Long): String {
    if (ts <= 0L) return ""
    return try {
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))
    } catch (e: Exception) {
        ""
    }
}

/* ───────────────────────── 页面 ───────────────────────── */

/**
 * 视角监控：看 AI 在用户看不见的地方做了什么（只记录，不干扰聊天）。
 * 数据来自 repo.behaviors() / repo.pinnedAi() / repo.character() / repo.autonomyEnabled()。
 */
@Composable
fun MonitorPage(repo: Repository, onBack: () -> Unit, onOpenAccount: (Long) -> Unit) {
    var tick by remember { mutableStateOf(0) }
    var tab by remember { mutableStateOf(0) }        // 0 = 行为监控（页面内切换，无弹窗）
    var filter by remember { mutableStateOf(0) }     // 0 = 全部 AI，1 = 置顶 AI
    var showPicker by remember { mutableStateOf(false) }

    val pinned = remember(tick) { repo.pinnedAi() }
    val pinnedIds = remember(pinned) { pinned.map { it.id }.toSet() }
    val autoOn = remember(tick) { repo.autonomyEnabled() }
    val allBehaviors = remember(tick) { repo.behaviors(null) }

    val shown: List<AiBehavior> =
        if (filter == 1) allBehaviors.filter { it.actorId in pinnedIds } else allBehaviors

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            DetailTopBar("视角监控", onBack)

            // 左上角刷新按钮：放在标题栏下方独立一行，不遮挡说明卡和列表
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { tick++ },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(MbIcons.Refresh, "刷新", Modifier.size(17.dp), tint = Color.White)
                }
            }

            // 说明卡
            Box(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    "这里能看到 AI 在你看不见的地方做了什么。行为只记录，不影响正常聊天。",
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 两个入口卡片
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MonitorEntryCard(
                    modifier = Modifier.weight(1f),
                    icon = MbIcons.EyeOff,
                    title = "行为监控",
                    subtitle = "AI 的每次动作",
                    selected = tab == 0
                ) { tab = 0 }
                MonitorEntryCard(
                    modifier = Modifier.weight(1f),
                    icon = MbIcons.Person,
                    title = "查看账号",
                    subtitle = "置顶 AI 的主页",
                    selected = false
                ) { showPicker = true }
            }

            Spacer(Modifier.height(12.dp))

            // 筛选 chip
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonitorChip("全部 AI", filter == 0) { filter = 0 }
                MonitorChip("置顶 AI", filter == 1) { filter = 1 }
                Spacer(Modifier.weight(1f))
                Text(
                    "共 ${shown.size} 条",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))

            // 主体
            when {
                shown.isEmpty() -> MonitorEmpty(
                    modifier = Modifier.weight(1f),
                    text = when {
                        filter == 1 && pinned.isEmpty() -> "还没有置顶的 AI。去「好友」页置顶一个再来看。"
                        filter == 1 -> "选中的置顶 AI 还没有任何行为记录。"
                        else -> "还没有任何行为记录"
                    },
                    showAutoHint = !autoOn
                )
                else -> LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(shown, key = { it.id }) { b ->
                        MonitorBehaviorRow(repo, b)
                    }
                }
            }
        }
    }

    // 「查看账号」弹窗：列出全部 AI（置顶的排前面）
    if (showPicker) {
        val all = remember(tick) { repo.characters() }
        MbDialog(
            onDismiss = { showPicker = false },
            title = "查看账号",
            content = {
                if (all.isEmpty()) {
                    Text("还没有 AI 角色。", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("选择要登录的 AI 账号（置顶的排在前面）",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 340.dp)) {
                        items(all.sortedByDescending { it.isStarred }, key = { it.id }) { c ->
                            MonitorAccountRow(c) {
                                showPicker = false
                                onOpenAccount(c.id)
                            }
                        }
                    }
                }
            },
            buttons = { MbTextButton("关闭") { showPicker = false } }
        )
    }
}

/* ───────────────────────── 组件 ───────────────────────── */

@Composable
private fun MonitorEntryCard(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, null, Modifier.size(18.dp),
                tint = if (selected) Color.White else MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle, fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Spacer(Modifier.width(4.dp))
            Icon(MbIcons.Check, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MonitorChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text, fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MonitorBehaviorRow(repo: Repository, b: AiBehavior) {
    val ch = remember(b.actorId) { repo.character(b.actorId) }
    val initial = remember(b.actorId, b.actorName) {
        val i = ch?.initial.orEmpty()
        if (i.isNotBlank()) i else b.actorName.take(1).ifBlank { "?" }
    }
    val avatarPath = remember(b.actorId) { ch?.avatarPath.orEmpty() }
    val timeText = remember(b.ts) { monitorTime(b.ts) }
    val label = remember(b.kind) { monitorKindLabel(b.kind) }
    val icon = remember(b.kind) { monitorKindIcon(b.kind) }

    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        AvatarView(initial, 38, b.actorId.toInt(), avatarPath)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    b.actorName, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    timeText, fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    icon, null,
                    Modifier.padding(top = 2.dp).size(13.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (b.detail.isBlank()) label else "$label · ${b.detail}",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
    HorizontalDivider(
        Modifier.padding(start = 62.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.6.dp
    )
}

@Composable
private fun MonitorAccountRow(c: Character, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarView(c.initial, 38, c.id.toInt(), c.avatarPath)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                c.name, fontSize = 14.5.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (c.relationship.isNotBlank()) {
                Text(
                    c.relationship, fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            MbIcons.ChevronRight, null, Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MonitorEmpty(modifier: Modifier, text: String, showAutoHint: Boolean) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text, fontSize = 13.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 30.dp)
            )
            if (showAutoHint) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "（自主性总开关当前是关闭的）",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
