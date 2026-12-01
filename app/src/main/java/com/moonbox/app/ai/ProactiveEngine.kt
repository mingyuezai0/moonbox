package com.moonbox.app.ai

import com.moonbox.app.data.Character
import com.moonbox.app.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 主动消息引擎（实时版）。
 *
 * 不再依赖"重开 App"：由 [LiveEngine] 每 15 秒调用一次，按每个角色的
 * `nextProAt` 时间点判断该不该发。
 *
 * 频率由性格决定（[Repository.sociality]）：
 *  - 很热情（话痨/元气/爽朗）→ 6~14 分钟就可能来一条
 *  - 中性 → 12~25 分钟
 *  - 偏内向 → 25~50 分钟
 *  - 很沉默 → 45~90 分钟
 * 你不回，间隔会翻倍（×2、×4），并扣好感度；你一回话，立刻恢复热情档位。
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
    private val FOLLOW_UPS = listOf(
        "还在吗？", "我这边没什么事，就是问问你。", "你要是有空再回我就好。",
        "刚又想起你说的那句。", "算了，你忙吧。"
    )

    /** 每轮最多让几个角色主动发消息 */
    private const val MAX_PER_RUN = 2

    /** 由 LiveEngine 定时调用 */
    suspend fun realtimeTick(repo: Repository): Int = withContext(Dispatchers.IO) {
        if (!repo.autonomyEnabled()) return@withContext 0
        val now = System.currentTimeMillis()
        var sent = 0
        var modelCalls = 0

        repo.characters().forEach { ch ->
            if (sent >= MAX_PER_RUN) return@forEach
            if (repo.isPassive(ch.id)) return@forEach
            val conv = repo.conversations().firstOrNull {
                it.characterId == ch.id && !it.isGroup && it.origin == 0
            } ?: return@forEach

            val sociality = repo.sociality(ch.id)
            // 停止条件：连发 3 条仍没被回，或好感度低于 25 → 不再主动，直到用户说话或好感回到 25
            val n0 = repo.proactiveCount(ch.id)
            val aff = repo.affinity(ch.id)
            if (n0 >= 3 || (repo.affinityEnabled() && aff < 25)) {
                if (repo.settingPublic("pro_stop_${ch.id}", "0") != "1") {
                    repo.putSettingPublic("pro_stop_${ch.id}", "1")
                    repo.logBehavior(ch.id, ch.name, "proactive_stop",
                        if (n0 >= 3) "主动发了 $n0 条都没被回，先不再打扰"
                        else "好感度只有 $aff，先不再主动找你")
                }
                return@forEach
            }
            var next = repo.nextProAt(ch.id)
            if (next <= 0L) {
                // 首次排期：热情的人很快就来，内向的人要久一点
                repo.setNextProAt(ch.id, now + firstDelayMs(sociality))
                return@forEach
            }
            if (now < next) return@forEach

            val n = repo.proactiveCount(ch.id)
            val text: String = run {
                if (repo.charAutoUseModel(ch.id) && modelCalls < 2) {
                    val gen = generate(repo, ch, n)
                    if (gen != null) { modelCalls++; return@run gen }
                }
                if (n == 0) OPENERS.random() else FOLLOW_UPS.random()
            }

            repo.addMessage(conv.id, false, ch.name, ch.initial, ch.avatarPath, text)
            repo.setProactiveCount(ch.id, n + 1)
            repo.logBehavior(ch.id, ch.name, "proactive_msg",
                "主动给你发了消息（性格温度 $sociality）：$text")

            if (n + 1 >= 3 && repo.affinityEnabled()) {
                repo.bumpAffinity(ch.id, -1)
                repo.logBehavior(ch.id, ch.name, "affinity_down", "你一直没有回，TA 有点失落（好感度 -1）")
            }
            // 排下一次：没被回就翻倍
            val base = gapMs(sociality)
            val factor = when {
                n <= 0 -> 1L
                n == 1 -> 2L
                else -> 4L
            }
            repo.setNextProAt(ch.id, now + base * factor)
            sent++
        }
        sent
    }

    private fun firstDelayMs(sociality: Int): Long =
        when {
            sociality >= 75 -> (2..6).random() * 60_000L
            sociality >= 55 -> (4..10).random() * 60_000L
            sociality >= 35 -> (8..18).random() * 60_000L
            else -> (15..30).random() * 60_000L
        }

    private fun gapMs(sociality: Int): Long = when {
        sociality >= 75 -> (6..14).random() * 60_000L
        sociality >= 55 -> (12..25).random() * 60_000L
        sociality >= 35 -> (25..50).random() * 60_000L
        else -> (45..90).random() * 60_000L
    }

    /** 用户发消息后调用：立刻恢复热情档，重新排下一次 */
    fun onUserSpoke(repo: Repository, characterId: Long) {
        repo.setProactiveCount(characterId, 0)
        repo.setLastInteract(characterId, System.currentTimeMillis())
        repo.setNextProAt(characterId, System.currentTimeMillis() + gapMs(repo.sociality(characterId)))
        // 用户主动说话 → 解除「停止主动」状态
        repo.putSettingPublic("pro_stop_$characterId", "0")
    }

    /** 兼容旧调用 */
    suspend fun tick(repo: Repository, force: Boolean = false): Int = realtimeTick(repo)

    private fun generate(repo: Repository, ch: Character, sentCount: Int): String? {
        val cfg = repo.effectiveModel(ch.id)
        if (cfg.apiKey.isBlank() || cfg.model.isBlank()) return null
        val mems = repo.memories(ch.id, false).map { it.text }
        val kws = repo.keywords(ch.id, false)
        val me = repo.nickname()
        val sys = LlmClient.buildSystemPrompt(me, ch, mems, kws, repo.appearance(ch.id).size) +
                "\n\n现在你要主动给「$me」发一条消息，主动开启话题。" +
                if (sentCount == 0) "像日常随口一问，1 句，不超过 25 字。"
                else "你之前主动发过 $sentCount 条，对方还没回。这条要更短、更留余地，不超过 20 字。"
        return LlmClient.chatRaw(cfg, listOf(
            LlmClient.ChatMsg("system", sys),
            LlmClient.ChatMsg("user", "（现在，主动发一条消息）")
        )).getOrNull()?.let { LlmClient.splitActions(it).text }?.takeIf { it.isNotBlank() }
    }
}
