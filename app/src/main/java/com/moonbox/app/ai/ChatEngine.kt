package com.moonbox.app.ai

import com.moonbox.app.data.AiActions
import com.moonbox.app.data.Character
import com.moonbox.app.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 对话编排。
 *  - 角色可以使用「专属模型」，留空跟随全局
 *  - 人设 / 记忆 / 关键词 在私聊与群聊中通用（同一份数据）
 *  - 回复末尾的状态标记会被剥离并落地（记忆/关键词/签名/动态）
 *  - 允许时调用生图接口，把生成的图片作为该角色发出的图片消息 / 动态配图
 */
object ChatEngine {

    /** 用户这句话是否在问「你长什么样」，用来决定要不要把外观图一起发给模型 */
    private val APPEAR_HINTS = listOf(
        "长相", "样子", "外貌", "穿", "衣服", "发型", "头发", "照片", "自拍",
        "好看", "帅", "漂亮", "长得", "模样", "打扮", "换装"
    )

    private fun wantsToSee(lastUserText: String): Boolean =
        lastUserText.isNotBlank() && APPEAR_HINTS.any { lastUserText.contains(it) }

    /** 生成图的画面描述：把角色固定外貌 + AI 自己的描述拼起来，尽量保持长相一致 */
    private fun buildDrawPrompt(ch: Character, raw: String): String = buildString {
        append("角色：").append(ch.name).append("。")
        if (ch.signature.isNotBlank()) append("气质：").append(ch.signature).append("。")
        append("保持同一个人物长相与风格一致。画面：").append(raw)
        append("。写实摄影风格，自然光。")
    }

    /** 谁对这个话题感兴趣：性格温度 + 关键词命中 */
    private fun interestScore(repo: Repository, characterId: Long, recentText: String): Int {
        var s = repo.sociality(characterId) / 3
        repo.keywords(characterId, false).forEach { kw ->
            if (kw.word.isNotBlank() && recentText.contains(kw.word)) s += 25
        }
        return s
    }

    /** 单角色：生成一条回复。onDelta 不为空且开启流式时，会边生成边回调 */
    suspend fun replyToCharacter(
        repo: Repository, convId: Long, characterId: Long, onDelta: ((String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val ch = repo.character(characterId)
            ?: return@withContext Result.failure(Exception("角色不存在"))
        // 角色专属模型优先，留空跟随全局
        val cfg = repo.effectiveModel(characterId)
        val me = repo.nickname()
        val memories = repo.memories(characterId, false).map { it.text }
        val keywords = repo.keywords(characterId, false)
        val appear = repo.appearance(characterId)

        val history = repo.messages(convId)
        val sys = LlmClient.buildSystemPrompt(me, ch, memories, keywords, appear.size)
        val ctxMsgs = ArrayList<LlmClient.ChatMsg>()
        ctxMsgs.add(LlmClient.ChatMsg("system", sys))
        history.takeLast(30).forEach { m ->
            val t = if (m.text.isBlank() && m.imagePath.isNotBlank()) "[发了一张图片]" else m.text
            ctxMsgs.add(LlmClient.ChatMsg(if (m.fromMe) "user" else "assistant", t))
        }
        if (ctxMsgs.none { it.role == "user" }) {
            ctxMsgs.add(LlmClient.ChatMsg("user", "（我先开口）"))
        }

        // 图片识别：同一 apiKey 只识别一次，结果以「画面描述」注入，不掺角色设定
        if (cfg.capImage) {
            val imgMsg = history.lastOrNull { it.imagePath.isNotBlank() }
            if (imgMsg != null) {
                runCatching {
                    MediaVision.describeImage(repo.context(), repo, cfg, characterId, imgMsg.imagePath)
                }.getOrNull()?.let { desc ->
                    ctxMsgs.add(1, LlmClient.ChatMsg("system", MediaVision.asPromptLine("你", desc)))
                }
            }
        }

        val lastUser = history.lastOrNull { it.fromMe }?.text.orEmpty()
        // 同一条用户消息只回一次：避免 AI 反复去回很久之前那条
        val lastUserId = history.lastOrNull { it.fromMe }?.id ?: 0L
        if (lastUserId > 0 && repo.lastRepliedMsgId(convId) == lastUserId) {
            return@withContext Result.success("")
        }
        val raw: Result<String> = if (appear.isNotEmpty() && wantsToSee(lastUser)) {
            // 带外观图的多模态请求；模型不支持视觉时自动回退纯文本
            val withImg = LlmClient.chatWithImages(
                cfg, sys, ctxMsgs.drop(1).dropLast(1), appear.take(2),
                "（他刚才说：$lastUser）请结合这几张你本人的参考图来回答，保持长相、发型、穿着前后一致。"
            )
            if (withImg.isSuccess) withImg else LlmClient.chatRaw(cfg, ctxMsgs)
        } else if (repo.streamingEnabled() && onDelta != null) {
            // 流式：失败（模型/接口不支持 stream）就退回整段
            val s = LlmClient.chatStream(cfg, ctxMsgs, onDelta)
            if (s.isSuccess) s else LlmClient.chatRaw(cfg, ctxMsgs)
        } else {
            LlmClient.chatRaw(cfg, ctxMsgs)
        }

        raw.onSuccess { text ->
            val turn = LlmClient.splitActions(text)
            repo.setLastRepliedMsgId(convId, lastUserId)
            repo.setUsage(convId, LlmClient.lastPromptTokens, LlmClient.lastCachedTokens)
            // 模仿真人：把一大段拆成最多 5 条短消息，时间戳依次错开
            val segs = LlmClient.splitReply(turn.text, 5).ifEmpty { listOf(turn.text) }
            val base = System.currentTimeMillis()
            segs.forEachIndexed { i, seg ->
                val ts = base - (segs.size - 1 - i) * 1200L
                repo.addMessage(convId, false, ch.name, ch.initial, ch.avatarPath, seg, ts = if (i == 0) ts else ts)
            }
            // 有来有回：更新互动时间、清零主动计数、好感度小幅上涨
            repo.setLastInteract(characterId, System.currentTimeMillis())
            repo.setProactiveCount(characterId, 0)
            if (repo.affinityEnabled()) repo.bumpAffinity(characterId, 1)
            // 上下文超阈值自动压缩
            val stat = repo.contextStat(convId, cfg.contextLength)
            if (stat.percent >= repo.compressThreshold()) {
                repo.compressContext(convId, 8)
                repo.logBehavior(characterId, ch.name, "ctx_compress",
                    "上下文达到 ${stat.percent}%，自动压缩了较早的对话")
            }
            val rest = applyAndDraw(repo, turn.actions, characterId, false, ch, convId, ch.name, ch.initial,
                allowChatImage = repo.genPerms(characterId).first,
                allowMomentImage = repo.genPerms(characterId).third)
            repo.applyAiActions(rest, characterId, false, ch)
        }
        raw.map { LlmClient.splitActions(it).text }
    }

    /** 群聊：一次生成多个角色发言 */
    suspend fun replyToGroup(
        repo: Repository, convId: Long
    ): Result<List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        val group = repo.groupInfo(convId)
            ?: return@withContext Result.failure(Exception("群不存在"))
        val me = repo.nickname()
        val members = repo.groupMembers(convId)
        // 被动状态只影响"主动"，群里照样会回话
        val speakers = members
        val allChars = repo.characters().associateBy { it.id }
        val memories = repo.memories(convId, true).map { it.text }
        val keywords = repo.keywords(convId, true)
        // 每个成员自己的记忆 / 关键词，与私聊共用同一份
        val memMap = HashMap<Long, List<String>>()
        val kwMap = HashMap<Long, List<String>>()
        members.forEach { m ->
            memMap[m.characterId] = repo.memories(m.characterId, false).map { it.text }
            kwMap[m.characterId] = repo.keywords(m.characterId, false).map { it.word }
        }
        // 群聊统一用群主（第一个成员）的模型配置；群内角色各自的专属配置优先
        val cfg = speakers.firstOrNull()?.characterId?.let { repo.effectiveModel(it) } ?: repo.modelConfig()

        val history = repo.messages(convId)
        val ctxMsgs = ArrayList<LlmClient.ChatMsg>()
        ctxMsgs.add(LlmClient.ChatMsg("system",
            LlmClient.buildGroupSystemPrompt(me, group, speakers, allChars, memories, keywords, memMap, kwMap)))
        history.takeLast(20).forEach { m ->
            val prefix = if (m.fromMe) "$me：" else if (m.senderName.isNotBlank()) "${m.senderName}：" else ""
            val body = if (m.text.isBlank() && m.imagePath.isNotBlank()) "[发了一张图片]" else m.text
            ctxMsgs.add(LlmClient.ChatMsg(if (m.fromMe) "user" else "assistant", prefix + body))
        }
        if (ctxMsgs.none { it.role == "user" }) {
            ctxMsgs.add(LlmClient.ChatMsg("user", "（我先开口，跟大家打个招呼）"))
        }
        // 群聊里的图片：适用同一个共享识别缓存
        if (cfg.capImage) {
            val imgMsg = history.lastOrNull { it.imagePath.isNotBlank() }
            val viewer = speakers.firstOrNull()?.characterId ?: 0L
            if (imgMsg != null && viewer > 0) {
                runCatching {
                    MediaVision.describeImage(repo.context(), repo, cfg, viewer, imgMsg.imagePath)
                }.getOrNull()?.let { desc ->
                    ctxMsgs.add(1, LlmClient.ChatMsg("system", MediaVision.asPromptLine("群里的人", desc)))
                }
            }
        }

        val names = speakers.map { it.name }
        // 选择性回复：对话题感兴趣的人优先；被 @ 的人必回
        val lastUser = history.lastOrNull { it.fromMe }?.text.orEmpty()
        val recentText = history.takeLast(3).joinToString(" ") { it.text }
        val mentioned = speakers.filter { repo.containsAt(lastUser, it.name) }
        val pickN = (1..minOf(3, speakers.size)).random()
        val picked = if (mentioned.isNotEmpty()) mentioned.take(3)
        else speakers.shuffled()
            .sortedByDescending { interestScore(repo, it.characterId, recentText) }
            .take(pickN)
        val pickedNames = picked.map { it.name }
        ctxMsgs.add(LlmClient.ChatMsg("system",
            "这一轮只有这些人在说话：${pickedNames.joinToString("、")}。其他人保持沉默，" +
                    "不要输出他们的名字，也不要每个人都来一句。"))
        val r = LlmClient.groupChatRaw(cfg, ctxMsgs)
        r.onSuccess { raw ->
            val turn = LlmClient.splitActions(raw)
            val lines = LlmClient.splitSpeakers(turn.text, pickedNames)
                .filter { (name, _) -> pickedNames.contains(name) }
            repo.setUsage(convId, LlmClient.lastPromptTokens, LlmClient.lastCachedTokens)
            lines.forEach { (name, content) ->
                val mem = members.firstOrNull { it.name == name }
                val ch = mem?.let { allChars[it.characterId] }
                // 群聊每人最多拆 3 条，避免刷屏
                LlmClient.splitReply(content, 3).ifEmpty { listOf(content) }.forEach { seg ->
                    repo.addMessage(convId, false, name, mem?.initial ?: name.take(1),
                        ch?.avatarPath ?: "", seg)
                }
            }
            // 动作记在群里；生图/动态归最先发言的角色
            val speaker = lines.firstOrNull()?.first
            val speakerMem = members.firstOrNull { it.name == speaker }
            val speakerChar = speakerMem?.let { allChars[it.characterId] }
            val perms = speakerMem?.let { repo.genPerms(it.characterId) } ?: Triple(true, true, true)
            val rest = applyAndDraw(
                repo, turn.actions, convId, true, speakerChar, convId,
                speakerChar?.name ?: speaker ?: me, speakerChar?.initial ?: "月",
                allowChatImage = perms.second, allowMomentImage = perms.third
            )
            repo.applyAiActions(rest, convId, true, speakerChar)
        }
        r.map { LlmClient.splitSpeakers(LlmClient.splitActions(it).text, pickedNames) }
    }

    /**
     * 处理「动态 + 生图」部分：先把需要配图的动态带着图片写进去，
     * 再把作为聊天图片发送的生图请求处理掉，返回剩余的普通动作。
     */
    private fun applyAndDraw(
        repo: Repository, actions: AiActions,
        ownerId: Long, isGroup: Boolean, ch: Character?,
        convId: Long, senderName: String, senderInitial: String,
        allowChatImage: Boolean, allowMomentImage: Boolean
    ): AiActions {
        val imgCfg = repo.imageConfig()
        // 没配生图模型：动态照发（不带图），生图请求丢弃
        if (!imgCfg.usable) {
            return if (actions.drawPrompt != null) actions.copy(drawPrompt = null) else actions
        }

        var rest = actions
        val draw = actions.drawPrompt
        val moment = actions.moment

        // ① 动态配图
        if (moment != null && allowMomentImage) {
            val prompt = when {
                draw != null -> if (ch != null) buildDrawPrompt(ch, draw) else draw
                else -> if (ch != null) buildDrawPrompt(ch, moment) else moment
            }
            val img = ImageClient.generate(repo.context(), imgCfg, prompt, "moment_${ch?.id ?: ownerId}")
            val paths = img.map { listOf(it) }.getOrDefault(emptyList())
            repo.publishMomentBy(ch?.name ?: senderName, ch?.initial ?: senderInitial, moment, paths)
            rest = rest.copy(moment = null)
            if (draw != null) rest = rest.copy(drawPrompt = null)
            return rest
        }

        // ② 作为聊天图片发出
        if (draw != null && allowChatImage) {
            val prompt = if (ch != null) buildDrawPrompt(ch, draw) else draw
            ImageClient.generate(repo.context(), imgCfg, prompt, "chat_${ch?.id ?: ownerId}")
                .onSuccess { path ->
                    repo.addMessage(convId, false, senderName, senderInitial, ch?.avatarPath ?: "",
                        "", imagePath = path)
                }
            rest = rest.copy(drawPrompt = null)
        }
        return rest
    }

    /** 新角色主动问候 */
    suspend fun greeting(repo: Repository, convId: Long, characterId: Long): Result<String> =
        withContext(Dispatchers.IO) {
            val ch = repo.character(characterId) ?: return@withContext Result.failure(Exception("角色不存在"))
            if (repo.isPassive(characterId)) return@withContext Result.success("")
            val cfg = repo.effectiveModel(characterId)
            val me = repo.nickname()
            val memories = repo.memories(characterId, false).map { it.text }
            val keywords = repo.keywords(characterId, false)
            val appear = repo.appearance(characterId)
            val sys = LlmClient.buildSystemPrompt(me, ch, memories, keywords, appear.size) +
                    "\n\n这是你们的第一句对话，请你作为「${ch.name}」主动发一条问候，简短自然，1~2 句。"
            val msgs = listOf(
                LlmClient.ChatMsg("system", sys),
                LlmClient.ChatMsg("user", "（我刚加你为好友）")
            )
            val r = LlmClient.chatRaw(cfg, msgs)
            r.onSuccess { raw ->
                val turn = LlmClient.splitActions(raw)
                repo.addMessage(convId, false, ch.name, ch.initial, ch.avatarPath, turn.text)
                repo.applyAiActions(turn.actions, characterId, false, ch)
            }
            r.map { LlmClient.splitActions(it).text }
        }
}
