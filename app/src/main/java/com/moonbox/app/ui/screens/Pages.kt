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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.AvatarShape
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView

@Composable
fun DetailHost(
    repo: Repository, detail: Detail,
    onBack: () -> Unit, onPush: (Detail) -> Unit,
    onChanged: () -> Unit, animOn: Boolean
) {
    var tick by remember { mutableStateOf(0) }
    when (detail) {
        is Detail.Chat -> ChatScreen(repo, detail.convId, onBack, {
            val c = repo.conversation(detail.convId)
            if (c?.isGroup == true) onPush(Detail.GroupSettings(detail.convId))
            else if (c != null && c.characterId > 0) onPush(Detail.CharacterDetail(c.characterId))
        }, animOn, onChanged,
            onOpenContext = { onPush(Detail.Context(detail.convId)) })
        is Detail.Context -> ContextPage(repo, detail.convId, onBack) { tick++; onChanged() }
        is Detail.CharMore -> CharacterMorePage(repo, detail.characterId, onBack) { tick++; onChanged() }
        is Detail.GroupSettings -> GroupSettingsScreen(repo, detail.convId, tick, onBack,
            { onPush(Detail.CharacterDetail(it)) },
            { tick++; onChanged() },
            onOpenWorldview = { onPush(Detail.Persona(detail.convId, true, "群世界观")) },
            onOpenGroupMemory = { onPush(Detail.Memory(detail.convId, true, "群记忆")) },
            onOpenGroupKeywords = { onPush(Detail.Keywords(detail.convId, true, "群关键词")) },
            onOpenGroupRelations = {
                val first = repo.groupMembers(detail.convId).firstOrNull()?.characterId ?: 0L
                if (first > 0) onPush(Detail.RelationGraph(first))
            })
        is Detail.CharacterDetail -> CharacterDetailScreen(repo, detail.characterId, tick, onBack,
            onSettings = { onPush(Detail.CharacterSettings(detail.characterId)) },
            onChat = { onPush(Detail.Chat(it)) }, onChanged = { tick++; onChanged() },
            onOpenMoments = { onPush(Detail.MomentSpace(detail.characterId)) },
            onOpenMore = { onPush(Detail.CharMore(detail.characterId)) })
        is Detail.CharacterSettings -> CharacterSettingsScreen(repo, detail.characterId, tick, onBack,
            { tick++; onChanged() },
            onOpenPersona = { onPush(Detail.Persona(detail.characterId, false, "人设")) },
            onOpenMemory = { onPush(Detail.Memory(detail.characterId, false, "记忆")) },
            onOpenKeywords = { onPush(Detail.Keywords(detail.characterId, false, "关键词")) },
            onOpenRelations = { onPush(Detail.RelationGraph(detail.characterId)) },
            onOpenAppearance = { onPush(Detail.Appearance(detail.characterId)) },
            onOpenCharacterModel = { onPush(Detail.CharacterModel(detail.characterId)) },
            onOpenAutonomy = { onPush(Detail.CharAutonomy(detail.characterId)) })
        is Detail.Appearance -> AppearancePage(repo, detail.characterId,
            repo.character(detail.characterId)?.name ?: "TA", onBack) { tick++; onChanged() }
        is Detail.CharacterModel -> CharacterModelPage(repo, detail.characterId,
            repo.character(detail.characterId)?.name ?: "TA", onBack) { tick++; onChanged() }
        is Detail.MomentSpace -> MomentSpacePage(repo, detail.characterId, onBack) { tick++; onChanged() }
        Detail.ImageModel -> ImageModelPage(repo, onBack)
        Detail.Autonomy -> AutonomySettingsPage(repo, onBack)
        is Detail.CharAutonomy -> CharAutonomyPage(repo, detail.characterId,
            repo.character(detail.characterId)?.name ?: "TA", onBack) { tick++; onChanged() }
        Detail.Monitor -> MonitorPage(repo, onBack) { onPush(Detail.AiAccount(it)) }
        is Detail.AiAccount -> AiAccountPage(repo, detail.characterId, onBack) { tick++; onChanged() }
        is Detail.Persona -> PersonaPage(repo, detail.ownerId, detail.isGroup, detail.title, onBack) {
            tick++; onChanged()
        }
        is Detail.Memory -> MemoryPage(repo, detail.ownerId, detail.isGroup, detail.title, onBack) {
            tick++; onChanged()
        }
        is Detail.Keywords -> KeywordPage(repo, detail.ownerId, detail.isGroup, detail.title, onBack) {
            tick++; onChanged()
        }
        is Detail.RelationGraph -> RelationGraphPage(repo, detail.characterId, onBack)
        Detail.Account -> AccountPage(repo, tick, onBack, onChanged)
        Detail.Album -> AlbumPage(repo, onBack)
        Detail.Favorite -> FavoritePage(repo, onBack)
        Detail.File -> FilePage(repo, onBack)
        Detail.Settings -> SettingsScreen(repo, onBack, onPush, onChanged)
        Detail.ModelSettings -> ModelSettingsScreen(repo, onBack)
        Detail.ChatHistory -> ChatHistoryScreen(repo, onBack, onChanged)
        Detail.About -> AboutScreen(repo, onBack)
        Detail.CreateGroup -> CreateGroupScreen(repo, onBack, { onPush(Detail.Chat(it)) }, onChanged)
        Detail.AddFriend -> AddFriendScreen(repo, onBack, { onPush(Detail.CharacterDetail(it)) }, onChanged)
        Detail.PublishMoment -> PublishMomentScreen(repo, onBack, onChanged)
        Detail.Search -> SearchScreen(repo, onBack, { onPush(Detail.Chat(it)) }, { onPush(Detail.CharacterDetail(it)) })
        Detail.Tutorial -> TutorialScreen(repo, onBack)
    }
}

/** 账号页：可上传头像 + 主页背景 */
@Composable
fun AccountPage(repo: Repository, tick: Int, onBack: () -> Unit, onChanged: () -> Unit) {
    var nickname by remember(tick) { mutableStateOf(repo.nickname()) }
    var signature by remember(tick) { mutableStateOf(repo.signature()) }
    var avatar by remember(tick) { mutableStateOf(repo.myAvatar()) }
    var bg by remember(tick) { mutableStateOf(repo.myBg()) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var editing by remember { mutableStateOf<String?>(null) }
    var pendingBmp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var pendingTarget by remember { mutableStateOf("avatar") }

    val avatarLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val b = com.moonbox.app.util.ImageUtil.loadFromUri(ctx, it)
            if (b != null) { pendingTarget = "avatar"; pendingBmp = b }
        }
    }
    val bgLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val b = com.moonbox.app.util.ImageUtil.loadFromUri(ctx, it)
            if (b != null) { pendingTarget = "bg"; pendingBmp = b }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("账号", onBack)
        // 背景 + 头像
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            val bgBmp = remember(bg) { com.moonbox.app.util.ImageUtil.load(bg) }
            if (bgBmp != null) androidx.compose.foundation.Image(bgBmp.asImageBitmap(), null,
                Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF2B7FFF), Color(0xFF4C9AFF)))))
            Box(Modifier.fillMaxSize().background(Color(0x22000000)))
            Row(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.clickable { avatarLauncher.launch("image/*") }) {
                    AvatarView("月", 72, 0, avatar, false, AvatarShape.CIRCLE)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.padding(bottom = 6.dp)) {
                    Text(nickname, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(signature, fontSize = 12.sp, color = Color(0xE6FFFFFF), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SettingRow("昵称", nickname, null) { editing = "name" }
        SettingRow("个性签名", signature.ifBlank { "未设置" }, null) { editing = "sign" }
        SettingRow("更换头像", if (avatar.isBlank()) "未设置" else "已设置", null) { avatarLauncher.launch("image/*") }
        SettingRow("更换主页背景", if (bg.isBlank()) "未设置" else "已设置", null) { bgLauncher.launch("image/*") }
    }

    // 图片编辑（头像方形 / 背景 16:9）
    pendingBmp?.let { bmp ->
        val isAvatar = pendingTarget == "avatar"
        ImageEditDialog(bmp, aspect = if (isAvatar) 1f else 16f / 9f,
            onDismiss = { pendingBmp = null; editing = null },
            onDone = { cropped ->
                val p = com.moonbox.app.util.ImageUtil.saveEdited(ctx, cropped, if (isAvatar) "myavatar" else "mybg")
                if (p != null) {
                    if (isAvatar) { repo.setMyAvatar(p); avatar = p } else { repo.setMyBg(p); bg = p }
                    onChanged()
                }
                pendingBmp = null; editing = null
            })
    }

    editing?.let { f ->
        if (f == "name" || f == "sign") {
            MbInputDialog(if (f == "name") "修改昵称" else "修改个性签名",
                if (f == "name") nickname else signature, multiline = f == "sign",
                onDismiss = { editing = null }) { v ->
                if (f == "name") { nickname = v; repo.setNickname(v) } else { signature = v; repo.setSignature(v) }
                onChanged(); editing = null
            }
        }
    }
}


@Composable
fun AlbumPage(repo: Repository, onBack: () -> Unit) {
    val imgs = remember { repo.allImages() }
    var viewer by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("相册", onBack)
        if (imgs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有图片。你和 AI 发过的图片都会汇总到这里。",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(4.dp)) {
                items(imgs.chunked(3)) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { p ->
                            val bmp = remember(p) { com.moonbox.app.util.ImageUtil.load(p) }
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { viewer = p }
                            ) {
                                if (bmp != null) androidx.compose.foundation.Image(
                                    bmp.asImageBitmap(), null, Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
    ImageViewerDialog(viewer) { viewer = null }
}

@Composable
fun FavoritePage(repo: Repository, onBack: () -> Unit) {
    val favs = remember { repo.favorites() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("收藏", onBack)
        LazyColumn(Modifier.fillMaxSize()) {
            items(favs, key = { it.id }) { f ->
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(MbIcons.Star, null, Modifier.size(17.dp), tint = Color(0xFFFFB800))
                        Spacer(Modifier.width(8.dp))
                        Text(f.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(f.time, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(f.summary, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            }
        }
    }
}

@Composable
fun FilePage(repo: Repository, onBack: () -> Unit) {
    val files = remember { repo.allFiles() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("文件", onBack)
        if (files.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有文件。聊天里收发过的文件都会汇总到这里。",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(count = files.size, key = { i -> files[i].first }) { idx ->
                    val f = files[idx]
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center) {
                            Icon(MbIcons.Doc, null, tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.second, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(f.third, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(Modifier.padding(start = 72.dp),
                        color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
                }
            }
        }
    }
}

/** 设置页 */
@Composable
fun SettingsScreen(repo: Repository, onBack: () -> Unit, onPush: (Detail) -> Unit, onChanged: () -> Unit) {
    var anim by remember { mutableStateOf(repo.animationsEnabled()) }
    var streamOn by remember { mutableStateOf(repo.streamingEnabled()) }
    var affOn by remember { mutableStateOf(repo.affinityEnabled()) }
    var autoModel by remember { mutableStateOf(repo.autoUseModel()) }
    var delayed by remember { mutableStateOf(repo.replyDelayed()) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var bgRun by remember { mutableStateOf(repo.backgroundRun()) }
    val notifPerm = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            repo.setBackgroundRun(true); bgRun = true
            com.moonbox.app.service.MoonboxFg.start(ctx)
        } else {
            repo.setBackgroundRun(false); bgRun = false
        }
    }

    fun applyBgRun(on: Boolean) {
        bgRun = on
        repo.setBackgroundRun(on)
        if (on) {
            val needPerm = android.os.Build.VERSION.SDK_INT >= 33 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        ctx, android.Manifest.permission.POST_NOTIFICATIONS
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            if (needPerm) notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else com.moonbox.app.service.MoonboxFg.start(ctx)
            // 排心跳，并引导用户把 App 加入电池优化白名单（否则国产 ROM 仍会清后台）
            com.moonbox.app.service.KeepAlive.schedule(ctx)
            runCatching {
                val i = android.content.Intent(
                    android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    android.net.Uri.parse("package:" + ctx.packageName)
                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            }
        } else {
            com.moonbox.app.service.KeepAlive.cancel(ctx)
            com.moonbox.app.service.MoonboxFg.stop(ctx)
        }
        onChanged()
    }
    var friendShape by remember { mutableStateOf(repo.friendAvatarShape()) }
    var groupShape by remember { mutableStateOf(repo.groupAvatarShape()) }
    var notifOn by remember { mutableStateOf(true) }
    var fontScale by remember { mutableStateOf("标准") }
    var showFont by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("设置", onBack)
        LazyColumn(Modifier.fillMaxSize()) {
            item { SettingRow("模型", repo.modelConfig().model.ifBlank { "未配置" }, null) { onPush(Detail.ModelSettings) } }
            item { SettingRow("生图模型", repo.imageConfig().model.ifBlank { "未配置" }, null) { onPush(Detail.ImageModel) } }
            item { SwitchRow("界面动画", anim) { anim = it; repo.setAnimations(it); onChanged() } }
            item {
                SwitchRow("流式输出", streamOn,
                    info = "AI 边想边说、逐字出现；关闭后整段一次性出现。") {
                    streamOn = it; repo.setStreaming(it); onChanged()
                }
            }
            item { SettingRow("自主性", if (repo.autonomyEnabled()) "AI 会自己行动" else "已关闭", null) { onPush(Detail.Autonomy) } }
            item {
                SwitchRow("稍后回复", delayed,
                    info = "关闭 = 立刻回复（你来不及补第二句）；开启 = 等 6 秒再回，期间你补的话会一起进上下文。") {
                    delayed = it; repo.setReplyDelayed(it); onChanged()
                }
            }
            item {
                SwitchRow("后台运行", bgRun,
                    info = "开启后通知栏会出现一条前台服务通知（显示最新消息与未读数），长按可「完全关闭软件」。关闭则划掉即完全退出。") {
                    applyBgRun(it)
                }
            }
            item {
                SwitchRow("好感度显示", affOn, info = "开启后聊天页顶部会显示「爱心 + 好感度（0~100）」。") {
                    affOn = it; repo.setAffinityEnabled(it); onChanged()
                }
            }
            item {
                SwitchRow("自主行为调用模型", autoModel,
                    info = "AI 发动态、评论、私聊时用模型生成句子（更鲜活，但消耗额度）；关闭则用内置语料。") {
                    autoModel = it; repo.setAutoUseModel(it); onChanged()
                }
            }
            item { SwitchRow("消息通知", notifOn) { notifOn = it } }
            item { SettingRow("字体大小", fontScale, null) { showFont = true } }
            item {
                Text("　头像形状", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp))
            }
            item { ShapeChoiceRow("好友头像", friendShape) { friendShape = it; repo.setFriendAvatarShape(it); onChanged() } }
            item { ShapeChoiceRow("群头像", groupShape) { groupShape = it; repo.setGroupAvatarShape(it); onChanged() } }
            item { Spacer(Modifier.height(8.dp)) }
            item { SettingRow("聊天记录管理", "${repo.totalMessageCount()} 条消息", null) { onPush(Detail.ChatHistory) } }
            item { SettingRow("存储空间", "${repo.dbSizeKb()} KB", null) { onPush(Detail.ChatHistory) } }
            item { SettingRow("关于月匣", "v" + com.moonbox.app.data.AppInfo.versionName(
                androidx.compose.ui.platform.LocalContext.current), null) { onPush(Detail.About) } }
            item { Spacer(Modifier.height(20.dp)) }
            item {
                Text("月匣 Moonbox · AI 角色聊天\n数据存于本机；对话会发送到你配置的模型接口",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }

    if (showFont) {
        MbDialog(onDismiss = { showFont = false }, title = "字体大小",
            content = {
                listOf("小", "标准", "大", "超大").forEach { s ->
                    Row(Modifier.fillMaxWidth().clickable { fontScale = s; showFont = false }
                        .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = fontScale == s, onClick = { fontScale = s; showFont = false })
                        Text(s, fontSize = 14.sp)
                    }
                }
            },
            buttons = { MbTextButton("关闭") { showFont = false } })
    }
}

@Composable
private fun ShapeChoiceRow(label: String, current: AvatarShape, onPick: (AvatarShape) -> Unit) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Row {
            listOf(AvatarShape.CIRCLE to "圆形", AvatarShape.SQUARE to "方形").forEach { (sh, name) ->
                val sel = sh == current
                Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onPick(sh) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(name, fontSize = 12.5.sp, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
}

@Composable
fun CreateGroupScreen(repo: Repository, onBack: () -> Unit, onCreated: (Long) -> Unit, onChanged: () -> Unit) {
    val chars = remember { repo.characters() }
    var selected = remember { mutableStateListOf<Long>() }
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("创建群聊", onBack, action = {
            TextButton(onClick = {
                if (selected.isNotEmpty()) {
                    val gid = repo.createGroup(name.ifBlank { "新的群聊" }, selected.toList())
                    onChanged(); onCreated(gid)
                }
            }) { Text("创建") }
        })
        Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("群名称") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Text("已选 ${selected.size} 个 AI 角色（第一个为群主）", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(chars, key = { it.id }) { p ->
                val checked = selected.contains(p.id)
                Row(Modifier.fillMaxWidth().clickable { if (checked) selected.remove(p.id) else selected.add(p.id) }
                    .background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = checked, onCheckedChange = { if (it) selected.add(p.id) else selected.remove(p.id) })
                    AvatarView(p.initial, 42, p.id.toInt(), p.avatarPath)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(p.name, fontSize = 15.sp)
                        if (p.relationship.isNotBlank()) Text(p.relationship, fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun PublishMomentScreen(repo: Repository, onBack: () -> Unit, onPublished: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var images = remember { mutableStateListOf<String>() }
    var pending by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val b = com.moonbox.app.util.ImageUtil.loadFromUri(ctx, it)
            if (b != null) pending = b
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("发布动态", onBack, action = {
            TextButton(onClick = {
                if (text.isNotBlank() || images.isNotEmpty()) {
                    repo.publishMoment(text, images.toList()); onPublished(); onBack()
                }
            }) { Text("发布") }
        })
        OutlinedTextField(value = text, onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(140.dp),
            placeholder = { Text("这一刻的想法…") }, textStyle = MaterialTheme.typography.bodyLarge)
        if (images.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                images.forEach { p ->
                    val bmp = remember(p) { com.moonbox.app.util.ImageUtil.load(p) }
                    Box(Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        if (bmp != null) androidx.compose.foundation.Image(bmp.asImageBitmap(), null,
                            Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            PublishTool(MbIcons.Photo, "图片") { picker.launch("image/*") }
            PublishTool(MbIcons.Camera, "拍照") { picker.launch("image/*") }
            PublishTool(MbIcons.Location, "位置") { text = text + "📍 我的位置" }
        }
    }

    // 选图后先进入编辑器：可缩放 / 拖动 / 裁切
    pending?.let { bmp ->
        ImageEditDialog(bmp, aspect = 4f / 3f,
            onDismiss = { pending = null },
            onDone = { cropped ->
                val p = com.moonbox.app.util.ImageUtil.saveEdited(ctx, cropped, "moment")
                if (p != null) images.add(p)
                pending = null
            })
    }
}

@Composable
private fun PublishTool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DetailTopBar(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(Modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(MbIcons.ArrowBack, "返回", Modifier.size(22.dp)) }
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) { action?.invoke() }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
        }
    }
}

/** 设置项后面的「i」：点开看解释 */
@Composable
fun InfoDot(text: String?) {
    if (text.isNullOrBlank()) return
    var open by remember { mutableStateOf(false) }
    Box(
        Modifier.padding(start = 6.dp).size(17.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.outlineVariant)
            .clickable { open = true },
        contentAlignment = Alignment.Center
    ) {
        Text("i", fontSize = 11.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        MbDialog(onDismiss = { open = false }, title = "说明",
            content = {
                Text(text, fontSize = 13.5.sp, lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface)
            },
            buttons = { MbTextButton("知道了", primary = true) { open = false } })
    }
}

@Composable
fun SettingRow(title: String, value: String, iconTint: Color?, info: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick)
        .background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp)
        InfoDot(info)
        Spacer(Modifier.weight(1f))
        if (value.isNotEmpty()) Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 190.dp))
        Spacer(Modifier.width(6.dp))
        Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
}

@Composable
fun SwitchRow(title: String, checked: Boolean, info: String? = null, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp)
        InfoDot(info)
        Spacer(Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
}
