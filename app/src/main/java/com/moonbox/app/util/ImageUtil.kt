package com.moonbox.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.AvatarShape
import java.io.File
import java.io.FileOutputStream

object ImageUtil {

    /** 载入原始 Bitmap（用于裁剪） */
    fun loadFromUri(context: Context, uri: Uri): Bitmap? = try {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    } catch (e: Exception) { null }

    /** 保存已编辑（旋转/裁切/缩放）后的 Bitmap —— 无损 PNG，不降质 */
    fun saveEdited(context: Context, bmp: Bitmap, prefix: String): String? = try {
        val dir = File(context.filesDir, "img").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        file.absolutePath
    } catch (e: Exception) { null }

    /** 兼容旧的直接复制（缩到 maxSide） */
    fun copyToInternal(context: Context, uri: Uri, prefix: String): String? {
        val bmp = loadFromUri(context, uri) ?: return null
        val scaled = scaleDown(bmp, 2048)
        return saveEdited(context, scaled, prefix)
    }

    fun scaleDown(bmp: Bitmap, maxSide: Int): Bitmap {
        val max = maxOf(bmp.width, bmp.height)
        if (max <= maxSide) return bmp
        val ratio = maxSide.toFloat() / max
        return Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true)
    }

    // 位图 LRU 缓存（关键性能优化：避免每帧 decodeFile）
    private val bmpCache = object : android.util.LruCache<String, Bitmap>(32) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }

    /**
     * 读取用于显示的图片（头像/背景/动态图）。
     * 按 maxSide 做 inSampleSize 降采样，避免 12MP 原图直接进内存造成卡顿与 OOM；
     * 需要原图时请用 [loadFromUri]。
     */
    fun load(path: String, maxSide: Int = 1440): Bitmap? {
        if (path.isBlank()) return null
        val key = "$path@$maxSide"
        bmpCache.get(key)?.let { return it }
        return try {
            if (!File(path).exists()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sample > maxSide) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val b = BitmapFactory.decodeFile(path, opts)
            if (b != null) bmpCache.put(key, b)
            b
        } catch (e: Exception) { null }
    }

    fun invalidate(path: String) {
        if (path.isBlank()) return
        bmpCache.snapshot().keys.filter { it.startsWith("$path@") }.forEach { bmpCache.remove(it) }
    }
}

/** 头像：支持圆形/方形，有图用图，无图用首字 */
@Composable
fun AvatarView(
    initial: String, sizeDp: Int, seed: Int,
    path: String = "", group: Boolean = false,
    shape: AvatarShape = AvatarShape.CIRCLE
) {
    val bmp = remember(path) { ImageUtil.load(path) }
    val colors = listOf(
        Color(0xFF5B8DEF), Color(0xFF48B7A8), Color(0xFFE0869A),
        Color(0xFF8B7FD6), Color(0xFF7CA85C), Color(0xFFD9A05B)
    )
    val bg = if (group) Color(0xFF4C9AFF) else colors[Math.abs(seed) % colors.size]
    val clipMod = if (shape == AvatarShape.CIRCLE)
        Modifier.clip(CircleShape)
    else
        Modifier.clip(RoundedCornerShape((sizeDp * 0.18f).dp))
    Box(
        Modifier.size(sizeDp.dp).then(clipMod).background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(bmp.asImageBitmap(), null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(initial.take(1), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = (sizeDp * 0.4f).sp)
        }
    }
}
