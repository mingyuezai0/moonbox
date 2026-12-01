package com.moonbox.app.ai

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import com.moonbox.app.data.ImageGenConfig
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 极简生图客户端（OpenAI 兼容 /images/generations）。
 * 支持返回 url 或 b64_json 两种形式，拿到图片后统一落到本地 img 目录，返回本地路径。
 */
object ImageClient {

    /**
     * @param cfg    生图配置（apiKey / baseUrl / model / size）
     * @param prompt 画面描述
     * @param prefix 本地文件名前缀（区分角色）
     * @return 本地图片绝对路径；失败返回 Result.failure
     */
    fun generate(ctx: Context, cfg: ImageGenConfig, prompt: String, prefix: String = "gen"): Result<String> {
        if (!cfg.usable) return Result.failure(Exception("未配置生图模型"))
        if (prompt.isBlank()) return Result.failure(Exception("画面描述为空"))
        return try {
            // baseUrl 留空时沿用全局 chat 接口的域名
            val base = cfg.baseUrl.trim().trimEnd('/')
            if (base.isBlank()) return Result.failure(Exception("未填写生图接口地址"))
            val url = URL("$base/images/generations")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20000
                readTimeout = 180000
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = JSONObject().apply {
                put("model", cfg.model)
                put("prompt", prompt.take(1800))
                put("n", 1)
                // "ai" = 由 AI 自定尺寸，不传 size 让服务端自己决定
                if (cfg.size.isNotBlank() && cfg.size != "ai") put("size", cfg.size)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            if (code !in 200..299) return Result.failure(Exception("生图失败 HTTP $code: ${text.take(200)}"))

            val data = JSONObject(text).optJSONArray("data")
                ?: return Result.failure(Exception("生图返回格式异常"))
            if (data.length() == 0) return Result.failure(Exception("生图没有返回图片"))
            val first = data.getJSONObject(0)
            val b64 = first.optString("b64_json")
            val remote = first.optString("url")

            val bytes: ByteArray = when {
                b64.isNotBlank() -> Base64.decode(b64, Base64.DEFAULT)
                remote.isNotBlank() -> download(remote)
                else -> return Result.failure(Exception("生图返回里没有图片数据"))
            }
            if (bytes.isEmpty()) return Result.failure(Exception("图片数据为空"))
            // 简单校验确实是图片
            if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) == null) {
                return Result.failure(Exception("返回的不是有效图片"))
            }
            val dir = File(ctx.filesDir, "img").apply { mkdirs() }
            val f = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
            FileOutputStream(f).use { it.write(bytes) }
            Result.success(f.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 检测该接口下可用的模型（GET {base}/models），用于生图配置页的「检测可用模型」 */
    fun listModels(cfg: ImageGenConfig): Result<List<String>> {
        if (cfg.apiKey.isBlank()) return Result.failure(Exception("请先填写 API Key"))
        val base = cfg.baseUrl.trim().trimEnd('/')
        if (base.isBlank()) return Result.failure(Exception("请先填写接口地址"))
        return try {
            val url = URL("$base/models")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 25000
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
                setRequestProperty("Content-Type", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            if (code !in 200..299) return Result.failure(Exception("HTTP $code: ${text.take(200)}"))
            val arr = JSONObject(text).optJSONArray("data") ?: return Result.success(emptyList())
            val out = ArrayList<String>()
            for (i in 0 until arr.length()) {
                val id = arr.getJSONObject(i).optString("id")
                if (id.isNotBlank()) out.add(id)
            }
            Result.success(out.sorted())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 把本地图片缩到 maxSide 以内，编成 data:image/jpeg;base64,... 供多模态接口使用 */
    fun dataUrl(path: String, maxSide: Int = 768): String? {
        return try {
            val f = File(path)
            if (!f.exists()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sample > maxSide) sample *= 2
            val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            val out = java.io.ByteArrayOutputStream()
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (_: Throwable) {
            null
        }
    }

    private fun download(url: String): ByteArray {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 120000
            setRequestProperty("User-Agent", "Moonbox/1.0")
        }
        c.inputStream.use { return it.readBytes() }
    }

    /** 连接测试：只发一个最小请求，看是否被接受 */
    fun test(cfg: ImageGenConfig, ctx: Context): Result<String> {
        val r = generate(ctx, cfg, "a small test image, plain gradient", "imgtest")
        return r.map { "生图成功：$it" }
    }
}
