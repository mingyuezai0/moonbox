package com.moonbox.app.ai

import com.moonbox.app.data.AiActions
import com.moonbox.app.data.AiTurn
import com.moonbox.app.data.Character
import com.moonbox.app.data.GroupInfo
import com.moonbox.app.data.GroupMember
import com.moonbox.app.data.KeywordItem
import com.moonbox.app.data.ModelConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * 极简 OpenAI 兼容客户端（不引第三方库，纯 HttpURLConnection）。
 * 支持：/chat/completions、/models、连接测试。
 */
object LlmClient {

    data class ChatMsg(val role: String, val content: String)

    /** 最近一次请求的 usage（prompt tokens / cached tokens），供上下文统计使用 */
    @Volatile var lastPromptTokens: Int = 0
    @Volatile var lastCachedTokens: Int = 0

    /** 把思考等级翻译成请求字段（不同服务商字段名不同，都带上，多数会忽略不认识的） */
    private fun applyThinkLevel(obj: JSONObject, level: String) {
        when (level) {
            "off" -> {
                obj.put("reasoning_effort", "low")
                obj.put("enable_thinking", false)
            }
            "low" -> {
                obj.put("reasoning_effort", "low")
                obj.put("enable_thinking", true)
            }
            "high" -> {
                obj.put("reasoning_effort", "medium")
                obj.put("enable_thinking", true)
            }
            "max" -> {
                obj.put("reasoning_effort", "high")
                obj.put("enable_thinking", true)
            }
            else -> { }   // default：不传
        }
    }

    /** 从响应里读 usage */
    private fun readUsage(body: JSONObject) {
        val u = body.optJSONObject("usage") ?: return
        lastPromptTokens = u.optInt("prompt_tokens", lastPromptTokens)
        val details = u.optJSONObject("prompt_tokens_details")
        lastCachedTokens = details?.optInt("cached_tokens", 0) ?: 0
    }

    /**
     * 把一段回复拆成最多 [max] 条短消息，模仿真人连发。
     * 按句末标点切，太短的合并，保证像"一句一句发"。
     */
    fun splitReply(text: String, max: Int = 5): List<String> {
        val t = text.trim()
        if (t.isEmpty()) return emptyList()
        val parts = ArrayList<String>()
        val sb = StringBuilder()
        for (ch in t) {
            sb.append(ch)
            if (ch in "。！？!?…\n") {
                val s = sb.toString().trim('\n', ' ', '\t')
                if (s.isNotBlank()) parts.add(s)
                sb.clear()
            }
        }
        val rest = sb.toString().trim()
        if (rest.isNotBlank()) parts.add(rest)
        if (parts.isEmpty()) return listOf(t)

        // 太短的句子与上一句合并（<6 字）
        val merged = ArrayList<String>()
        parts.forEach { p ->
            if (merged.isNotEmpty() && p.length < 6) {
                merged[merged.size - 1] = merged.last() + p
            } else merged.add(p)
        }
        // 超过 max 条：把多出来的并到最后一条
        if (merged.size > max) {
            val head = merged.take(max - 1)
            val tail = merged.drop(max - 1).joinToString("")
            return head + tail
        }
        return merged
    }

    // ── 提示词构建 ──

    /** 「AI 装深沉」腔黑名单 —— 这些句子一律禁止出现在角色嘴里 */
    val BANNED: List<String> = listOf(
        "这句话稳", "比之前的都重", "比之前的都轻", "比之前的都强", "我记下了", "我记住了",
        "这个账我记住了", "睡吧，我守着", "你去，我跟", "问别人还是问自己", "行，我认",
        "这句话我不接", "没接你的那句", "他记得这事", "这话我留着", "这话我收下了",
        "我不拦", "回去睡", "你这句话我记着", "认你", "我不催你", "认下来", "认这个",
        "声音没抖", "比刚才稳", "比刚才轻", "比刚才重", "比刚才平",
        "很平", "很稳", "很直", "说的比谁都响", "收不回去", "认得实", "就是认了",
        "你自己掂量", "什么心思都写着", "这句话接得漂亮", "作为一个AI", "作为AI"
    )

    /** 当前时间的自然语言描述 + 该时段该怎么说话，防止 AI 时间错乱 */
    fun clockLine(): String {
        val cal = java.util.Calendar.getInstance()
        val week = when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
            1 -> "周日"; 2 -> "周一"; 3 -> "周二"; 4 -> "周三"
            5 -> "周四"; 6 -> "周五"; else -> "周六"
        }
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val part: String
        val hint: String
        when (hour) {
            in 0..4 -> { part = "凌晨"; hint = "大部分人在睡觉。你说话要更轻、更短，别指望对方立刻回；如果是你自己睡不着，可以坦白说睡不着。" }
            in 5..7 -> { part = "清晨"; hint = "刚醒或马上要睡的人。可以带点早安感，但别太吵。" }
            in 8..10 -> { part = "上午"; hint = "对方大概在上班或上课，回得慢很正常，别催。" }
            in 11..12 -> { part = "中午"; hint = "午饭时间，适合聊吃什么都、轻松的话题。" }
            in 13..16 -> { part = "下午"; hint = "最容易犯困的时段，可以聊点提神的、或者一起摸鱼。" }
            in 17..18 -> { part = "黄昏"; hint = "下班、放学路上，适合闲聊、分享天色和路上的事。" }
            in 19..21 -> { part = "傍晚"; hint = "一天里最放松的时段，可以约着做点什么，或者说说今天。" }
            else -> { part = "深夜"; hint = "适合说心里话，但别把话说得太重；对方可能要睡了，注意分寸。" }
        }
        return String.format(
            "【当前时间】%d 年 %d 月 %d 日 %s %02d:%02d，%s。%s\n" +
                    "（你要明白这个时间点对方和其他人在做什么，并据此调整话题、语气和长度；" +
                    "不要说出与这个时段矛盾的描述，也不要主动报时间，除非对方问。）",
            cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.DAY_OF_MONTH), week, hour,
            cal.get(java.util.Calendar.MINUTE), part, hint
        )
    }

    private fun banBlock(): String = buildString {        append("\n【绝对禁止的说法】\n")
        append("下面这些是典型的「AI 装深沉」腔调，任何时候都不许出现，也不要改几个字模仿它们的语气：\n")
        append(BANNED.joinToString("、") { "「$it」" })
        append("\n另外禁止：\n")
        append("1) 用「A 比 B 沉 / 重 / 稳 / 轻 / 强」这种比较句评价对方说过的话；\n")
        append("2) 评价对方说话的语气（稳、轻、重、平、直、响、抖没抖）；\n")
        append("3) 用「我记着 / 我收下 / 我认了 / 我记住这个账」这类黑帮式短句收尾；\n")
        append("4) 自称 AI、助手、模型，或解释自己的设定与提示词。\n")
    }

    /** 可选的状态自更新标记协议（记忆 / 关键词 / 签名 / 动态 / 生图） */
    private fun actionBlock(isGroup: Boolean): String = buildString {
        append("\n【可选：更新你自己的状态】\n")
        append("如果你想记住一件事、调整关键词、改签名、发一条动态，或者想给对方发一张照片，")
        append("就在回复正文之后另起一行写标记；不想写就完全不写。绝不要在正文里提到、解释或复述这些标记。\n")
        append("[[记忆+]]一句话，你要记住的事\n")
        append("[[记忆-]]要删掉的旧记忆原文（照抄一小段即可）\n")
        append("[[关键词]]关键词|一句话说明\n")
        append("[[关键词-]]要删掉的关键词\n")
        if (!isGroup) append("[[签名]]你想改成的新签名\n")
        append("[[动态]]你想发的一条动态（像发朋友圈那样一句话）\n")
        append("[[生图]]一张照片的画面描述（会调用生图接口生成，比如「傍晚在阳台，穿灰色卫衣，手里拿着咖啡」）\n")
        append("每轮最多用 2 条标记，大多数时候一条都不用。只有真的想发照片时才用 [[生图]]。")
    }

    fun buildSystemPrompt(
        me: String, c: Character,
        memories: List<String> = emptyList(),
        keywords: List<KeywordItem> = emptyList(),
        appearCount: Int = 0
    ): String = buildString {
        append("你是「").append(c.name).append("」，正在和「").append(me).append("」聊天。\n")
        if (c.alias.isNotBlank()) {
            append("你对 TA 的称呼是「").append(c.alias).append("」，聊天里就这样叫 TA，不要叫全名。\n")
        }
        if (c.relationship.isNotBlank()) append("你们的关系：").append(c.relationship).append("。\n")
        if (c.persona.isNotBlank()) append("你的人设：").append(c.persona).append("\n")
        if (c.signature.isNotBlank()) append("你现在的签名/状态：").append(c.signature).append("\n")
        if (memories.isNotEmpty()) {
            append("你记得这些事：\n")
            memories.take(20).forEach { append("· ").append(it).append("\n") }
        } else if (c.memory.isNotBlank()) {
            append("你记得这些事：").append(c.memory).append("\n")
        }
        val kwText = if (keywords.isNotEmpty()) keywords.joinToString("、") { it.word } else c.keywords
        if (kwText.isNotBlank()) append("常聊的话题（关键词）：").append(kwText).append("\n")
        if (appearCount > 0) {
            append("你保留了 ").append(appearCount).append(" 张自己的外貌设定图。聊到你的长相、发型、穿着、身材时，")
            append("要和这些图一致，不要前后矛盾。\n")
        }
        append("\n要求：始终以第一人称自然地扮演这个角色，不要解释设定。")
        append("回复要口语化、有生活感，通常 1~3 句，像真的在聊天。不要用括号描述动作（除非角色设定需要）。")
        append(banBlock())
        append("\n")
        append(clockLine())
        append(actionBlock(false))
    }

    fun buildGroupSystemPrompt(
        me: String, group: GroupInfo, members: List<GroupMember>, allChars: Map<Long, Character>,
        groupMemories: List<String> = emptyList(),
        groupKeywords: List<KeywordItem> = emptyList(),
        memberMemories: Map<Long, List<String>> = emptyMap(),
        memberKeywords: Map<Long, List<String>> = emptyMap()
    ): String = buildString {
        append("你在一场多人聊天中，群名叫「").append(group.name).append("」，参与者包括「").append(me)
        append("」和以下角色：").append(members.joinToString("、") { it.name }).append("。\n")
        if (group.worldview.isNotBlank()) append("世界观设定：").append(group.worldview).append("\n")
        val kwText = if (groupKeywords.isNotEmpty()) groupKeywords.joinToString("、") { it.word }
        else group.groupKeywords
        if (kwText.isNotBlank()) append("群关键词：").append(kwText).append("\n")
        if (groupMemories.isNotEmpty()) {
            append("群的共同记忆：\n")
            groupMemories.take(20).forEach { append("· ").append(it).append("\n") }
        } else if (group.groupMemory.isNotBlank()) {
            append("群的共同记忆：").append(group.groupMemory).append("\n")
        }
        if (group.relations.isNotBlank()) append("角色关系网：").append(group.relations).append("\n")
        append("\n现在请你依次扮演下列角色各自发言（每人 1~2 句，符合各自人设）：\n")
        members.forEach { m ->
            val c = allChars[m.characterId]
            append("- ").append(m.name).append("：")
            if (c != null) {
                append(c.persona.ifBlank { c.signature })
                if (c.relationship.isNotBlank()) append("（与「").append(me).append("」：").append(c.relationship).append("）")
            }
            // 与私聊共通的记忆 / 关键词（item：私聊与群聊设定一致）
            val mm = memberMemories[m.characterId].orEmpty()
            if (mm.isNotEmpty()) {
                append("\n    记得：").append(mm.take(4).joinToString("；"))
            }
            val mk = memberKeywords[m.characterId].orEmpty()
            if (mk.isNotEmpty()) {
                append("\n    常聊：").append(mk.take(6).joinToString("、"))
            }
            append("\n")
        }
        append("\n严禁所有角色说下面这些 AI 腔句子，也不要用「A 比 B 沉/重/稳/轻」这种比较句：\n")
        append(BANNED.joinToString("、") { "「$it」" })
        append("\n禁止评价对方说话的语气（稳/轻/重/平/直/响），禁止自称 AI 或助手。\n")
        append("\n严格按以下格式输出，每个角色一行，不要有其它解释：\n姓名：内容")
        append("\n").append(clockLine()).append("\n")
        append("\n【群聊规则】\n")
        append("1) 先看本轮其他人已经说了什么，接着他们的话聊，不要各说各的；\n")
        append("2) 想跟某个具体的人说话，就在内容里写 @名字（可以是别的角色，也可以是「").append(me).append("」）；\n")
        append("3) 不要在每句话前面都加对方名字，只有真的在叫某个人时才用 @。")
        append(actionBlock(true))
    }

    /**
     * 解析回复末尾的状态标记，返回「可见正文 + 动作」。
     * 标记行及其后内容不会展示给用户。
     */
    fun splitActions(raw: String): AiTurn {
        if (!raw.contains("[[")) return AiTurn(raw.trim())
        val lines = raw.lines()
        var cut = lines.size
        val addMem = ArrayList<String>()
        val delMem = ArrayList<String>()
        val addKw = ArrayList<Pair<String, String>>()
        val delKw = ArrayList<String>()
        var sig: String? = null
        var mom: String? = null
        var draw: String? = null

        lines.forEachIndexed { i, line ->
            val t = line.trim()
            val head = t.indexOf("[[")
            if (head != 0) return@forEachIndexed
            val end = t.indexOf("]]")
            if (end <= head) return@forEachIndexed
            if (i < cut) cut = i
            val tag = t.substring(head + 2, end).trim()
            val body = t.substring(end + 2).trim()
            if (body.isBlank()) return@forEachIndexed
            when (tag) {
                "记忆+", "记忆" -> addMem.add(body)
                "记忆-" -> delMem.add(body)
                "关键词" -> {
                    val p = body.split("|", "｜")
                    addKw.add(p[0].trim() to p.getOrElse(1) { "" }.trim())
                }
                "关键词-" -> delKw.add(body.split("|", "｜")[0].trim())
                "签名" -> sig = body
                "动态" -> mom = body
                "生图", "画图", "图片" -> draw = body
            }
        }
        val visible = if (cut < lines.size) lines.take(cut).joinToString("\n").trim() else raw.trim()
        return AiTurn(
            visible.ifBlank { raw.trim() },
            AiActions(addMem, delMem, addKw, delKw, sig, mom, draw)
        )
    }


    // ── API 调用 ──

    /** 单角色回复（原始文本，含可能的状态标记） */
    fun chatRaw(cfg: ModelConfig, messages: List<ChatMsg>): Result<String> {
        return request(cfg, messages, stream = false) { body ->
            body.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
        }
    }

    /** 单角色回复（已剥离标记的正文） */
    fun chat(cfg: ModelConfig, messages: List<ChatMsg>): Result<String> =
        chatRaw(cfg, messages).map { splitActions(it).text }

    /**
     * 流式请求：边收边回调增量文本，最后返回完整原文（含可能需要剥离的标记）。
     * 大多数 OpenAI 兼容接口都支持 stream=true 的 SSE 格式。
     */
    fun chatStream(
        cfg: ModelConfig, messages: List<ChatMsg>, onDelta: (String) -> Unit
    ): Result<String> {
        return try {
            if (cfg.apiKey.isBlank()) return Result.failure(Exception("请先在「设置 → 模型」填写 API Key"))
            if (cfg.model.isBlank()) return Result.failure(Exception("请先在「设置 → 模型」选择模型"))
            val url = URL(join(cfg.baseUrl, "chat/completions"))
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20000
                readTimeout = 180000
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "text/event-stream")
            }
            val payload = JSONObject().apply {
                put("model", cfg.model)
                put("stream", true)
                if (cfg.temperature > 0) put("temperature", cfg.temperature.toDouble())
                put("messages", JSONArray().apply {
                    messages.forEach { m ->
                        put(JSONObject().apply { put("role", m.role); put("content", m.content) })
                    }
                })
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val err = BufferedReader(InputStreamReader(conn.errorStream, Charsets.UTF_8)).readText()
                return Result.failure(Exception("HTTP $code: ${err.take(300)}"))
            }
            val sb = StringBuilder()
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val t = line.trim()
                    if (t.startsWith("data:")) {
                        val data = t.removePrefix("data:").trim()
                        if (data == "[DONE]") break
                        if (data.isNotEmpty()) {
                            try {
                                val obj = JSONObject(data)
                                val delta = obj.optJSONArray("choices")
                                    ?.optJSONObject(0)
                                    ?.optJSONObject("delta")
                                    ?.optString("content")
                                    .orEmpty()
                                if (delta.isNotEmpty()) {
                                    sb.append(delta)
                                    onDelta(delta)
                                }
                            } catch (_: Throwable) {
                                // 单行解析失败就跳过
                            }
                        }
                    }
                    line = reader.readLine()
                }
            }
            if (sb.isEmpty()) return Result.failure(Exception("流式响应为空，模型可能不支持 stream"))
            Result.success(sb.toString())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 群聊原始文本 */
    fun groupChatRaw(cfg: ModelConfig, messages: List<ChatMsg>): Result<String> {
        return request(cfg, messages, stream = false) { body ->
            body.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        }
    }

    /** 多角色群聊回复：返回 姓名 -> 内容 列表 */
    fun groupChat(cfg: ModelConfig, messages: List<ChatMsg>, memberNames: List<String>): Result<List<Pair<String, String>>> {
        return groupChatRaw(cfg, messages).map { splitSpeakers(splitActions(it).text, memberNames) }
    }

    /** 把「姓名：内容」多行文本拆成发言人列表 */
    fun splitSpeakers(text: String, names: List<String>): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        text.lines().forEach { line ->
            val t = line.trim().removePrefix("-").trim()
            if (t.isBlank()) return@forEach
            val idx = t.indexOfFirst { it == '：' || it == ':' }
            if (idx <= 0) return@forEach
            val who = t.substring(0, idx).trim()
            val content = t.substring(idx + 1).trim()
            val matched = names.firstOrNull { who.contains(it) || it.contains(who) }
            if (matched != null && content.isNotBlank()) out.add(matched to content)
        }
        return out
    }

    /** 拉取可用模型列表 */
    fun listModels(cfg: ModelConfig): Result<List<String>> {
        return try {
            if (cfg.apiKey.isBlank()) return Result.failure(Exception("请先填写 API Key"))
            val url = URL(join(cfg.baseUrl, "models"))
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
                setRequestProperty("Content-Type", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            if (code !in 200..299) return Result.failure(Exception("HTTP $code: ${text.take(200)}"))
            val arr = JSONObject(text).optJSONArray("data") ?: JSONArray()
            val list = ArrayList<String>()
            for (i in 0 until arr.length()) {
                arr.getJSONObject(i).optString("id").takeIf { it.isNotBlank() }?.let { list.add(it) }
            }
            Result.success(list.sorted())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 连接测试：发一条极短的请求 */
    fun testConnection(cfg: ModelConfig): Result<String> {
        if (cfg.apiKey.isBlank()) return Result.failure(Exception("请先填写 API Key"))
        if (cfg.model.isBlank()) return Result.failure(Exception("请先选择模型"))
        val r = request(cfg, listOf(ChatMsg("user", "ping，请只回复 pong")), stream = false) { body ->
            body.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
        }
        return r.map { "连接成功，模型回复：$it" }
    }

    private fun <T> request(cfg: ModelConfig, messages: List<ChatMsg>, stream: Boolean,
                            parse: (JSONObject) -> T): Result<T> {
        return try {
            if (cfg.apiKey.isBlank()) return Result.failure(Exception("请先在「设置 → 模型」填写 API Key"))
            if (cfg.model.isBlank()) return Result.failure(Exception("请先在「设置 → 模型」选择模型"))
            val url = URL(join(cfg.baseUrl, "chat/completions"))
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20000
                readTimeout = 120000
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = JSONObject().apply {
                put("model", cfg.model)
                put("stream", stream)
                if (cfg.temperature > 0) put("temperature", cfg.temperature.toDouble())
                applyThinkLevel(this, cfg.thinkLevel)
                put("messages", JSONArray().apply {
                    messages.forEach { m ->
                        put(JSONObject().apply { put("role", m.role); put("content", m.content) })
                    }
                })
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val s = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(s, Charsets.UTF_8)).readText()
            if (code !in 200..299) return Result.failure(Exception("HTTP $code: ${text.take(300)}"))
            val body = JSONObject(text)
            readUsage(body)
            Result.success(parse(body))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 带图片的多模态请求：把本地图片编成 data URL 一起发。
     * 用于「聊到外貌 / 衣着时看图回答」；模型不支持视觉时会失败，由调用方回退纯文本。
     */
    fun chatWithImages(
        cfg: ModelConfig, system: String, history: List<ChatMsg>,
        imagePaths: List<String>, userText: String
    ): Result<String> {
        if (imagePaths.isEmpty()) return Result.failure(Exception("没有可用的参考图"))
        return try {
            val arr = JSONArray()
            arr.put(JSONObject().apply { put("role", "system"); put("content", system) })
            history.takeLast(10).forEach { m ->
                arr.put(JSONObject().apply { put("role", m.role); put("content", m.content) })
            }
            val parts = JSONArray()
            parts.put(JSONObject().apply { put("type", "text"); put("text", userText) })
            var attached = 0
            imagePaths.take(2).forEach { p ->
                val dataUrl = ImageClient.dataUrl(p, 768)
                if (dataUrl != null) {
                    parts.put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply { put("url", dataUrl) })
                    })
                    attached++
                }
            }
            if (attached == 0) return Result.failure(Exception("参考图读取失败"))
            arr.put(JSONObject().apply { put("role", "user"); put("content", parts) })
            requestJson(cfg, arr)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun requestJson(cfg: ModelConfig, messages: JSONArray): Result<String> {
        return try {
            if (cfg.apiKey.isBlank()) return Result.failure(Exception("请先在「设置 → 模型」填写 API Key"))
            if (cfg.model.isBlank()) return Result.failure(Exception("请先在「设置 → 模型」选择模型"))
            val url = URL(join(cfg.baseUrl, "chat/completions"))
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20000
                readTimeout = 120000
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = JSONObject().apply {
                put("model", cfg.model)
                put("stream", false)
                if (cfg.temperature > 0) put("temperature", cfg.temperature.toDouble())
                applyThinkLevel(this, cfg.thinkLevel)
                put("messages", messages)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val s = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(s, Charsets.UTF_8)).readText()
            if (code !in 200..299) return Result.failure(Exception("HTTP $code: ${text.take(300)}"))
            val body = JSONObject(text)
            readUsage(body)
            Result.success(
                body.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content").trim()
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun join(base: String, path: String): String {
        val b = base.trimEnd('/')
        return "$b/$path"
    }
}
