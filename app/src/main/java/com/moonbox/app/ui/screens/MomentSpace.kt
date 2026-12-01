package com.moonbox.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Moment
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView
import com.moonbox.app.util.ImageUtil

/**
 * 「TA 的空间」—— 单个 AI 角色的动态主页。
 * 头部：角色头图 + 头像 + 名字 + 签名；下方是该角色的全部动态（复用动态卡片视觉）。
 */
@Composable
fun MomentSpacePage(
    repo: Repository,
    characterId: Long,
    onBack: () -> Unit,
    onChanged: () -> Unit
) {
    var tick by remember { mutableStateOf(0) }

    val ch = remember(tick, characterId) { repo.character(characterId) }
    if (ch == null) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            DetailTopBar("TA 的空间", onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("角色不存在", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val all = remember(tick, ch.name) { repo.moments().filter { it.author == ch.name } }

    var menuFor by remember { mutableStateOf<Long?>(null) }
    var confirmFor by remember { mutableStateOf<Long?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("${ch.name} 的空间", onBack)

        LazyColumn(Modifier.fillMaxSize()) {
            // ── 头部头图 ──
            item(key = "space_header") {
                Box(Modifier.fillMaxWidth().height(170.dp)) {
                    val bgBmp = remember(ch.bgPath) { ImageUtil.load(ch.bgPath) }
                    if (bgBmp != null) {
                        Image(bgBmp.asImageBitmap(), null, Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop)
                    } else {
                        Box(Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color(0xFF2B7FFF), Color(0xFF6AA8FF)))))
                    }
                    Box(Modifier.fillMaxSize().background(Color(0x33000000)))
                    Row(
                        Modifier.align(Alignment.BottomStart).padding(16.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        AvatarView(ch.initial, 64, ch.id.toInt(), ch.avatarPath)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f).padding(bottom = 4.dp)) {
                            Text(ch.name, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (ch.signature.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(ch.signature, fontSize = 12.sp, color = Color(0xE6FFFFFF),
                                    lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // ── 统计行 ──
            item(key = "space_stats") {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("共 ${all.size} 条动态", fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            }

            // ── 动态列表 / 空态 ──
            if (all.isEmpty()) {
                item(key = "space_empty") {
                    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                        Text("TA 还没有发布过动态", fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            } else {
                items(all, key = { it.id }) { m ->
                    MomentSpaceCard(
                        repo = repo, m = m,
                        onLikeChanged = { tick++; onChanged() },
                        onCommentSent = { tick++; onChanged() },
                        onLongPress = { menuFor = m.id }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
                }
            }

            item(key = "space_bottom") { Spacer(Modifier.height(24.dp)) }
        }
    }

    // 长按菜单：删除动态
    menuFor?.let { id ->
        MbDialog(
            onDismiss = { menuFor = null },
            title = "动态操作",
            content = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    MbTextButton("删除这条动态", primary = true, danger = true) {
                        menuFor = null
                        confirmFor = id
                    }
                }
            },
            buttons = { MbTextButton("取消") { menuFor = null } }
        )
    }

    // 二次确认
    confirmFor?.let { id ->
        MbConfirmDialog(
            title = "删除动态",
            message = "删除后无法恢复，确定要删除这条动态吗？",
            confirmText = "删除",
            onDismiss = { confirmFor = null },
            onConfirm = {
                repo.deleteMoment(id)
                confirmFor = null
                tick++
                onChanged()
            }
        )
    }
}

/** 空间内单条动态卡片：无作者头像行，其余风格与动态页一致 */
@Composable
private fun MomentSpaceCard(
    repo: Repository,
    m: Moment,
    onLikeChanged: () -> Unit,
    onCommentSent: () -> Unit,
    onLongPress: () -> Unit
) {
    var liked by remember(m.id, m.liked) { mutableStateOf(m.liked) }
    var likes by remember(m.id, m.likes) { mutableStateOf(m.likes) }
    var showInput by remember(m.id) { mutableStateOf(false) }
    var text by remember(m.id) { mutableStateOf("") }
    var expand by remember(m.id) { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(m.id) { detectTapGestures(onLongPress = { onLongPress() }) }
            .padding(14.dp)
    ) {
        Text(m.time, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(m.content, fontSize = 14.5.sp, lineHeight = 21.sp)

        if (m.images.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                m.images.take(3).forEach { path ->
                    val bmp = remember(path) { ImageUtil.load(path) }
                    Box(
                        Modifier.size(96.dp).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (bmp != null) {
                            Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 点赞 / 评论
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(14.dp))
                    .clickable {
                        liked = !liked
                        likes += if (liked) 1 else -1
                        repo.toggleLike(m.id, liked)
                        onLikeChanged()
                    }
                    .background(
                        if (liked) Color(0x14FF4D4F) else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (liked) MbIcons.HeartFilled else MbIcons.Heart, null,
                    Modifier.size(16.dp),
                    tint = if (liked) Color(0xFFFF4D4F) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "$likes", fontSize = 12.5.sp,
                    color = if (liked) Color(0xFFFF4D4F) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier.clip(RoundedCornerShape(14.dp))
                    .clickable { showInput = !showInput }
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(MbIcons.Comment, null, Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(5.dp))
                Text("${m.comments}", fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 评论列表
        val cmts = remember(m.id, m.comments, m.likes) { repo.comments(m.id) }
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
                        Text("${cm.author}：", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary)
                        Text(cm.text, fontSize = 12.5.sp, lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(6.dp))
                        Text(cm.time, fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        // 评论输入行
        if (showInput) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    placeholder = { Text("写评论…", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    textStyle = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.width(6.dp))
                FilledIconButton(
                    onClick = {
                        val t = text.trim()
                        if (t.isNotBlank()) {
                            repo.addComment(m.id, t)
                            text = ""
                            showInput = false
                            onCommentSent()
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) { Icon(MbIcons.Send, "发送评论", Modifier.size(18.dp)) }
            }
        }
    }
}
