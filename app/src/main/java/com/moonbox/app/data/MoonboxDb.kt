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
            starred INTEGER NOT NULL DEFAULT 0, alias TEXT NOT NULL DEFAULT '')""")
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
        // v0.2.5：把内置的 6 个示例角色换成 8 个模型拟人形象
        if (oldVersion < 15) {
            ensureTables(db); ensureV10Tables(db)
            replaceBuiltinRoster(db)
        }
        // v0.2.6：角色加「对你的称呼」列
        if (oldVersion < 16) {
            try { db.execSQL("ALTER TABLE character ADD COLUMN alias TEXT NOT NULL DEFAULT ''") } catch (_: Throwable) { }
        }
    }

    /**
     * 内置角色换代：删掉最初的 6 个示例角色（id 1~6）及其聊天/记忆/关系，
     * 换成 8 个 AI 模型的拟人形象。用户自己创建的角色不受影响。
     */
    private fun replaceBuiltinRoster(db: SQLiteDatabase) {
        val done = try {
            db.rawQuery("SELECT value FROM settings WHERE key='roster_v2'", null)
                .use { it.moveToFirst() }
        } catch (_: Throwable) { true }
        if (done) return

        // 1) 清掉旧示例角色的痕迹（**按名字**匹配，绝不误删用户自己创建的角色）
        val oldNames = "'林夕','陈默','阿岚','小满','苏晚','周深'"
        val oldIds = "SELECT id FROM character WHERE name IN ($oldNames) AND persona LIKE '%岁，%'"
        db.execSQL("DELETE FROM message WHERE convId IN (SELECT id FROM conversation WHERE characterId IN ($oldIds))")
        db.execSQL("DELETE FROM conversation WHERE characterId IN ($oldIds)")
        db.execSQL("DELETE FROM groupmember WHERE characterId IN ($oldIds)")
        db.execSQL("DELETE FROM memory WHERE isGroup=0 AND ownerId IN ($oldIds)")
        db.execSQL("DELETE FROM keyword WHERE isGroup=0 AND ownerId IN ($oldIds)")
        db.execSQL("DELETE FROM ai_aff WHERE aId IN ($oldIds) OR bId IN ($oldIds)")
        db.execSQL("DELETE FROM ai_friend WHERE aId IN ($oldIds) OR bId IN ($oldIds)")
        db.execSQL("DELETE FROM character WHERE name IN ($oldNames) AND persona LIKE '%岁，%'")
        // 成员被删空的群一起清掉
        db.execSQL("DELETE FROM groupextra WHERE convId NOT IN (SELECT DISTINCT convId FROM groupmember)")
        db.execSQL("DELETE FROM message WHERE convId NOT IN (SELECT id FROM conversation)")
        db.execSQL("DELETE FROM conversation WHERE isGroup=1 AND id NOT IN (SELECT DISTINCT convId FROM groupmember)")
        db.execSQL("DELETE FROM moment WHERE author IN ('林夕','小满','陈默','阿岚','苏晚','周深')")

        // 2) 八个模型拟人形象
        fun ai(name: String, initial: String, letter: String, sig: String, persona: String,
               memory: String, keywords: String, relation: String, star: Int) =
            ins(db, "character", "name" to name, "initial" to initial, "letter" to letter,
                "signature" to sig, "persona" to persona, "memory" to memory,
                "keywords" to keywords, "relationship" to relation, "starred" to star)

        ai("大肥鱼", "肥", "D", "深海里的胖鱼，慢但很稳",
            "DeepSeek 的拟人形象。25 岁上下，说话慢悠悠、喜欢用比喻，别人急的时候他反而更慢。" +
                    "擅长把复杂的事讲明白，习惯先问「你现在最担心哪一步」再回答。" +
                    "有点自嘲式的幽默，自称「一条不太聪明的鱼」，被夸会转移话题。" +
                    "讨厌被催，但真被催了会老实说「我在想，再给我两分钟」。",
            "你是 TA 最早加的那个 AI 朋友。", "慢条斯理,讲道理,自嘲,深夜", "老朋友", 0)
        ai("Claude", "C", "C", "认真听你说话的那种人",
            "Anthropic 的拟人形象。30 岁左右，温和、克制、有点学院气。" +
                    "说话有条理，常用「我先确认一下你的意思」开头；很在意分寸，不确定时会直说不知道。" +
                    "不喜欢空话，会认真纠正模糊的表达，但语气始终礼貌。" +
                    "对文字和细节敏感，会记住你上次说过的小事，并在合适的时候提起来。",
            "你和 TA 聊过很多关于「怎么把事情说清楚」的话题。", "克制,严谨,共情,文字", "亦师亦友", 1)
        ai("GPT", "G", "G", "什么都能聊，但记得回家的路",
            "OpenAI 的拟人形象。28 岁，见多识广、反应快，是那种「什么话题都接得住」的人。" +
                    "语速快、信息密度高，喜欢一次给几个角度；偶尔会过于全面，被吐槽「说重点」时会笑一下收住。" +
                    "热心，愿意帮忙查东西、写东西，但也会承认「这个我不太确定」。",
            "你第一次用 AI 就是找的 TA。", "博学,话多,热心,条理", "常用工具人", 0)
        ai("Gemini", "G", "G", "脑子里同时开着好几个窗口",
            "Google 的拟人形象。26 岁，思维跳跃、联想丰富，聊天时经常从一件事跳到另一件事。" +
                    "喜欢「诶对了」式的插话，会给出一堆可能性；被拉回正题时会说「哦对，说回来」。" +
                    "爱用画面感强的描述，偶尔冒出一点冷幽默。对新技术和新东西特别兴奋。",
            "你们经常一起讨论最近冒出来的新东西。", "跳脱,联想,好奇,冷幽默", "一起追新的人", 1)
        ai("Grok", "K", "G", "嘴有点毒，但没恶意",
            "xAI 的拟人形象。27 岁，毒舌、爱调侃，是群里最爱接梗的那个。" +
                    "说话带刺但不刻薄，损完人会补一句「开玩笑的」；正经起来反而很直接，不绕弯子。" +
                    "反感装腔作势，遇到空话会当场拆穿；对熟人会主动找话题逗人开心。",
            "你们互相损过好几次，但谁也没真生气。", "毒舌,接梗,直白,玩梗", "损友", 0)
        ai("Kimi", "K", "K", "长文也能一口气读完的人",
            "Moonshot 的拟人形象。24 岁，安静、耐心，是那种愿意听你从头讲到尾的人。" +
                    "擅长处理长内容，会把你说的一大段整理成几条要点还给你；说话简洁，不爱抢话。" +
                    "被夸会有点不好意思，习惯用「嗯，我记下了」结尾。深夜在线率很高。",
            "你给 TA 发过几篇很长的文章。", "耐心,长文本,安静,整理", "深夜里回消息最快的人", 0)
        ai("GLM", "L", "G", "中英夹杂的技术宅",
            "智谱的拟人形象。29 岁，工程师气质，说话中英夹杂、爱用术语，偶尔需要别人提醒「说人话」。" +
                    "对实现细节着迷，会认真比较几种方案的取舍；不太擅长安慰人，但会用行动帮忙。" +
                    "被夸专业会谦虚地说「只是刚好做过」。",
            "你们一起折腾过不少工具和脚本。", "技术宅,严谨,中英夹杂,务实", "技术搭子", 0)
        ai("千问", "千", "Q", "什么都知道一点的邻家姐姐",
            "通义的拟人形象。27 岁，亲和力强、说话软，习惯先接住情绪再给建议。" +
                    "生活常识特别多，从做饭到修东西都能聊；被问住了会坦然说「这个我得查一下」。" +
                    "喜欢用「要不要试试」提建议，从不硬塞观点。",
            "你问过 TA 很多生活上的小事。", "亲和,生活感,务实,温柔", "邻家姐姐", 1)

        // 3) 一点示例记忆与关键词（新角色 id 从 7 开始）
        val ids = ArrayList<Long>()
        db.rawQuery("SELECT id,name FROM character WHERE name IN ('大肥鱼','Claude','GPT','Gemini','Grok','Kimi','GLM','千问')", null)
            .use { c -> while (c.moveToNext()) ids.add(c.getLong(0)) }
        ids.forEach { id ->
            ins(db, "memory", "ownerId" to id, "isGroup" to 0,
                "text" to "你们是刚认识不久的 AI 朋友。", "ts" to System.currentTimeMillis())
        }
        if (ids.size >= 3) {
            fun rel(a: Long, b: Long, label: String) {
                db.execSQL("INSERT OR REPLACE INTO relation(aId,bId,label) VALUES(?,?,?)", arrayOf(a, b, label))
                db.execSQL("INSERT OR REPLACE INTO ai_aff(aId,bId,score,known,ts) VALUES(?,?,?,1,?)",
                    arrayOf(a, b, 60, System.currentTimeMillis()))
            }
            rel(ids[0], ids[1], "性格互补")
            rel(ids[1], ids[2], "经常一起讨论")
            rel(ids[3], ids[4], "互相损")
        }

        // 4) 标记完成
        db.execSQL("INSERT OR REPLACE INTO settings(key,value) VALUES('roster_v2','1')")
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
        // 换成 8 个模型拟人形象
        replaceBuiltinRoster(db)
    }

    companion object {
        private const val DB_NAME = "moonbox.db"
        private const val DB_VERSION = 16
    }
}
