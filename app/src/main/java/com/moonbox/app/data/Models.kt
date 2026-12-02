package com.moonbox.app.data

/** AI 角色（原「好友」） */
data class Character(
    val id: Long,
    val name: String,
    val initial: String,
    val avatarPath: String = "",
    val bgPath: String = "",
    val signature: String = "",
    val persona: String = "",
    val memory: String = "",
    val keywords: String = "",
    val relationship: String = "",
    val chatBgPath: String = "",
    val letter: Char = '#',
    val isStarred: Boolean = false,
    /** 这个 AI 对你的专属称呼（空 = 用用户昵称） */
    val alias: String = ""
) {
    val displayName: String get() = name
}

data class Conversation(
    val id: Long,
    val peerName: String,
    val initial: String,
    val lastMessage: String,
    val time: String,
    val lastTs: Long = 0L,
    val unread: Int = 0,
    val pinned: Boolean = false,
    val isGroup: Boolean = false,
    val memberCount: Int = 0,
    val muted: Boolean = false,
    val avatarPath: String = "",
    val chatBgPath: String = "",
    val characterId: Long = 0,
    val hidden: Boolean = false,
    /** 0 = 用户参与的会话；1 = AI 之间自建的会话（只出现在视角监控里） */
    val origin: Int = 0,
    val aiA: Long = 0,
    val aiB: Long = 0
)

data class ChatMessage(
    val id: Long,
    val convId: Long,
    val fromMe: Boolean,
    val senderName: String,
    val senderInitial: String,
    val senderAvatarPath: String = "",
    val text: String,
    val ts: Long,
    val isSystem: Boolean = false,
    val revoked: Boolean = false,
    val quoteText: String = "",
    val quoteName: String = "",
    /** 图片消息：本地图片路径（AI 生成的图 / 用户发的图） */
    val imagePath: String = "",
    /** 文件消息：本地路径 / 文件名 / 体积文本 */
    val filePath: String = "",
    val fileName: String = "",
    val fileSize: String = ""
)

data class GroupInfo(
    val convId: Long,
    val name: String,
    val memberCount: Int,
    val announcement: String = "",
    val worldview: String = "",
    val groupKeywords: String = "",
    val groupMemory: String = "",
    val relations: String = "",
    val ownerName: String = "",
    val muted: Boolean = false,
    val pinned: Boolean = false,
    val bgPath: String = "",
    val chatBgPath: String = ""
)

data class GroupMember(
    val characterId: Long,
    val name: String,
    val initial: String,
    val avatarPath: String = "",
    val role: String = "成员"
)

data class Moment(
    val id: Long,
    val author: String,
    val initial: String,
    val content: String,
    val time: String,
    val likes: Int,
    val comments: Int,
    val liked: Boolean = false,
    val images: List<String> = emptyList()
)

data class Comment(val id: Long, val momentId: Long, val author: String, val text: String, val time: String)

/** 记忆：按条存放，AI 会在对话中主动新增/修改/删除 */
data class MemoryItem(
    val id: Long,
    val ownerId: Long,
    val isGroup: Boolean,
    val text: String,
    val ts: Long
)

/** 关键词：分开编写，带一句话详情 */
data class KeywordItem(
    val id: Long,
    val ownerId: Long,
    val isGroup: Boolean,
    val word: String,
    val detail: String,
    val ts: Long
)

/** AI 一轮回复：可见正文 + 附带的自更新动作 */
data class AiTurn(val text: String, val actions: AiActions = AiActions())

/** 角色之间的关系边（用于关系网图） */
data class RelationEdge(val aId: Long, val bId: Long, val label: String)

/** AI 在一轮回复里附带的自我更新动作 */
data class AiActions(
    val addMemories: List<String> = emptyList(),
    val delMemories: List<String> = emptyList(),
    val addKeywords: List<Pair<String, String>> = emptyList(),
    val delKeywords: List<String> = emptyList(),
    val signature: String? = null,
    val moment: String? = null,
    /** 想让「生图模型」画一张图（画面描述） */
    val drawPrompt: String? = null
) {
    val isEmpty: Boolean
        get() = addMemories.isEmpty() && delMemories.isEmpty() && addKeywords.isEmpty() &&
                delKeywords.isEmpty() && signature == null && moment == null && drawPrompt == null
}

data class AlbumItem(val id: Long, val title: String, val date: String, val count: Int)
data class FavoriteItem(val id: Long, val title: String, val summary: String, val time: String)
data class LocalFile(val id: Long, val name: String, val size: String, val kind: String, val time: String)

data class ModelConfig(
    val apiKey: String = "",
    val baseUrl: String = "https://api.openai.com/v1",
    val model: String = "",
    val contextLength: Long = 1_000_000L,
    val temperature: Float = 0.8f,
    /** 思考等级：default / off / low / high / max */
    val thinkLevel: String = "default",
    /** 模型能力：文字 / 识图 */
    val capText: Boolean = true,
    val capImage: Boolean = true
)

/** 生图模型配置（OpenAI 兼容 /images/generations） */
data class ImageGenConfig(
    val apiKey: String = "",
    val baseUrl: String = "",
    val model: String = "",
    val size: String = "1024x1024"
) {
    val usable: Boolean get() = apiKey.isNotBlank() && model.isNotBlank()
}

enum class AvatarShape { CIRCLE, SQUARE }

sealed class SearchResult {
    data class CharHit(val id: Long, val name: String, val sub: String) : SearchResult()
    data class GroupHit(val id: Long, val name: String, val sub: String) : SearchResult()
    data class MsgHit(val convId: Long, val convName: String, val text: String, val time: String) : SearchResult()
    data class FileHit(val name: String, val size: String) : SearchResult()
    data class AlbumHit(val title: String, val count: Int) : SearchResult()
}

/** AI 对另一个 AI 的单向好感 / 是否认识：score -1 表示不认识 */
data class AiAff(val aId: Long, val bId: Long, val score: Int, val known: Boolean, val ts: Long)

/** 上下文使用情况 */
data class ContextStat(
    val usedTokens: Int,
    val limitTokens: Long,
    val cachedTokens: Int,
    val messageCount: Int
) {
    val percent: Int
        get() = if (limitTokens <= 0) 0 else ((usedTokens * 100.0) / limitTokens).toInt().coerceIn(0, 100)
    val cacheHitPercent: Int
        get() = if (usedTokens <= 0) 0 else ((cachedTokens * 100.0) / usedTokens).toInt().coerceIn(0, 100)
}

/** 模型思考等级 */
object ThinkLevel {
    val ALL = listOf("default", "off", "low", "high", "max")
    fun label(v: String) = when (v) {
        "off" -> "关闭思考"
        "low" -> "低"
        "high" -> "高"
        "max" -> "最高"
        else -> "默认"
    }
}

/** AI 一手做出的、用户平时看不见的行为（视角监控的数据源） */
data class AiBehavior(
    val id: Long,
    val actorId: Long,
    val actorName: String,
    val kind: String,
    val detail: String,
    val ts: Long
)

/** AI 与 AI 的好友关系：state 0=申请中 1=已互加 */
data class AiBuddy(val aId: Long, val bId: Long, val state: Int, val ts: Long)

/** 用户与某个 AI 的关系：state 0=好友 1=被用户取消 2=用户申请中 */
data class UserRel(val characterId: Long, val state: Int, val mood: Int, val ts: Long)

/** 自主性开关的 7 个 key */
object Autonomy {
    const val ADD_FRIEND = "add_friend"          // 主动添加 / 删除 AI 好友
    const val REACT_MOMENT = "react_moment"      // 主动评论 / 点赞动态
    const val VIEW_MOMENT = "view_moment"        // 查看其他动态
    const val PUBLISH_MOMENT = "publish_moment"  // 发布动态
    const val CREATE_GROUP = "create_group"      // 主动建群
    const val INVITE_GROUP = "invite_group"      // 主动拉好友进群
    const val DM_AI = "dm_ai"                    // 主动私聊其他 AI

    val ALL = listOf(ADD_FRIEND, REACT_MOMENT, VIEW_MOMENT, PUBLISH_MOMENT,
        CREATE_GROUP, INVITE_GROUP, DM_AI)

    val LABELS = mapOf(
        ADD_FRIEND to "主动添加删除好友",
        REACT_MOMENT to "主动评论点赞动态",
        VIEW_MOMENT to "查看其他动态",
        PUBLISH_MOMENT to "发布动态",
        CREATE_GROUP to "主动建群",
        INVITE_GROUP to "主动拉好友进群",
        DM_AI to "主动私聊其他 AI"
    )

    /** 默认开：评论点赞动态、查看其他动态、发布动态 */
    val DEFAULT_ON = setOf(REACT_MOMENT, VIEW_MOMENT, PUBLISH_MOMENT)
}

/** 更新日志 */
data class ChangelogEntry(
    val version: String,
    val date: String,
    val added: List<String> = emptyList(),
    val fixed: List<String> = emptyList(),
    val improved: List<String> = emptyList()
)
