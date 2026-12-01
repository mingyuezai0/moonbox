package com.moonbox.app.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.ai.ImageClient
import com.moonbox.app.data.ImageGenConfig
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 生图模型设置：AI 有生图需求时（发照片 / 动态配图）走这个接口 */
@Composable
fun ImageModelPage(repo: Repository, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var cfg by remember { mutableStateOf(repo.imageConfig()) }
    var testing by remember { mutableStateOf(false) }
    var testMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    // 检测可用模型
    var detecting by remember { mutableStateOf(false) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var showModels by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun save(new: ImageGenConfig) {
        cfg = new
        repo.saveImageConfig(new)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("生图模型", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {

            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("AI 想给你发照片、或者给动态配图时，会调用这个接口。留空则不生图。",
                    fontSize = 12.5.sp, lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))

            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                FieldLabel("API Key")
                OutlinedTextField(
                    value = cfg.apiKey,
                    onValueChange = { save(cfg.copy(apiKey = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("sk-...", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    textStyle = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(14.dp))
                FieldLabel("接口地址")
                OutlinedTextField(
                    value = cfg.baseUrl,
                    onValueChange = { save(cfg.copy(baseUrl = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("https://api.openai.com/v1", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    textStyle = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                Text("会请求 {接口地址}/images/generations，兼容 OpenAI 格式即可",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                FieldLabel("模型名")
                OutlinedTextField(
                    value = cfg.model,
                    onValueChange = { save(cfg.copy(model = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("gpt-image-1 / dall-e-3 / flux-schnell …", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    textStyle = MaterialTheme.typography.bodyMedium
                )
                // 「检测可用模型」：拉 {接口地址}/models，列出来点一下就填进模型名
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = {
                            detecting = true
                            testMsg = null
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { ImageClient.listModels(cfg) }
                                detecting = false
                                if (r.isSuccess) {
                                    val list = r.getOrNull().orEmpty()
                                    models = list
                                    if (list.isEmpty()) {
                                        testMsg = false to "接口没有返回模型列表，请手动填写"
                                    } else {
                                        showModels = true
                                        testMsg = true to "检测到 ${list.size} 个可用模型，点选一个即可"
                                    }
                                } else {
                                    models = emptyList()
                                    testMsg = false to (r.exceptionOrNull()?.message ?: "检测失败")
                                }
                            }
                        },
                        enabled = !detecting
                    ) {
                        Text(if (detecting) "检测中…" else "检测可用模型", fontSize = 12.5.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                FieldLabel("尺寸")
                // 四个胶囊分两行，避免一行放不下
                listOf(
                    listOf("1024x1024", "1024x1792"),
                    listOf("1792x1024", "ai")
                ).forEach { rowSizes ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowSizes.forEach { s ->
                            SizeChip(
                                text = if (s == "ai") "AI 自定尺寸" else s,
                                selected = cfg.size == s,
                                modifier = Modifier.weight(1f)
                            ) { save(cfg.copy(size = s)) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text("选「AI 自定尺寸」时不传 size，由生图接口自己决定画面比例。",
                    fontSize = 11.sp, lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        testing = true; testMsg = null
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { ImageClient.test(cfg, ctx) }
                            testing = false
                            testMsg = r.isSuccess to (r.getOrNull() ?: (r.exceptionOrNull()?.message ?: "失败"))
                        }
                    },
                    enabled = !testing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(if (testing) "生成中…" else "测试生图", fontSize = 13.5.sp) }
                Button(
                    onClick = { save(cfg) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("保存", fontSize = 13.5.sp) }
            }

            testMsg?.let { (ok, msg) ->
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (ok) Color(0x1A1A9B4D) else Color(0x1AFF4D4F))
                    .padding(12.dp)) {
                    Text(msg, fontSize = 12.5.sp, lineHeight = 18.sp,
                        color = if (ok) Color(0xFF1A9B4D) else Color(0xFFFF4D4F))
                }
            }
        }
    }

    // 可用模型列表弹窗
    if (showModels) {
        MbDialog(
            onDismiss = { showModels = false },
            title = "可用模型",
            content = {
                if (models.isEmpty()) {
                    Text("没有检测到模型。", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                        items(models) { m ->
                            val sel = cfg.model == m
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        save(cfg.copy(model = m))
                                        showModels = false
                                        testMsg = true to "已选择模型：$m"
                                    }
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    m, fontSize = 13.sp, lineHeight = 18.sp,
                                    color = if (sel) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (sel) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(MbIcons.Check, null, Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            buttons = { MbTextButton("关闭") { showModels = false } }
        )
    }
}

@Composable
private fun SizeChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, fontSize = 12.sp, maxLines = 1, textAlign = TextAlign.Center,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FieldLabel(t: String) {
    Text(t, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(5.dp))
}
