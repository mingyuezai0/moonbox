package com.moonbox.app.ai

import com.moonbox.app.data.Character
import com.moonbox.app.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 主动消息引擎：模拟真人「想起你 → 发条消息」的节奏。
 *
 * 规则（越不回越少发、还会掉好感）：
 *  - 距上次互动 < 10 分钟：不动
 *  - 第一次主动：距上次互动超过 10~30 分钟（随机）
 *  - 已经发过 1~2 条没被回：要等到 45 分钟以上
 *  - 已经发过 3 条以上：要等 4 小时，并且好感度 -1
 *  - 关闭自主性（被动）的角色永远不会主动发消息
 */
object ProactiveEngine {

    private val OPENERS = listOf(
        "在忙吗？突然想到你。",
        "刚才看到一样东西，很像你会喜欢的。",
        "今天有点安静，过来问一句。",
        "睡了吗？没睡的话聊两句。",
        "外面在下雨，你那边呢。",
        "很久没说话了，还好吗？"
    )

    /** 每轮最多让几个角色主动发消息 */
    private const val MAX_PER_RUN = 2

    suspend fun tick(repo: Repository, force: Boolean = false): Int = withContext(Dispatchers.IO) {
        if (!repo.autonomyEnabled()) return@withContext 0
        val now = System.currentTimeMillis()
        var sent = 0
        var modelCalls = 0

        repo.characters().forEach { ch ->
            if (sent >= MAX_PER_RUN) return@forEach
            if (repo.isPassive(ch.id)) return@forEach          // 被动：只回不主动
            // 必须已经有过私聊会话
            val conv = repo.conversations().firstOrNull {
                it.characterId == ch.id && !it.isGroup && it.origin == 0
            } ?: return@forEach

            val last = repo.lastInteract(ch.id)
            if (last <= 0L) {
                // 从没聊过：先记一次时间，别一上来就发
                repo.setLastInteract(ch.id, now)
                return@forEach
            }
            val idle = now - last
            val n = repo.proactiveCount(ch.id)

            val threshold = when {
                n <= 0 -> (10..30).random() * 60_000L
                n <= 2 -> 45 * 60_000L
                else -> 4 * 60 * 60_000L
            }
            if (!force && idle < threshold) return@forEach

            // 越往后越不想发：前两条必发，后面按概率
            if (n >= 1 && !force && (0..(n + 1)).random() > 1) return@forEach

            val text: String = run {
                if (repo.charAutoUseModel(ch.id) && modelCalls < 2) {
                    val gen = generate(repo, ch, n)
                    if (gen != null) { modelCalls++; return@run gen }
                }
                if (n == 0) OPENERS.random()
                else listOf("还在吗？", "我这边没什么事，就是问问你。", "你要是有空再回我就好。").random()
            }

            repo.addMessage(conv.id, false, ch.name, ch.initial, ch.avatarPath, text)
            repo.setProactiveCount(ch.id, n + 1)
            repo.setLastInteract(ch.id, now)
            repo.logBehavior(ch.id, ch.name, "proactive_msg", "主动给你发了消息：$text")
            // 连发 3 条以上还没被回，掉好感
            if (n + 1 >= 3 && repo.affinityEnabled()) {
                repo.bumpAffinity(ch.id, -1)
                repo.logBehavior(ch.id, ch.name, "affinity_down", "你一直没有回，TA 有点失落（好感度 -1）")
            }
            sent++
        }
        sent
    }

    /** 让模型自己写一句主动消息；失败返回 null 由调用方用内置语料 */
    private fun generate(repo: Repository, ch: Character, sentCount: Int): String? {
        val cfg = repo.effectiveModel(ch.id)
        if (cfg.apiKey.isBlank() || cfg.model.isBlank()) return null
        val mems = repo.memories(ch.id, false).map { it.text }
        val kws = repo.keywords(ch.id, false)
        val me = repo.nickname()
        val sys = LlmClient.buildSystemPrompt(me, ch, mems, kws, repo.appearance(ch.id).size) +
                "\n\n现在你要主动给「$me」发一条消息，主动开启话题。" +
                if (sentCount == 0) "这是你主动找 TA，别太热情，像日常随口一问，1 句，不超过 25 字。"
                else "你之前主动发过 $sentCount 条，对方还没回。这条要更短、更留余地，1 句，不超过 20 字。"
        return LlmClient.chatRaw(cfg, listOf(
            LlmClient.ChatMsg("system", sys),
            LlmClient.ChatMsg("user", "（现在，主动发一条消息）")
        )).getOrNull()?.let { LlmClient.splitActions(it).text }?.takeIf { it.isNotBlank() }
    }
}
