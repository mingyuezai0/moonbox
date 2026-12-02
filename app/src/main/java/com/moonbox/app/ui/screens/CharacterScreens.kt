package com.moonbox.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.AvatarShape
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView
import com.moonbox.app.util.ImageUtil

/** 角色主页：只显示 头像/名字/主页背景/签名/TA的动态/主页留言(占位)；人设等移到右上「更多」 */
@Composable
fun CharacterDetailScreen(
    repo: Repository, characterId: Long, tick: Int,
    onBack: () -> Unit, onSettings: () -> Unit, onChat: (Long) -> Unit, onChanged: () -> Unit,
    onOpenMoments: () -> Unit = {},
    onOpenMore: () -> Unit = {}
) {
    val chNow = remember(characterId, tick) { repo.character(characterId) }
    LaunchedEffect(chNow) { if (chNow == null) onBack() }
    val ch = chNow ?: run {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    val shape = remember(tick) { repo.friendAvatarShape() }
    val bg = remember(ch.bgPath) { ImageUtil.load(ch.bgPath) }
    var showInfo by remember { mutableStateOf(false) }
    val moments = remember(tick) { repo.moments().filter { it.author == ch.name } }
    val ctx = LocalContext.current
    var editingBmp by remember { mutableStateOf<Bitmap?>(null) }
    var editingTarget by remember { mutableStateOf("bg") }
    var showExport by remember { mutableStateOf(false) }
    var exportMsg by remember { mutableStateOf<String?>(null) }

    fun onPicked(uri: android.net.Uri?, target: String) {
        uri ?: return
        val b = ImageUtil.loadFromUri(ctx, uri) ?: return
        editingTarget = target
        editingBmp = b
    }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { onPicked(it, "bg") }
    val pickChatBg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { onPicked(it, "chatbg") }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // 主页背景头图
            Box(Modifier.fillMaxWidth().height(230.dp)) {
                if (bg != null) Image(bg.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Box(Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0xFF2B7FFF), Color(0xFF6AA8FF)))))
                Box(Modifier.fillMaxSize().background(Color(0x33000000)))
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(MbIcons.ArrowBack, "返回", tint = Color.White) }
                    Spacer(Modifier.weight(1f))
                    // 右上三个点：显示人设/记忆/关键词/关系
                    IconButton(onClick = onOpenMore) { Icon(MbIcons.More, "更多", tint = Color.White) }
                }
                Row(Modifier.align(Alignment.BottomStart).padding(20.dp), verticalAlignment = Alignment.Bottom) {
                    AvatarView(ch.initial, 76, ch.id.toInt(), ch.avatarPath, false, shape)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.padding(bottom = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ch.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            if (ch.isStarred) {
                                Spacer(Modifier.width(6.dp))
                                Icon(MbIcons.Star, "特别关注", Modifier.size(18.dp), tint = Color(0xFFFFC53D))
                            }
                        }
                        if (ch.signature.isNotBlank())
                            Text(ch.signature, fontSize = 12.5.sp, color = Color(0xE6FFFFFF), maxLines = 2)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            // TA 的动态：主页只显示最新一条，点进去看全部
            SectionCard("TA 的动态") {
                if (moments.isEmpty()) {
                    Text("TA 还没有发布动态", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val m = moments.first()
                    Row(Modifier.fillMaxWidth().clickable { onOpenMoments() }.padding(vertical = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(m.content, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3)
                            Text(m.time, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (m.images.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        val bmp = remember(m.images.first()) { ImageUtil.load(m.images.first()) }
                        Box(Modifier.size(96.dp).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant).clickable { onOpenMoments() }) {
                            if (bmp != null) Image(bmp.asImageBitmap(), null,
                                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().clickable { onOpenMoments() }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("查看全部 ${moments.size} 条动态", fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        Icon(MbIcons.ChevronRight, null, Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            // 主页留言（占位）
            SectionCard("主页留言") {
                Text("留言功能开发中，敬请期待～", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(90.dp))
        }

        // 底部：聊天 / 编辑
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp).navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onSettings, modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(24.dp)) {
                Icon(MbIcons.Settings, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp)); Text("编辑")
            }
            Button(onClick = { onChat(repo.openOrCreateChat(ch)); onChanged() },
                modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(24.dp)) {
                Icon(MbIcons.Chat, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp)); Text("和 ${ch.name} 聊天")
            }
        }
    }

    // 右上三个点：主页背景 / 聊天背景 / 角色设置
    if (showInfo) {
        MbDialog(onDismiss = { showInfo = false }, title = "更多",
            content = {
                CharMenuRow("主页背景", if (ch.bgPath.isBlank()) "未设置" else "已设置") {
                    showInfo = false; pickBg.launch("image/*")
                }
                CharMenuRow("聊天背景", if (ch.chatBgPath.isBlank()) "未设置" else "已设置") {
                    showInfo = false; pickChatBg.launch("image/*")
                }
                CharMenuRow("导出角色卡", "md / txt / json / 酒馆 PNG") {
                    showInfo = false; showExport = true
                }
            },
            buttons = { MbTextButton("关闭") { showInfo = false } })
    }

    // 导出角色卡
    if (showExport) {
        MbDialog(onDismiss = { showExport = false }, title = "导出角色卡",
            content = {
                Text("选择格式。酒馆 PNG 可以直接被 SillyTavern 等工具读取。",
                    fontSize = 12.5.sp, lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                com.moonbox.app.util.CharacterCard.Format.values().forEach { f ->
                    CharMenuRow(f.label, ".${f.ext}") {
                        val p = com.moonbox.app.util.CharacterCard.export(ctx, repo, characterId, f)
                        exportMsg = if (p != null) "已导出：$p" else "导出失败"
                    }
                }
                exportMsg?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            },
            buttons = { MbTextButton("关闭") { showExport = false; exportMsg = null } })
    }

    editingBmp?.let { bmp ->
        ImageEditDialog(bmp,
            aspect = if (editingTarget == "bg") 16f / 9f else 9f / 16f,
            onDismiss = { editingBmp = null },
            onDone = { cropped ->
                val p = ImageUtil.saveEdited(ctx, cropped, "${editingTarget}_${ch.id}")
                if (p != null) {
                    val n = if (editingTarget == "bg") ch.copy(bgPath = p) else ch.copy(chatBgPath = p)
                    repo.updateCharacter(n); onChanged()
                }
                editingBmp = null
            })
    }
}

/** 好友主页「三个点」的独立页面：背景 / 导出角色卡 / 特别关注 */
@Composable
fun CharacterMorePage(repo: Repository, characterId: Long, onBack: () -> Unit, onChanged: () -> Unit) {
    val chNow = remember(characterId) { repo.character(characterId) }
    LaunchedEffect(chNow) { if (chNow == null) onBack() }
    val ch = chNow ?: run {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    val ctx = LocalContext.current
    var editingBmp by remember { mutableStateOf<Bitmap?>(null) }
    var editingTarget by remember { mutableStateOf("bg") }
    var showExport by remember { mutableStateOf(false) }
    var exportMsg by remember { mutableStateOf<String?>(null) }
    var starred by remember { mutableStateOf(ch.isStarred) }

    fun onPicked(uri: android.net.Uri?, target: String) {
        uri ?: return
        val b = ImageUtil.loadFromUri(ctx, uri) ?: return
        editingTarget = target
        editingBmp = b
    }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { onPicked(it, "bg") }
    val pickChatBg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { onPicked(it, "chatbg") }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("更多", onBack)
        Spacer(Modifier.height(6.dp))
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
            CharMenuRow("主页背景", if (ch.bgPath.isBlank()) "未设置" else "已设置") { pickBg.launch("image/*") }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            CharMenuRow("聊天背景", if (ch.chatBgPath.isBlank()) "未设置" else "已设置") { pickChatBg.launch("image/*") }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            CharMenuRow("特别关注", if (starred) "已关注 · 名字后显示星标" else "未关注") {
                starred = !starred
                repo.setStarred(characterId, starred)
                onChanged()
            }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            CharMenuRow("导出角色卡", "md / txt / json / 酒馆 PNG") { showExport = true }
        }
    }

    if (showExport) {
        MbDialog(onDismiss = { showExport = false }, title = "导出角色卡",
            content = {
                Text("选择格式。酒馆 PNG 可以直接被 SillyTavern 等工具读取。",
                    fontSize = 12.5.sp, lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                com.moonbox.app.util.CharacterCard.Format.values().forEach { f ->
                    CharMenuRow(f.label, ".${f.ext}") {
                        val p = com.moonbox.app.util.CharacterCard.export(ctx, repo, characterId, f)
                        exportMsg = if (p != null) "已导出：$p" else "导出失败"
                    }
                }
                exportMsg?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            },
            buttons = { MbTextButton("关闭") { showExport = false; exportMsg = null } })
    }

    editingBmp?.let { bmp ->
        ImageEditDialog(bmp,
            aspect = if (editingTarget == "bg") 16f / 9f else 9f / 16f,
            onDismiss = { editingBmp = null },
            onDone = { cropped ->
                val p = ImageUtil.saveEdited(ctx, cropped, "${editingTarget}_${ch.id}")
                if (p != null) {
                    val n = if (editingTarget == "bg") ch.copy(bgPath = p) else ch.copy(chatBgPath = p)
                    repo.updateCharacter(n); onChanged()
                }
                editingBmp = null
            })
    }
}

@Composable
private fun CharMenuRow(title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.5.sp)
            if (sub.isNotBlank())
                Text(sub, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Icon(MbIcons.ChevronRight, null, Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        content()
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(Modifier.padding(bottom = 12.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(3.dp))
        Text(value.ifBlank { "未设置" }, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** 角色编辑 */
@Composable
fun CharacterSettingsScreen(
    repo: Repository, characterId: Long, tick: Int, onBack: () -> Unit, onChanged: () -> Unit,
    onOpenPersona: () -> Unit = {},
    onOpenMemory: () -> Unit = {},
    onOpenKeywords: () -> Unit = {},
    onOpenRelations: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenCharacterModel: () -> Unit = {},
    onOpenAutonomy: () -> Unit = {}
) {
    val chNow = remember(characterId, tick) { repo.character(characterId) }
    LaunchedEffect(chNow) { if (chNow == null) onBack() }
    val ch = chNow ?: run {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    val shape = remember(tick) { repo.friendAvatarShape() }
    val memCount = remember(characterId, tick) { repo.memories(characterId, false).size }
    val kwCount = remember(characterId, tick) { repo.keywords(characterId, false).size }
    val ctx = LocalContext.current
    var editField by remember { mutableStateOf<String?>(null) }
    var editingBmp by remember { mutableStateOf<Bitmap?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showGenPerm by remember { mutableStateOf(false) }
    var showRel by remember { mutableStateOf(false) }
    var showAutoModel by remember { mutableStateOf(false) }

    // 主页背景 / 聊天背景 已移到好友主页右上角三个点里，这里只处理头像
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val bmp = ImageUtil.loadFromUri(ctx, it)
            if (bmp != null) editingBmp = bmp
        }
    }
    val lookCount = remember(characterId, tick) { repo.appearance(characterId).size }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("角色设置", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .clickable { pickAvatar.launch("image/*") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                AvatarView(ch.initial, 64, ch.id.toInt(), ch.avatarPath, false, shape)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("头像", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text("点击更换（可旋转/缩放/裁切）", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            EditRow("名字", ch.name) { editField = "name" }
            EditRow("对你的称呼", ch.alias.ifBlank { repo.nickname() }) { editField = "alias" }
            Spacer(Modifier.height(8.dp))
            EditRow("签名", ch.signature.ifBlank { "未设置（AI 会自己改）" }) { editField = "signature" }
            EditRow("人设", if (ch.persona.isBlank()) "未设置" else "点击查看与编辑") { onOpenPersona() }
            EditRow("记忆", "$memCount 条 · 点击管理") { onOpenMemory() }
            EditRow("关键词", "$kwCount 个 · 点击管理") { onOpenKeywords() }
            EditRow("关系网", "以 TA 为中心查看关系") { onOpenRelations() }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .clickable { onOpenAppearance() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("外观设定", fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(if (lookCount == 0) "未上传" else "$lookCount 张", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .clickable { onOpenCharacterModel() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("专属模型", fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(
                    repo.characterModel(characterId).model.ifBlank { "跟随全局" },
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, modifier = Modifier.widthIn(max = 170.dp)
                )
                Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .clickable { showGenPerm = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("生图许可", fontSize = 15.sp, modifier = Modifier.weight(1f))
                val p = repo.genPerms(characterId)
                val txt = listOfNotNull(
                    if (p.first) "私聊" else null,
                    if (p.second) "群聊" else null,
                    if (p.third) "动态" else null
                ).joinToString("·").ifBlank { "全部关闭" }
                Text(txt, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .clickable { onOpenAutonomy() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("自主性", fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(
                    when {
                        repo.isPassive(characterId) -> "被动（不主动）"
                        repo.charUsesGlobalAutonomy(characterId) -> "跟随全局"
                        else -> "单独设置"
                    },
                    fontSize = 13.sp,
                    color = if (repo.isPassive(characterId)) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .clickable { showAutoModel = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("自主行为用模型", fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(
                    if (!repo.charAutoUseModel(characterId)) "已关闭"
                    else if (repo.charUsesGlobalAutoModel(characterId)) "跟随全局" else "单独开启",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .clickable { showRel = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("好友关系", fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(
                    when (repo.userRelState(characterId)) {
                        0 -> "好友"
                        2 -> "申请中"
                        else -> "已取消"
                    },
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(24.dp))
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                Button(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("删除角色") }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    editingBmp?.let { bmp ->
        ImageEditDialog(bmp, aspect = 1f,
            onDismiss = { editingBmp = null },
            onDone = { cropped ->
                val p = ImageUtil.saveEdited(ctx, cropped, "avatar_${ch.id}")
                if (p != null) {
                    repo.updateCharacter(ch.copy(avatarPath = p)); onChanged()
                }
                editingBmp = null
            })
    }

    if (showGenPerm) {
        val p = repo.genPerms(characterId)
        var c1 by remember { mutableStateOf(p.first) }
        var c2 by remember { mutableStateOf(p.second) }
        var c3 by remember { mutableStateOf(p.third) }
        MbDialog(onDismiss = { showGenPerm = false }, title = "生图许可",
            content = {
                Text("允许「${ch.name}」在哪些地方调用生图接口（需要先在「设置 → 生图模型」里配置）",
                    fontSize = 12.5.sp, lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                GenPermRow("私聊", c1) { c1 = it }
                GenPermRow("群聊", c2) { c2 = it }
                GenPermRow("动态", c3) { c3 = it }
            },
            buttons = {
                MbTextButton("取消") { showGenPerm = false }
                MbTextButton("保存", primary = true) {
                    repo.setGenPerms(characterId, c1, c2, c3); onChanged(); showGenPerm = false
                }
            })
    }

    editField?.let { f ->
        val init = when (f) {
            "name" -> ch.name; "alias" -> ch.alias; "relationship" -> ch.relationship
            "signature" -> ch.signature
            "persona" -> ch.persona; "memory" -> ch.memory; else -> ch.keywords
        }
        val label = when (f) {
            "name" -> "名字"; "alias" -> "TA 对你的称呼"; "relationship" -> "关系"
            "signature" -> "签名"
            "persona" -> "人设"; "memory" -> "记忆"; else -> "关键词（逗号分隔）"
        }
        MbInputDialog(label, init, hint = if (f == "alias") "留空则用你的昵称" else "",
            multiline = f in listOf("persona", "memory"),
            onDismiss = { editField = null }) { v ->
            val n = when (f) {
                "name" -> ch.copy(name = v.ifBlank { ch.name })
                "alias" -> ch.copy(alias = v.trim())
                "relationship" -> ch.copy(relationship = v)
                "signature" -> ch.copy(signature = v); "persona" -> ch.copy(persona = v)
                "memory" -> ch.copy(memory = v); else -> ch.copy(keywords = v)
            }
            repo.updateCharacter(n); onChanged(); editField = null
        }
    }

    if (showAutoModel) {
        var own by remember { mutableStateOf(!repo.charUsesGlobalAutoModel(characterId)) }
        var on by remember { mutableStateOf(repo.charAutoUseModel(characterId)) }
        MbDialog(onDismiss = { showAutoModel = false }, title = "自主行为用模型",
            content = {
                Text("TA 发动态、评论、私聊其他 AI 时，是否用模型现场生成句子。关闭则使用内置语料，省额度。",
                    fontSize = 12.5.sp, lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                GenPermRow("单独设置（不使用全局）", own) {
                    own = it
                    repo.setCharUsesGlobalAutoModel(characterId, !it)
                }
                GenPermRow("用模型生成自主行为", if (own) on else repo.autoUseModel()) {
                    if (own) { on = it; repo.setCharAutoUseModel(characterId, it) }
                }
            },
            buttons = {
                MbTextButton("完成") { onChanged(); showAutoModel = false }
            })
    }

    if (showRel) {
        var explain by remember { mutableStateOf("") }
        var tip by remember { mutableStateOf<String?>(null) }
        val state = repo.userRelState(characterId)
        MbDialog(onDismiss = { showRel = false }, title = "与 ${ch.name} 的好友关系",
            content = {
                Text(
                    when (state) {
                        0 -> "现在是好友，可以私聊。取消后就不能私聊了，但群里和动态里还能说话。"
                        2 -> "好友申请还在等 TA 回应。可以再解释一下原因。"
                        else -> "已取消好友关系，私聊被关闭。重新加回需要 TA 同意——关系越差越难通过。"
                    },
                    fontSize = 13.sp, lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state != 0) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = explain, onValueChange = { explain = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
                        placeholder = { Text("解释一下原因…", fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium
                    )
                }
                tip?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
            },
            buttons = {
                MbTextButton("关闭") { showRel = false }
                if (state == 0) {
                    MbTextButton("取消好友", primary = true, danger = true) {
                        repo.unfriendAi(characterId); onChanged(); showRel = false
                    }
                } else {
                    MbTextButton("申请加回", primary = true) {
                        val ok = repo.requestBeFriend(characterId, explain)
                        tip = if (ok) "TA 同意了" else "TA 没同意，可能还在生气"
                        onChanged()
                    }
                }
            })
    }

    if (confirmDelete) {
        ConfirmDialog3s("删除角色", "将删除「${ch.name}」及其设定，无法恢复。", "确认删除",
            onDismiss = { confirmDelete = false }) {
            repo.deleteCharacter(characterId); onChanged(); confirmDelete = false; onBack()
        }
    }
}

@Composable
private fun GenPermRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun EditRow(title: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
        .clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, modifier = Modifier.widthIn(max = 180.dp))
        Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
}

/** 兼容旧调用：转调 MbInputDialog */
@Composable
fun MultiEditDialog(title: String, init: String, multiline: Boolean = false,
                    onDismiss: () -> Unit, onSave: (String) -> Unit) =
    MbInputDialog(title, init, multiline = multiline, onDismiss = onDismiss, onSave = onSave)
