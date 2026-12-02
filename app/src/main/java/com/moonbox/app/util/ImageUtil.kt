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

    /**
     * 存图去重：内容完全相同的图片只保存一份（用内容哈希做文件名）。
     * 用户/多个 AI 发同一张图时不会重复占空间。
     */
    fun saveEditedDedup(context: Context, bmp: Bitmap, prefix: String): String? = try {
        val dir = File(context.filesDir, "img").apply { mkdirs() }
        val tmp = File(dir, "tmp_${System.currentTimeMillis()}.png")
        FileOutputStream(tmp).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val md = java.security.MessageDigest.getInstance("MD5")
        val hash = md.digest(tmp.readBytes()).joinToString("") { "%02x".format(it) }
        val target = File(dir, "img_$hash.png")
        if (target.exists()) {
            tmp.delete()
            target.absolutePath
        } else {
            if (tmp.renameTo(target)) target.absolutePath
            else { tmp.copyTo(target, overwrite = true); tmp.delete(); target.absolutePath }
        }
    } catch (_: Throwable) {
        try { saveEdited(context, bmp, prefix) } catch (_: Throwable) { null }
    }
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

    /**
     * 把任意类型的文件原样复制到内部存储（不限格式、不限体积，流式复制）。
     * 文件名保持原样，重名时加时间戳前缀。
     */
    fun copyAnyFile(context: Context, uri: Uri, prefix: String): String? {
        return try {
            val dir = File(context.filesDir, "files").apply { mkdirs() }
            var name = "file"
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) {
                        val n = c.getString(idx)
                        if (!n.isNullOrBlank()) name = n
                    }
                }
            } catch (_: Throwable) { }
            val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val target = File(dir, "${prefix}_${System.currentTimeMillis()}_$safe")
            val input = context.contentResolver.openInputStream(uri)
            if (input == null) return null
            input.use { ins -> FileOutputStream(target).use { out -> ins.copyTo(out, 64 * 1024) } }
            target.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    /** 人类可读体积 */
    fun humanSize(path: String): String = try {
        val len = File(path).length()
        when {
            len >= 1024L * 1024 * 1024 -> String.format("%.1f GB", len / 1024.0 / 1024 / 1024)
            len >= 1024L * 1024 -> String.format("%.1f MB", len / 1024.0 / 1024)
            len >= 1024L -> String.format("%.0f KB", len / 1024.0)
            else -> "$len B"
        }
    } catch (_: Throwable) { "" }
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
