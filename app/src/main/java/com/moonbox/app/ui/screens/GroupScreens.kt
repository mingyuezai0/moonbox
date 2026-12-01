package com.moonbox.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView
import com.moonbox.app.util.ImageUtil

@Composable
fun GroupSettingsScreen(
    repo: Repository, convId: Long, tick: Int,
    onBack: () -> Unit, onOpenMember: (Long) -> Unit, onChanged: () -> Unit,
    onOpenWorldview: () -> Unit = {},
    onOpenGroupMemory: () -> Unit = {},
    onOpenGroupKeywords: () -> Unit = {},
    onOpenGroupRelations: () -> Unit = {}
) {
    val info = remember(convId, tick) { repo.groupInfo(convId) } ?: return
    val members = remember(convId, tick) { repo.groupMembers(convId) }
    val groupShape = remember(tick) { repo.groupAvatarShape() }
    val gMemCount = remember(convId, tick) { repo.memories(convId, true).size }
    val gKwCount = remember(convId, tick) { repo.keywords(convId, true).size }
    var muted by remember { mutableStateOf(info.muted) }
    var pinned by remember { mutableStateOf(info.pinned) }
    var editing by remember { mutableStateOf<String?>(null) }
    var showInvite by remember { mutableStateOf(false) }
    var confirmDissolve by remember { mutableStateOf(false) }
    var editingBmp by remember { mutableStateOf<Bitmap?>(null) }
    val ctx = LocalContext.current

    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { val b = ImageUtil.loadFromUri(ctx, it); if (b != null) editingBmp = b }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("群设置", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                val meTile = com.moonbox.app.data.GroupMember(
                    0L, repo.nickname(), "月", repo.myAvatar(), "我")
                val tiles = listOf(meTile) + members
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("群成员（${tiles.size}）", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text("邀请 AI", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { showInvite = true })
                }
                Spacer(Modifier.height(12.dp))
                tiles.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { mem ->
                            Column(Modifier.width(56.dp).clickable { if (mem.characterId > 0) onOpenMember(mem.characterId) },
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                AvatarView(mem.initial, 46, mem.name.hashCode(), mem.avatarPath, true, groupShape)
                                Spacer(Modifier.height(4.dp))
                                Text(mem.name, fontSize = 10.sp, maxLines = 1,
                                    color = if (mem.role != "成员") MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        repeat(5 - row.size) { Spacer(Modifier.width(56.dp)) }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            SettingRow("群名称", info.name, null) { editing = "name" }
            SettingRow("群头像/背景", if (info.bgPath.isBlank()) "未设置" else "已设置", null) { pickBg.launch("image/*") }
            SettingRow("群公告", info.announcement.ifBlank { "未设置" }, null) { editing = "announcement" }
            Spacer(Modifier.height(8.dp))
            Text("　AI 群设定", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp))
            SettingRow("世界观", if (info.worldview.isBlank()) "未设置" else "点击查看与编辑", null) { onOpenWorldview() }
            SettingRow("群关键词", "$gKwCount 个 · 点击管理", null) { onOpenGroupKeywords() }
            SettingRow("群记忆", "$gMemCount 条 · 点击管理", null) { onOpenGroupMemory() }
            SettingRow("关系网", "以成员为中心查看关系网图", null) { onOpenGroupRelations() }
            Spacer(Modifier.height(8.dp))
            SwitchRow("消息免打扰", muted) { muted = it; repo.setMuted(convId, it); onChanged() }
            SwitchRow("置顶聊天", pinned) { pinned = it; repo.setPinned(convId, it); onChanged() }
            Spacer(Modifier.height(24.dp))
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                Button(onClick = { confirmDissolve = true }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("解散群聊") }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    editingBmp?.let { bmp ->
        ImageEditDialog(bmp, aspect = 16f / 9f, onDismiss = { editingBmp = null }, onDone = { cropped ->
            val p = ImageUtil.saveEdited(ctx, cropped, "gbg_$convId")
            if (p != null) { repo.saveGroupInfo(info.copy(bgPath = p, chatBgPath = info.chatBgPath.ifBlank { p })); onChanged() }
            editingBmp = null
        })
    }

    editing?.let { f ->
        val init = when (f) {
            "name" -> info.name; "announcement" -> info.announcement; "worldview" -> info.worldview
            "keywords" -> info.groupKeywords; "memory" -> info.groupMemory; else -> info.relations
        }
        val label = when (f) {
            "name" -> "群名称"; "announcement" -> "群公告"; "worldview" -> "世界观"
            "keywords" -> "群关键词"; "memory" -> "群记忆"; else -> "关系网"
        }
        MbInputDialog(label, init, multiline = f in listOf("worldview", "memory", "relations", "announcement"),
            onDismiss = { editing = null }) { v ->
            val n = when (f) {
                "name" -> info.copy(name = v.ifBlank { info.name }); "announcement" -> info.copy(announcement = v)
                "worldview" -> info.copy(worldview = v); "keywords" -> info.copy(groupKeywords = v)
                "memory" -> info.copy(groupMemory = v); else -> info.copy(relations = v)
            }
            repo.saveGroupInfo(n); onChanged(); editing = null
        }
    }

    if (showInvite) {
        val allChars = remember { repo.characters() }
        val existing = members.map { it.characterId }.toSet()
        var selected = remember { mutableStateListOf<Long>() }
        MbDialog(onDismiss = { showInvite = false }, title = "邀请 AI 加入",
            content = {
                if (allChars.none { it.id !in existing }) {
                    Text("没有可邀请的角色了，请先去「添加好友」创建。", fontSize = 13.sp)
                } else {
                    LazyColumn(Modifier.heightIn(max = 300.dp)) {
                        items(allChars.filter { it.id !in existing }, key = { it.id }) { cch ->
                            val checked = selected.contains(cch.id)
                            Row(Modifier.fillMaxWidth().clickable {
                                if (checked) selected.remove(cch.id) else selected.add(cch.id)
                            }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = checked, onCheckedChange = {
                                    if (it) selected.add(cch.id) else selected.remove(cch.id) })
                                AvatarView(cch.initial, 32, cch.id.toInt(), cch.avatarPath)
                                Spacer(Modifier.width(10.dp)); Text(cch.name, fontSize = 14.sp)
                            }
                        }
                    }
                }
            },
            buttons = {
                MbTextButton("取消") { showInvite = false }
                Spacer(Modifier.width(8.dp))
                MbTextButton("邀请", primary = true) {
                    selected.forEach { repo.addGroupMember(convId, it) }; onChanged(); showInvite = false
                }
            })
    }

    if (confirmDissolve) {
        ConfirmDialog3s("解散群聊", "将删除该群聊及全部消息，无法恢复。", "确认解散",
            onDismiss = { confirmDissolve = false }) {
            repo.deleteConversation(convId); onChanged(); confirmDissolve = false; onBack()
        }
    }
}
