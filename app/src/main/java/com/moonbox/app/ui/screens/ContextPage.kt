package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.ContextStat
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons

/**
 * 上下文管理页：看当前对话的 token 占用、缓存命中、自动压缩阈值，
 * 并可手动把较早的消息压缩成一条摘要。
 *
 * 数据全部来自 Repository（同进程同步读 SQLite + SharedPreferences），
 * 所以每次写操作后只需自增 [tick] 即重新取值。
 */
@Composable
fun ContextPage(repo: Repository, convId: Long, onBack: () -> Unit, onChanged: () -> Unit) {
    var tick by remember { mutableStateOf(0) }
    var showThreshold by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var compressResult by remember { mutableStateOf<Int?>(null) }

    // 会话 → 角色 → 该角色实际生效的上下文上限（角色专属优先，留空跟随全局）
    val conv = remember(convId, tick) { repo.conversation(convId) }
    val limitTokens: Long = remember(convId, tick) {
        val characterId = conv?.characterId ?: 0L
        val len = repo.effectiveModel(characterId).contextLength
        if (len > 0L) len else 1_000_000L
    }
    val stat: ContextStat = remember(convId, tick, limitTokens) {
        repo.contextStat(convId, limitTokens)
    }
    val threshold: Int = remember(tick) { repo.compressThreshold() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("上下文", onBack)

        Column(
            Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = 14.dp, bottom = 18.dp)
        ) {
            // ── 顶部大号进度卡 ──
            ContextUsageCard(stat, Modifier.padding(horizontal = 16.dp))

            Spacer(Modifier.height(14.dp))

            // ── 详情卡 ──
            Column(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                ContextDetailRow("已用 token", "${stat.usedTokens}")
                HorizontalDivider(
                    Modifier.padding(start = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = 0.6.dp
                )
                ContextDetailRow("上下文上限", "${stat.limitTokens}")
                HorizontalDivider(
                    Modifier.padding(start = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = 0.6.dp
                )
                ContextDetailRow("缓存命中", "${stat.cachedTokens} tokens（${stat.cacheHitPercent}%）")
                HorizontalDivider(
                    Modifier.padding(start = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = 0.6.dp
                )
                // 阈值行：点击弹选项弹窗
                ContextDetailRow(
                    title = "自动压缩阈值",
                    value = "$threshold%",
                    onClick = { showThreshold = true }
                )
            }

            // ── 压缩结果提示 ──
            compressResult?.let { n ->
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(MbIcons.Check, null, Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (n > 0) "已压缩 $n 条消息，最近 8 条已保留" else "暂时没有可以压缩的较早消息（对话不足 9 条）",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // ── 底部主操作 ──
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Button(
                onClick = { showConfirm = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                )
            ) {
                Icon(MbIcons.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("立即压缩当前上下文", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    // ── 阈值选择弹窗 ──
    if (showThreshold) {
        MbDialog(
            onDismiss = { showThreshold = false },
            title = "自动压缩阈值",
            content = {
                Text(
                    "上下文达到该比例时，会自动把较早的对话压缩掉。",
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                listOf(50, 60, 70, 80, 90).forEach { v ->
                    ThresholdOptionRow(
                        value = v,
                        selected = v == threshold,
                        onClick = {
                            repo.setCompressThreshold(v)
                            tick++          // 阈值变了 → 详情卡重新取数
                        }
                    )
                }
            },
            buttons = {
                MbTextButton("关闭") { showThreshold = false }
            }
        )
    }

    // ── 压缩确认弹窗 ──
    if (showConfirm) {
        MbConfirmDialog(
            title = "压缩上下文",
            message = "会把较早的消息替换成一条摘要，无法恢复。确定压缩吗？",
            confirmText = "确认压缩",
            danger = false,
            onDismiss = { showConfirm = false },
            onConfirm = {
                showConfirm = false
                val n = repo.compressContext(convId, 8)
                compressResult = n
                tick++              // 重新取 stat：条数 / token / 缓存都变了
                onChanged()         // 通知上层刷新会话列表
            }
        )
    }
}

/* ───────────────────────── 组件 ───────────────────────── */

/** 顶部大号百分比进度卡：44sp 数字 + 用量行 + 进度条 + 灰字统计 */
@Composable
private fun ContextUsageCard(stat: ContextStat, modifier: Modifier = Modifier) {
    val percentColor = when {
        stat.percent >= 80 -> MaterialTheme.colorScheme.error
        stat.percent >= 50 -> Color(0xFFFFB020)
        else -> MaterialTheme.colorScheme.primary
    }
    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "${stat.percent}%",
            fontSize = 44.sp,
            fontWeight = FontWeight.Bold,
            color = percentColor
        )
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("当前 / 上限", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${stat.usedTokens} / ${stat.limitTokens} tokens",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { stat.percent / 100f },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = percentColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "共 ${stat.messageCount} 条消息 · 缓存命中 ${stat.cacheHitPercent}%",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 左右两栏行：左标题 14sp，右值 13sp 灰；传 onClick 则显示箭头并可点击 */
@Composable
private fun ContextDetailRow(
    title: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    val rowModifier = if (onClick != null) {
        Modifier.fillMaxWidth().clickable(onClick = onClick)
    } else {
        Modifier.fillMaxWidth()
    }
    Row(
        rowModifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(
                value,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(MbIcons.ChevronRight, null, Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 阈值弹窗里的单个选项（圆点单选） */
@Composable
private fun ThresholdOptionRow(value: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(18.dp)
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "$value%",
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(MbIcons.Check, null, Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary)
        }
    }
}
