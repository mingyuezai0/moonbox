package com.moonbox.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.util.Base64
import com.moonbox.app.data.Character
import com.moonbox.app.data.Repository
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32

/**
 * 角色卡导入 / 导出（纯逻辑，不含 UI）。
 *
 * 支持 4 种格式：
 *  - MD   ：人类可读的 Markdown（`# 名字` + `## 人设 / 签名 / 关系 / 记忆 / 关键词`）
 *  - TXT  ：一行一项的纯文本（`名字：xxx` / `记忆：` 后每行一条 / `关键词：词|说明`）
 *  - JSON ：酒馆 character card v2 结构（data 里放标准字段，extensions.moonbox 放月匣私有数据）
 *  - PNG  ：酒馆 / SillyTavern 角色卡 —— 普通 PNG 里插入一个 `tEXt` chunk，
 *           keyword = `chara`，内容是 base64(UTF-8 的 v2 JSON)；部分工具用 `ccv3`，读的时候两个都试。
 *
 * PNG chunk 结构（大端）：
 *    长度(4) + type(4) + data + CRC32(4)，CRC32 覆盖 type + data，这一点不能算错。
 * tEXt 的 data = keyword(Latin-1) + 0x00 + text(UTF-8)。
 *
 * 依赖仅限 JDK + Android SDK（java.util.zip.CRC32 / android.util.Base64 / org.json），无第三方库。
 */
object CharacterCard {

    enum class Format(val label: String, val ext: String) {
        MD("Markdown", "md"), TXT("纯文本", "txt"), JSON("JSON", "json"), PNG("酒馆角色卡 PNG", "png")
    }

    /** 酒馆角色卡写在这个关键字里；导入时 [KEY_CHARA] 与 [KEY_CCV3] 都会尝试 */
    private const val KEY_CHARA = "chara"
    private const val KEY_CCV3 = "ccv3"

    /** 导出目录名（ctx.filesDir/exports） */
    private const val EXPORT_DIR = "exports"

    /** PNG 文件签名 89 50 4E 47 0D 0A 1A 0A */
    private val PNG_SIG = byteArrayOf(
        0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte(),
        0x0D.toByte(), 0x0A.toByte(), 0x1A.toByte(), 0x0A.toByte()
    )

    // ══════════════════════════════ 导出 ══════════════════════════════

    /** 导出：返回写好的文件名（文件写在 ctx.filesDir/exports 下），失败返回 null */
    fun export(
        ctx: Context,
        repo: Repository,
        characterId: Long,
        format: Format
    ): String? = try {
        val ch = repo.character(characterId)
        if (ch == null) {
            null
        } else {
            val dir = File(ctx.filesDir, EXPORT_DIR)
            if (!dir.exists()) dir.mkdirs()
            val fileName = "${sanitize(ch.name)}_${stamp()}.${format.ext}"
            val file = File(dir, fileName)
            when (format) {
                Format.MD -> file.writeText(buildMarkdown(ch, repo), Charsets.UTF_8)
                Format.TXT -> file.writeText(buildPlainText(ch, repo), Charsets.UTF_8)
                Format.JSON -> file.writeText(buildCardJson(ch, repo).toString(2), Charsets.UTF_8)
                Format.PNG -> {
                    // 底图（400×600 竖直渐变）→ PNG 字节 → 插入 chara tEXt chunk → 落盘
                    val png = renderCardPng(ch.name)
                    val payload = Base64.encodeToString(
                        buildCardJson(ch, repo).toString().toByteArray(Charsets.UTF_8),
                        Base64.NO_WRAP
                    )
                    file.writeBytes(pngInsertText(png, KEY_CHARA, payload))
                }
            }
            fileName
        }
    } catch (e: Exception) {
        null
    }

    /** Markdown：`# 名字` + 五个二级标题，末尾留一行标记 */
    private fun buildMarkdown(ch: Character, repo: Repository): String {
        val mem = repo.memories(ch.id, false)
        val kws = repo.keywords(ch.id, false)
        val sb = StringBuilder()
        sb.append("# ").append(ch.name).append("\n\n")
        sb.append("## 人设\n\n").append(ch.persona.trim()).append("\n\n")
        sb.append("## 签名\n\n").append(ch.signature.trim()).append("\n\n")
        sb.append("## 关系\n\n").append(ch.relationship.trim()).append("\n\n")
        sb.append("## 记忆\n\n")
        mem.forEach { sb.append("- ").append(oneLine(it.text)).append("\n") }
        sb.append("\n## 关键词\n\n")
        kws.forEach { sb.append("- ").append(oneLine(it.word)).append("：").append(oneLine(it.detail)).append("\n") }
        sb.append("\n<!-- moonbox character card -->\n")
        return sb.toString()
    }

    /** 纯文本：一行一项，记忆与关键词各自成行 */
    private fun buildPlainText(ch: Character, repo: Repository): String {
        val mem = repo.memories(ch.id, false)
        val kws = repo.keywords(ch.id, false)
        val sb = StringBuilder()
        sb.append("名字：").append(oneLine(ch.name)).append("\n")
        sb.append("人设：").append(oneLine(ch.persona)).append("\n")
        sb.append("签名：").append(oneLine(ch.signature)).append("\n")
        sb.append("关系：").append(oneLine(ch.relationship)).append("\n")
        sb.append("记忆：\n")
        mem.forEach { sb.append(oneLine(it.text)).append("\n") }
        sb.append("关键词：\n")
        kws.forEach { sb.append("关键词：").append(oneLine(it.word)).append("|").append(oneLine(it.detail)).append("\n") }
        sb.append("\n<!-- moonbox character card -->\n")
        return sb.toString()
    }

    /** 酒馆 v2 JSON：标准字段 + extensions.moonbox（月匣私有数据） */
    private fun buildCardJson(ch: Character, repo: Repository): JSONObject {
        val data = JSONObject()
        data.put("name", ch.name)
        data.put("description", ch.persona)
        data.put("personality", ch.signature)
        data.put("scenario", "")
        data.put("first_mes", "")
        data.put("mes_example", "")
        data.put("creator_notes", ch.relationship)
        data.put("system_prompt", "")
        data.put("post_history_instructions", "")
        data.put("tags", JSONArray())
        data.put("creator", "月匣")
        data.put("character_version", "")
        data.put("alternate_greetings", JSONArray())

        val mb = JSONObject()
        val memArr = JSONArray()
        repo.memories(ch.id, false).forEach { memArr.put(it.text) }
        mb.put("memory", memArr)

        val kwArr = JSONArray()
        repo.keywords(ch.id, false).forEach { k ->
            kwArr.put(JSONObject().put("word", k.word).put("detail", k.detail))
        }
        mb.put("keywords", kwArr)

        val lookArr = JSONArray()
        repo.appearance(ch.id).forEach { lookArr.put(it) }
        mb.put("appearance", lookArr)

        mb.put("signature", ch.signature)
        mb.put("relationship", ch.relationship)
        data.put("extensions", JSONObject().put("moonbox", mb))

        return JSONObject()
            .put("spec", "chara_card_v2")
            .put("spec_version", "2.0")
            .put("data", data)
    }

    /**
     * 画 400×600 的竖直渐变底图（#2B7FFF → 深蓝）再压成 PNG 字节。
     * 用 Bitmap.createBitmap + Canvas，不引入任何网络图片。
     */
    private fun renderCardPng(name: String): ByteArray {
        val w = 400
        val h = 600
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF2B7FFF.toInt(), 0xFF1B4FBF.toInt(), 0xFF0A1730.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        // 右下角一圈柔光，避免整张图太呆板
        paint.shader = null
        paint.color = 0x22FFFFFF
        canvas.drawCircle(w * 0.84f, h * 0.88f, w * 0.44f, paint)

        // 角色名 + 小字标注
        paint.color = 0xFFFFFFFF.toInt()
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 46f
        paint.setFakeBoldText(true)
        canvas.drawText(name.take(10), 36f, h * 0.78f, paint)
        paint.color = 0xCCFFFFFF.toInt()
        paint.textSize = 20f
        paint.setFakeBoldText(false)
        canvas.drawText("月匣 · 角色卡", 38f, h * 0.78f + 34f, paint)

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    // ══════════════════════════════ 导入 ══════════════════════════════

    /** 从本地文件 / URI 导入并创建角色，返回新角色 id；失败返回 null */
    fun importFrom(ctx: Context, repo: Repository, uri: Uri): Long? = try {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null || bytes.isEmpty()) {
            null
        } else {
            // PNG 优先按酒馆卡解析；解析不出 chara/ccv3 时退回文本行规则
            val card = if (isPng(bytes)) {
                parseTavernPng(bytes) ?: parseFromText(decodeText(bytes))
            } else {
                parseFromText(decodeText(bytes))
            }
            if (card.name.isBlank() && card.persona.isBlank() &&
                card.memory.isEmpty() && card.keywords.isEmpty()
            ) {
                null
            } else {
                val safeName = sanitize(card.name.ifBlank { "导入角色" })
                val newId = repo.createCharacter(safeName)

                // createCharacter 返回的是计数，取回时按 id + 名字双重校验，避免删过角色后错位
                val fresh = repo.character(newId)?.takeIf { it.name == safeName }
                    ?: repo.characters().filter { it.name == safeName }.maxByOrNull { it.id }
                if (fresh != null) {
                    repo.updateCharacter(
                        fresh.copy(
                            persona = card.persona,
                            signature = card.signature,
                            relationship = card.relationship,
                            // 旧字段也写一份，供只看 character.memory / keywords 的老逻辑兜底
                            memory = card.memory.joinToString("；").take(2000),
                            keywords = card.keywords.joinToString("、") {
                                if (it.second.isBlank()) it.first else "${it.first}：${it.second}"
                            }.take(2000)
                        )
                    )
                }
                card.memory.take(40).forEach { repo.addMemory(newId, false, it) }
                card.keywords.take(30).forEach { (word, detail) ->
                    repo.saveKeyword(0, newId, false, word, detail)
                }
                runCatching { repo.addFavorite("导入角色：$safeName", "来自角色卡") }
                newId
            }
        }
    } catch (e: Exception) {
        null
    }

    /** 根据文件名或内容猜测格式 */
    fun guessFormat(name: String, head: ByteArray): Format {
        if (isPng(head)) return Format.PNG
        when (name.lowercase(Locale.US).substringAfterLast('.', "")) {
            "md", "markdown" -> return Format.MD
            "txt", "text" -> return Format.TXT
            "json" -> return Format.JSON
            "png" -> return Format.PNG
        }
        // 没有可用扩展名：看内容头部
        val text = String(head.copyOf(minOf(head.size, 512)), Charsets.UTF_8).trimStart()
        return when {
            text.startsWith("{") || text.startsWith("[") -> Format.JSON
            text.startsWith("<!--") || text.lines().any { it.trimStart().startsWith("# ") } -> Format.MD
            else -> Format.TXT
        }
    }

    // ── 解析：酒馆 PNG ──

    /** 扫描全部 tEXt chunk，依次尝试 chara / ccv3（base64 解码后当成 v2/v1 JSON 读） */
    private fun parseTavernPng(bytes: ByteArray): Card? {
        val chunks = pngReadTextChunks(bytes)
        for (key in listOf(KEY_CHARA, KEY_CCV3)) {
            val raw = chunks.firstOrNull { it.first.equals(key, ignoreCase = true) }?.second
                ?: continue
            val json = decodeBase64Text(raw) ?: continue
            parseJsonCard(json)?.let { return it }
        }
        // 关键字大小写/别名兜底：带 card 字样的 tEXt 也试一把
        for ((k, v) in chunks) {
            if (!k.contains("char", ignoreCase = true)) continue
            val json = decodeBase64Text(v) ?: continue
            parseJsonCard(json)?.let { return it }
        }
        // 最后一道兜底：直接在字节里找 chara / ccv3，取后面连续的 base64 字符
        return scanForCard(bytes)
    }

    /** 在整份 PNG 字节里搜 chara / ccv3，把后面连续的 base64 串解出来 */
    private fun scanForCard(png: ByteArray): Card? {
        for (kw in listOf(KEY_CHARA, KEY_CCV3)) {
            val needle = kw.toByteArray(Charsets.ISO_8859_1)
            var from = 0
            while (from < png.size) {
                val idx = indexOfBytes(png, needle, from)
                if (idx < 0) break
                from = idx + needle.size
                var p = from
                // 跳过 keyword 与 data 之间的 0x00 / 0x01
                while (p < png.size && (png[p] == 0.toByte() || png[p] == 1.toByte())) p++
                val sb = StringBuilder()
                while (p < png.size) {
                    val ch = (png[p].toInt() and 0xFF).toChar()
                    if (ch.isLetterOrDigit() || ch == '+' || ch == '/' || ch == '=') {
                        sb.append(ch); p++
                    } else break
                }
                if (sb.length > 40) {
                    decodeBase64Text(sb.toString())?.let { js ->
                        parseJsonCard(js)?.let { return it }
                    }
                }
            }
        }
        return null
    }

    private fun indexOfBytes(hay: ByteArray, needle: ByteArray, start: Int): Int {
        if (needle.isEmpty() || hay.size < needle.size) return -1
        var i = start
        while (i <= hay.size - needle.size) {
            var j = 0
            while (j < needle.size && hay[i + j] == needle[j]) j++
            if (j == needle.size) return i
            i++
        }
        return -1
    }

    /** base64（或本来就是明文的 JSON）→ JSON 字符串；解不出返回 null */
    private fun decodeBase64Text(raw: String): String? {
        val s = raw.trim().replace("\n", "").replace("\r", "").replace(" ", "")
        if (s.isEmpty()) return null
        if (s.startsWith("{")) return s
        // 补上 base64 的 padding（有的工具会省掉 =）
        val padded = when (s.length % 4) {
            2 -> "$s=="
            3 -> "$s="
            else -> s
        }
        val flags = intArrayOf(
            Base64.NO_WRAP,
            Base64.DEFAULT,
            Base64.NO_WRAP or Base64.URL_SAFE,
            Base64.URL_SAFE
        )
        for (cand in listOf(padded, s)) {
            for (f in flags) {
                try {
                    val plain = String(Base64.decode(cand, f), Charsets.UTF_8).trim()
                    if (plain.startsWith("{") || plain.startsWith("[")) return plain
                } catch (_: Exception) {
                    // 换下一种变体
                }
            }
        }
        return null
    }

    // ── 解析：JSON（v2 优先，v1 平铺兜底）──

    private fun parseJsonCard(json: String): Card? {
        val root = try {
            JSONObject(json.trim())
        } catch (e: Exception) {
            return null
        }
        // v2：字段在 data 里；v1：平铺在根上
        val data = root.optJSONObject("data") ?: root

        val ext = data.optJSONObject("extensions")?.optJSONObject("moonbox")

        val name = data.optString("name", "").ifBlank { root.optString("name", "") }
        var persona = data.optString("description", "")
        if (persona.isBlank()) persona = data.optString("scenario", "")

        val signature = ext?.optString("signature", "").orEmpty()
            .ifBlank { data.optString("personality", "") }
        val relationship = ext?.optString("relationship", "").orEmpty()
            .ifBlank { data.optString("creator_notes", "") }

        val memory = ArrayList<String>()
        ext?.optJSONArray("memory")?.let { arr ->
            for (i in 0 until arr.length()) {
                val v = arr.opt(i) ?: continue
                val t = v.toString().trim()
                if (t.isNotEmpty() && t != "null") memory.add(t)
            }
        }

        val keywords = ArrayList<Pair<String, String>>()
        ext?.optJSONArray("keywords")?.let { arr ->
            for (i in 0 until arr.length()) {
                when (val v = arr.opt(i)) {
                    is JSONObject -> {
                        val w = v.optString("word", "").ifBlank { v.optString("name", "") }.trim()
                        if (w.isNotEmpty()) {
                            val d = v.optString("detail", "").ifBlank { v.optString("description", "") }
                            keywords.add(w to d.trim())
                        }
                    }

                    is String -> if (v.isNotBlank()) keywords.add(splitKwLine(v))
                    else -> Unit
                }
            }
        }

        if (name.isBlank() && persona.isBlank() && memory.isEmpty() && keywords.isEmpty()) return null
        return Card(name.trim(), persona.trim(), signature.trim(), relationship.trim(),
            memory.distinct(), keywords.distinct())
    }

    // ── 解析：文本（MD 段落 + key：value 行）──

    private fun parseFromText(text: String): Card {
        val trimmed = text.trim()
        if (trimmed.startsWith("{")) parseJsonCard(trimmed)?.let { return it }
        val md = parseMarkdownSections(text)
        val kv = parseKeyValueLines(text)
        return Card(
            name = md.name.ifBlank { kv.name },
            persona = md.persona.ifBlank { kv.persona },
            signature = md.signature.ifBlank { kv.signature },
            relationship = md.relationship.ifBlank { kv.relationship },
            memory = if (md.memory.isNotEmpty()) md.memory else kv.memory,
            keywords = if (md.keywords.isNotEmpty()) md.keywords else kv.keywords
        )
    }

    /** `##` 标题分段：人设 / 签名 / 关系 / 记忆（- 列表）/ 关键词（- 词：说明） */
    private fun parseMarkdownSections(text: String): Card {
        var name = ""
        val secs = LinkedHashMap<String, MutableList<String>>()
        var cur = ""
        for (raw in text.lines()) {
            val t = raw.trim()
            if (t.isEmpty()) continue
            if (t.startsWith("#")) {
                val level = t.takeWhile { it == '#' }.length
                val title = t.drop(level).trim()
                if (level == 1) {
                    if (name.isBlank()) name = title
                    cur = ""
                } else {
                    cur = title
                    secs.getOrPut(title) { ArrayList() }
                }
                continue
            }
            if (t.startsWith("<!--")) continue
            if (cur.isNotEmpty()) secs[cur]?.add(t)
        }

        fun section(vararg keys: String): String =
            secs.entries.firstOrNull { e -> keys.any { e.key.contains(it, ignoreCase = true) } }
                ?.value?.joinToString("\n")?.trim() ?: ""

        val persona = section("人设", "设定", "描述", "persona", "description")
        val signature = section("签名", "signature")
        val relationship = section("关系", "relationship")

        val memory = ArrayList<String>()
        secs.entries.firstOrNull { it.key.contains("记忆") || it.key.equals("memory", true) }
            ?.value?.forEach { line ->
                val item = stripBullet(line)
                if (item.isNotEmpty()) memory.add(item)
            }

        val keywords = ArrayList<Pair<String, String>>()
        secs.entries.firstOrNull {
            it.key.contains("关键词") || it.key.contains("关键字") || it.key.equals("keywords", true)
        }?.value?.forEach { line ->
            val item = stripBullet(line)
            if (item.isNotEmpty()) keywords.add(splitKwLine(item))
        }

        return Card(name.trim(), persona, signature, relationship,
            memory.distinct(), keywords.distinct())
    }

    /** `名字：xxx` 这类一行一项（TXT 主格式；"记忆：" 之后的连续行都算记忆） */
    private fun parseKeyValueLines(text: String): Card {
        var name = ""
        var persona = ""
        var signature = ""
        var relationship = ""
        val memory = ArrayList<String>()
        val keywords = ArrayList<Pair<String, String>>()
        var mode = ""

        for (raw in text.lines()) {
            val t = raw.trim()
            if (t.isEmpty()) continue
            if (t.startsWith("#") || t.startsWith("<!--")) continue

            val kv = splitKvLine(t)
            if (kv != null) {
                val key = normalizeKey(kv.first)
                val value = kv.second.trim()
                when (key) {
                    "名字", "名称", "姓名", "角色名", "name", "character" -> {
                        if (name.isBlank()) name = value
                        mode = ""
                    }

                    "人设", "设定", "描述", "角色设定", "persona", "description", "desc" -> {
                        if (persona.isBlank()) persona = value
                        mode = ""
                    }

                    "签名", "个性签名", "signature" -> {
                        if (signature.isBlank()) signature = value
                        mode = ""
                    }

                    "关系", "人物关系", "relationship" -> {
                        if (relationship.isBlank()) relationship = value
                        mode = ""
                    }

                    "记忆", "memory", "记忆条目" -> {
                        mode = "memory"
                        if (value.isNotBlank()) memory.add(stripBullet(value))
                    }

                    "关键词", "关键字", "keywords", "keyword" -> {
                        mode = "keywords"
                        if (value.isNotBlank()) keywords.add(splitKwLine(value))
                    }

                    else -> if (mode == "memory" && value.isNotBlank()) {
                        // 记忆模式下遇到带冒号的续行，整行都算一条记忆
                        memory.add(stripBullet(t))
                    }
                }
                continue
            }

            val item = stripBullet(t)
            if (item.isBlank()) continue
            when (mode) {
                "memory" -> memory.add(item)
                "keywords" -> keywords.add(splitKwLine(item))
            }
        }

        return Card(name, persona, signature, relationship,
            memory.distinct(), keywords.distinct())
    }

    // ══════════════════════════════ PNG chunk ══════════════════════════════

    private fun isPng(bytes: ByteArray): Boolean {
        if (bytes.size < PNG_SIG.size) return false
        for (i in PNG_SIG.indices) if (bytes[i] != PNG_SIG[i]) return false
        return true
    }

    /**
     * 在 IHDR 之后插入一个 tEXt chunk（PNG 要求 IHDR 是第一个 chunk）。
     * 找不到 IHDR 时退到 IEND 之前，最后再退到文件末尾。
     */
    private fun pngInsertText(png: ByteArray, keyword: String, text: String): ByteArray {
        if (!isPng(png)) return png
        var pos = 8
        var insertAt = -1
        var beforeIend = -1
        while (pos + 12 <= png.size) {
            val len = readIntBE(png, pos)
            if (len < 0 || pos.toLong() + 12L + len.toLong() > png.size.toLong()) break
            val type = String(png, pos + 4, 4, Charsets.ISO_8859_1)
            val end = pos + 12 + len
            if (type == "IHDR") {
                insertAt = end
                break
            }
            if (type == "IEND") {
                beforeIend = pos
                break
            }
            pos = end
        }
        val at = when {
            insertAt > 0 -> insertAt
            beforeIend > 0 -> beforeIend
            else -> png.size
        }
        val chunk = buildTextChunk(keyword, text)
        val out = ByteArray(png.size + chunk.size)
        System.arraycopy(png, 0, out, 0, at)
        System.arraycopy(chunk, 0, out, at, chunk.size)
        System.arraycopy(png, at, out, at + chunk.size, png.size - at)
        return out
    }

    /** 组装 tEXt chunk：长度 + type + (keyword + 0x00 + UTF-8 文本) + CRC32(type+data) */
    private fun buildTextChunk(keyword: String, text: String): ByteArray {
        val kw = keyword.toByteArray(Charsets.ISO_8859_1)
        val body = text.toByteArray(Charsets.UTF_8)
        val data = ByteArray(kw.size + 1 + body.size)
        System.arraycopy(kw, 0, data, 0, kw.size)
        data[kw.size] = 0x00.toByte()
        System.arraycopy(body, 0, data, kw.size + 1, body.size)

        val type = "tEXt".toByteArray(Charsets.ISO_8859_1)
        val crc = CRC32()
        crc.update(type)   // CRC 覆盖 type
        crc.update(data)   // 以及 data，不含长度字段

        val out = ByteArray(4 + 4 + data.size + 4)
        System.arraycopy(writeIntBE(data.size), 0, out, 0, 4)
        System.arraycopy(type, 0, out, 4, 4)
        System.arraycopy(data, 0, out, 8, data.size)
        System.arraycopy(writeIntBE(crc.value.toInt()), 0, out, 8 + data.size, 4)
        return out
    }

    /** 扫描所有 tEXt chunk，返回 (keyword, 文本) 列表 */
    private fun pngReadTextChunks(png: ByteArray): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        if (!isPng(png)) return out
        var pos = 8
        while (pos + 12 <= png.size) {
            val len = readIntBE(png, pos)
            if (len < 0 || pos.toLong() + 12L + len.toLong() > png.size.toLong()) break
            val type = String(png, pos + 4, 4, Charsets.ISO_8859_1)
            val dataStart = pos + 8
            val dataEnd = dataStart + len
            if (type == "tEXt" && len > 0) {
                var zero = -1
                for (i in dataStart until dataEnd) {
                    if (png[i].toInt() == 0) {
                        zero = i
                        break
                    }
                }
                if (zero > dataStart) {
                    val kw = String(png, dataStart, zero - dataStart, Charsets.ISO_8859_1)
                    val txt = String(png, zero + 1, dataEnd - zero - 1, Charsets.UTF_8)
                    out.add(kw to txt)
                }
            } else if (type == "iTXt" && len > 0) {
                // keyword \0 compFlag(1) compMethod(1) langTag \0 translatedKeyword \0 text
                var zero = -1
                for (i in dataStart until dataEnd) {
                    if (png[i].toInt() == 0) { zero = i; break }
                }
                if (zero > dataStart && zero + 3 < dataEnd) {
                    val kw = String(png, dataStart, zero - dataStart, Charsets.ISO_8859_1)
                    val compFlag = png[zero + 1].toInt()
                    var p = zero + 3                     // 跳过 compFlag 与 compMethod
                    while (p < dataEnd && png[p].toInt() != 0) p++   // langTag
                    p++
                    while (p < dataEnd && png[p].toInt() != 0) p++   // translatedKeyword
                    p++
                    if (p < dataEnd) {
                        val payload = png.copyOfRange(p, dataEnd)
                        val txt = if (compFlag == 1) inflate(payload) else String(payload, Charsets.UTF_8)
                        if (!txt.isNullOrBlank()) out.add(kw to txt)
                    }
                }
            } else if (type == "zTXt" && len > 0) {
                var zero = -1
                for (i in dataStart until dataEnd) {
                    if (png[i].toInt() == 0) { zero = i; break }
                }
                if (zero > dataStart && zero + 2 < dataEnd) {
                    val kw = String(png, dataStart, zero - dataStart, Charsets.ISO_8859_1)
                    val txt = inflate(png.copyOfRange(zero + 2, dataEnd))   // 跳过 compMethod
                    if (!txt.isNullOrBlank()) out.add(kw to txt)
                }
            }
            if (type == "IEND") break
            pos = dataEnd + 4   // 跳过 CRC
        }
        return out
    }

    /** zlib 解压（zTXt / 压缩的 iTXt） */
    private fun inflate(data: ByteArray): String? = try {
        val inf = java.util.zip.Inflater()
        inf.setInput(data)
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (!inf.finished()) {
            val n = inf.inflate(buf)
            if (n <= 0) break
            out.write(buf, 0, n)
        }
        inf.end()
        String(out.toByteArray(), Charsets.UTF_8)
    } catch (_: Throwable) {
        null
    }

    private fun readIntBE(b: ByteArray, off: Int): Int =        ((b[off].toInt() and 0xFF) shl 24) or
                ((b[off + 1].toInt() and 0xFF) shl 16) or
                ((b[off + 2].toInt() and 0xFF) shl 8) or
                (b[off + 3].toInt() and 0xFF)

    private fun writeIntBE(v: Int): ByteArray = byteArrayOf(
        (v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte()
    )

    // ══════════════════════════════ 小工具 ══════════════════════════════

    /** 解析结果（内部用） */
    private data class Card(
        val name: String = "",
        val persona: String = "",
        val signature: String = "",
        val relationship: String = "",
        val memory: List<String> = emptyList(),
        val keywords: List<Pair<String, String>> = emptyList()
    )

    /** UTF-8 解码并去掉 BOM */
    private fun decodeText(bytes: ByteArray): String {
        var b = bytes
        if (b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) {
            b = b.copyOfRange(3, b.size)
        }
        return String(b, Charsets.UTF_8)
    }

    /** 第一处 `：` 或 `:` 切成 key / value；没有分隔符返回 null */
    private fun splitKvLine(line: String): Pair<String, String>? {
        for (sep in charArrayOf('：', ':')) {
            val i = line.indexOf(sep)
            if (i > 0) return line.substring(0, i) to line.substring(i + 1)
        }
        return null
    }

    /** 关键词行 `词|说明` / `词：说明` → (词, 说明) */
    private fun splitKwLine(line: String): Pair<String, String> {
        val t = stripBullet(line)
        for (sep in charArrayOf('|', '｜', '：', ':')) {
            val i = t.indexOf(sep)
            if (i > 0) return t.substring(0, i).trim() to t.substring(i + 1).trim()
        }
        return t.trim() to ""
    }

    /** 去掉 Markdown 的 `- ` / `* ` / `• ` 前缀 */
    private fun stripBullet(s: String): String {
        var t = s.trim()
        while (t.isNotEmpty() && (t[0] == '-' || t[0] == '*' || t[0] == '•' || t[0] == '·')) {
            t = t.substring(1).trim()
        }
        return t
    }

    private fun normalizeKey(k: String): String =
        k.trim().lowercase(Locale.US).replace(" ", "").replace("\t", "")

    /** 多行文本压成一行（记忆 / 关键词写进 MD、TXT 时不破坏行结构） */
    private fun oneLine(s: String): String =
        s.replace("\r", " ").replace("\n", " ").replace(Regex("\\s+"), " ").trim()

    /** 文件名安全化：只留字母数字与少量符号 */
    private fun sanitize(name: String): String {
        val sb = StringBuilder()
        for (c in name.trim()) {
            sb.append(
                if (c.isLetterOrDigit() || c == '-' || c == '_' || c == '·' ||
                    c == '（' || c == '）' || c == '(' || c == ')'
                ) c else '_'
            )
        }
        val s = sb.toString().trim('_', '.', ' ')
        return (if (s.isBlank()) "character" else s).take(24)
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
}
