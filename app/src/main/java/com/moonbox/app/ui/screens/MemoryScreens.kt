package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.KeywordItem
import com.moonbox.app.data.MemoryItem
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 记忆条目的时间显示：MM-dd HH:mm */
private fun fmtTs(ts: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))

// ───────────────────────── 人设 / 世界观 ─────────────────────────

@Composable
fun PersonaPage(
    repo: Repository, ownerId: Long, isGroup: Boolean, title: String,
    onBack: () -> Unit, onChanged: () -> Unit
) {
    var text by remember(ownerId, isGroup) {
        mutableStateOf(
            if (isGroup) repo.groupInfo(ownerId)?.worldview ?: ""
            else repo.character(ownerId)?.persona ?: ""
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar(title, onBack, action = {
            TextButton(onClick = {
                if (isGroup) {
                    val g = repo.groupInfo(ownerId)
                    if (g != null) repo.saveGroupInfo(g.copy(worldview = text))
                } else {
                    val c = repo.character(ownerId)
                    if (c != null) repo.updateCharacter(c.copy(persona = text))
                }
                onChanged()
                onBack()
            }) { Text("保存") }
        })

        Column(
            Modifier.fillMaxSize().navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                "这段设定会随每次对话发送给 AI",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
            )
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().weight(1f),
                placeholder = {
                    Text(
                        if (isGroup) "例如：常年下雨的南方小城，三个人合租着一间旧公寓…"
                        else "例如：25 岁插画师，说话很轻，怕吵，深夜才清醒…",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                minLines = 10,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 群世界观：内部复用 PersonaPage（isGroup = true） */
@Composable
fun WorldviewPage(
    repo: Repository, convId: Long,
    onBack: () -> Unit, onChanged: () -> Unit
) {
    PersonaPage(repo, convId, isGroup = true, title = "群世界观", onBack = onBack, onChanged = onChanged)
}

// ───────────────────────── 记忆 ─────────────────────────

@Composable
fun MemoryPage(
    repo: Repository, ownerId: Long, isGroup: Boolean, title: String,
    onBack: () -> Unit, onChanged: () -> Unit
) {
    var tick by remember { mutableStateOf(0) }
    val list = remember(tick) { repo.memories(ownerId, isGroup) }

    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MemoryItem?>(null) }
    var deleting by remember { mutableStateOf<MemoryItem?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar(title, onBack, action = {
            IconButton(onClick = { adding = true }) {
                Icon(MbIcons.Plus, "新增记忆", Modifier.size(20.dp))
            }
        })

        if (list.isEmpty()) {
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "还没有记忆，和 TA 多聊聊，或点右上角手动添加",
                    fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { m ->
                    MemoryCard(
                        m = m,
                        onEdit = { editing = m },
                        onDelete = { deleting = m }
                    )
                }
            }
        }

        Text(
            "记忆由 AI 在对话中自动按条新增 / 修改，你也可以手动整理。",
            fontSize = 11.5.sp, lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }

    if (adding) {
        MbInputDialog(
            title = "新增记忆", init = "",
            hint = "例如：她说雨天最适合听爵士",
            multiline = true,
            onDismiss = { adding = false }
        ) { v ->
            if (v.isNotBlank()) {
                repo.addMemory(ownerId, isGroup, v.trim())
                tick++
                onChanged()
            }
            adding = false
        }
    }

    editing?.let { m ->
        MbInputDialog(
            title = "编辑记忆", init = m.text,
            multiline = true,
            onDismiss = { editing = null }
        ) { v ->
            if (v.isNotBlank()) {
                repo.updateMemoryText(m.id, v.trim())
                tick++
                onChanged()
            }
            editing = null
        }
    }

    deleting?.let { m ->
        MbConfirmDialog(
            title = "删除记忆",
            message = "删除后无法恢复，确定要删除这条记忆吗？",
            confirmText = "删除",
            onDismiss = { deleting = null }
        ) {
            repo.deleteMemory(m.id)
            deleting = null
            tick++
            onChanged()
        }
    }
}

@Composable
private fun MemoryCard(m: MemoryItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                .padding(start = 12.dp, end = 2.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                Modifier.width(3.dp).fillMaxHeight()
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(top = 1.dp)) {
                Text(
                    m.text, fontSize = 14.sp, lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    fmtTs(m.ts), fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(4.dp))
            Column {
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(percent = 50)).clickable(onClick = onEdit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        MbIcons.Pencil, "编辑", Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(percent = 50)).clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        MbIcons.Trash, "删除", Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ───────────────────────── 关键词 ─────────────────────────

@Composable
fun KeywordPage(
    repo: Repository, ownerId: Long, isGroup: Boolean, title: String,
    onBack: () -> Unit, onChanged: () -> Unit
) {
    var tick by remember { mutableStateOf(0) }
    val list = remember(tick) { repo.keywords(ownerId, isGroup) }

    var adding by remember { mutableStateOf(false) }
    var detailOf by remember { mutableStateOf<KeywordItem?>(null) }
    var editingDetail by remember { mutableStateOf<KeywordItem?>(null) }
    var deleting by remember { mutableStateOf<KeywordItem?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar(title, onBack, action = {
            IconButton(onClick = { adding = true }) {
                Icon(MbIcons.Plus, "新增关键词", Modifier.size(20.dp))
            }
        })

        if (list.isEmpty()) {
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "还没有关键词，点右上角手动添加",
                    fontSize = 13.sp, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 100.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(list, key = { it.id }) { k ->
                    KeywordTag(k) { detailOf = k }
                }
            }
        }

        Text(
            "AI 会根据聊天内容自动新增、修改或删除关键词。",
            fontSize = 11.5.sp, lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }

    if (adding) {
        KeywordAddDialog(onDismiss = { adding = false }) { word, detail ->
            repo.saveKeyword(0L, ownerId, isGroup, word, detail)
            adding = false
            tick++
            onChanged()
        }
    }

    detailOf?.let { k ->
        MbDialog(
            onDismiss = { detailOf = null },
            title = k.word,
            content = {
                Text(
                    if (k.detail.isBlank()) "暂无详细说明" else k.detail,
                    fontSize = 14.sp, lineHeight = 21.sp,
                    color = if (k.detail.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    fmtTs(k.ts), fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            buttons = {
                MbTextButton("删除", primary = true, danger = true) {
                    detailOf = null
                    deleting = k
                }
                MbTextButton("编辑") {
                    detailOf = null
                    editingDetail = k
                }
                MbTextButton("关闭") { detailOf = null }
            }
        )
    }

    editingDetail?.let { k ->
        MbInputDialog(
            title = "编辑关键词：${k.word}",
            init = k.detail,
            hint = "这个词代表的关系、偏好或设定",
            multiline = true,
            onDismiss = { editingDetail = null }
        ) { v ->
            repo.saveKeyword(k.id, ownerId, isGroup, k.word, v.trim())
            editingDetail = null
            tick++
            onChanged()
        }
    }

    deleting?.let { k ->
        MbConfirmDialog(
            title = "删除关键词",
            message = "确定要删除「${k.word}」吗？",
            confirmText = "删除",
            onDismiss = { deleting = null }
        ) {
            repo.deleteKeyword(k.id)
            deleting = null
            tick++
            onChanged()
        }
    }
}

@Composable
private fun KeywordTag(k: KeywordItem, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(percent = 50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            k.word, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KeywordAddDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var word by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }

    MbDialog(
        onDismiss = onDismiss,
        title = "新增关键词",
        content = {
            OutlinedTextField(
                value = word, onValueChange = { word = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("关键词，如：雨天", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = detail, onValueChange = { detail = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                placeholder = { Text("详细说明（可留空）", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                singleLine = false,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodyMedium
            )
        },
        buttons = {
            MbTextButton("取消") { onDismiss() }
            MbTextButton("保存", primary = true, enabled = word.isNotBlank()) {
                if (word.isNotBlank()) onSave(word.trim(), detail.trim()) else onDismiss()
            }
        }
    )
}
