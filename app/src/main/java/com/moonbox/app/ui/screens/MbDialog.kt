package com.moonbox.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 月匣统一弹窗 —— 全部按软件配色/布局自绘，不使用系统 AlertDialog。
 * 圆角 20dp、固定最大宽度 340dp、缩放入场；按钮区右对齐、主按钮为实心胶囊。
 */
@Composable
fun MbDialog(
    onDismiss: () -> Unit,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
    buttons: @Composable RowScope.() -> Unit
) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val appear by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(170),
        label = "dialogIn"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier.fillMaxSize().padding(horizontal = 34.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp).graphicsLayer {
                    val s = 0.93f + 0.07f * appear
                    scaleX = s
                    scaleY = s
                    alpha = appear
                }
            ) {
                Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                    if (title != null) {
                        Text(
                            title, fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    Column(
                        Modifier.weight(1f, fill = false)
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState())
                    ) { content() }
                    Spacer(Modifier.height(18.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) { buttons() }
                }
            }
        }
    }
}

/** 弹窗按钮：primary = 实心主按钮；danger = 红色 */
@Composable
fun MbTextButton(
    text: String, primary: Boolean = false, enabled: Boolean = true,
    danger: Boolean = false, onClick: () -> Unit
) {
    val bg = when {
        !enabled -> if (primary) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
        primary && danger -> MaterialTheme.colorScheme.error
        primary -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.outline
        primary -> Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (primary) 20.dp else 16.dp, vertical = 10.dp)
            .defaultMinSize(minHeight = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, fontSize = 14.5.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            color = fg
        )
    }
}

/** 通用输入弹窗 */
@Composable
fun MbInputDialog(
    title: String, init: String, hint: String = "", multiline: Boolean = false,
    onDismiss: () -> Unit, onSave: (String) -> Unit
) {
    var tmp by remember { mutableStateOf(init) }
    MbDialog(
        onDismiss = onDismiss, title = title,
        content = {
            OutlinedTextField(
                value = tmp, onValueChange = { tmp = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = if (multiline) 150.dp else 58.dp),
                placeholder = { if (hint.isNotBlank()) Text(hint, fontSize = 13.sp) },
                singleLine = !multiline,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodyMedium
            )
        },
        buttons = {
            MbTextButton("取消") { onDismiss() }
            MbTextButton("保存", primary = true) { onSave(tmp) }
        }
    )
}

/** 通用确认弹窗（可选 3 秒倒数） */
@Composable
fun MbConfirmDialog(
    title: String, message: String, confirmText: String = "确定",
    countdown: Int = 0, danger: Boolean = true,
    onDismiss: () -> Unit, onConfirm: () -> Unit
) {
    var remain by remember { mutableStateOf(countdown) }
    LaunchedEffect(Unit) { while (remain > 0) { kotlinx.coroutines.delay(1000); remain-- } }
    MbDialog(
        onDismiss = onDismiss, title = title,
        content = {
            Text(message, fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (remain > 0) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { (countdown - remain).toFloat() / countdown.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.height(8.dp))
                Text("请稍候 $remain 秒…", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        buttons = {
            MbTextButton("取消") { onDismiss() }
            MbTextButton(
                if (remain > 0) "${remain}s" else confirmText,
                primary = true, danger = danger, enabled = remain == 0
            ) { onConfirm() }
        }
    )
}
