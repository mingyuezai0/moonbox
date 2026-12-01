package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.ai.LlmClient
import com.moonbox.app.data.ModelConfig
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSettingsScreen(repo: Repository, onBack: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var cfg by remember { mutableStateOf(repo.modelConfig()) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var testMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showModelPicker by remember { mutableStateOf(false) }
    var showCtxDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun save(new: ModelConfig) {
        cfg = new
        repo.saveModelConfig(new)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("模型设置", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {

            SectionTitle("接口")
            // API Key
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("API Key", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = cfg.apiKey,
                    onValueChange = { save(cfg.copy(apiKey = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("sk-...") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(10.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            // Base URL
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("接口网址 (Base URL)", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = cfg.baseUrl,
                    onValueChange = { save(cfg.copy(baseUrl = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("https://api.openai.com/v1") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text("兼容 OpenAI 格式的任意服务（OpenAI / DeepSeek / 通义 / 本地 vLLM 等）",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(8.dp))
            SectionTitle("模型")
            SettingRow("当前模型", cfg.model.ifBlank { "未选择" }, null) { showModelPicker = true }
            SettingRow("上下文长度", formatTokens(cfg.contextLength), null) { showCtxDialog = true }

            // 思考等级
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("思考等级", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.moonbox.app.data.ThinkLevel.ALL.forEach { lv ->
                        val sel = if (lv == "default") cfg.thinkLevel == "default" else cfg.thinkLevel == lv
                        Box(
                            Modifier.clip(RoundedCornerShape(12.dp))
                                .background(if (sel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { save(cfg.copy(thinkLevel = lv)) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                com.moonbox.app.data.ThinkLevel.label(lv), fontSize = 12.sp,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "default 不传参；off / low / high / max 会附加 reasoning_effort、enable_thinking 等字段，具体是否生效取决于服务商。",
                    fontSize = 11.sp, lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 自动识别模型
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Button(
                    onClick = {
                        loading = true
                        testMsg = null
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { LlmClient.listModels(cfg) }
                            loading = false
                            r.onSuccess { models = it
                                if (it.isNotEmpty() && cfg.model.isBlank()) save(cfg.copy(model = it.first()))
                                testMsg = true to "识别到 ${it.size} 个可用模型"
                            }.onFailure { testMsg = false to (it.message ?: "识别失败") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    enabled = !loading
                ) {
                    if (loading) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(8.dp)) }
                    Text(if (loading) "识别中…" else "自动识别可用模型")
                }
            }

            // 模型能力
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("模型能力", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                SwitchRow("文字", cfg.capText) { save(cfg.copy(capText = it)) }
                SwitchRow("图片（识图）", cfg.capImage) { save(cfg.copy(capImage = it)) }
                Spacer(Modifier.height(6.dp))
                Text(
                    "勾选文字 = 能正常对话；勾选图片 = 会把图片发给模型识别。两个都勾是默认值。",
                    fontSize = 11.sp, lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Button(
                    onClick = {
                        testMsg = null
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { LlmClient.testConnection(cfg) }
                            r.onSuccess { testMsg = true to it }
                                .onFailure { testMsg = false to (it.message ?: "连接失败") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) { Text("连接测试") }
            }

            testMsg?.let { (ok, msg) ->
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = if (ok) Color(0xFFE6F7EC) else MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (ok) MbIcons.Check else MbIcons.Bell, null,
                            tint = if (ok) Color(0xFF1A9B4D) else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(msg, fontSize = 12.5.sp,
                            color = if (ok) Color(0xFF1A9B4D) else MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("提示：API Key 仅保存在本机数据库，不会上传到任何第三方（除了你自己填的模型服务）。",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp))
        }
    }

    if (showModelPicker) {
        MbDialog(
            onDismiss = { showModelPicker = false },
            title = "选择模型",
            content = {
                if (models.isEmpty()) {
                    Text("还没有模型列表，请先点「自动识别可用模型」", fontSize = 13.sp)
                } else {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(models, key = { it }) { m ->
                            Row(Modifier.fillMaxWidth().clickable {
                                save(cfg.copy(model = m)); showModelPicker = false
                            }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = m == cfg.model, onClick = {
                                    save(cfg.copy(model = m)); showModelPicker = false
                                })
                                Text(m, fontSize = 14.sp)
                            }
                        }
                    }
                }
            },
            buttons = { MbTextButton("关闭") { showModelPicker = false } }
        )
    }

    if (showCtxDialog) {
        var tmp by remember { mutableStateOf(cfg.contextLength.toString()) }
        MbDialog(
            onDismiss = { showCtxDialog = false },
            title = "上下文长度",
            content = {
                OutlinedTextField(value = tmp, onValueChange = { tmp = it.filter { c -> c.isDigit() } },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("token 数") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("默认 1,000,000（1M）。部分模型上限更小，超出会被服务端拒绝。",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            buttons = {
                MbTextButton("取消") { showCtxDialog = false }
                Spacer(Modifier.width(8.dp))
                MbTextButton("保存", primary = true) {
                    save(cfg.copy(contextLength = tmp.toLongOrNull() ?: 1_000_000L))
                    showCtxDialog = false
                }
            }
        )
    }
}


@Composable
private fun SectionTitle(t: String) {
    Text(t, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp))
}

private fun formatTokens(n: Long): String = when {
    n >= 1_000_000L -> "${n / 1_000_000}M"
    n >= 1000L -> "${n / 1000}K"
    else -> "$n"
}
