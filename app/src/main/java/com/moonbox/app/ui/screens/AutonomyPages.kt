package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Autonomy
import com.moonbox.app.data.Repository

// ─────────────────────────────────────────────────────────────
// 自主性设置：全局 + 单角色两页。只做展示与开关，逻辑全在 Repository。
// ─────────────────────────────────────────────────────────────

/**
 * 顶部说明卡片：surfaceVariant 圆角 12dp，内边距 14dp，灰色 12.5sp。
 */
@Composable
private fun AutonomyNote(text: String) {
    Box(
        Modifier.fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(14.dp)
    ) {
        Text(
            text,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 分组小标题（灰色 12sp，左内边距 16dp），右侧可带一句补充说明。 */
@Composable
private fun AutonomyGroupTitle(title: String, suffix: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (suffix != null) {
            Text(suffix, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 禁用态的开关行：不改 Pages.kt 的 SwitchRow，用 Row + Switch(onCheckedChange = null) 自绘。
 * 文字统一降到 onSurfaceVariant，暗示「当前不可操作」。
 */
@Composable
private fun DisabledSwitchRow(title: String, checked: Boolean, hint: String? = null) {
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (hint != null) {
                Text(hint, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
            }
        }
        Switch(checked = checked, onCheckedChange = null, enabled = false)
    }
    HorizontalDivider(
        Modifier.padding(start = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.6.dp
    )
}

/** 底部灰色小字说明。 */
@Composable
private fun AutonomyFootnote(text: String) {
    Text(
        text,
        fontSize = 11.sp,
        lineHeight = 17.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
    )
}

/** 全局自主性设置 */
@Composable
fun AutonomySettingsPage(repo: Repository, onBack: () -> Unit) {
    var tick by remember { mutableStateOf(0) }
    val masterOn = remember(tick) { repo.autonomyEnabled() }
    val flags = remember(tick) { repo.autonomyFlags() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("自主性", onBack)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            AutonomyNote(
                "开启后，AI 会在你看不见的地方自己行动：评论点赞、发动态、加好友、建群、私聊其他 AI。" +
                    "这些行为可以在侧边栏「视角监控」里查看。"
            )
            Spacer(Modifier.height(6.dp))
            SwitchRow("允许 AI 自主行动", masterOn) {
                repo.setAutonomyEnabled(it)
                tick++
            }
            AutonomyGroupTitle("具体行为", if (masterOn) null else "（总开关已关闭）")
            Autonomy.ALL.forEach { key ->
                val label = Autonomy.LABELS[key] ?: key
                val value = flags[key] == true
                if (masterOn) {
                    SwitchRow(label, value) {
                        repo.setAutonomyFlag(key, it)
                        tick++
                    }
                } else {
                    DisabledSwitchRow(label, value)
                }
            }
            AutonomyFootnote("新建的 AI 好友会继承这里的设置，也可以在「好友 → 编辑 → 自主性」里单独调整。")
        }
    }
}

/** 单个角色的自主性设置 */
@Composable
fun CharAutonomyPage(
    repo: Repository, characterId: Long, characterName: String,
    onBack: () -> Unit, onChanged: () -> Unit
) {
    var tick by remember { mutableStateOf(0) }
    val usesGlobal = remember(tick) { repo.charUsesGlobalAutonomy(characterId) }
    val flags = remember(tick) { repo.charAutonomyFlags(characterId) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("$characterName 的自主性", onBack)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            AutonomyNote("默认跟随「设置 → 自主性」的全局设置。打开下面的开关后，只对 TA 单独生效。")
            Spacer(Modifier.height(6.dp))
            SwitchRow("单独设置（不使用全局）", !usesGlobal) { on ->
                repo.setCharUsesGlobalAutonomy(characterId, !on)
                tick++
                onChanged()
            }
            val selfOn = remember(tick) { repo.charAutonomyOn(characterId) }
            if (usesGlobal) {
                DisabledSwitchRow("允许 TA 自主行动", selfOn, hint = "跟随全局总开关")
            } else {
                SwitchRow("允许 TA 自主行动", selfOn) { on ->
                    repo.setCharAutonomyOn(characterId, on)
                    tick++
                    onChanged()
                }
            }
            if (!selfOn) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(12.dp)
                ) {
                    Text(
                        "被动状态：TA 不会主动做任何事，也不会自动回复你的消息。想恢复对话请重新打开上面的开关。",
                        fontSize = 12.sp, lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            AutonomyGroupTitle("具体行为", if (usesGlobal) "（跟随全局）" else null)
            Autonomy.ALL.forEach { key ->
                val label = Autonomy.LABELS[key] ?: key
                val value = flags[key] == true
                if (usesGlobal) {
                    DisabledSwitchRow(label, value, hint = "跟随全局")
                } else if (!selfOn) {
                    DisabledSwitchRow(label, false, hint = "被动状态")
                } else {
                    SwitchRow(label, value) {
                        repo.setCharAutonomyFlag(characterId, key, it)
                        tick++
                        onChanged()
                    }
                }
            }
            AutonomyFootnote("「主动建群 / 拉好友进群 / 私聊其他 AI」这些行为你自己看不到，可在侧边栏「视角监控」里查。")
        }
    }
}
