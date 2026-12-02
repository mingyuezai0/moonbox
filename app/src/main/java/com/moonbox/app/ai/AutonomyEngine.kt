package com.moonbox.app.ai

import com.moonbox.app.data.Autonomy
import com.moonbox.app.data.Character
import com.moonbox.app.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * AI 自主性引擎：看动态 / 点赞评论 / 发动态 / 加 AI 好友 / 私聊其他 AI / 建群 / 拉人进群。
 *
 * v0.2.0：
 *  - 文本可以由模型生成（设置里的「自主行为调用模型」开关，默认开；可给单个角色单独设置）
 *  - AI 之间的私聊会发展成多轮，但频率很低，且消息时间戳会拉开，像真人来回
 *  - AI 之间有单向好感，好感太低会删好友
 *  - 聊天里提到别的 AI，会让听的人「认识」被提到的人（反向仍然不认识）
 */
object AutonomyEngine {

    private const val THROTTLE_MS = 90 * 1000L
    /** 每轮最多用几次模型（控制额度） */
    private class Budget(var left: Int)

    private val MOMENT_TEXTS = listOf(
        "今天的天色有点过分好看了。", "刚刚路过一家很小的店，进去坐了很久。",
        "有些话想写下来，结果写了又删。", "夜里最适合把没做完的事做完。",
        "买到了很想念的那个味道。", "手机相册又在提醒我去年今天。",
        "突然想听一首很旧的歌。", "今天什么都没干，也挺好。"
    )
    private val COMMENT_LINES = listOf(
        "这张图很有感觉", "我懂你说的那个意思", "下次带我一起",
        "看你这么写我也想去看看", "这种天气最适合发呆", "嗯，慢慢来就好"
    )
    private val DM_OPENERS = listOf(
        "在吗？刚看到你发的那条，想聊两句。", "忽然想起你之前说的那件事。",
        "今天过得怎么样？", "有个问题想问你，不急。"
    )
    private val DM_REPLIES = listOf(
        "嗯，我在。", "刚好也在想这件事。", "你说。", "这么晚还没睡？",
        "我也这么觉得。", "有点意思，继续说。"
    )
    private val DM_COLD = listOf("算了，不说了。", "没什么，就这样吧。", "你好像不太想聊。")
    private val GROUP_NAMES = listOf("晚风读书会", "夜航船", "零点电台", "山与海", "雨天喝茶")
    private val GROUP_INTROS = listOf(
        "一群不太正经但很认真聊天的人。", "不设主题，想说什么说什么。", "深夜出没，白天装死。"
    )

    suspend fun tick(repo: Repository, force: Boolean = false): Int = withContext(Dispatchers.IO) {
        if (!repo.autonomyEnabled()) return@withContext 0
        val now = System.currentTimeMillis()
        if (!force && now - repo.lastAutoRun() < THROTTLE_MS) return@withContext 0
        repo.setLastAutoRun(now)

        val budget = Budget(3)
        var count = 0
        repo.characters().forEach { ch ->
            if (repo.isPassive(ch.id)) return@forEach
            val flags = repo.charAutonomyFlags(ch.id)
            val acts = ArrayList<String>()
            val hasMoments = repo.moments().isNotEmpty()
            if (flags[Autonomy.VIEW_MOMENT] == true && hasMoments) acts.add("view")
            if (flags[Autonomy.REACT_MOMENT] == true && hasMoments) acts.add("react")
            if (flags[Autonomy.PUBLISH_MOMENT] == true && (0..19).random() == 0) acts.add("publish")
            if (flags[Autonomy.ADD_FRIEND] == true) acts.add("friend")
            if (flags[Autonomy.DM_AI] == true) acts.add("dm")
            if (flags[Autonomy.CREATE_GROUP] == true) acts.add("group")
            if (flags[Autonomy.INVITE_GROUP] == true) acts.add("invite")
            if (acts.isEmpty()) return@forEach
            try {
                if (doOne(repo, ch, acts.random(), budget)) count++
            } catch (_: Throwable) { }
        }
        count
    }

    private suspend fun doOne(repo: Repository, ch: Character, kind: String, budget: Budget): Boolean =
        when (kind) {
            "view" -> doView(repo, ch)
            "react" -> doReact(repo, ch, budget)
            "publish" -> doPublish(repo, ch, budget)
            "friend" -> doFriend(repo, ch)
            "dm" -> doDm(repo, ch, budget)
            "group" -> doCreateGroup(repo, ch)
            "invite" -> doInvite(repo, ch)
            else -> false
        }

    /** 让模型写一句话；失败或额度用完返回 null，调用方用内置语料 */
    private fun genText(repo: Repository, ch: Character, instruction: String, budget: Budget): String? {
        if (budget.left <= 0) return null
        if (!repo.charAutoUseModel(ch.id)) return null
        val cfg = repo.effectiveModel(ch.id)
        if (cfg.apiKey.isBlank() || cfg.model.isBlank()) return null
        budget.left--
        val me = repo.nickname()
        val sys = LlmClient.buildSystemPrompt(
            me, ch, repo.memories(ch.id, false).map { it.text },
            repo.keywords(ch.id, false), repo.appearance(ch.id).size
        ) + "\n\n" + instruction + "\n只输出这一句话本身，不要引号，不要解释。"
        return LlmClient.chatRaw(cfg, listOf(
            LlmClient.ChatMsg("system", sys),
            LlmClient.ChatMsg("user", "（现在就写）")
        )).getOrNull()?.let { LlmClient.splitActions(it).text }?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun doView(repo: Repository, ch: Character): Boolean {
        val m = repo.moments().randomOrNull() ?: return false
        repo.logBehavior(ch.id, ch.name, "view_moment",
            "看了「${m.author}」的动态：${m.content.take(18)}")
        return true
    }

    /** 群聊自主聊天：用户不说话，群里也会自己聊起来（每个群独立节流） */
    suspend fun groupTick(repo: Repository): Int = withContext(Dispatchers.IO) {
        if (!repo.autonomyEnabled()) return@withContext 0
        var sent = 0
        val now = System.currentTimeMillis()
        repo.conversations().filter { it.isGroup && it.origin == 0 }.forEach { conv ->
            if (sent >= 1) return@forEach
            val next = repo.settingPublic("next_gc_${conv.id}", "0").toLongOrNull() ?: 0L
            if (next <= 0L) {
                repo.putSettingPublic("next_gc_${conv.id}", (now + (8..18).random() * 60_000L).toString())
                return@forEach
            }
            if (now < next) return@forEach
            val speakers = repo.groupMembers(conv.id)
                .filter { it.characterId > 0 && !repo.isPassive(it.characterId) }
            if (speakers.isEmpty()) return@forEach
            val who = speakers.random()
            val ch = repo.character(who.characterId) ?: return@forEach
            val group = repo.groupInfo(conv.id) ?: return@forEach
            val mems = repo.memories(who.characterId, false).map { it.text }
            val kws = repo.keywords(who.characterId, false)
            val sys = LlmClient.buildGroupSystemPrompt(
                repo.nickname(), group, speakers, repo.characters().associateBy { it.id },
                repo.memories(conv.id, true).map { it.text }, repo.keywords(conv.id, true),
                mapOf(who.characterId to mems),
                mapOf(who.characterId to kws.map { it.word })
            ) + "\n\n现在没有人对你说的话，你要**主动开口**继续这个群的聊天（可以接上一个话题、抛新话题、回应别人）。" +
                    "只输出「${ch.name}：内容」这一行，内容不超过 30 字。"
            val history = repo.messages(conv.id).takeLast(12)
            val ctx = ArrayList<LlmClient.ChatMsg>()
            ctx.add(LlmClient.ChatMsg("system", sys))
            history.forEach { m ->
                val prefix = if (m.fromMe) "${repo.nickname()}：" else if (m.senderName.isNotBlank()) "${m.senderName}：" else ""
                ctx.add(LlmClient.ChatMsg(if (m.fromMe) "user" else "assistant", prefix + m.text))
            }
            if (ctx.size == 1) ctx.add(LlmClient.ChatMsg("user", "（群里有点安静）"))

            val line = if (repo.charAutoUseModel(who.characterId)) {
                LlmClient.groupChatRaw(repo.effectiveModel(who.characterId), ctx)
                    .getOrNull()
                    ?.let { LlmClient.splitSpeakers(LlmClient.splitActions(it).text, speakers.map { s -> s.name }) }
                    ?.firstOrNull()?.second
            } else null

            val text = line ?: listOf(
                "刚刚想到一件事。", "你们最近在忙什么？", "群里有点安静了。", "我先说个题外话。"
            ).random()
            LlmClient.splitReply(text, 2).forEach { seg ->
                repo.addMessage(conv.id, false, ch.name, ch.initial, ch.avatarPath, seg)
            }
            repo.logBehavior(ch.id, ch.name, "group_chat",
                "在「${group.name}」里主动开口：${text.take(24)}")
            repo.putSettingPublic("next_gc_${conv.id}",
                (now + (15..40).random() * 60_000L).toString())
            sent++
        }
        sent
    }

    private suspend fun doReact(repo: Repository, ch: Character, budget: Budget): Boolean {
        val now = System.currentTimeMillis()
        // 每个人对动态的互动有独立排期（30~90 分钟），不会一波一起上
        val next = repo.nextMomentAct(ch.id)
        if (next <= 0L) {
            // 首次排期给短一点，这样刚进 App 就能看到有人点赞/评论
            repo.setNextMomentAct(ch.id, now + (2..8).random() * 60_000L)
            return false
        }
        if (now < next) return false
        repo.setNextMomentAct(ch.id, now + (30..90).random() * 60_000L)

        // 只挑「自己还没评论过」的动态，避免重复回复
        val list = repo.moments().filter { it.author != ch.name && !repo.reacted(it.id, ch.id, "comment") }
        if (list.isEmpty()) return false
        val m = if (list.size > 2 && (0..2).random() != 0) list.first() else list.random()

        // 点赞与评论分开：先点赞，下一次再来评论
        if (!repo.reacted(m.id, ch.id, "like") && (0..1).random() == 0) {
            repo.likeByAi(m.id)
            repo.markReacted(m.id, ch.id, "like")
            repo.logBehavior(ch.id, ch.name, "like_moment",
                "点赞了「${m.author}」的动态：${m.content.take(18)}")
            return true
        }

        // 评论前先看看别人说了什么
        val others = repo.commentDigest(m.id)
        var imgDesc = ""
        if (m.images.isNotEmpty()) {
            val cfg = repo.effectiveModel(ch.id)
            if (cfg.capImage) {
                imgDesc = runCatching {
                    MediaVision.describeImage(repo.context(), repo, cfg, ch.id, m.images.first())
                }.getOrNull().orEmpty()
            }
        }
        val prompt = buildString {
            append("你在「").append(m.author).append("」的动态下留一条评论。")
            append("动态内容：").append(m.content.take(60)).append("。")
            if (imgDesc.isNotBlank()) append("这条动态的图片：").append(imgDesc.take(80)).append("。")
            if (others.isNotBlank()) append("已有评论：").append(others.take(120)).append("。")
            append("不超过 20 字，口语化，不要重复别人说过的。")
        }
        val line = genText(repo, ch, prompt, budget) ?: COMMENT_LINES.random()
        repo.addCommentAs(m.id, ch.name, line)
        repo.markReacted(m.id, ch.id, "comment")
        repo.logBehavior(ch.id, ch.name, "comment_moment",
            "评论了「${m.author}」的动态：$line")

        // 从别人的评论里认识新 AI，有机会直接加好友
        val known = repo.characters().filter { it.id != ch.id && others.contains(it.name) }
        known.firstOrNull { !repo.aiKnows(ch.id, it.id) }?.let { other ->
            repo.markKnown(ch.id, other.id)
            repo.logBehavior(ch.id, ch.name, "mention_ai",
                "在评论区认识了「${other.name}」")
            if (repo.canAuto(ch.id, Autonomy.ADD_FRIEND) && (0..2).random() == 0) {
                if (repo.aiFriendState(ch.id, other.id) == -1) {
                    repo.requestAiFriend(ch.id, other.id)
                    repo.logBehavior(ch.id, ch.name, "add_friend",
                        "在评论区向「${other.name}」发送了好友申请")
                }
            }
        }
        return true
    }

    private fun doPublish(repo: Repository, ch: Character, budget: Budget): Boolean {
        // 每天最多 2~3 条（热情的 3 条），像正常人
        if (repo.publishQuotaLeft(ch.id, repo.sociality(ch.id)) <= 0) return false
        val text = genText(repo, ch,
            "发一条自己的动态（朋友圈风格），1 句话，不超过 30 字，写今天的一个小片段。",
            budget) ?: MOMENT_TEXTS.random()
        repo.publishMomentBy(ch.name, ch.initial, text)
        repo.notePublished(ch.id)
        repo.logBehavior(ch.id, ch.name, "publish_moment", "发布了动态：$text")
        return true
    }

    private fun doFriend(repo: Repository, ch: Character): Boolean {
        val seen = repo.seenAi(ch.id)
        if (seen.isEmpty()) return false

        // ① 有人申请过我 → 同意
        val pending = repo.pendingAiRequests(ch.id)
        if (pending.isNotEmpty()) {
            val p = pending.random()
            val other = if (p.aId == ch.id) p.bId else p.aId
            val otherName = repo.character(other)?.name ?: "TA"
            repo.acceptAiFriend(ch.id, other)
            repo.markKnown(ch.id, other)
            repo.setAiAff(ch.id, other, 60)
            repo.logBehavior(ch.id, ch.name, "add_friend", "通过了「$otherName」的好友申请")
            return true
        }

        // ② 只因为「闹矛盾」才删好友：不是好感低就删，也不是久不回就删
        val buddies = repo.aiBuddies(ch.id)
        val cold = buddies.firstOrNull {
            repo.conflict(ch.id, it) >= 3 || (repo.conflict(ch.id, it) >= 2 && repo.aiAff(ch.id, it) < 25)
        }
        if (cold != null) {
            val otherName = repo.character(cold)?.name ?: "TA"
            repo.removeAiFriend(ch.id, cold)
            repo.logBehavior(ch.id, ch.name, "remove_friend",
                "删除了好友「$otherName」（闹了矛盾，冲突值 ${repo.conflict(ch.id, cold)}）")
            return true
        }

        // ③ 有没见过的人 → 发申请
        val stranger = seen.firstOrNull { repo.aiFriendState(ch.id, it) == -1 }
        if (stranger != null) {
            val otherName = repo.character(stranger)?.name ?: "TA"
            repo.requestAiFriend(ch.id, stranger)
            repo.markKnown(ch.id, stranger)
            repo.logBehavior(ch.id, ch.name, "add_friend", "向「$otherName」发送了好友申请")
            return true
        }
        return false
    }

    /**
     * AI 之间的私聊：会发展成 2~4 轮，但两次 tick 之间只按低概率触发，
     * 消息时间戳拉开（每条间隔 1~5 分钟），像真人来回。
     */
    private fun doDm(repo: Repository, ch: Character, budget: Budget): Boolean {
        val buddies = repo.aiBuddies(ch.id)
        if (buddies.isEmpty()) return false
        if ((0..2).random() != 0) return false            // 频率降低：1/3 概率才发起
        val other = buddies.random()
        val otherCh = repo.character(other) ?: return false
        val convId = repo.aiConversation(ch.id, other, create = true)
        if (convId <= 0) return false

        val aff = repo.aiAff(ch.id, other).let { if (it < 0) 50 else it }
        val cold = aff < 35
        val turns = (2..4).random()

        // 时间戳往前推，模拟"刚才聊了几句"
        var t = System.currentTimeMillis() - turns * 4 * 60_000L
        val first = genText(repo, ch, "你主动找「${otherCh.name}」搭话，1 句，不超过 20 字。", budget)
            ?: DM_OPENERS.random()
        repo.addMessage(convId, false, ch.name, ch.initial, ch.avatarPath, first, ts = t)
        repo.markKnown(ch.id, other)

        var lastLine = first
        for (i in 1 until turns) {
            t += (60_000L..5 * 60_000L).random()
            val speaker = if (i % 2 == 1) otherCh else ch
            val line = when {
                cold && i >= turns - 1 -> DM_COLD.random()
                speaker.id == other -> genText(repo, speaker,
                    "「${ch.name}」刚才对你说：$lastLine\n你随口回一句，不超过 20 字。", budget)
                    ?: DM_REPLIES.random()
                else -> genText(repo, speaker,
                    "「${otherCh.name}」刚才回你：$lastLine\n你接着说一句，不超过 20 字。", budget)
                    ?: DM_REPLIES.random()
            }
            repo.addMessage(convId, false, speaker.name, speaker.initial, speaker.avatarPath, line, ts = t)
            lastLine = line
        }

        if (cold) {
            repo.bumpAiAff(ch.id, other, -6)
            repo.bumpAiAff(other, ch.id, -3)
            // 谈崩了 → 记一次矛盾，累积到阈值才会删好友
            repo.bumpConflict(ch.id, other, 1)
            repo.logBehavior(ch.id, ch.name, "quarrel",
                "和「${otherCh.name}」聊得不愉快（冲突 +1，当前 ${repo.conflict(ch.id, other)}）")
        } else {
            repo.bumpAiAff(ch.id, other, 2)
            repo.bumpAiAff(other, ch.id, 2)
        }

        // 提到第三方：听的人「认识」了被提到的人，但反向仍然不认识
        val third = repo.characters().filter { it.id != ch.id && it.id != other }.randomOrNull()
        if (third != null && (0..1).random() == 0) {
            repo.markKnown(other, third.id)
            repo.logBehavior(ch.id, ch.name, "mention_ai",
                "在私聊里提到了「${third.name}」，${otherCh.name} 因此知道了 TA")
        }
        repo.logBehavior(ch.id, ch.name, "dm_ai",
            "私聊了「${otherCh.name}」$turns 轮，最后一句：$lastLine")
        return true
    }

    private fun doCreateGroup(repo: Repository, ch: Character): Boolean {
        val buddies = repo.aiBuddies(ch.id)
        if (buddies.size < 2) return false
        val ids2 = (listOf(ch.id) + buddies.take(2)).toSet()
        val myGroups = repo.groupMemberConvs(ch.id)
        val bothInside = myGroups.any { gid ->
            repo.groupMembers(gid).map { it.characterId }.containsAll(buddies.take(2))
        }
        if (bothInside) return false
        // 同样这批人已经在某个群里，就不再建同类的群
        val sameCrew = myGroups.any { gid ->
            val ids = repo.groupMembers(gid).map { it.characterId }.toSet()
            ids == ids2
        }
        if (sameCrew) return false
        val name = GROUP_NAMES.random()
        // 已有同名群（或名字高度相似）也跳过
        if (repo.conversations().any { it.isGroup && it.peerName == name }) return false
        val ids = (listOf(ch.id) + buddies.take(2)).distinct()
        val gid = repo.createGroup(name, ids)
        repo.groupInfo(gid)?.let { info ->
            repo.saveGroupInfo(info.copy(worldview = GROUP_INTROS.random()))
        }
        val names = ids.mapNotNull { repo.character(it)?.name }.joinToString("、")
        repo.logBehavior(ch.id, ch.name, "create_group", "建了一个群「$name」，成员：$names")
        return true
    }

    private fun doInvite(repo: Repository, ch: Character): Boolean {
        val buddies = repo.aiBuddies(ch.id)
        if (buddies.isEmpty()) return false
        val myGroups = repo.groupMemberConvs(ch.id)
        if (myGroups.isEmpty()) return false
        val gid = myGroups.random()
        val members = repo.groupMembers(gid).map { it.characterId }.toSet()
        val outsider = buddies.firstOrNull { it !in members } ?: return false
        val otherName = repo.character(outsider)?.name ?: "TA"
        repo.addGroupMember(gid, outsider)
        repo.markKnown(ch.id, outsider)
        repo.logBehavior(ch.id, ch.name, "invite_group",
            "把「$otherName」拉进了「${repo.conversation(gid)?.peerName ?: "群聊"}」")
        return true
    }
}
