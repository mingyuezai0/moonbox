package com.moonbox.app.data

import android.content.Context
import android.content.SharedPreferences

class Repository private constructor(context: Context) {

    private val db = MoonboxDb(context)
    private val appCtx: Context = context.applicationContext
    fun context(): Context = appCtx
    private val sp: SharedPreferences =
        context.getSharedPreferences("moonbox_prefs", Context.MODE_PRIVATE)

    private var cacheChars: List<Character>? = null
    private var cacheConvs: List<Conversation>? = null
    private val cacheMsgs = HashMap<Long, List<ChatMessage>>()
    private var cacheMoments: List<Moment>? = null
    private val cacheComments = HashMap<Long, List<Comment>>()
    private val cacheMem = HashMap<String, List<MemoryItem>>()
    private val cacheKw = HashMap<String, List<KeywordItem>>()
    private var cacheRelations: List<RelationEdge>? = null

    /** 当前正在查看的会话（决定新消息要不要记未读） */
    @Volatile private var activeConvId: Long = 0

    private fun kOf(ownerId: Long, isGroup: Boolean) = "$ownerId:${if (isGroup) 1 else 0}"

    private fun invalidateAll() {
        cacheChars = null; cacheConvs = null; cacheMsgs.clear(); cacheMoments = null
        cacheComments.clear(); cacheMem.clear(); cacheKw.clear(); cacheRelations = null
        DataBus.bump()
    }
    private fun invalidateConvs() { cacheConvs = null; DataBus.bump() }
    private fun invalidateMsgs(convId: Long) { cacheMsgs.remove(convId); cacheConvs = null; DataBus.bump() }
    private fun invalidateMoments() { cacheMoments = null; cacheComments.clear(); DataBus.bump() }

    // ── 全局设置 ──
    fun isDarkTheme() = sp.getBoolean("dark_theme", false)
    fun setDarkTheme(v: Boolean) = sp.edit().putBoolean("dark_theme", v).apply()
    fun animationsEnabled() = setting("animations", "1") == "1"
    fun setAnimations(v: Boolean) = putSetting("animations", if (v) "1" else "0")
    fun nickname() = setting("nickname", "月下客")
    fun signature() = setting("signature", "")
    fun myAvatar() = setting("my_avatar", "")
    fun myBg() = setting("my_bg", "")
    // 写入后 bump 全局信号 → 侧边栏/顶栏当帧同步，无需重进软件
    fun setNickname(v: String) { putSetting("nickname", v); ProfileState.bump() }
    fun setSignature(v: String) { putSetting("signature", v); ProfileState.bump() }
    fun setMyAvatar(p: String) { putSetting("my_avatar", p); ProfileState.bump() }
    fun setMyBg(p: String) { putSetting("my_bg", p); ProfileState.bump() }

    // ── 头像形状 ──
    fun friendAvatarShape() = if (setting("avatar_shape_friend", "circle") == "square") AvatarShape.SQUARE else AvatarShape.CIRCLE
    fun setFriendAvatarShape(s: AvatarShape) = putSetting("avatar_shape_friend", if (s == AvatarShape.SQUARE) "square" else "circle")
    fun groupAvatarShape() = if (setting("avatar_shape_group", "circle") == "square") AvatarShape.SQUARE else AvatarShape.CIRCLE
    fun setGroupAvatarShape(s: AvatarShape) = putSetting("avatar_shape_group", if (s == AvatarShape.SQUARE) "square" else "circle")

    // ── 模型 ──
    fun modelConfig() = ModelConfig(
        apiKey = setting("api_key", ""), baseUrl = setting("base_url", "https://api.openai.com/v1"),
        model = setting("model", ""), contextLength = setting("context_length", "1000000").toLongOrNull() ?: 1_000_000L,
        temperature = setting("temperature", "0.8").toFloatOrNull() ?: 0.8f,
        thinkLevel = setting("think_level", "default"),
        capText = setting("cap_text", "1") == "1",
        capImage = setting("cap_image", "1") == "1"
    )
    fun saveModelConfig(c: ModelConfig) {
        putSetting("api_key", c.apiKey); putSetting("base_url", c.baseUrl); putSetting("model", c.model)
        putSetting("context_length", c.contextLength.toString()); putSetting("temperature", c.temperature.toString())
        putSetting("think_level", c.thinkLevel)
        putSetting("cap_text", if (c.capText) "1" else "0")
        putSetting("cap_image", if (c.capImage) "1" else "0")
    }

    // ── 角色专属：外观图 / 生图许可 / 专属模型 / 生图模型 ──
    fun appearance(characterId: Long): List<String> =
        (sp.getString("char_look_$characterId", "") ?: "").split('|').filter { it.isNotBlank() }

    fun setAppearance(characterId: Long, paths: List<String>) {
        sp.edit().putString("char_look_$characterId", paths.take(5).joinToString("|")).apply()
        ProfileState.bump()
    }

    /** 生图许可：(私聊, 群聊, 动态)，默认全开 */
    fun genPerms(characterId: Long): Triple<Boolean, Boolean, Boolean> = Triple(
        sp.getBoolean("char_gen_chat_$characterId", true),
        sp.getBoolean("char_gen_group_$characterId", true),
        sp.getBoolean("char_gen_moment_$characterId", true)
    )

    fun setGenPerms(characterId: Long, chat: Boolean, group: Boolean, moment: Boolean) {
        sp.edit().putBoolean("char_gen_chat_$characterId", chat)
            .putBoolean("char_gen_group_$characterId", group)
            .putBoolean("char_gen_moment_$characterId", moment).apply()
        ProfileState.bump()
    }

    /** 角色专属模型：空串 / 0 表示跟随全局 */
    fun characterModel(characterId: Long) = ModelConfig(
        apiKey = setting("char_api_key_$characterId", ""),
        baseUrl = setting("char_base_url_$characterId", ""),
        model = setting("char_model_$characterId", ""),
        contextLength = setting("char_context_$characterId", "").toLongOrNull() ?: 0L,
        temperature = setting("char_temp_$characterId", "").toFloatOrNull() ?: 0f,
        thinkLevel = setting("char_think_$characterId", ""),
        capText = setting("char_cap_text_$characterId", "") != "0",
        capImage = setting("char_cap_img_$characterId", "") != "0"
    )

    fun saveCharacterModel(characterId: Long, c: ModelConfig) {
        putSetting("char_api_key_$characterId", c.apiKey)
        putSetting("char_base_url_$characterId", c.baseUrl)
        putSetting("char_model_$characterId", c.model)
        putSetting("char_context_$characterId", if (c.contextLength > 0) c.contextLength.toString() else "")
        putSetting("char_temp_$characterId", if (c.temperature > 0f) c.temperature.toString() else "")
        putSetting("char_think_$characterId", c.thinkLevel.takeIf { it != "default" } ?: "")
        putSetting("char_cap_text_$characterId", if (c.capText) "" else "0")
        putSetting("char_cap_img_$characterId", if (c.capImage) "" else "0")
        ProfileState.bump()
    }

    /** 实际使用：角色专属优先，留空跟随全局 */
    fun effectiveModel(characterId: Long): ModelConfig {
        val g = modelConfig()
        val c = characterModel(characterId)
        return ModelConfig(
            apiKey = c.apiKey.ifBlank { g.apiKey },
            baseUrl = c.baseUrl.ifBlank { g.baseUrl },
            model = c.model.ifBlank { g.model },
            contextLength = if (c.contextLength > 0) c.contextLength else g.contextLength,
            temperature = if (c.temperature > 0f) c.temperature else g.temperature,
            thinkLevel = c.thinkLevel.ifBlank { g.thinkLevel },
            capText = c.capText && g.capText,
            capImage = c.capImage && g.capImage
        )
    }

    fun imageConfig() = ImageGenConfig(
        apiKey = setting("img_api_key", ""),
        baseUrl = setting("img_base_url", ""),
        model = setting("img_model", ""),
        size = setting("img_size", "1024x1024")
    )

    fun saveImageConfig(c: ImageGenConfig) {
        putSetting("img_api_key", c.apiKey)
        putSetting("img_base_url", c.baseUrl)
        putSetting("img_model", c.model)
        putSetting("img_size", c.size)
    }

    // ── 角色 ──
    fun characters(): List<Character> = cacheChars ?: run {
        val out = ArrayList<Character>()
        db.readableDatabase.rawQuery(
            """SELECT id,name,initial,avatarPath,bgPath,signature,persona,memory,keywords,
               relationship,chatBgPath,letter,starred,alias FROM character ORDER BY letter ASC, name ASC""", null
        ).use { c ->
            while (c.moveToNext()) out.add(Character(
                c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
                c.getString(5), c.getString(6), c.getString(7), c.getString(8), c.getString(9),
                c.getString(10), c.getString(11).firstOrNull() ?: '#', c.getInt(12) == 1,
                c.getString(13) ?: ""))
        }
        cacheChars = out; out
    }
    fun character(id: Long): Character? = characters().firstOrNull { it.id == id }
    fun updateCharacter(c: Character) {
        db.writableDatabase.execSQL(
            """UPDATE character SET name=?,initial=?,avatarPath=?,bgPath=?,signature=?,persona=?,
               memory=?,keywords=?,relationship=?,chatBgPath=?,alias=? WHERE id=?""",
            arrayOf(c.name, c.name.take(1), c.avatarPath, c.bgPath, c.signature, c.persona,
                c.memory, c.keywords, c.relationship, c.chatBgPath, c.alias, c.id))
        cacheChars = null
        DataBus.bump()
    }
    fun setStarred(id: Long, star: Boolean) {
        db.writableDatabase.execSQL("UPDATE character SET starred=? WHERE id=?", arrayOf(if (star) 1 else 0, id))
        cacheChars = null
    }
    fun deleteCharacter(id: Long) { db.writableDatabase.execSQL("DELETE FROM character WHERE id=?", arrayOf(id)); invalidateAll() }
    fun createCharacter(name: String): Long {
        val cv = android.content.ContentValues().apply {
            put("name", name)
            put("initial", name.take(1))
            put("letter", name.take(1))
        }
        val id = db.writableDatabase.insert("character", null, cv)
        cacheChars = null
        DataBus.bump()
        return id
    }

    // ── 会话 ──
    fun conversations(): List<Conversation> = cacheConvs ?: run {
        val out = ArrayList<Conversation>()
        db.readableDatabase.rawQuery(
            """SELECT id,peerName,initial,lastMessage,time,unread,pinned,isGroup,memberCount,
               muted,avatarPath,chatBgPath,characterId,hidden,lastTs,origin,aiA,aiB
               FROM conversation ORDER BY pinned DESC, lastTs DESC, id ASC""", null
        ).use { c ->
            while (c.moveToNext()) out.add(Conversation(
                c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
                c.getLong(14), c.getInt(5), c.getInt(6) == 1, c.getInt(7) == 1, c.getInt(8), c.getInt(9) == 1,
                c.getString(10), c.getString(11), c.getLong(12), c.getInt(13) == 1,
                c.getInt(15), c.getLong(16), c.getLong(17)))
        }
        cacheConvs = out; out
    }
    fun conversation(id: Long): Conversation? = conversations().firstOrNull { it.id == id }
    /** 用户自己的会话列表（AI 之间的私聊不出现在这里） */
    fun visibleConversations(): List<Conversation> = conversations().filter { !it.hidden && it.origin == 0 }
    fun allGroups(): List<Conversation> = conversations().filter { it.isGroup }

    fun openOrCreateChat(ch: Character): Long {
        db.readableDatabase.rawQuery("SELECT id FROM conversation WHERE isGroup=0 AND characterId=?",
            arrayOf(ch.id.toString())).use { c -> if (c.moveToFirst()) return c.getLong(0) }
        db.writableDatabase.execSQL(
            """INSERT INTO conversation(peerName,initial,lastMessage,time,unread,pinned,isGroup,
               memberCount,muted,avatarPath,chatBgPath,characterId,hidden,lastTs) VALUES(?,?,'',?,0,0,0,0,0,?,?,?,0,0)""",
            arrayOf(ch.name, ch.initial, nowHm(), ch.avatarPath, ch.chatBgPath, ch.id))
        invalidateConvs()
        return android.database.DatabaseUtils.queryNumEntries(db.readableDatabase, "conversation")
    }

    fun clearUnread(convId: Long) {
        db.writableDatabase.execSQL("UPDATE conversation SET unread=0 WHERE id=?", arrayOf(convId)); invalidateConvs()
    }
    fun deleteConversation(convId: Long) {
        db.writableDatabase.execSQL("DELETE FROM conversation WHERE id=?", arrayOf(convId))
        db.writableDatabase.execSQL("DELETE FROM message WHERE convId=?", arrayOf(convId))
        db.writableDatabase.execSQL("DELETE FROM groupextra WHERE convId=?", arrayOf(convId))
        db.writableDatabase.execSQL("DELETE FROM groupmember WHERE convId=?", arrayOf(convId))
        invalidateAll()
    }
    fun setPinned(convId: Long, v: Boolean) {
        db.writableDatabase.execSQL("UPDATE conversation SET pinned=? WHERE id=?", arrayOf(if (v) 1 else 0, convId)); invalidateConvs()
    }
    fun setMuted(convId: Long, v: Boolean) {
        db.writableDatabase.execSQL("UPDATE conversation SET muted=? WHERE id=?", arrayOf(if (v) 1 else 0, convId)); invalidateConvs()
    }
    fun setHidden(convId: Long, v: Boolean) {
        db.writableDatabase.execSQL("UPDATE conversation SET hidden=? WHERE id=?", arrayOf(if (v) 1 else 0, convId)); invalidateConvs()
    }
    fun markUnread(convId: Long) {
        db.writableDatabase.execSQL("UPDATE conversation SET unread=unread+1 WHERE id=?", arrayOf(convId)); invalidateConvs()
    }

    // ── 消息 ──
    fun messages(convId: Long): List<ChatMessage> = cacheMsgs[convId] ?: run {
        val out = ArrayList<ChatMessage>()
        db.readableDatabase.rawQuery(
            """SELECT id,convId,fromMe,senderName,senderInitial,senderAvatarPath,text,ts,isSystem,
               revoked,quoteText,quoteName,imagePath,filePath,fileName,fileSize
               FROM message WHERE convId=? ORDER BY ts ASC, id ASC""",
            arrayOf(convId.toString())
        ).use { c ->
            while (c.moveToNext()) out.add(ChatMessage(
                c.getLong(0), c.getLong(1), c.getInt(2) == 1, c.getString(3), c.getString(4), c.getString(5),
                c.getString(6), c.getLong(7), c.getInt(8) == 1, c.getInt(9) == 1, c.getString(10), c.getString(11),
                c.getString(12) ?: "", c.getString(13) ?: "", c.getString(14) ?: "", c.getString(15) ?: ""))
        }
        cacheMsgs[convId] = out; out
    }

    fun addMessage(convId: Long, fromMe: Boolean, senderName: String, senderInitial: String,
                   senderAvatar: String, text: String, isSystem: Boolean = false,
                   quoteText: String = "", quoteName: String = "", imagePath: String = "",
                   ts: Long = 0L, filePath: String = "", fileName: String = "",
                   fileSize: String = ""): Long {
        val now = if (ts > 0) ts else System.currentTimeMillis()
        db.writableDatabase.execSQL(
            """INSERT INTO message(convId,fromMe,senderName,senderInitial,senderAvatarPath,text,ts,isSystem,
               revoked,quoteText,quoteName,imagePath,filePath,fileName,fileSize)
               VALUES(?,?,?,?,?,?,?,?,0,?,?,?,?,?,?)""",
            arrayOf(convId, if (fromMe) 1 else 0, senderName, senderInitial, senderAvatar, text, now,
                if (isSystem) 1 else 0, quoteText, quoteName, imagePath, filePath, fileName, fileSize))
        val preview = when {
            isSystem -> text
            imagePath.isNotBlank() -> if (senderName.isNotBlank()) "$senderName：[图片]" else "[图片]"
            filePath.isNotBlank() -> if (senderName.isNotBlank()) "$senderName：[文件] $fileName" else "[文件] $fileName"
            senderName.isNotBlank() -> "$senderName：$text"
            else -> text
        }
        db.writableDatabase.execSQL(
            // hidden=0：被隐藏的会话只要再来消息，就重新出现在消息列表
            // 未读：只有「不是自己发的、不是系统消息、且我没正在看这个会话」才 +1
            "UPDATE conversation SET lastMessage=?, time=?, lastTs=?, unread=unread+?, hidden=0 WHERE id=?",
            arrayOf(preview, hmOf(now), now,
                if (!fromMe && !isSystem && convId != activeConvId) 1 else 0, convId))
        invalidateMsgs(convId)
        return android.database.DatabaseUtils.queryNumEntries(db.readableDatabase, "message")
    }

    fun revokeMessage(msgId: Long, convId: Long) {
        db.writableDatabase.execSQL("UPDATE message SET revoked=1, text='' WHERE id=?", arrayOf(msgId))
        invalidateMsgs(convId)
    }
    fun deleteMessage(msgId: Long, convId: Long) {
        db.writableDatabase.execSQL("DELETE FROM message WHERE id=?", arrayOf(msgId)); invalidateMsgs(convId)
    }
    /** 删除该消息及之后所有消息（重置） */
    fun resetFromMessage(msgId: Long, convId: Long) {
        db.writableDatabase.execSQL("DELETE FROM message WHERE convId=? AND id>=?", arrayOf(convId, msgId))
        invalidateMsgs(convId)
    }

    // ── 群 ──
    fun groupInfo(convId: Long): GroupInfo? {
        val conv = conversation(convId) ?: return null
        if (!conv.isGroup) return null
        var wv = ""; var kw = ""; var mem = ""; var rel = ""; var ann = ""; var bg = ""; var cbg = ""
        db.readableDatabase.rawQuery(
            "SELECT worldview,keywords,memory,relations,announcement,bgPath,chatBgPath FROM groupextra WHERE convId=?",
            arrayOf(convId.toString())
        ).use { c ->
            if (c.moveToFirst()) { wv = c.getString(0); kw = c.getString(1); mem = c.getString(2)
                rel = c.getString(3); ann = c.getString(4); bg = c.getString(5); cbg = c.getString(6) }
        }
        val owner = groupMembers(convId).firstOrNull { it.role == "群主" }?.name ?: nickname()
        return GroupInfo(convId, conv.peerName, conv.memberCount, ann, wv, kw, mem, rel,
            owner, conv.muted, conv.pinned, bg, cbg)
    }
    fun groupMembers(convId: Long): List<GroupMember> {
        val out = ArrayList<GroupMember>()
        db.readableDatabase.rawQuery(
            """SELECT m.characterId, c.name, c.initial, c.avatarPath, m.role
               FROM groupmember m LEFT JOIN character c ON c.id=m.characterId
               WHERE m.convId=? ORDER BY CASE m.role WHEN '群主' THEN 0 WHEN '管理员' THEN 1 ELSE 2 END, m.characterId""",
            arrayOf(convId.toString())
        ).use { c ->
            while (c.moveToNext()) out.add(GroupMember(c.getLong(0), c.getString(1) ?: "已删除",
                c.getString(2) ?: "?", c.getString(3) ?: "", c.getString(4)))
        }
        return out
    }
    fun saveGroupInfo(g: GroupInfo) {
        db.writableDatabase.execSQL(
            """INSERT OR REPLACE INTO groupextra(convId,worldview,keywords,memory,relations,announcement,bgPath,chatBgPath)
               VALUES(?,?,?,?,?,?,?,?)""",
            arrayOf(g.convId, g.worldview, g.groupKeywords, g.groupMemory, g.relations, g.announcement, g.bgPath, g.chatBgPath))
        db.writableDatabase.execSQL("UPDATE conversation SET peerName=?, memberCount=?, avatarPath=?, chatBgPath=? WHERE id=?",
            arrayOf(g.name, g.memberCount, g.bgPath, g.chatBgPath, g.convId))
        invalidateConvs()
    }
    fun createGroup(name: String, memberIds: List<Long>): Long {
        db.writableDatabase.execSQL(
            """INSERT INTO conversation(peerName,initial,lastMessage,time,unread,pinned,isGroup,
               memberCount,muted,characterId,hidden,lastTs) VALUES(?,?,'',?,0,0,1,?,0,0,0,0)""",
            arrayOf(name, name.take(1), nowHm(), memberIds.size))
        val convId = android.database.DatabaseUtils.queryNumEntries(db.readableDatabase, "conversation")
        memberIds.forEachIndexed { i, cid ->
            db.writableDatabase.execSQL("INSERT INTO groupmember(convId,characterId,role) VALUES(?,?,?)",
                arrayOf(convId, cid, if (i == 0) "群主" else "成员"))
        }
        db.writableDatabase.execSQL("INSERT INTO groupextra(convId) VALUES(?)", arrayOf(convId))
        addMessage(convId, false, "", "", "", "群聊已创建", isSystem = true)
        invalidateAll()
        return convId
    }
    fun addGroupMember(convId: Long, characterId: Long) {
        db.writableDatabase.execSQL("INSERT OR IGNORE INTO groupmember(convId,characterId,role) VALUES(?,?,'成员')",
            arrayOf(convId, characterId))
        db.writableDatabase.execSQL("UPDATE conversation SET memberCount=? WHERE id=?",
            arrayOf(android.database.DatabaseUtils.queryNumEntries(db.readableDatabase, "groupmember", "convId=$convId"), convId))
        invalidateConvs()
    }

    // ── 动态 ──
    fun moments(): List<Moment> = cacheMoments ?: run {
        val out = ArrayList<Moment>()
        db.readableDatabase.rawQuery(
            "SELECT id,author,initial,content,time,likes,comments,liked,images FROM moment ORDER BY id DESC", null
        ).use { c ->
            while (c.moveToNext()) out.add(Moment(c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
                c.getString(4), c.getInt(5), c.getInt(6), c.getInt(7) == 1,
                c.getString(8).split('|').filter { it.isNotBlank() }))
        }
        cacheMoments = out; out
    }
    fun publishMoment(content: String, images: List<String> = emptyList()) {
        db.writableDatabase.execSQL("INSERT INTO moment(author,initial,content,time,images) VALUES(?,?,?,?,?)",
            arrayOf(nickname(), "月", content, nowHm(), images.joinToString("|")))
        invalidateMoments()
    }
    fun toggleLike(id: Long, liked: Boolean) {
        db.writableDatabase.execSQL("UPDATE moment SET liked=?, likes=likes+? WHERE id=?",
            arrayOf(if (liked) 1 else 0, if (liked) 1 else -1, id)); invalidateMoments()
    }
    /** 某条动态的全部评论（含其他 AI 角色），带内存缓存，避免列表滚动时反复查库 */
    fun comments(momentId: Long): List<Comment> = cacheComments[momentId] ?: run {
        val out = ArrayList<Comment>()
        db.readableDatabase.rawQuery(
            "SELECT id,momentId,author,text,time FROM momentcomment WHERE momentId=? ORDER BY id ASC",
            arrayOf(momentId.toString())
        ).use { c ->
            while (c.moveToNext()) out.add(Comment(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4)))
        }
        cacheComments[momentId] = out
        out
    }

    /**
     * 发表评论。你评论之后，其他 AI 角色会跟评 1~2 条，
     * 这样「查看其他人的评论」在单机离线状态下也有真实内容。
     */
    fun addComment(momentId: Long, text: String) {
        val now = nowHm()
        db.writableDatabase.execSQL(
            "INSERT INTO momentcomment(momentId,author,text,time) VALUES(?,?,?,?)",
            arrayOf(momentId, nickname(), text, now))
        val m = moments().firstOrNull { it.id == momentId }
        val chars = characters()
            .filter { it.name != nickname() && it.name != m?.author }
            .shuffled()
        val take = if (chars.size >= 1) (1..2).random().coerceAtMost(chars.size) else 0
        chars.take(take).forEach { ch ->
            val line = AI_REPLIES[ch.name]?.random() ?: DEFAULT_REPLIES.random()
            db.writableDatabase.execSQL(
                "INSERT INTO momentcomment(momentId,author,text,time) VALUES(?,?,?,?)",
                arrayOf(momentId, ch.name, line, now))
        }
        val n = android.database.DatabaseUtils.queryNumEntries(
            db.readableDatabase, "momentcomment", "momentId=$momentId")
        db.writableDatabase.execSQL("UPDATE moment SET comments=? WHERE id=?", arrayOf(n, momentId))
        invalidateMoments()
    }

    /** 查看评论（详情弹窗用）：返回作者+正文+时间 */
    fun commentRows(momentId: Long): List<Triple<String, String, String>> =
        comments(momentId).map { Triple(it.author, it.text, it.time) }

    fun deleteMoment(id: Long) { db.writableDatabase.execSQL("DELETE FROM moment WHERE id=?", arrayOf(id)); invalidateMoments() }

    fun albums(): List<AlbumItem> {
        val out = ArrayList<AlbumItem>()
        db.readableDatabase.rawQuery("SELECT id,title,date,count FROM album ORDER BY date DESC", null).use { c ->
            while (c.moveToNext()) out.add(AlbumItem(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3))) }
        return out
    }
    fun favorites(): List<FavoriteItem> {
        val out = ArrayList<FavoriteItem>()
        db.readableDatabase.rawQuery("SELECT id,title,summary,time FROM favorite ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) out.add(FavoriteItem(c.getLong(0), c.getString(1), c.getString(2), c.getString(3))) }
        return out
    }
    fun files(): List<LocalFile> {
        val out = ArrayList<LocalFile>()
        db.readableDatabase.rawQuery("SELECT id,name,size,kind,time FROM localfile ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) out.add(LocalFile(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4))) }
        return out
    }

    // ── 好感度（用户 ↔ AI，0~100）与主动消息节奏 ──
    fun affinityEnabled() = setting("aff_on", "1") == "1"
    fun setAffinityEnabled(v: Boolean) { putSetting("aff_on", if (v) "1" else "0") }

    fun affinity(characterId: Long): Int =
        (setting("aff_$characterId", "50").toIntOrNull() ?: 50).coerceIn(0, 100)

    fun setAffinity(characterId: Long, v: Int) {
        putSetting("aff_$characterId", v.coerceIn(0, 100).toString())
        ProfileState.bump()
    }

    fun bumpAffinity(characterId: Long, delta: Int) {
        setAffinity(characterId, affinity(characterId) + delta)
    }

    fun lastInteract(characterId: Long) =
        setting("last_it_$characterId", "0").toLongOrNull() ?: 0L

    fun setLastInteract(characterId: Long, ts: Long) { putSetting("last_it_$characterId", ts.toString()) }

    /** 连续主动发了几条而用户没回 */
    fun proactiveCount(characterId: Long) =
        setting("pro_$characterId", "0").toIntOrNull() ?: 0

    fun setProactiveCount(characterId: Long, n: Int) { putSetting("pro_$characterId", n.coerceIn(0, 9).toString()) }

    /** 用户发了一句 → 视为有互动 */
    fun markUserSpoke(characterId: Long) {
        setLastInteract(characterId, System.currentTimeMillis())
        setProactiveCount(characterId, 0)
        if (affinityEnabled()) bumpAffinity(characterId, 1)
    }

    // ── 自主行为是否调用模型（更鲜活，但会消耗额度）──
    fun autoUseModel() = setting("auto_model", "1") == "1"
    fun setAutoUseModel(v: Boolean) { putSetting("auto_model", if (v) "1" else "0") }

    fun charUsesGlobalAutoModel(characterId: Long) = setting("auto_model_own_$characterId", "0") != "1"
    fun setCharUsesGlobalAutoModel(characterId: Long, v: Boolean) {
        putSetting("auto_model_own_$characterId", if (v) "1" else "0")
    }

    fun charAutoUseModel(characterId: Long): Boolean =
        if (charUsesGlobalAutoModel(characterId)) autoUseModel()
        else setting("auto_model_c$characterId", "1") == "1"

    fun setCharAutoUseModel(characterId: Long, v: Boolean) {
        putSetting("auto_model_c$characterId", if (v) "1" else "0")
    }

    // ── AI 之间的单向好感 / 认识关系 ──
    /** @return -1 表示 a 根本不认识 b */
    fun aiAff(aId: Long, bId: Long): Int {
        if (aId == bId) return -1
        db.readableDatabase.rawQuery(
            "SELECT score FROM ai_aff WHERE aId=? AND bId=?", arrayOf(aId.toString(), bId.toString())
        ).use { c -> if (c.moveToFirst()) return c.getInt(0) }
        return -1
    }

    fun aiKnows(aId: Long, bId: Long): Boolean = aiAff(aId, bId) >= 0

    fun setAiAff(aId: Long, bId: Long, score: Int) {
        if (aId == bId) return
        db.writableDatabase.execSQL(
            "INSERT OR REPLACE INTO ai_aff(aId,bId,score,known,ts) VALUES(?,?,?,1,?)",
            arrayOf(aId, bId, score.coerceIn(0, 100), System.currentTimeMillis()))
    }

    /** a 通过别人的转述「听说」了 b（b 可能完全不认识 a） */
    fun markKnown(aId: Long, bId: Long) {
        if (aId == bId) return
        if (aiKnows(aId, bId)) return
        db.writableDatabase.execSQL(
            "INSERT OR REPLACE INTO ai_aff(aId,bId,score,known,ts) VALUES(?,?,?,1,?)",
            arrayOf(aId, bId, 45, System.currentTimeMillis()))
    }

    fun bumpAiAff(aId: Long, bId: Long, delta: Int) {
        if (aId == bId) return
        val cur = aiAff(aId, bId)
        setAiAff(aId, bId, if (cur < 0) 45 + delta else cur + delta)
    }

    /** a 认识的所有 AI：(对方 id, 好感) */
    fun knownList(aId: Long): List<Pair<Long, Int>> {
        val out = ArrayList<Pair<Long, Int>>()
        db.readableDatabase.rawQuery(
            "SELECT bId,score FROM ai_aff WHERE aId=? ORDER BY score DESC",
            arrayOf(aId.toString())
        ).use { c -> while (c.moveToNext()) out.add(c.getLong(0) to c.getInt(1)) }
        return out
    }

    // ── 输出方式 ──
    fun streamingEnabled() = setting("stream_out", "1") == "1"
    fun setStreaming(v: Boolean) { putSetting("stream_out", if (v) "1" else "0") }

    // ── 自主性 ──
    fun autonomyEnabled() = setting("auto_master", "1") == "1"
    fun setAutonomyEnabled(v: Boolean) { putSetting("auto_master", if (v) "1" else "0") }

    fun autonomyDefault(key: String) = Autonomy.DEFAULT_ON.contains(key)

    fun autonomyFlags(): Map<String, Boolean> = Autonomy.ALL.associateWith {
        setting("auto_$it", if (autonomyDefault(it)) "1" else "0") == "1"
    }

    fun setAutonomyFlag(key: String, v: Boolean) { putSetting("auto_$key", if (v) "1" else "0") }

    /** 该角色是否使用全局自主性设置（默认是） */
    fun charUsesGlobalAutonomy(characterId: Long) = setting("auto_own_$characterId", "0") != "1"

    fun setCharUsesGlobalAutonomy(characterId: Long, v: Boolean) {
        putSetting("auto_own_$characterId", if (v) "1" else "0")
    }

    /** 实际生效的 7 个开关：全局优先，或角色单独覆盖 */
    fun charAutonomyFlags(characterId: Long): Map<String, Boolean> {
        if (charUsesGlobalAutonomy(characterId)) return autonomyFlags()
        val g = autonomyFlags()
        return Autonomy.ALL.associateWith { k ->
            setting("auto_c${characterId}_$k", if (g[k] == true) "1" else "0") == "1"
        }
    }

    fun setCharAutonomyFlag(characterId: Long, key: String, v: Boolean) {
        putSetting("auto_c${characterId}_$key", if (v) "1" else "0")
    }

    /** 该角色自己的自主性总开关（关掉 = 被动：不主动行动，也不自动回复） */
    fun charAutonomyOn(characterId: Long): Boolean {
        if (charUsesGlobalAutonomy(characterId)) return autonomyEnabled()
        return setting("auto_self_$characterId", "1") == "1"
    }

    fun setCharAutonomyOn(characterId: Long, v: Boolean) {
        putSetting("auto_self_$characterId", if (v) "1" else "0")
    }

    /** 被动状态：不会主动做任何事，连用户发的消息也不自动回复 */
    fun isPassive(characterId: Long): Boolean = !charAutonomyOn(characterId)

    /** 总开关 + 单项，两者都开才允许 */
    fun canAuto(characterId: Long, key: String): Boolean =
        charAutonomyOn(characterId) && (charAutonomyFlags(characterId)[key] == true)

    // ── AI 之间的好友关系（用户看不见）──
    fun aiFriendState(aId: Long, bId: Long): Int {
        if (aId == bId) return -1
        db.readableDatabase.rawQuery(
            "SELECT state FROM ai_friend WHERE (aId=? AND bId=?) OR (aId=? AND bId=?)",
            arrayOf(aId.toString(), bId.toString(), bId.toString(), aId.toString())
        ).use { c -> if (c.moveToFirst()) return c.getInt(0) }
        return -1
    }

    fun aiBuddies(characterId: Long): List<Long> {
        val out = ArrayList<Long>()
        db.readableDatabase.rawQuery(
            "SELECT aId,bId FROM ai_friend WHERE state=1 AND (aId=? OR bId=?)",
            arrayOf(characterId.toString(), characterId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val a = c.getLong(0); val b = c.getLong(1)
                out.add(if (a == characterId) b else a)
            }
        }
        return out
    }

    fun requestAiFriend(aId: Long, bId: Long) {
        if (aId == bId) return
        db.writableDatabase.execSQL(
            "INSERT OR REPLACE INTO ai_friend(aId,bId,state,ts) VALUES(?,?,0,?)",
            arrayOf(aId, bId, System.currentTimeMillis()))
    }

    fun acceptAiFriend(aId: Long, bId: Long) {
        db.writableDatabase.execSQL(
            "INSERT OR REPLACE INTO ai_friend(aId,bId,state,ts) VALUES(?,?,1,?)",
            arrayOf(aId, bId, System.currentTimeMillis()))
    }

    fun removeAiFriend(aId: Long, bId: Long) {
        db.writableDatabase.execSQL(
            "DELETE FROM ai_friend WHERE (aId=? AND bId=?) OR (aId=? AND bId=?)",
            arrayOf(aId, bId, bId, aId))
    }

    fun pendingAiRequests(toId: Long): List<AiBuddy> {
        val out = ArrayList<AiBuddy>()
        db.readableDatabase.rawQuery(
            "SELECT aId,bId,state,ts FROM ai_friend WHERE state=0 AND (aId=? OR bId=?)",
            arrayOf(toId.toString(), toId.toString())
        ).use { c ->
            while (c.moveToNext()) out.add(AiBuddy(c.getLong(0), c.getLong(1), c.getInt(2), c.getLong(3)))
        }
        return out
    }

    // ── 用户与 AI 的关系（0 好友 / 1 被取消 / 2 申请中）──
    private fun ensureUserRel(characterId: Long) {
        db.writableDatabase.execSQL(
            "INSERT OR IGNORE INTO user_rel(characterId,state,mood,ts) VALUES(?,0,0,?)",
            arrayOf(characterId, System.currentTimeMillis()))
    }

    fun userRelState(characterId: Long): Int {
        ensureUserRel(characterId)
        db.readableDatabase.rawQuery("SELECT state FROM user_rel WHERE characterId=?",
            arrayOf(characterId.toString())).use { c -> if (c.moveToFirst()) return c.getInt(0) }
        return 0
    }

    fun setUserRelState(characterId: Long, state: Int) {
        ensureUserRel(characterId)
        db.writableDatabase.execSQL("UPDATE user_rel SET state=?, ts=? WHERE characterId=?",
            arrayOf(state, System.currentTimeMillis(), characterId))
    }

    fun userMood(characterId: Long): Int {
        ensureUserRel(characterId)
        db.readableDatabase.rawQuery("SELECT mood FROM user_rel WHERE characterId=?",
            arrayOf(characterId.toString())).use { c -> if (c.moveToFirst()) return c.getInt(0) }
        return 0
    }

    fun addUserMood(characterId: Long, delta: Int) {
        ensureUserRel(characterId)
        val v = (userMood(characterId) + delta).coerceIn(-5, 5)
        db.writableDatabase.execSQL("UPDATE user_rel SET mood=?, ts=? WHERE characterId=?",
            arrayOf(v, System.currentTimeMillis(), characterId))
    }

    /** 只有好友关系才能私聊；取消后仍可在群聊 / 动态里说话 */
    fun canDmAi(characterId: Long): Boolean = userRelState(characterId) == 0

    /** 用户取消好友：AI 会不高兴 */
    fun unfriendAi(characterId: Long) {
        val name = character(characterId)?.name ?: "TA"
        setUserRelState(characterId, 1)
        addUserMood(characterId, -2)
        logBehavior(characterId, name, "user_unfriend", "你取消了和 TA 的好友关系")
    }

    /**
     * 用户重新申请加回好友。
     * 关系越差越难通过：情绪 >= -1，或者解释里有道歉/理由，才会同意。
     * @return 是否通过
     */
    fun requestBeFriend(characterId: Long, explain: String): Boolean {
        val name = character(characterId)?.name ?: "TA"
        val mood = userMood(characterId)
        val sorry = listOf("对不起", "抱歉", "不好意思", "是我", "解释", "因为", "我的错", "别生气")
            .any { explain.contains(it) }
        val accept = mood >= -1 || sorry
        addUserMood(characterId, if (accept) 1 else 0)
        setUserRelState(characterId, if (accept) 0 else 1)
        logBehavior(
            characterId, name, "user_friend",
            if (accept) "通过了你的好友申请" + (if (explain.isNotBlank()) "（你说：${explain.take(30)}）" else "")
            else "没有通过你的好友申请"
        )
        return accept
    }

    /** 自主性节流时间 */
    fun lastAutoRun() = setting("auto_last_run", "0").toLongOrNull() ?: 0L
    fun setLastAutoRun(ts: Long) { putSetting("auto_last_run", ts.toString()) }

    /** 某个 AI「见过」的其他 AI：群里的同伴 + 发过动态的人（动态默认所有人可见） */
    fun seenAi(characterId: Long): List<Long> {
        val ids = LinkedHashSet<Long>()
        // 群里的同伴
        val myGroups = groupMemberConvs(characterId)
        myGroups.forEach { convId ->
            groupMembers(convId).forEach { if (it.characterId != characterId) ids.add(it.characterId) }
        }
        // 发过动态的人（所有人可见）
        val authors = moments().map { it.author }.toSet()
        characters().filter { it.name in authors && it.id != characterId }.forEach { ids.add(it.id) }
        return ids.toList()
    }

    /** 该角色所在的所有群会话 id */
    fun groupMemberConvs(characterId: Long): List<Long> {
        val out = ArrayList<Long>()
        db.readableDatabase.rawQuery(
            "SELECT convId FROM groupmember WHERE characterId=?", arrayOf(characterId.toString())
        ).use { c -> while (c.moveToNext()) out.add(c.getLong(0)) }
        return out
    }

    // ── AI 行为日志（视角监控）──
    fun logBehavior(actorId: Long, actorName: String, kind: String, detail: String) {
        db.writableDatabase.execSQL(
            "INSERT INTO ai_behavior(actorId,actorName,kind,detail,ts) VALUES(?,?,?,?,?)",
            arrayOf(actorId, actorName, kind, detail.take(400), System.currentTimeMillis()))
        // 只保留最近 500 条
        db.writableDatabase.execSQL(
            "DELETE FROM ai_behavior WHERE id NOT IN (SELECT id FROM ai_behavior ORDER BY id DESC LIMIT 500)")
    }

    fun behaviors(actorId: Long? = null, limit: Int = 300): List<AiBehavior> {
        val out = ArrayList<AiBehavior>()
        val sql = if (actorId == null)
            "SELECT id,actorId,actorName,kind,detail,ts FROM ai_behavior ORDER BY id DESC LIMIT $limit"
        else
            "SELECT id,actorId,actorName,kind,detail,ts FROM ai_behavior WHERE actorId=$actorId ORDER BY id DESC LIMIT $limit"
        db.readableDatabase.rawQuery(sql, null).use { c ->
            while (c.moveToNext()) out.add(AiBehavior(c.getLong(0), c.getLong(1), c.getString(2),
                c.getString(3), c.getString(4), c.getLong(5)))
        }
        return out
    }

    fun pinnedAi(): List<Character> = characters().filter { it.isStarred }

    // ── AI 之间的私聊会话（origin=1，用户列表里看不到）──
    fun aiConversation(aId: Long, bId: Long, create: Boolean = false): Long {
        db.readableDatabase.rawQuery(
            "SELECT id FROM conversation WHERE origin=1 AND ((aiA=? AND aiB=?) OR (aiA=? AND aiB=?))",
            arrayOf(aId.toString(), bId.toString(), bId.toString(), aId.toString())
        ).use { c -> if (c.moveToFirst()) return c.getLong(0) }
        if (!create) return 0
        val a = character(aId)
        val b = character(bId)
        db.writableDatabase.execSQL(
            """INSERT INTO conversation(peerName,initial,lastMessage,time,unread,pinned,isGroup,
               memberCount,muted,characterId,hidden,lastTs,origin,aiA,aiB)
               VALUES(?,?,'',?,0,0,0,2,0,0,0,0,1,?,?)""",
            arrayOf("${a?.name ?: "?"} & ${b?.name ?: "?"}", b?.initial ?: "?", nowHm(), aId, bId))
        invalidateConvs()
        return android.database.DatabaseUtils.queryNumEntries(db.readableDatabase, "conversation")
    }

    fun aiConversations(limit: Int = 20): List<Conversation> =
        conversations().filter { it.origin == 1 }.take(limit)

    // ── 记忆（按条，AI 会主动增删改）──
    fun memories(ownerId: Long, isGroup: Boolean): List<MemoryItem> {
        val key = kOf(ownerId, isGroup)
        cacheMem[key]?.let { return it }
        val out = ArrayList<MemoryItem>()
        db.readableDatabase.rawQuery(
            "SELECT id,ownerId,isGroup,text,ts FROM memory WHERE ownerId=? AND isGroup=? ORDER BY id DESC",
            arrayOf(ownerId.toString(), if (isGroup) "1" else "0")
        ).use { c ->
            while (c.moveToNext()) out.add(MemoryItem(c.getLong(0), c.getLong(1),
                c.getInt(2) == 1, c.getString(3), c.getLong(4)))
        }
        cacheMem[key] = out
        return out
    }

    fun addMemory(ownerId: Long, isGroup: Boolean, text: String): Long {
        val t = text.trim()
        if (t.isBlank()) return 0
        db.writableDatabase.execSQL(
            "INSERT INTO memory(ownerId,isGroup,text,ts) VALUES(?,?,?,?)",
            arrayOf(ownerId, if (isGroup) 1 else 0, t, System.currentTimeMillis()))
        // 只保留最近 40 条，避免无限膨胀
        db.writableDatabase.execSQL(
            """DELETE FROM memory WHERE ownerId=? AND isGroup=? AND id NOT IN
               (SELECT id FROM memory WHERE ownerId=? AND isGroup=? ORDER BY id DESC LIMIT 40)""",
            arrayOf(ownerId, if (isGroup) 1 else 0, ownerId, if (isGroup) 1 else 0))
        cacheMem.remove(kOf(ownerId, isGroup))
        return android.database.DatabaseUtils.queryNumEntries(db.readableDatabase, "memory")
    }

    fun updateMemoryText(id: Long, text: String) {
        db.writableDatabase.execSQL("UPDATE memory SET text=? WHERE id=?", arrayOf(text.trim(), id))
        cacheMem.clear()
    }

    fun deleteMemory(id: Long) {
        db.writableDatabase.execSQL("DELETE FROM memory WHERE id=?", arrayOf(id))
        cacheMem.clear()
    }

    fun deleteMemoryByText(ownerId: Long, isGroup: Boolean, text: String) {
        db.writableDatabase.execSQL(
            "DELETE FROM memory WHERE ownerId=? AND isGroup=? AND text LIKE ?",
            arrayOf(ownerId, if (isGroup) 1 else 0, "%${text.trim()}%"))
        cacheMem.clear()
    }

    // ── 关键词（分开编写，带详情）──
    fun keywords(ownerId: Long, isGroup: Boolean): List<KeywordItem> {
        val key = kOf(ownerId, isGroup)
        cacheKw[key]?.let { return it }
        val out = ArrayList<KeywordItem>()
        db.readableDatabase.rawQuery(
            "SELECT id,ownerId,isGroup,word,detail,ts FROM keyword WHERE ownerId=? AND isGroup=? ORDER BY id ASC",
            arrayOf(ownerId.toString(), if (isGroup) "1" else "0")
        ).use { c ->
            while (c.moveToNext()) out.add(KeywordItem(c.getLong(0), c.getLong(1),
                c.getInt(2) == 1, c.getString(3), c.getString(4), c.getLong(5)))
        }
        cacheKw[key] = out
        return out
    }

    /** id = 0 时按 word 合并写入（同名词覆盖详情） */
    fun saveKeyword(id: Long, ownerId: Long, isGroup: Boolean, word: String, detail: String) {
        val w = word.trim()
        if (w.isBlank()) return
        val g = if (isGroup) 1 else 0
        if (id > 0) {
            db.writableDatabase.execSQL("UPDATE keyword SET word=?, detail=? WHERE id=?",
                arrayOf(w, detail.trim(), id))
        } else {
            var exist = -1L
            db.readableDatabase.rawQuery(
                "SELECT id FROM keyword WHERE ownerId=? AND isGroup=? AND word=? LIMIT 1",
                arrayOf(ownerId.toString(), g.toString(), w)
            ).use { c -> if (c.moveToFirst()) exist = c.getLong(0) }
            if (exist > 0) {
                db.writableDatabase.execSQL("UPDATE keyword SET detail=? WHERE id=?",
                    arrayOf(detail.trim(), exist))
            } else {
                db.writableDatabase.execSQL(
                    "INSERT INTO keyword(ownerId,isGroup,word,detail,ts) VALUES(?,?,?,?,?)",
                    arrayOf(ownerId, g, w, detail.trim(), System.currentTimeMillis()))
                db.writableDatabase.execSQL(
                    """DELETE FROM keyword WHERE ownerId=? AND isGroup=? AND id NOT IN
                       (SELECT id FROM keyword WHERE ownerId=? AND isGroup=? ORDER BY id ASC LIMIT 30)""",
                    arrayOf(ownerId, g, ownerId, g))
            }
        }
        cacheKw.remove(kOf(ownerId, isGroup))
    }

    fun deleteKeyword(id: Long) {
        db.writableDatabase.execSQL("DELETE FROM keyword WHERE id=?", arrayOf(id))
        cacheKw.clear()
    }

    fun deleteKeywordByWord(ownerId: Long, isGroup: Boolean, word: String) {
        db.writableDatabase.execSQL(
            "DELETE FROM keyword WHERE ownerId=? AND isGroup=? AND word LIKE ?",
            arrayOf(ownerId, if (isGroup) 1 else 0, "%${word.trim()}%"))
        cacheKw.clear()
    }

    // ── 关系网 ──
    fun relations(): List<RelationEdge> = cacheRelations ?: run {
        val out = ArrayList<RelationEdge>()
        db.readableDatabase.rawQuery("SELECT aId,bId,label FROM relation", null).use { c ->
            while (c.moveToNext()) out.add(RelationEdge(c.getLong(0), c.getLong(1), c.getString(2)))
        }
        cacheRelations = out
        out
    }

    fun relationsOf(centerId: Long): List<RelationEdge> =
        relations().filter { it.aId == centerId || it.bId == centerId }

    fun relationLabel(aId: Long, bId: Long): String =
        relations().firstOrNull {
            (it.aId == aId && it.bId == bId) || (it.aId == bId && it.bId == aId)
        }?.label ?: ""

    fun upsertRelation(aId: Long, bId: Long, label: String) {
        db.writableDatabase.execSQL("INSERT OR REPLACE INTO relation(aId,bId,label) VALUES(?,?,?)",
            arrayOf(aId, bId, label.trim()))
        cacheRelations = null
    }

    // ── AI 空间 ──
    fun setCharacterSignature(characterId: Long, sig: String) {
        db.writableDatabase.execSQL("UPDATE character SET signature=? WHERE id=?",
            arrayOf(sig.trim(), characterId))
        cacheChars = null
    }

    fun publishMomentBy(author: String, initial: String, content: String, images: List<String> = emptyList()) {
        if (content.isBlank() && images.isEmpty()) return
        db.writableDatabase.execSQL(
            "INSERT INTO moment(author,initial,content,time,images) VALUES(?,?,?,?,?)",
            arrayOf(author, initial.ifBlank { author.take(1) }, content.trim(), nowHm(),
                images.take(9).joinToString("|")))
        invalidateMoments()
    }

    fun memberNames(convId: Long): List<String> = groupMembers(convId).map { it.name }

    /**
     * 把 AI 一轮回复里附带的自更新动作落到本地库。
     * 角色：ownerId = characterId；群：ownerId = convId。
     */
    fun applyAiActions(a: AiActions, ownerId: Long, isGroup: Boolean, character: Character?) {
        if (a.isEmpty) return
        a.addMemories.forEach { addMemory(ownerId, isGroup, it) }
        a.delMemories.forEach { deleteMemoryByText(ownerId, isGroup, it) }
        a.addKeywords.forEach { (w, d) -> saveKeyword(0, ownerId, isGroup, w, d) }
        a.delKeywords.forEach { deleteKeywordByWord(ownerId, isGroup, it) }
        if (!isGroup && character != null) {
            a.signature?.takeIf { it.isNotBlank() }?.let { setCharacterSignature(character.id, it) }
        }
        a.moment?.takeIf { it.isNotBlank() }?.let {
            publishMomentBy(character?.name ?: nickname(), character?.initial ?: "月", it)
        }
    }

    // ── 回复速度 / 上下文 / 收藏聚合 ──
    /** 稍后回复：等几秒再回，用户可以先补几句，AI 一起看到 */
    fun replyDelayed() = setting("reply_delay", "0") == "1"
    fun setReplyDelayed(v: Boolean) { putSetting("reply_delay", if (v) "1" else "0") }

    /** 上下文自动压缩阈值（百分比） */
    fun compressThreshold() = setting("ctx_compress_at", "60").toIntOrNull() ?: 60
    fun setCompressThreshold(v: Int) { putSetting("ctx_compress_at", v.coerceIn(30, 95).toString()) }

    fun lastPromptTokens(convId: Long) = setting("pt_$convId", "0").toIntOrNull() ?: 0
    fun lastCachedTokens(convId: Long) = setting("cache_$convId", "0").toIntOrNull() ?: 0

    fun setUsage(convId: Long, promptTokens: Int, cachedTokens: Int) {
        putSetting("pt_$convId", promptTokens.toString())
        putSetting("cache_$convId", cachedTokens.toString())
    }

    /** 粗略估算当前对话占用（中英混排按 1.6 字符 ≈ 1 token） */
    fun contextStat(convId: Long, limitTokens: Long): ContextStat {
        val msgs = messages(convId)
        var chars = 0
        msgs.forEach { chars += it.text.length + 10 }
        val est = (chars / 1.6).toInt()
        val used = maxOf(est, lastPromptTokens(convId))
        return ContextStat(used, limitTokens, lastCachedTokens(convId), msgs.size)
    }

    /**
     * 压缩上下文：保留最近 [keep] 条，之前的删掉，并插入一条摘要系统消息。
     * @return 被压缩掉的消息条数
     */
    fun compressContext(convId: Long, keep: Int = 8): Int {
        val all = messages(convId)
        if (all.size <= keep + 1) return 0
        val cutIndex = all.size - keep
        val cutTs = all[cutIndex].ts
        db.writableDatabase.execSQL("DELETE FROM message WHERE convId=? AND ts<?", arrayOf(convId, cutTs))
        addMessage(convId, false, "", "", "",
            "（更早的 ${cutIndex} 条对话已压缩，只保留最近 $keep 条）", isSystem = true)
        invalidateMsgs(convId)
        return cutIndex
    }

    // ── 收藏（文字 / 图片 / 文件）──
    fun addFavorite(title: String, summary: String) {
        db.writableDatabase.execSQL(
            "INSERT INTO favorite(title,summary,time) VALUES(?,?,?)",
            arrayOf(title.take(60), summary.take(200), nowHm()))
        DataBus.bump()
    }

    fun deleteFavorite(id: Long) {
        db.writableDatabase.execSQL("DELETE FROM favorite WHERE id=?", arrayOf(id))
        DataBus.bump()
    }

    // ── 相册 / 文件：聚合用户与所有 AI 的内容（按路径去重）──
    fun allImages(): List<String> {
        val set = LinkedHashSet<String>()
        db.readableDatabase.rawQuery(
            "SELECT imagePath FROM message WHERE imagePath<>'' ORDER BY ts DESC", null
        ).use { c -> while (c.moveToNext()) set.add(c.getString(0)) }
        moments().forEach { m -> m.images.forEach { set.add(it) } }
        return set.toList()
    }

    /** (本地路径, 文件名, 体积文本) */
    fun allFiles(): List<Triple<String, String, String>> {
        val out = ArrayList<Triple<String, String, String>>()
        db.readableDatabase.rawQuery(
            "SELECT filePath,fileName,fileSize FROM message WHERE filePath<>'' ORDER BY ts DESC", null
        ).use { c ->
            while (c.moveToNext()) {
                val p = c.getString(0)
                if (out.none { it.first == p }) out.add(Triple(p, c.getString(1), c.getString(2)))
            }
        }
        return out
    }

    // ── 性格温度（稳定，用来决定主动消息频率）──
    fun sociality(characterId: Long): Int {
        val ch = character(characterId) ?: return 50
        val text = ch.keywords + ch.persona + ch.signature + ch.relationship
        var s = 50
        listOf("话痨", "元气", "热情", "爽朗", "活泼", "开朗", "健谈", "直接")
            .forEach { if (text.contains(it)) s += 12 }
        listOf("沉默", "克制", "话不多", "安静", "内向", "寡言", "冷静", "社恐", "慢热")
            .forEach { if (text.contains(it)) s -= 12 }
        s += (characterId % 7).toInt() - 3
        return s.coerceIn(10, 95)
    }

    fun nextProAt(characterId: Long) = setting("next_pro_$characterId", "0").toLongOrNull() ?: 0L
    fun setNextProAt(characterId: Long, ts: Long) { putSetting("next_pro_$characterId", ts.toString()) }

    // ── 当前正在看的会话 / 未读 ──
    fun setActiveConv(convId: Long) { activeConvId = convId }

    fun unreadTotal(): Int {
        var n = 0
        db.readableDatabase.rawQuery("SELECT SUM(unread) FROM conversation WHERE origin=0", null)
            .use { c -> if (c.moveToFirst()) n = c.getInt(0) }
        return n
    }

    /** 通知栏用：最新一条收到的消息 (会话名, 预览, 时间) */
    fun latestIncoming(): Triple<String, String, String>? {
        db.readableDatabase.rawQuery(
            """SELECT c.peerName, c.lastMessage, c.time FROM conversation c
               WHERE c.origin=0 AND c.lastMessage<>'' ORDER BY c.lastTs DESC LIMIT 1""", null
        ).use { c -> if (c.moveToFirst()) return Triple(c.getString(0), c.getString(1), c.getString(2)) }
        return null
    }

    // ── 后台运行（前台服务）──
    fun backgroundRun() = setting("bg_run", "0") == "1"
    fun setBackgroundRun(v: Boolean) { putSetting("bg_run", if (v) "1" else "0") }

    // ── AI 之间的「矛盾」：吵架/意见不合才会删好友 ──
    fun conflict(aId: Long, bId: Long): Int {
        val k = if (aId < bId) "conf_${aId}_$bId" else "conf_${bId}_$aId"
        return setting(k, "0").toIntOrNull() ?: 0
    }

    fun bumpConflict(aId: Long, bId: Long, delta: Int = 1) {
        val k = if (aId < bId) "conf_${aId}_$bId" else "conf_${bId}_$aId"
        putSetting(k, (conflict(aId, bId) + delta).coerceIn(0, 9).toString())
    }

    // ── 图片 / 文件识别结果共享：同 apiKey 只识别一次 ──
    fun keyHash(apiKey: String): String =
        if (apiKey.isBlank()) "nokey" else Integer.toHexString(apiKey.hashCode())

    fun mediaDesc(path: String, apiKey: String): String? {
        db.readableDatabase.rawQuery(
            "SELECT desc FROM media_desc WHERE path=? AND keyHash=?",
            arrayOf(path, keyHash(apiKey))
        ).use { c -> if (c.moveToFirst()) return c.getString(0) }
        return null
    }

    fun putMediaDesc(path: String, apiKey: String, desc: String) {
        db.writableDatabase.execSQL(
            "INSERT OR REPLACE INTO media_desc(path,keyHash,desc,ts) VALUES(?,?,?,?)",
            arrayOf(path, keyHash(apiKey), desc, System.currentTimeMillis()))
    }

    fun mediaSeenBy(path: String, characterId: Long, apiKey: String): Boolean {
        db.readableDatabase.rawQuery(
            "SELECT 1 FROM media_seen WHERE path=? AND characterId=? AND keyHash=?",
            arrayOf(path, characterId.toString(), keyHash(apiKey))
        ).use { c -> if (c.moveToFirst()) return true }
        return false
    }

    fun markMediaSeen(path: String, characterId: Long, apiKey: String) {
        db.writableDatabase.execSQL(
            "INSERT OR REPLACE INTO media_seen(path,characterId,keyHash,ts) VALUES(?,?,?,?)",
            arrayOf(path, characterId, keyHash(apiKey), System.currentTimeMillis()))
    }

    /** 按 AI 身份发评论（自主行为专用，不能顶用户的名字） */
    fun addCommentAs(momentId: Long, author: String, text: String) {
        db.writableDatabase.execSQL(
            "INSERT INTO momentcomment(momentId,author,text,time) VALUES(?,?,?,?)",
            arrayOf(momentId, author, text, nowHm()))
        val n = android.database.DatabaseUtils.queryNumEntries(
            db.readableDatabase, "momentcomment", "momentId=$momentId")
        db.writableDatabase.execSQL("UPDATE moment SET comments=? WHERE id=?", arrayOf(n, momentId))
        invalidateMoments()
    }

    // ── 动态互动：按角色去重（AI 不会重复点赞/评论；也不污染用户的 liked 标记）──
    fun reacted(momentId: Long, characterId: Long, kind: String): Boolean {
        db.readableDatabase.rawQuery(
            "SELECT 1 FROM moment_react WHERE momentId=? AND characterId=? AND kind=?",
            arrayOf(momentId.toString(), characterId.toString(), kind)
        ).use { c -> if (c.moveToFirst()) return true }
        return false
    }

    fun markReacted(momentId: Long, characterId: Long, kind: String) {
        db.writableDatabase.execSQL(
            "INSERT OR REPLACE INTO moment_react(momentId,characterId,kind,ts) VALUES(?,?,?,?)",
            arrayOf(momentId, characterId, kind, System.currentTimeMillis()))
    }

    /** AI 点赞：只加计数，绝不改 liked（liked 只代表用户本人） */
    fun likeByAi(momentId: Long) {
        db.writableDatabase.execSQL("UPDATE moment SET likes=likes+1 WHERE id=?", arrayOf(momentId))
        invalidateMoments()
    }

    /** 这条动态下的评论（含作者），给 AI 看别人说了什么 */
    fun commentDigest(momentId: Long, limit: Int = 8): String =
        comments(momentId).takeLast(limit).joinToString("；") { "${it.author}：${it.text}" }

    // ── 发布频率：每人每天最多几条 ──
    fun publishQuotaLeft(characterId: Long, sociality: Int): Int {
        val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
            .format(java.util.Date())
        val key = "pub_${characterId}_$today"
        val used = setting(key, "0").toIntOrNull() ?: 0
        val cap = if (sociality >= 70) 3 else 2
        return (cap - used).coerceAtLeast(0)
    }

    fun notePublished(characterId: Long) {
        val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
            .format(java.util.Date())
        val key = "pub_${characterId}_$today"
        val used = setting(key, "0").toIntOrNull() ?: 0
        putSetting(key, (used + 1).toString())
    }

    // ── 动态互动的独立排期（避免一波行动）──
    fun nextMomentAct(characterId: Long) = setting("next_ma_$characterId", "0").toLongOrNull() ?: 0L
    fun setNextMomentAct(characterId: Long, ts: Long) { putSetting("next_ma_$characterId", ts.toString()) }

    // ── @ 提醒 ──
    /** 该会话最近一条消息里有没有 @我（用于会话列表上的红字「有人@你」） */
    fun hasAtMe(convId: Long): Boolean {
        val me = nickname()
        if (me.isBlank()) return false
        val seen = atMeSeenTs(convId)
        db.readableDatabase.rawQuery(
            "SELECT text FROM message WHERE convId=? AND fromMe=0 AND ts>? ORDER BY ts DESC LIMIT 10",
            arrayOf(convId.toString(), seen.toString())
        ).use { c ->
            while (c.moveToNext()) {
                if ((c.getString(0) ?: "").contains("@$me")) return true
            }
        }
        return false
    }

    /** 消息里是否 @ 了某个角色名 */
    fun containsAt(text: String, name: String): Boolean =
        name.isNotBlank() && text.contains("@$name")

    // ── 回复去重：同一会话同时只允许一个回复在跑；相同的连续回复丢弃 ──
    private val replying = java.util.concurrent.ConcurrentHashMap<Long, Boolean>()

    /** @return true 表示抢到了"这一轮由我来回" */
    fun beginReply(convId: Long): Boolean = replying.putIfAbsent(convId, true) == null

    fun endReply(convId: Long) { replying.remove(convId) }

    /** 上一条是不是同一个人、同样的内容（2 秒内视为重复） */
    fun isDuplicateReply(convId: Long, senderName: String, text: String): Boolean {
        val last = messages(convId).lastOrNull { !it.isSystem } ?: return false
        return last.senderName == senderName && last.text.trim() == text.trim() &&
                System.currentTimeMillis() - last.ts < 4000
    }

    // ── 「有人@你」的已读状态 ──
    fun clearAtMe(convId: Long) {
        putSetting("at_seen_$convId", System.currentTimeMillis().toString())
    }

    fun atMeSeenTs(convId: Long) = setting("at_seen_$convId", "0").toLongOrNull() ?: 0L

    // ── 「同一条用户消息只回一次」的记账 ──
    fun lastRepliedMsgId(convId: Long) = setting("rmsg_$convId", "0").toLongOrNull() ?: 0L
    fun setLastRepliedMsgId(convId: Long, msgId: Long) { putSetting("rmsg_$convId", msgId.toString()) }

    // ── 搜索 ──
    fun search(q: String): List<SearchResult> {
        val key = q.trim(); if (key.isEmpty()) return emptyList()
        val out = ArrayList<SearchResult>()
        fun hit(s: String) = s.contains(key, ignoreCase = true)
        characters().filter { hit(it.name) || hit(it.relationship) || hit(it.signature) || hit(it.keywords) }
            .forEach { out.add(SearchResult.CharHit(it.id, it.name, it.relationship.ifBlank { "AI 角色" })) }
        conversations().filter { it.isGroup && (hit(it.peerName) || hit(it.lastMessage)) }
            .forEach { out.add(SearchResult.GroupHit(it.id, it.peerName, "${it.memberCount} 个 AI")) }
        db.readableDatabase.rawQuery(
            """SELECT m.convId, c.peerName, m.text, m.ts FROM message m JOIN conversation c ON c.id=m.convId
               WHERE m.text LIKE ? ORDER BY m.ts DESC LIMIT 30""", arrayOf("%$key%")
        ).use { c -> while (c.moveToNext()) out.add(SearchResult.MsgHit(c.getLong(0), c.getString(1), c.getString(2), hmOf(c.getLong(3)))) }
        files().filter { hit(it.name) }.forEach { out.add(SearchResult.FileHit(it.name, it.size)) }
        albums().filter { hit(it.title) }.forEach { out.add(SearchResult.AlbumHit(it.title, it.count)) }
        return out
    }

    // ── 管理 ──
    fun clearAllMessages() {
        db.writableDatabase.execSQL("DELETE FROM message")
        db.writableDatabase.execSQL("UPDATE conversation SET lastMessage='', unread=0")
        invalidateAll()
    }
    fun clearHiddenChats() { conversations().filter { it.hidden }.forEach { deleteConversation(it.id) } }
    fun totalMessageCount(): Long = android.database.DatabaseUtils.queryNumEntries(db.readableDatabase, "message")
    fun totalConversationCount(): Long = android.database.DatabaseUtils.queryNumEntries(db.readableDatabase, "conversation")
    fun dbSizeKb(): Long = (db.readableDatabase.path?.let { java.io.File(it) }?.length() ?: 0L) / 1024

    // ── 内部 ──
    // 设置读写走 SharedPreferences（内存缓存，避免每次重组查 SQLite）
    private fun setting(k: String, d: String): String = sp.getString(k, d) ?: d
    private fun putSetting(k: String, v: String) { sp.edit().putString(k, v).apply() }

    /** 给引擎用的公开读写（节流时间等） */
    fun settingPublic(k: String, d: String = ""): String = setting(k, d)
    fun putSettingPublic(k: String, v: String) { putSetting(k, v) }

    /** 开屏期间在 IO 线程预热：迁移设置 + 把角色/会话/动态预载进内存缓存 */
    fun warmUp() {
        try {
            migrateSettings()
            // v0.1.6：老版本动画开关可能被关掉过，这里一次性重新打开，
            // 保证升级后一定能看到页面切换动画
            if (!sp.getBoolean("__anim_forced_016", false)) {
                sp.edit().putString("animations", "1")
                    .putBoolean("__anim_forced_016", true).apply()
            }
            // v0.2.5：再强制打开一次动画（有人可能中途关掉过）
            if (!sp.getBoolean("__anim_forced_025", false)) {
                sp.edit().putString("animations", "1")
                    .putBoolean("__anim_forced_025", true).apply()
            }
            characters(); conversations(); moments()
        } catch (_: Throwable) { }
    }

    /** 首次启动把 SQLite settings 迁移到 SharedPreferences */
    fun migrateSettings() {
        if (sp.getBoolean("__settings_migrated", false)) return
        try {
            db.readableDatabase.rawQuery("SELECT key,value FROM settings", null).use { c ->
                val e = sp.edit()
                while (c.moveToNext()) {
                    val k = c.getString(0); val v = c.getString(1)
                    if (!sp.contains(k)) e.putString(k, v)
                }
                e.putBoolean("__settings_migrated", true)
                e.apply()
            }
        } catch (_: Throwable) { }
    }
    private fun nowHm(): String = hmOf(System.currentTimeMillis())
    private fun hmOf(ts: Long): String {
        val t = java.util.Calendar.getInstance().apply { timeInMillis = ts }
        return String.format("%02d:%02d", t.get(java.util.Calendar.HOUR_OF_DAY), t.get(java.util.Calendar.MINUTE))
    }

    companion object {
        @Volatile private var inst: Repository? = null
        fun get(context: Context): Repository =
            inst ?: synchronized(this) { inst ?: Repository(context.applicationContext).also { inst = it } }

        /** 各 AI 角色的跟评语气（离线本地文案，不依赖模型接口） */
        private val AI_REPLIES: Map<String, List<String>> = mapOf(
            "林夕" to listOf("我看到了，也和你说一声", "这一点我同意", "你这个角度我没想到", "嗯，我在听"),
            "陈默" to listOf("有点意思。", "值得记下来。", "我倒觉得相反。", "说得克制一点会更好。"),
            "阿岚" to listOf("哈哈哈说得对", "下次一起去！", "我就喜欢这么直白的", "这波我站你"),
            "小满" to listOf("啊啊啊同感！！", "我也要我也要", "好想现在就试试", "你太会说了吧"),
            "苏晚" to listOf("听起来你今天状态不错", "辛苦了，记得休息", "我能感觉到你的情绪", "慢慢来，不着急"),
            "周深" to listOf("这句适合写进歌里", "我脑子里已经有旋律了", "深夜看到这句，有点被击中", "挺好，真的")
        )
        private val DEFAULT_REPLIES = listOf("说得好", "同感", "我也这么想", "记下了")
    }
}
