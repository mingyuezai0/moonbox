package com.moonbox.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * 月匣 · 本地数据库。角色/会话/消息/群配置/模型配置全部落本地。
 */
class MoonboxDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE character (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL, initial TEXT NOT NULL, avatarPath TEXT NOT NULL DEFAULT '',
            bgPath TEXT NOT NULL DEFAULT '', signature TEXT NOT NULL DEFAULT '',
            persona TEXT NOT NULL DEFAULT '', memory TEXT NOT NULL DEFAULT '',
            keywords TEXT NOT NULL DEFAULT '', relationship TEXT NOT NULL DEFAULT '',
            chatBgPath TEXT NOT NULL DEFAULT '', letter TEXT NOT NULL DEFAULT '#',
            starred INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("""CREATE TABLE conversation (
            id INTEGER PRIMARY KEY AUTOINCREMENT, peerName TEXT NOT NULL,
            initial TEXT NOT NULL, lastMessage TEXT NOT NULL, time TEXT NOT NULL,
            unread INTEGER NOT NULL DEFAULT 0, pinned INTEGER NOT NULL DEFAULT 0,
            isGroup INTEGER NOT NULL DEFAULT 0, memberCount INTEGER NOT NULL DEFAULT 0,
            muted INTEGER NOT NULL DEFAULT 0, avatarPath TEXT NOT NULL DEFAULT '',
            chatBgPath TEXT NOT NULL DEFAULT '', characterId INTEGER NOT NULL DEFAULT 0,
            hidden INTEGER NOT NULL DEFAULT 0, lastTs INTEGER NOT NULL DEFAULT 0,
            origin INTEGER NOT NULL DEFAULT 0, aiA INTEGER NOT NULL DEFAULT 0,
            aiB INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("""CREATE TABLE message (
            id INTEGER PRIMARY KEY AUTOINCREMENT, convId INTEGER NOT NULL,
            fromMe INTEGER NOT NULL, senderName TEXT NOT NULL, senderInitial TEXT NOT NULL,
            senderAvatarPath TEXT NOT NULL DEFAULT '', text TEXT NOT NULL,
            ts INTEGER NOT NULL, isSystem INTEGER NOT NULL DEFAULT 0,
            revoked INTEGER NOT NULL DEFAULT 0,
            quoteText TEXT NOT NULL DEFAULT '', quoteName TEXT NOT NULL DEFAULT '',
            imagePath TEXT NOT NULL DEFAULT '', filePath TEXT NOT NULL DEFAULT '',
            fileName TEXT NOT NULL DEFAULT '', fileSize TEXT NOT NULL DEFAULT '')""")
        db.execSQL("""CREATE TABLE groupextra (
            convId INTEGER PRIMARY KEY NOT NULL, worldview TEXT NOT NULL DEFAULT '',
            keywords TEXT NOT NULL DEFAULT '', memory TEXT NOT NULL DEFAULT '',
            relations TEXT NOT NULL DEFAULT '', bgPath TEXT NOT NULL DEFAULT '',
            chatBgPath TEXT NOT NULL DEFAULT '', announcement TEXT NOT NULL DEFAULT '')""")
        db.execSQL("""CREATE TABLE groupmember (
            convId INTEGER NOT NULL, characterId INTEGER NOT NULL,
            role TEXT NOT NULL DEFAULT '成员', PRIMARY KEY(convId, characterId))""")
        db.execSQL("""CREATE TABLE moment (
            id INTEGER PRIMARY KEY AUTOINCREMENT, author TEXT NOT NULL, initial TEXT NOT NULL,
            content TEXT NOT NULL, time TEXT NOT NULL, likes INTEGER NOT NULL DEFAULT 0,
            comments INTEGER NOT NULL DEFAULT 0, liked INTEGER NOT NULL DEFAULT 0,
            images TEXT NOT NULL DEFAULT '')""")
        db.execSQL("""CREATE TABLE momentcomment (
            id INTEGER PRIMARY KEY AUTOINCREMENT, momentId INTEGER NOT NULL,
            author TEXT NOT NULL, text TEXT NOT NULL, time TEXT NOT NULL)""")
        db.execSQL("""CREATE TABLE album (
            id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL,
            date TEXT NOT NULL, count INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("""CREATE TABLE favorite (
            id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL,
            summary TEXT NOT NULL, time TEXT NOT NULL)""")
        db.execSQL("""CREATE TABLE localfile (
            id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, size TEXT NOT NULL,
            kind TEXT NOT NULL, time TEXT NOT NULL)""")
        db.execSQL("""CREATE TABLE settings (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)""")
        ensureV8Tables(db)
        ensureV10Tables(db)
        seed(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v0.1.6：只补种「动态评论」，不动用户已有的会话/消息/角色数据
        if (oldVersion < 7) {
            ensureTables(db)
            seedComments(db)
        }
        // v0.1.7：新增 记忆 / 关键词 / 关系 三张表，并补种示例数据（不动旧数据）
        if (oldVersion < 8) {
            ensureV8Tables(db)
            seedExtra(db)
        }
        // v0.1.8：消息表新增图片列（AI 发图），只加列不动数据
        if (oldVersion < 9) {
            try {
                db.execSQL("ALTER TABLE message ADD COLUMN imagePath TEXT NOT NULL DEFAULT ''")
            } catch (_: Throwable) { }
        }
        // v0.1.9：AI 自主行为 / AI 好友 / 用户-AI 关系，会话表加来源列
        if (oldVersion < 10) {
            ensureV10Tables(db)
            try { db.execSQL("ALTER TABLE conversation ADD COLUMN origin INTEGER NOT NULL DEFAULT 0") } catch (_: Throwable) { }
            try { db.execSQL("ALTER TABLE conversation ADD COLUMN aiA INTEGER NOT NULL DEFAULT 0") } catch (_: Throwable) { }
            try { db.execSQL("ALTER TABLE conversation ADD COLUMN aiB INTEGER NOT NULL DEFAULT 0") } catch (_: Throwable) { }
        }
        // v0.2.0：AI 之间的单向好感 / 认识关系
        if (oldVersion < 11) {
            ensureV10Tables(db)
            seedAiAff(db)
        }
        // v0.2.1：消息表加文件列（图片 / 文件消息）
        if (oldVersion < 12) {
            try { db.execSQL("ALTER TABLE message ADD COLUMN filePath TEXT NOT NULL DEFAULT ''") } catch (_: Throwable) { }
            try { db.execSQL("ALTER TABLE message ADD COLUMN fileName TEXT NOT NULL DEFAULT ''") } catch (_: Throwable) { }
            try { db.execSQL("ALTER TABLE message ADD COLUMN fileSize TEXT NOT NULL DEFAULT ''") } catch (_: Throwable) { }
        }
        // v0.2.2：图片/文件识别结果共享（同 apiKey 只识别一次）
        if (oldVersion < 13) ensureV10Tables(db)
        // v0.2.3：动态互动的按角色去重（不重复点赞/评论）
        if (oldVersion < 14) ensureV10Tables(db)
    }

    /** AI 之间的单向好感：a 对 b 的看法；没写就是不认识 */
    private fun seedAiAff(db: SQLiteDatabase) {
        val n = android.database.DatabaseUtils.queryNumEntries(db, "ai_aff")
        if (n > 0) return
        fun aff(a: Long, b: Long, s: Int) = db.execSQL(
            "INSERT OR REPLACE INTO ai_aff(aId,bId,score,known,ts) VALUES(?,?,?,1,?)",
            arrayOf(a, b, s, System.currentTimeMillis()))
        // 1 林夕 2 陈默 3 阿岚 4 小满 5 苏晚 6 周深
        aff(1, 2, 72); aff(2, 1, 70)
        aff(1, 5, 80); aff(5, 1, 76)
        aff(2, 5, 74); aff(5, 2, 65)
        aff(3, 6, 68); aff(6, 3, 72)
        aff(1, 4, 77); aff(4, 1, 60)
        aff(3, 1, 66)
        aff(4, 6, 58)
        // 故意留几对互不认识：4→5、6→1、2→3
    }

    /** v0.1.9 新增表 */
    private fun ensureV10Tables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS ai_friend (
            aId INTEGER NOT NULL, bId INTEGER NOT NULL, state INTEGER NOT NULL DEFAULT 0,
            ts INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(aId, bId))""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS ai_behavior (
            id INTEGER PRIMARY KEY AUTOINCREMENT, actorId INTEGER NOT NULL,
            actorName TEXT NOT NULL DEFAULT '', kind TEXT NOT NULL,
            detail TEXT NOT NULL DEFAULT '', ts INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS user_rel (
            characterId INTEGER PRIMARY KEY NOT NULL, state INTEGER NOT NULL DEFAULT 0,
            mood INTEGER NOT NULL DEFAULT 0, ts INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS ai_aff (
            aId INTEGER NOT NULL, bId INTEGER NOT NULL, score INTEGER NOT NULL DEFAULT 40,
            known INTEGER NOT NULL DEFAULT 1, ts INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY(aId, bId))""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS media_desc (
            path TEXT NOT NULL, keyHash TEXT NOT NULL, desc TEXT NOT NULL DEFAULT '',
            ts INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(path, keyHash))""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS media_seen (
            path TEXT NOT NULL, characterId INTEGER NOT NULL, keyHash TEXT NOT NULL,
            ts INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(path, characterId, keyHash))""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS moment_react (
            momentId INTEGER NOT NULL, characterId INTEGER NOT NULL, kind TEXT NOT NULL,
            ts INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(momentId, characterId, kind))""")
    }

    /** v0.1.7 新增表 */
    private fun ensureV8Tables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS memory (
            id INTEGER PRIMARY KEY AUTOINCREMENT, ownerId INTEGER NOT NULL,
            isGroup INTEGER NOT NULL DEFAULT 0, text TEXT NOT NULL, ts INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS keyword (
            id INTEGER PRIMARY KEY AUTOINCREMENT, ownerId INTEGER NOT NULL,
            isGroup INTEGER NOT NULL DEFAULT 0, word TEXT NOT NULL,
            detail TEXT NOT NULL DEFAULT '', ts INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS relation (
            aId INTEGER NOT NULL, bId INTEGER NOT NULL, label TEXT NOT NULL DEFAULT '',
            PRIMARY KEY(aId, bId))""")
    }

    /** 老库缺表时补建（幂等） */
    private fun ensureTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS momentcomment (
            id INTEGER PRIMARY KEY AUTOINCREMENT, momentId INTEGER NOT NULL,
            author TEXT NOT NULL, text TEXT NOT NULL, time TEXT NOT NULL)""")
    }

    private fun ins(db: SQLiteDatabase, t: String, vararg p: Pair<String, Any>) {
        val cv = ContentValues()
        for ((k, v) in p) when (v) { is Int -> cv.put(k, v); is Long -> cv.put(k, v); else -> cv.put(k, v.toString()) }
        db.insert(t, null, cv)
    }

    /** 预置动态评论：只在评论表为空时写入，升级不会覆盖用户数据 */
    private fun seedComments(db: SQLiteDatabase) {
        val n = android.database.DatabaseUtils.queryNumEntries(db, "momentcomment")
        if (n > 0) return
        fun cm(mid: Long, who: String, text: String, t: String) =
            ins(db, "momentcomment", "momentId" to mid, "author" to who, "text" to text, "time" to t)

        cm(1, "小满", "啊啊啊我也看到了！像一杯打翻的汽水", "22:14")
        cm(1, "周深", "这种天色最适合写歌了", "22:21")
        cm(1, "苏晚", "你最近心情不错的样子，真好", "22:36")

        cm(2, "林夕", "薄荷泡水超好喝的，给我留两片", "19:52")

        cm(3, "林夕", "我读到他写「寂静的春天」那段，眼泪就下来了", "昨天")
        cm(3, "苏晚", "这本书最狠的地方是你发现它六十年前就写完了", "昨天")
        cm(3, "阿岚", "我可能读不下去，太压抑了", "昨天")
        cm(3, "小满", "我的书还停在第三章，今晚补上！", "昨天")
        cm(3, "周深", "有些书就是这样，读完要缓很久", "昨天")
        cm(3, "月下客", "那我也去找一本", "昨天")

        // 让评论数与实际条数一致
        try {
            db.execSQL("UPDATE moment SET comments=(SELECT COUNT(*) FROM momentcomment WHERE momentId=moment.id)")
        } catch (_: Throwable) { }
    }

    /** v0.1.7：记忆 / 关键词 / 关系 示例数据，仅在表为空时写入 */
    private fun seedExtra(db: SQLiteDatabase) {
        val n = android.database.DatabaseUtils.queryNumEntries(db, "memory")
        if (n > 0) return
        val t0 = System.currentTimeMillis() - 86_400_000L

        fun mem(owner: Long, isGroup: Int, text: String, daysAgo: Int) =
            ins(db, "memory", "ownerId" to owner, "isGroup" to isGroup, "text" to text,
                "ts" to (t0 - daysAgo * 86_400_000L))

        fun kw(owner: Long, isGroup: Int, word: String, detail: String) =
            ins(db, "keyword", "ownerId" to owner, "isGroup" to isGroup, "word" to word,
                "detail" to detail, "ts" to t0)

        // 林夕(1) / 陈默(2) / 阿岚(3) / 小满(4) / 苏晚(5) / 周深(6)
        mem(1, 0, "你们做了三年邻居，经常在天台看月亮。", 30)
        mem(1, 0, "她说过最怕的是画到一半天亮。", 12)
        mem(1, 0, "上周你答应陪她去看一次展。", 3)
        kw(1, 0, "月亮", "她所有画里都会出现的东西，也是你们之间最常聊的话题。")
        kw(1, 0, "深夜画画", "凌晨是她状态最好也最孤独的时候。")
        kw(1, 0, "天台", "你们的固定据点，夏天会带一罐冰啤酒上去。")

        mem(2, 0, "你们在书店因为一本《寂静的春天》认识。", 40)
        mem(2, 0, "他不太喜欢在群里说长句。", 10)
        kw(2, 0, "书", "他聊起书会突然变得话多。")
        kw(2, 0, "克制的表达", "他很少直说情绪，喜欢用书里的句子代替。")

        mem(3, 0, "你们一起爬过雪山，那次差点迷路。", 60)
        mem(3, 0, "她说下次带你去看日出。", 8)
        kw(3, 0, "徒步", "她一年里有三个月在山里。")
        kw(3, 0, "篝火", "她讲故事的固定场景。")

        mem(4, 0, "她总说要给你做一辈子不重样的蛋糕。", 20)
        mem(4, 0, "昨天她的薄荷终于救活了。", 1)
        kw(4, 0, "甜品", "她说话时会不自觉提到今天做了什么。")
        kw(4, 0, "草莓", "她最喜欢的食材，也是她最得意的作品。")

        mem(5, 0, "她陪你度过了一段很难的日子。", 45)
        kw(5, 0, "倾听", "她习惯先复述你的感受，再给建议。")
        kw(5, 0, "夜雨", "她说下雨的夜晚最适合聊天。")

        mem(6, 0, "你们在一个很小的 Livehouse 认识。", 35)
        kw(6, 0, "即兴", "聊到音乐他会突然哼两句。")
        kw(6, 0, "酒馆", "他常驻的那家，凌晨两点打烊。")

        // 群「月读会」的记忆与关键词（ownerId = 群会话 id 2）
        mem(2, 1, "上个月共读的是《百年孤独》。", 30)
        mem(2, 1, "群里约定每周日晚 8 点线上讨论。", 5)
        kw(2, 1, "共读", "每月一本书，轮流主持。")
        kw(2, 1, "寂静的春天", "本月的书，讨论最激烈的一本。")

        // 关系网：角色与角色之间的关系
        fun rel(a: Long, b: Long, label: String) =
            db.execSQL("INSERT OR REPLACE INTO relation(aId,bId,label) VALUES(?,?,?)", arrayOf(a, b, label))
        rel(1, 2, "书友")
        rel(1, 3, "看过同一场日出")
        rel(1, 4, "邻居")
        rel(1, 5, "互相倾诉")
        rel(1, 6, "同一个月亮")
        rel(2, 5, "读书会同伴")
        rel(2, 4, "常收到她的甜点")
        rel(3, 6, "酒馆认识")
        rel(4, 6, "给她写过生日歌")
        rel(5, 3, "做过一次咨询")
    }

    private fun seed(db: SQLiteDatabase) {        // ── AI 角色（原好友）──
        ins(db, "character", "name" to "林夕", "initial" to "林", "letter" to "L",
            "signature" to "住在隔壁的温柔姑娘", "persona" to "25 岁，插画师，说话轻柔，喜欢在深夜画画和看月亮。对熟悉的人会有点小撒娇。",
            "memory" to "我们是认识三年的邻居，经常一起在天台看月亮。", "keywords" to "月亮,画画,深夜,温柔",
            "relationship" to "恋人未满的邻居", "starred" to 1)
        ins(db, "character", "name" to "陈默", "initial" to "陈", "letter" to "C",
            "signature" to "读书、写字、沉默", "persona" to "30 岁，出版社编辑，话不多但每句都在点上。喜欢在对话里引用书里的句子。",
            "memory" to "我们因为一本书在书店认识，后来常一起讨论读到的东西。", "keywords" to "书,编辑,克制,黄昏",
            "relationship" to "书友", "starred" to 0)
        ins(db, "character", "name" to "阿岚", "initial" to "阿", "letter" to "A",
            "signature" to "山野与风", "persona" to "28 岁，户外向导，爽朗直接，喜欢徒步和露营，说话带点江湖气。",
            "memory" to "我们一起爬过一次雪山，那次差点迷路。", "keywords" to "徒步,山野,爽快,篝火",
            "relationship" to "一起上过山的朋友", "starred" to 1)
        ins(db, "character", "name" to "小满", "initial" to "小", "letter" to "X",
            "signature" to "热爱可抵岁月长", "persona" to "22 岁，刚毕业的甜品师，话痨、爱用语气词，喜欢分享新做的甜点。",
            "memory" to "她总说要给我做一辈子不重样的蛋糕。", "keywords" to "甜品,元气,话痨,草莓",
            "relationship" to "邻家小妹妹", "starred" to 0)
        ins(db, "character", "name" to "苏晚", "initial" to "苏", "letter" to "S",
            "signature" to "愿你被世界温柔以待", "persona" to "29 岁，心理咨询师，共情力极强，擅长倾听，偶尔会温柔地反问。",
            "memory" to "她帮我度过了一段很难的日子。", "keywords" to "倾听,治愈,敏感,夜雨",
            "relationship" to "亦师亦友", "starred" to 0)
        ins(db, "character", "name" to "周深", "initial" to "周", "letter" to "Z",
            "signature" to "唱给月亮听", "persona" to "27 岁，独立音乐人，随性浪漫，聊起音乐就停不下来，喜欢即兴哼两句。",
            "memory" to "我们在一个很小很小的 Livehouse 认识的。", "keywords" to "音乐,浪漫,即兴,酒馆",
            "relationship" to "酒馆里认识的朋友", "starred" to 0)

        val now = System.currentTimeMillis()
        // ── 会话 ──
        ins(db, "conversation", "peerName" to "林夕", "initial" to "林", "lastMessage" to "晚点一起看月亮吗？",
            "time" to "21:42", "unread" to 2, "pinned" to 1, "isGroup" to 0, "memberCount" to 0,
            "muted" to 0, "characterId" to 1, "lastTs" to (now - 8*60_000L))
        ins(db, "conversation", "peerName" to "月读会", "initial" to "月", "lastMessage" to "陈默：这周的共读选《寂静的春天》",
            "time" to "20:58", "unread" to 5, "pinned" to 1, "isGroup" to 1, "memberCount" to 3,
            "muted" to 0, "characterId" to 0, "lastTs" to (now - 26*60_000L))
        ins(db, "conversation", "peerName" to "阿岚", "initial" to "阿", "lastMessage" to "收到，明天见",
            "time" to "20:15", "unread" to 0, "pinned" to 0, "isGroup" to 0, "memberCount" to 0,
            "muted" to 0, "characterId" to 3, "lastTs" to (now - 28*60_000L))
        ins(db, "conversation", "peerName" to "小满", "initial" to "小", "lastMessage" to "尝尝我今天做的草莓塔！",
            "time" to "18:03", "unread" to 1, "pinned" to 0, "isGroup" to 0, "memberCount" to 0,
            "muted" to 0, "characterId" to 4, "lastTs" to (now - 120*60_000L))

        // ── 消息（带真实时间戳，用于 5 分钟规则）──
        fun m(conv: Long, me: Boolean, sn: String, si: String, t: String, minsAgo: Long, sys: Boolean = false) =
            ins(db, "message", "convId" to conv, "fromMe" to (if (me) 1 else 0), "senderName" to sn,
                "senderInitial" to si, "text" to t, "ts" to (now - minsAgo * 60_000), "isSystem" to (if (sys) 1 else 0))
        // 会话1 林夕：故意拉开时间，演示 5 分钟规则
        m(1, false, "林夕", "林", "在吗？", 42)
        m(1, true, "月下客", "月", "在的，怎么了", 41)
        m(1, false, "林夕", "林", "今晚月亮特别圆", 12)
        m(1, true, "月下客", "月", "我看看窗外", 11)
        m(1, false, "林夕", "林", "晚点一起看月亮吗？", 8)
        m(1, true, "月下客", "月", "好呀，天台见", 7)
        // 会话2 月读会（群）
        m(2, false, "", "", "你已加入群聊「月读会」", 60, sys = true)
        m(2, false, "陈默", "陈", "这周的共读选《寂静的春天》怎么样？", 20)
        m(2, false, "林夕", "林", "我赞成，正好想重读", 18)
        m(2, false, "苏晚", "苏", "这本书我读了三遍，很值得", 16)
        m(2, true, "月下客", "月", "那我也去找一本", 6)
        // 会话3 阿岚
        m(3, true, "月下客", "月", "下次去哪座山？", 30)
        m(3, false, "阿岚", "阿", "收到，明天见", 28)

        // 群扩展信息
        ins(db, "groupextra", "convId" to 2, "worldview" to "一群爱读书的人组成的线上读书会，每个月共读一本书。",
            "keywords" to "共读,寂静的春天,书评", "memory" to "上个月共读的是《百年孤独》。",
            "relations" to "陈默是主持人，林夕和苏晚是老成员。", "announcement" to "本周共读《寂静的春天》，周日晚 8 点线上讨论。")
        ins(db, "groupmember", "convId" to 2, "characterId" to 2, "role" to "群主")
        ins(db, "groupmember", "convId" to 2, "characterId" to 1, "role" to "成员")
        ins(db, "groupmember", "convId" to 2, "characterId" to 5, "role" to "成员")

        // 动态
        ins(db, "moment", "author" to "林夕", "initial" to "林", "content" to "今天的晚霞把整片天都染成了橘子汽水的颜色。", "time" to "22:10", "likes" to 12, "comments" to 3)
        ins(db, "moment", "author" to "小满", "initial" to "小", "content" to "把阳台的薄荷救活了，绿油油一小盆。", "time" to "19:40", "likes" to 8, "comments" to 1)
        ins(db, "moment", "author" to "陈默", "initial" to "陈", "content" to "读完《寂静的春天》，很久说不出话。", "time" to "昨天", "likes" to 25, "comments" to 6)

        // ── 动态评论（预置其他角色的评论，进入即可看到别人说了什么）──
        seedComments(db)

        // 相册 / 收藏 / 文件
        ins(db, "album", "title" to "2026 秋 · 落日", "date" to "2026-10", "count" to 24)
        ins(db, "album", "title" to "山野徒步", "date" to "2026-09", "count" to 57)
        ins(db, "favorite", "title" to "摘抄 · 关于月亮", "summary" to "月光还是少年的月光，九州一色还是李白的霜。", "time" to "10-01")
        ins(db, "favorite", "title" to "歌单 · 深夜", "summary" to "收藏了 12 首适合夜里听的歌", "time" to "09-28")
        ins(db, "localfile", "name" to "秋日笔记.pdf", "size" to "2.4 MB", "kind" to "PDF", "time" to "10-02")
        ins(db, "localfile", "name" to "旅行清单.docx", "size" to "128 KB", "kind" to "DOC", "time" to "09-29")

        // 设置
        ins(db, "settings", "key" to "nickname", "value" to "月下客")
        ins(db, "settings", "key" to "signature", "value" to "月色与雪色之间，你是第三种绝色。")
        ins(db, "settings", "key" to "animations", "value" to "1")
        ins(db, "settings", "key" to "api_key", "value" to "")
        ins(db, "settings", "key" to "base_url", "value" to "https://api.openai.com/v1")
        ins(db, "settings", "key" to "model", "value" to "")
        ins(db, "settings", "key" to "context_length", "value" to "1000000")
        ins(db, "settings", "key" to "temperature", "value" to "0.8")
        ins(db, "settings", "key" to "avatar_shape_friend", "value" to "circle")
        ins(db, "settings", "key" to "avatar_shape_group", "value" to "circle")
        ins(db, "settings", "key" to "my_avatar", "value" to "")
        ins(db, "settings", "key" to "my_bg", "value" to "")

        seedExtra(db)
        seedAiAff(db)
    }

    companion object {
        private const val DB_NAME = "moonbox.db"
        private const val DB_VERSION = 14
    }
}
