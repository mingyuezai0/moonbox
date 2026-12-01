package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.ai.ChatEngine
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import kotlinx.coroutines.launch

/** 添加好友（新建 AI 角色）：填写设定 → 确认 → 角色主动发一句问候 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFriendScreen(repo: Repository, onBack: () -> Unit, onCreated: (Long) -> Unit, onChanged: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var relationship by remember { mutableStateOf("") }
    var persona by remember { mutableStateOf("") }
    var signature by remember { mutableStateOf("") }
    var keywords by remember { mutableStateOf("") }
    var memory by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var importMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val pickCard = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val id = com.moonbox.app.util.CharacterCard.importFrom(ctx, repo, it)
            if (id != null) { importMsg = "导入成功"; onChanged(); onCreated(id) }
            else importMsg = "无法识别这个角色卡"
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("添加好友", onBack, action = {
            TextButton(enabled = name.isNotBlank() && !creating, onClick = {
                creating = true
                scope.launch {
                    val id = repo.createCharacter(name.trim())
                    repo.updateCharacter(repo.character(id)!!.copy(
                        relationship = relationship, persona = persona, signature = signature,
                        keywords = keywords, memory = memory
                    ))
                    // 角色主动问候
                    val convId = repo.openOrCreateChat(repo.character(id)!!)
                    ChatEngine.greeting(repo, convId, id)
                    onChanged(); onCreated(id)
                }
            }) { Text(if (creating) "创建中…" else "创建") }
        })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("给这个 AI 角色设定基本资料，创建后 TA 会主动跟你打招呼。",
                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            // 导入角色卡
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable { pickCard.launch("*/*") }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(MbIcons.Doc, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("导入角色卡", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary)
                    Text("支持 md / txt / json / 酒馆 PNG", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            importMsg?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(14.dp))

            FieldInput("名字 *", name, { name = it }, "例如：林夕")
            FieldInput("关系", relationship, { relationship = it }, "例如：恋人未满的邻居")
            FieldInput("签名", signature, { signature = it }, "一句话状态")
            FieldInput("人设", persona, { persona = it }, "年龄、职业、性格、说话方式…", multiline = true)
            FieldInput("记忆", memory, { memory = it }, "TA 应该记得的事…", multiline = true)
            FieldInput("关键词", keywords, { keywords = it }, "用逗号分隔，如：月亮,画画,温柔")
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun FieldInput(label: String, value: String, onChange: (String) -> Unit,
               hint: String, multiline: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 6.dp))
        OutlinedTextField(
            value = value, onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().height(if (multiline) 108.dp else 56.dp),
            placeholder = { Text(hint, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = !multiline,
            shape = RoundedCornerShape(10.dp),
            textStyle = MaterialTheme.typography.bodyMedium
        )
    }
}

/** 设置 → 聊天记录管理 */
@Composable
fun ChatHistoryScreen(repo: Repository, onBack: () -> Unit, onChanged: () -> Unit) {
    var msgCount by remember { mutableStateOf(repo.totalMessageCount()) }
    var convCount by remember { mutableStateOf(repo.totalConversationCount()) }
    var sizeKb by remember { mutableStateOf(repo.dbSizeKb()) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("聊天记录管理", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                StatCell("消息", "$msgCount", Modifier.weight(1f))
                StatCell("会话", "$convCount", Modifier.weight(1f))
                StatCell("占用", "${sizeKb}KB", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            SettingRow("清空所有聊天记录", "", null) { confirmClear = true }
            SettingRow("清理已隐藏的会话", "", null) { repo.clearHiddenChats(); onChanged() }
            Spacer(Modifier.height(16.dp))
            Text("提示：聊天记录只保存在本机数据库，清空后无法恢复。",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
    if (confirmClear) {
        ConfirmDialog3s("清空聊天记录", "此操作会删除全部消息，且无法恢复。确定继续吗？",
            confirmText = "确认清空", onDismiss = { confirmClear = false }) {
            repo.clearAllMessages()
            msgCount = repo.totalMessageCount()
            sizeKb = repo.dbSizeKb()
            confirmClear = false
            onChanged()
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, mod: Modifier) {
    Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
