package com.moonbox.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 图片编辑器 —— 全屏独立页面（不放可滚动容器里，否则手势会被父级吞掉）。
 *
 * v0.1.7 关键修复：预览基准从「铺满裁切(cover)」改为「完整显示(fit)」。
 *   1× 时整张图都看得见（可能留黑边），不会再一进来就被截掉一部分；
 *   想要无黑边裁切，点「填满」按钮一键放大到刚好覆盖。
 *
 * 交互：双指缩放 / 单指拖动 / －＋ 按钮 / 左转右转 / 填满 / 重置；白框内为裁切结果。
 */
@Composable
fun ImageEditDialog(
    src: Bitmap,
    aspect: Float,
    onDismiss: () -> Unit,
    onDone: (Bitmap) -> Unit
) {
    var rotation by remember { mutableStateOf(0f) }
    val scaleState = remember { mutableStateOf(1f) }
    var scale by scaleState
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val rotated: Bitmap = remember(rotation) {
        if (rotation % 360f == 0f) src else {
            val m = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        }
    }

    val curScale by rememberUpdatedState(scale)
    val curOffset by rememberUpdatedState(offset)
    val curBox by rememberUpdatedState(boxSize)
    val curImg by rememberUpdatedState(rotated)

    fun panLimit(s: Float): Pair<Float, Float> {
        val w = curImg.width.toFloat()
        val h = curImg.height.toFloat()
        val boxW = curBox.width.toFloat()
        val boxH = curBox.height.toFloat()
        if (w <= 0f || h <= 0f || boxW <= 0f || boxH <= 0f) return 0f to 0f
        val fit = min(boxW / w, boxH / h)
        val iw = w * fit * s
        val ih = h * fit * s
        return max(0f, (iw - boxW) / 2f) to max(0f, (ih - boxH) / 2f)
    }

    fun zoomTo(target: Float, pan: Offset = Offset.Zero) {
        val ns = target.coerceIn(1f, 8f)
        val (mx, my) = panLimit(ns)
        scale = ns
        offset = Offset(
            (curOffset.x + pan.x).coerceIn(-mx, mx),
            (curOffset.y + pan.y).coerceIn(-my, my)
        )
    }

    fun fillBox() {
        val w = curImg.width.toFloat()
        val h = curImg.height.toFloat()
        val boxW = curBox.width.toFloat()
        val boxH = curBox.height.toFloat()
        if (w <= 0f || h <= 0f || boxW <= 0f || boxH <= 0f) return
        val fit = min(boxW / w, boxH / h)
        val cover = max(boxW / w, boxH / h)
        val need = (cover / fit).coerceIn(1f, 8f)
        val (mx, my) = panLimit(need)
        scale = need
        offset = Offset(curOffset.x.coerceIn(-mx, mx), curOffset.y.coerceIn(-my, my))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF0B0B0E))
                .statusBarsPadding().navigationBarsPadding()
        ) {
            // ── 顶栏 ──
            Row(
                Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text("取消", color = Color(0xFFC9CDD6), fontSize = 15.sp) }
                Spacer(Modifier.weight(1f))
                Text("编辑图片", color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF2B7FFF))
                        .clickable { onDone(cropBitmap(rotated, scale, offset, boxSize)) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text("完成", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
            }

            // ── 预览 + 裁切框 ──
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                var cw = maxWidth
                var ch = cw / aspect
                if (ch > maxHeight) { ch = maxHeight; cw = ch * aspect }

                Box(
                    Modifier.size(cw, ch)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black)
                        .onSizeChanged { boxSize = it }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val (mx, my) = panLimit(curScale)
                                val ns = (curScale * zoom).coerceIn(1f, 8f)
                                val (nmx, nmy) = panLimit(ns)
                                scale = ns
                                offset = Offset(
                                    (curOffset.x + pan.x).coerceIn(-nmx, nmx) + 0f,
                                    (curOffset.y + pan.y).coerceIn(-nmy, nmy) + 0f
                                )
                                if (mx == 0f && my == 0f && ns == 1f) offset = Offset.Zero
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = rotated.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center
                    )
                    // 白框 + 三分网格
                    Canvas(Modifier.fillMaxSize()) {
                        val sw = 1.6.dp.toPx()
                        drawRect(color = Color(0xE6FFFFFF), style = Stroke(sw))
                        for (i in 1..2) {
                            val x = size.width * i / 3f
                            val y = size.height * i / 3f
                            drawLine(Color(0x66FFFFFF), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                            drawLine(Color(0x66FFFFFF), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                    }
                }
            }

            // ── 底部工具条 ──
            Text(
                "1.0× 是整张图；白框内 = 裁切结果",
                color = Color(0xFF8A8F99), fontSize = 11.5.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                RoundTool("－") { zoomTo(curScale / 1.25f) }
                Spacer(Modifier.width(8.dp))
                ZoomLabel(scaleState)
                Spacer(Modifier.width(8.dp))
                RoundTool("＋") { zoomTo(curScale * 1.25f) }
                Spacer(Modifier.width(14.dp))
                RotateTool(clockwise = false) { rotation -= 90f; scale = 1f; offset = Offset.Zero }
                Spacer(Modifier.width(8.dp))
                RotateTool(clockwise = true) { rotation += 90f; scale = 1f; offset = Offset.Zero }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillButton("填满") { fillBox() }
                Spacer(Modifier.width(12.dp))
                PillButton("重置") { scale = 1f; offset = Offset.Zero }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun RoundTool(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF1C1F26))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium) }
}

/** 只订阅 scale 的小组件：缩放时只有它重组 */
@Composable
private fun ZoomLabel(state: androidx.compose.runtime.State<Float>) {
    Box(Modifier.width(58.dp), contentAlignment = Alignment.Center) {
        Text(
            String.format("%.1f×", state.value), color = Color.White, fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1F26))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 7.dp)
    ) { Text(label, color = Color(0xFFC9CDD6), fontSize = 12.5.sp) }
}

/** 旋转按钮：内置矢量图标，不依赖字体字形 */
@Composable
private fun RotateTool(clockwise: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF1C1F26))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            com.moonbox.app.ui.MbIcons.Refresh,
            contentDescription = if (clockwise) "右转" else "左转",
            modifier = Modifier.size(19.dp).graphicsLayer { scaleX = if (clockwise) 1f else -1f },
            tint = Color.White
        )
    }
}

/**
 * 按预览框与图片的可见交集裁切。
 * 预览框内图片按 ContentScale.Fit 铺放（再乘 scale、平移 offset），
 * 交集部分映射回源图像素坐标即可 —— scale = 1 时交集就是整张图。
 */
private fun cropBitmap(src: Bitmap, scale: Float, offset: Offset, boxSize: IntSize): Bitmap {
    if (boxSize.width <= 0 || boxSize.height <= 0) return src
    val w = src.width
    val h = src.height
    val boxW = boxSize.width.toFloat()
    val boxH = boxSize.height.toFloat()

    val fit = min(boxW / w, boxH / h)
    val imgW = w * fit * scale
    val imgH = h * fit * scale
    val left = (boxW - imgW) / 2f + offset.x
    val top = (boxH - imgH) / 2f + offset.y

    val vLeft = max(0f, left)
    val vTop = max(0f, top)
    val vRight = min(boxW, left + imgW)
    val vBottom = min(boxH, top + imgH)
    val vw = vRight - vLeft
    val vh = vBottom - vTop
    if (vw <= 0.5f || vh <= 0.5f) return src

    val srcPerPx = 1f / (fit * scale)
    val sx = ((vLeft - left) * srcPerPx).roundToInt().coerceIn(0, w - 1)
    val sy = ((vTop - top) * srcPerPx).roundToInt().coerceIn(0, h - 1)
    val cw = (vw * srcPerPx).roundToInt().coerceIn(1, w - sx)
    val ch = (vh * srcPerPx).roundToInt().coerceIn(1, h - sy)
    return try {
        Bitmap.createBitmap(src, sx, sy, cw, ch)
    } catch (_: Throwable) { src }
}
