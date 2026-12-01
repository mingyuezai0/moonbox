package com.moonbox.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.ImageUtil
import kotlin.math.abs

// ─────────────────────────────────────────────────────────────
// 全屏看图组件（全局复用）
//   · 双指缩放 1f~6f
//   · 放大后单指拖动
//   · 双击：>1× 回 1×，否则放大到 2.5×
//   · 未放大时下滑关闭
//   · 右上角关闭按钮 / 底部文件名
// 纯黑背景，不跟随主题（夜间自适应由"黑底+白字"直接满足）
// ─────────────────────────────────────────────────────────────

/** 全屏看图：path 传 null 即关闭（不显示任何内容） */
@Composable
fun ImageViewerDialog(path: String?, onDismiss: () -> Unit) {
    if (path == null) return

    Dialog(
        onDismissRequest = onDismiss,
        // 关键：去掉平台默认宽度，让 Dialog 能铺满整屏
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ImageViewerContent(path = path, onDismiss = onDismiss)
    }
}

/** 记住"当前要看的图片"：返回 (打开函数, 挂在页面根部的 Dialog 宿主) */
@Composable
fun rememberImageViewer(): Pair<(String) -> Unit, @Composable () -> Unit> {
    // 当前要看的图片路径（页面重组后依然保留）
    val current = remember { mutableStateOf<String?>(null) }
    // 打开函数：写入路径即可弹出全屏看图
    val open: (String) -> Unit = { p: String -> current.value = p }
    // 宿主：挂到页面最后；path 为 null 时自身不渲染
    val host: @Composable () -> Unit = {
        ImageViewerDialog(path = current.value, onDismiss = { current.value = null })
    }
    return open to host
}

/** 另一种用法：外部自己持有 MutableState<String?>，把宿主挂到页面根部即可 */
@Composable
fun ImageViewerHost(state: MutableState<String?>) {
    ImageViewerDialog(path = state.value, onDismiss = { state.value = null })
}

/** 实际的看图内容：黑底 + 手势 + 关闭按钮 + 文件名 */
@Composable
private fun ImageViewerContent(path: String, onDismiss: () -> Unit) {
    // 位图按路径缓存，避免重组时重复解码
    val bitmap = remember(path) { ImageUtil.load(path) }

    // 缩放 / 位移：只在图形层读取，配合 graphicsLayer 的 lambda 在绘制阶段读状态，
    // 拖拽过程不触发重组（性能关键）
    var scale by remember(path) { mutableStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }
    // 未放大时的下滑累计距离，仅用于"下滑关闭"判定，不参与图像位移
    var pullDown by remember(path) { mutableStateOf(0f) }

    // 下滑关闭阈值：约 110dp
    val closeThreshold = with(LocalDensity.current) { 110.dp.toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    // 绘制阶段读取 scale / offset，改状态不会每帧重组
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    // 手势 1：缩放 + 拖动 + 下滑关闭
                    .pointerInput(path) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val atMinZoom = scale <= 1.001f
                            // 未放大时，明显的竖向单指下拉 = 关闭手势
                            if (atMinZoom && zoom <= 1.001f && abs(pan.y) > abs(pan.x)) {
                                pullDown += pan.y
                                if (pullDown > closeThreshold) {
                                    pullDown = 0f
                                    onDismiss()
                                }
                            } else {
                                pullDown = 0f
                                val ns = (scale * zoom).coerceIn(1f, 6f)
                                scale = ns
                                // scale 回到 1× 时不允许拖动，位移直接归零
                                offset = if (ns <= 1f) {
                                    Offset.Zero
                                } else {
                                    Offset(offset.x + pan.x, offset.y + pan.y)
                                }
                            }
                        }
                    }
                    // 手势 2：双击（与上面分开写，避免 detectTapGestures 被 transform 打断）
                    .pointerInput(path) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1f) {
                                    // 已放大 → 回到 1× 原位
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    // 原始大小 → 放大到 2.5×
                                    scale = 2.5f
                                }
                            }
                        )
                    }
            )
        } else {
            // 文件不存在 / 解码失败时的兜底提示
            Text(
                "图片加载失败",
                color = Color(0x99FFFFFF),
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 右上角关闭按钮：44dp 圆形半透明黑底 + 白色叉
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 12.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0x66000000))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MbIcons.Close,
                contentDescription = "关闭",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        // 底部文件名
        Text(
            text = path.substringAfterLast('/'),
            color = Color(0x99FFFFFF), // 白色 60%
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp, start = 24.dp, end = 24.dp)
        )
    }
}
