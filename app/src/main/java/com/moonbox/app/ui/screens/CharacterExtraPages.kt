package com.moonbox.app.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.ModelConfig
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.ImageUtil

/**
 * 角色扩展页：外观设定（0~5 张外貌参考图 + 生图许可）/ 角色专属模型。
 *
 * 弹窗统一走 MbDialog / MbConfirmDialog，不用系统 AlertDialog；
 * 颜色全部取 MaterialTheme.colorScheme，夜间自动适配。
 */

/** 每张外貌图边长 / 网格自适应最小宽度 */
private val LOOK_SIZE = 100.dp
private const val LOOK_MAX = 5

// ══════════════════════════════════════════════════════════════
// 1) 外观 + 生图许可
// ══════════════════════════════════════════════════════════════

@Composable
fun AppearancePage(
    repo: Repository,
    characterId: Long,
    characterName: String,
    onBack: () -> Unit,
    onChanged: () -> Unit
) {
    val ctx = LocalContext.current
    // 图片路径列表（0~5 张）
    var looks by remember { mutableStateOf(repo.appearance(characterId)) }
    // 生图许可三元组：(私聊, 群聊, 动态)
    var perms by remember { mutableStateOf(repo.genPerms(characterId)) }
    // 选图后待裁剪的 Bitmap
    var pendingBmp by remember { mutableStateOf<Bitmap?>(null) }
    // 待确认删除的图片路径
    var deleting by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { u ->
            val b = ImageUtil.loadFromUri(ctx, u)
            if (b != null) pendingBmp = b
        }
    }

    /** 写回图片列表并通知外部刷新 */
    fun persist(list: List<String>) {
        repo.setAppearance(characterId, list)
        looks = repo.appearance(characterId)
        onChanged()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("外观设定", onBack)

        // ── 说明卡片 ──
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(12.dp)
        ) {
            Text(
                "上传 0~5 张 TA 的外貌设定图。之后聊到外貌、衣着时 AI 会参考这些图，" +
                        "也有可能在私聊里给你发一张按这些图生成的照片。",
                fontSize = 12.sp, lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ── 图片区（网格给 weight(1f)，高度确定，不进 verticalScroll） ──
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(looks, key = { it }) { path ->
                LookTile(path = path, onDelete = { deleting = path })
            }
            // 满 5 张后不再出现「＋」入口
            if (looks.size < LOOK_MAX) {
                item {
                    AddLookTile {
                        if (looks.size >= LOOK_MAX) {
                            Toast.makeText(ctx, "最多 $LOOK_MAX 张", Toast.LENGTH_SHORT).show()
                        } else {
                            picker.launch("image/*")
                        }
                    }
                }
            }
        }

        // ── 分隔线 + 生图许可 ──
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
            Text(
                "AI 可以在哪些地方调用生图",
                fontSize = 13.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
            )
            SwitchRow("私聊", perms.first) { on ->
                perms = perms.copy(first = on)
                repo.setGenPerms(characterId, perms.first, perms.second, perms.third)
                onChanged()
            }
            SwitchRow("群聊", perms.second) { on ->
                perms = perms.copy(second = on)
                repo.setGenPerms(characterId, perms.first, perms.second, perms.third)
                onChanged()
            }
            SwitchRow("动态", perms.third) { on ->
                perms = perms.copy(third = on)
                repo.setGenPerms(characterId, perms.first, perms.second, perms.third)
                onChanged()
            }
        }
        Text(
            "关掉后，TA 在这些场景里不会调用生图接口。",
            fontSize = 11.sp, lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp)
        )
    }

    // ── 选图 → 裁剪 → 保存 ──
    // 已满 5 张时不弹出编辑器（避免覆盖已有图片）
    val editingBmp = pendingBmp
    if (editingBmp != null && looks.size < LOOK_MAX) {
        ImageEditDialog(
            editingBmp, aspect = 3f / 4f,
            onDismiss = { pendingBmp = null },
            onDone = { cropped ->
                val p = ImageUtil.saveEdited(ctx, cropped, "look_$characterId")
                if (p != null) {
                    persist((looks + p).take(LOOK_MAX))
                }
                pendingBmp = null
            }
        )
    }

    // ── 删除二次确认 ──
    deleting?.let { path ->
        MbConfirmDialog(
            title = "删除外观图",
            message = "从「$characterName」的外貌设定里移除这张图？后续生成照片时不会再参考它。",
            confirmText = "删除",
            onDismiss = { deleting = null },
            onConfirm = {
                persist(looks.filter { it != path })
                deleting = null
            }
        )
    }
}

/** 单张外观图：100dp 圆角方块 + 右上角半透明删除按钮 */
@Composable
private fun LookTile(path: String, onDelete: () -> Unit) {
    val bmp = remember(path) { ImageUtil.load(path) }
    Box(
        Modifier.size(LOOK_SIZE).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (bmp != null) {
            Image(
                bmp.asImageBitmap(), null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    MbIcons.Photo, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        // 右上角删除
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp)
                .clip(CircleShape)
                .background(Color(0x8A000000))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(MbIcons.Close, "删除", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

/** 「＋」新增入口：浅色虚线风格方块 */
@Composable
private fun AddLookTile(onClick: () -> Unit) {
    Box(
        Modifier.size(LOOK_SIZE).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                MbIcons.Plus, "添加",
                tint = Color(0xFF2B7FFF),
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "添加图片", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════
// 2) 角色专属模型
// ══════════════════════════════════════════════════════════════

@Composable
fun CharacterModelPage(
    repo: Repository,
    characterId: Long,
    characterName: String,
    onBack: () -> Unit,
    onChanged: () -> Unit
) {
    // 初值：角色专属配置（留空项在数据层就是空串 / 0）
    val init = remember { repo.characterModel(characterId) }
    val global = remember { repo.modelConfig() }

    var apiKey by remember { mutableStateOf(init.apiKey) }
    var baseUrl by remember { mutableStateOf(init.baseUrl) }
    var modelName by remember { mutableStateOf(init.model) }
    var ctxLen by remember {
        mutableStateOf(if (init.contextLength > 0L) init.contextLength.toString() else "")
    }
    var temp by remember {
        mutableStateOf(if (init.temperature > 0f) init.temperature.toString() else "")
    }
    var showKey by remember { mutableStateOf(false) }
    var think by remember { mutableStateOf(init.thinkLevel.ifBlank { "default" }) }
    var capText by remember { mutableStateOf(init.capText) }
    var capImage by remember { mutableStateOf(init.capImage) }

    /** 组装 ModelConfig：留空即「跟随全局」（数据层用空串 / 0 表示） */
    fun buildCfg(): ModelConfig {
        // 上下文长度：正数照用；写 0 / 留空 = 跟随全局；其余非法输入回落到默认
        val lenParsed = ctxLen.trim().toLongOrNull()
        val len = when {
            lenParsed != null -> if (lenParsed > 0L) lenParsed else 0L
            ctxLen.isBlank() -> 0L
            else -> 1_000_000L
        }
        // 温度：0 < t <= 2 照用；写 0 / 留空 = 跟随全局；其余非法输入回落到默认
        val tempParsed = temp.trim().toFloatOrNull()
        val t = when {
            tempParsed != null -> if (tempParsed > 0f) tempParsed.coerceAtMost(2f) else 0f
            temp.isBlank() -> 0f
            else -> 0.8f
        }
        return ModelConfig(
            apiKey = apiKey.trim(),
            baseUrl = baseUrl.trim(),
            model = modelName.trim(),
            contextLength = len,
            temperature = t,
            thinkLevel = think,
            capText = capText,
            capImage = capImage
        )
    }

    fun save() {
        repo.saveCharacterModel(characterId, buildCfg())
        onChanged()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("专属模型", onBack, action = {
            TextButton(onClick = { save() }) { Text("保存") }
        })

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(bottom = 40.dp)
        ) {
            // ── 说明卡片 ──
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        "「$characterName」的专属模型",
                        fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "留空的项会跟随「设置 → 模型」里的全局配置。全部留空 = 完全使用全局模型。",
                        fontSize = 12.sp, lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ExtraSectionTitle("接口")
            // API Key
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("API Key", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("留空跟随全局（${global.apiKey.ifBlank { "未配置" }}）") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    visualTransformation = if (showKey) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                if (showKey) MbIcons.EyeOff else MbIcons.Lock,
                                if (showKey) "隐藏" else "显示",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
            // Base URL
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("Base URL", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("留空跟随全局（${global.baseUrl}）") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "兼容 OpenAI 格式的任意服务；只填这一项也能单独给 TA 换服务商。",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            ExtraSectionTitle("模型")
            // 模型名
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("模型名", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("留空跟随全局（${global.model.ifBlank { "未选择" }}）")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            // 上下文长度
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("上下文长度", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = ctxLen,
                    onValueChange = { v -> ctxLen = v.filter { it.isDigit() } },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("留空跟随全局（${global.contextLength}）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "单位 token，默认 1,000,000（1M）。部分模型上限更小，超出会被服务端拒绝。",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            // 温度
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("温度", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = temp,
                    onValueChange = { v -> temp = v.filter { c -> c.isDigit() || c == '.' } },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("留空跟随全局（${global.temperature}）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "0 ~ 2，越大越发散；写 0 也按「跟随全局」处理。",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            // 思考等级
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("思考等级", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.moonbox.app.data.ThinkLevel.ALL.forEach { lv ->
                        val sel = if (lv == "default") (think == "default" || think.isBlank()) else think == lv
                        Box(
                            Modifier.clip(RoundedCornerShape(12.dp))
                                .background(if (sel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { think = lv }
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
                    "default 不传参、由服务端决定；off/low/high/max 会附加 reasoning_effort 等字段。",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            // 模型能力
            Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                Text("模型能力", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("文字", fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = capText, onCheckedChange = { capText = it })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("图片（识图）", fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = capImage, onCheckedChange = { capImage = it })
                }
                Spacer(Modifier.height(4.dp))
                Text("勾选文字 = 能对话；勾选图片 = 会把图片发给模型识别。保存后生效。",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // ── 底部按钮 ──
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        apiKey = ""
                        baseUrl = ""
                        modelName = ""
                        ctxLen = ""
                        temp = ""
                        repo.saveCharacterModel(
                            characterId,
                            ModelConfig(
                                apiKey = "",
                                baseUrl = "",
                                model = "",
                                contextLength = 0L,
                                temperature = 0f
                            )
                        )
                        onChanged()
                    },
                    modifier = Modifier.weight(1f).height(44.dp)
                ) { Text("清空，跟随全局", fontSize = 13.5.sp) }
                Button(
                    onClick = { save() },
                    modifier = Modifier.weight(1f).height(44.dp)
                ) { Text("保存", fontSize = 13.5.sp) }
            }
        }
    }
}

/** 分段标题（与模型设置页同款小灰字，本文件独立避免同名冲突） */
@Composable
private fun ExtraSectionTitle(t: String) {
    Text(
        t, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp)
    )
}
