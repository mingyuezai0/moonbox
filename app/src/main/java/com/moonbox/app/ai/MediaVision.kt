package com.moonbox.app.ai

import android.content.Context
import com.moonbox.app.data.ModelConfig
import com.moonbox.app.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 图片 / 文件的「一次性识别」入口。
 *
 * 目标：同一张图 + 同一个 API Key，只让模型识别一次，结果落库后共享给
 * 所有「用同一 API Key、看过这张图」的 AI；不同 API Key 各自识别一份。
 *
 * 铁律：本模块只产出「画面 / 文件内容描述」，绝不混入任何人设、记忆、
 * 历史对话或别的角色的上下文（调用 LlmClient 时 history 恒为 emptyList()，
 * system 为固定中立描述模板）。
 */
object MediaVision {

    /** 固定不变的中立描述系统提示：只描述画面，不扮演任何角色。 */
    private const val SYSTEM_PROMPT: String =
        "你是一个图像描述助手。只客观描述画面内容：人物外貌与衣着、场景、光线、物体、文字。不超过 120 字，不要编故事，不要扮演任何角色。"

    /** 允许本地直接读取的纯文本扩展名（小写比较）。 */
    private const val TEXT_EXTS: String = "txt,md,json,csv,log,ini,yaml,yml,xml,html"

    private val TEXT_EXT_SET: Set<String> = TEXT_EXTS.split(",").toSet()

    /**
     * 同 (apiKey, path) 的并发识别锁：避免两个 AI 同时没命中缓存、同时打一次模型。
     * key 是极短字符串，条目本身占内存极小，故不做清理（清理反而会放大重复识别窗口）。
     */
    private val recognizeLocks = ConcurrentHashMap<String, Mutex>()

    /**
     * 拿到「某个 AI 看到的这张图」的文字描述。
     * - 同一 apiKey 已有缓存 → 直接复用（并记一次 seen）
     * - 没有缓存但同 apiKey 的其他 AI 识别过 → 同样是缓存命中，直接复用（记 seen）
     * - 都没有 → 由本次调用去识别一次；模型不支持识图 / 关掉识图 / 识别失败 → null
     *
     * @param characterId 谁在看（只用于记录 seen）
     * @param path 本地图片路径
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun describeImage(
        ctx: Context,
        repo: Repository,
        cfg: ModelConfig,
        characterId: Long,
        path: String
    ): String? = withContext(Dispatchers.IO) {
        // 该模型的配置里关掉了识图能力 → 不识别、不缓存
        if (!cfg.capImage) return@withContext null

        // 文件不存在 / 空文件不必打扰模型
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) return@withContext null

        // ── 第一次缓存查询：命中就直接共享 ──
        val cached = repo.mediaDesc(path, cfg.apiKey)
        if (!cached.isNullOrBlank()) {
            markSeen(repo, path, characterId, cfg.apiKey)
            return@withContext cached
        }

        val lockKey = repo.keyHash(cfg.apiKey) + "|" + path
        val lock = recognizeLocks.getOrPut(lockKey) { Mutex() }

        var desc: String? = null
        lock.withLock {
            // ── 第二次缓存查询：排队期间可能已被同 key 的 AI 识别完 ──
            val recheck = repo.mediaDesc(path, cfg.apiKey)
            if (!recheck.isNullOrBlank()) {
                desc = recheck
            } else {
                // 先记 seen，再识别：命中与否这个 AI 都算「看过」
                markSeen(repo, path, characterId, cfg.apiKey)

                val text = try {
                    // history 恒为空：绝不带入任何角色人设 / 记忆 / 别的对话
                    LlmClient.chatWithImages(
                        cfg,
                        SYSTEM_PROMPT,
                        emptyList(),
                        listOf(path),
                        "描述这张图。"
                    ).getOrNull()?.trim()
                } catch (t: Throwable) {
                    // 失败就当没识别过：不写缓存、不抛异常
                    null
                }

                if (!text.isNullOrBlank()) {
                    // 识别成功 → 落库，供同一 apiKey 的其他 AI 复用
                    repo.putMediaDesc(path, cfg.apiKey, text)
                    desc = text
                }
            }
        }

        // 复用分支也要把 seen 补上（识别分支已在调用前记过，这里幂等）
        if (desc != null) markSeen(repo, path, characterId, cfg.apiKey)
        desc
    }

    /**
     * 文本类文件（txt / md / json / csv 等）：本地直读，不经过模型，也不做缓存。
     * 其它二进制（pdf / docx / doc ...）暂不支持 → null，由调用方决定要不要提一句。
     */
    fun readTextFile(path: String, maxChars: Int = 3000): String? {
        return try {
            val file = File(path)
            if (!file.isFile) return null
            if (file.extension.lowercase() !in TEXT_EXT_SET) return null
            val text = file.readText()
            val limit = maxChars.coerceAtLeast(1)
            if (text.length > limit) text.take(limit) else text
        } catch (t: Throwable) {
            null
        }
    }

    /**
     * 包装成一句可塞进 prompt 的说明。
     * 显式声明「只是画面描述、不是你的经历、不要当成记忆」，防止串人设。
     */
    fun asPromptLine(name: String, desc: String): String {
        val d = desc.trim()
        if (d.isEmpty()) return ""
        val n = name.trim().ifBlank { "对方" }
        return "（${n} 之前看过这张图，以下只是画面描述，不是你自己的经历，不要当成记忆：${d}）"
    }

    /** 幂等记录「这个 AI 用这把 key 看过这张图」。 */
    private fun markSeen(repo: Repository, path: String, characterId: Long, apiKey: String) {
        try {
            if (!repo.mediaSeenBy(path, characterId, apiKey)) {
                repo.markMediaSeen(path, characterId, apiKey)
            }
        } catch (t: Throwable) {
            // seen 只是辅助标记，写失败不影响本次描述返回
        }
    }
}
