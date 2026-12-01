package com.moonbox.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Process
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.moonbox.app.R
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MainActivity

/** 通知 ID 固定 1001（服务与刷新共用） */
private const val NOTIFY_ID = 1001

/** 通知渠道 ID */
private const val CHANNEL_ID = "moonbox_fg"

/** 「完全关闭软件」广播 action */
private const val ACTION_KILL = "com.moonbox.app.action.KILL"

private const val REQ_CONTENT = 1001
private const val REQ_KILL = 1002

/**
 * 月匣「后台运行」前台服务。
 *
 * 通知栏常驻一条通知：内容 = 最新一条收到的消息 + 未读条数，点击回到 App。
 * 通知展开后有一个「完全关闭软件」动作：停掉服务再 kill 掉整个进程，
 * 这才是真正的退出（按返回键只是退到后台）。
 *
 * 约束：不做网络请求、不做长耗时数据库操作，onCreate 里只读一次 Repo 的字符串。
 */
class MoonboxFgService : Service() {

    /** 杀进程用的广播接收器实例（onCreate 动态注册） */
    private val killReceiver = KillReceiver()

    override fun onCreate() {
        super.onCreate()
        // 1) 通知渠道（仅 API 26+ 需要）
        createChannel()

        // 2) 动态注册「完全关闭软件」接收器：
        //    即使 Manifest 里还没补 <receiver>，"完全关闭软件"按钮也能生效。
        try {
            ContextCompat.registerReceiver(
                this,
                killReceiver,
                IntentFilter(ACTION_KILL),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (e: Exception) {
            // 重复注册等异常忽略，不影响服务
        }

        // 3) 立刻 startForeground（服务启动后必须尽快调用，否则被系统杀）
        //    通知权限被关时也可能抛异常 → 兜住，服务照常跑，不崩。
        alive = true
        try {
            startForegroundCompat(buildNotification(this))
        } catch (e: Exception) {
            // 通知发不出去也继续运行
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 每次被拉起都刷新一次通知（内容可能已经变了）
        alive = true
        try {
            startForegroundCompat(buildNotification(this))
        } catch (e: Exception) {
            // 同上：失败不崩
        }
        // 排下一次心跳，进一步降低被清理的概率
        runCatching { com.moonbox.app.service.KeepAlive.schedule(this) }
        return START_STICKY
    }

    /** 从最近任务划掉：立刻尝试把自己重新拉起来（真正退出只能点通知里的按钮） */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (com.moonbox.app.data.Repository.get(this).backgroundRun()) {
            com.moonbox.app.service.KeepAlive.revive(this)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        alive = false
        runCatching { unregisterReceiver(killReceiver) }
        runCatching { NotificationManagerCompat.from(this).cancel(NOTIFY_ID) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** 渠道：低优先级、不响铃、不震动、不显示角标 */
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "月匣后台运行", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            ch.setSound(null, null)
            ch.enableVibration(false)
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(ch)
        }
    }

    /** Android 14 起 startForeground 必须带 type；低版本走两参重载 */
    private fun startForegroundCompat(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFY_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFY_ID, n)
        }
    }

    // ─────────────────────── 内部广播 ───────────────────────

    /**
     * 「完全关闭软件」：先停服务，再杀进程。
     * 同一个文件里嵌套定义，避免跨文件耦合。
     */
    class KillReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            // 真正退出：先关掉「后台运行」并取消心跳，否则会被重新拉起
            runCatching {
                com.moonbox.app.data.Repository.get(context).setBackgroundRun(false)
                com.moonbox.app.service.KeepAlive.cancel(context)
            }
            // 先停服务（否则 START_STICKY 可能把服务再拉起来）
            runCatching {
                context.stopService(Intent(context, MoonboxFgService::class.java))
            }
            // 再杀整个进程 → 真正的退出
            Process.killProcess(Process.myPid())
        }
    }

    companion object {
        /** 服务是否在跑（进程内标记，进程被杀即失效） */
        @Volatile
        private var alive = false

        /** 给 MoonboxFg 读 */
        internal fun isAlive(): Boolean = alive
    }
}

/**
 * 组装常驻通知（服务启动、消息刷新两处共用同一份逻辑）。
 * 只读 Repository 取字符串，无网络、无长耗时操作。
 */
private fun buildNotification(ctx: Context): Notification {
    // 数据：最新一条收到的消息 (会话名, 预览, 时间) / 未读总数 / 主题
    var latest: Triple<String, String, String>? = null
    var unread = 0
    var dark = false
    try {
        val repo = Repository.get(ctx)
        latest = repo.latestIncoming()
        unread = repo.unreadTotal()
        dark = repo.isDarkTheme()
    } catch (e: Exception) {
        // 数据库尚未就绪等极端情况：退化为「正在后台运行」
    }

    // 正文：有消息 → 「会话名：预览」（超过 40 字截断），没有则显示运行状态
    val content = latest?.let { l ->
        val full = "${l.first}：${l.second}"
        if (full.length > 40) full.take(40) + "…" else full
    } ?: "正在后台运行"
    // 副标题：未读条数
    val subText = if (unread > 0) "$unread 条未读" else "暂无未读"

    // 点击通知 → 回到 App（复用栈顶，避免叠一堆 Activity）
    val contentIntent = PendingIntent.getActivity(
        ctx,
        REQ_CONTENT,
        Intent(ctx, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    // 「完全关闭软件」→ 本文件里的 KillReceiver
    val killPendingIntent = PendingIntent.getBroadcast(
        ctx,
        REQ_KILL,
        Intent(ctx, MoonboxFgService.KillReceiver::class.java).apply { action = ACTION_KILL },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    // 配色跟软件走：深浅色统一用品牌蓝
    val brand = if (dark) 0xFF2B7FFF.toInt() else 0xFF2B7FFF.toInt()

    val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_moon)                 // 单色 vector 小图标
        .setContentTitle("月匣")
        .setContentText(content)
        .setSubText(subText)                              // 未读条数
        .setOngoing(true)                                 // 常驻，划不掉
        .setOnlyAlertOnce(true)                           // 刷新不再响
        .setShowWhen(true)
        .setColor(brand)
        .setContentIntent(contentIntent)
        .addAction(0, "完全关闭软件", killPendingIntent)   // 通知展开时可见
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)

    // setColorized 只在 API 26+ 开
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        builder.setColorized(true)
    }
    return builder.build()
}

/**
 * 便捷入口：启动 / 停止 / 刷新通知 / 查状态。
 * 全部基于 applicationContext，任意线程可调。
 */
object MoonboxFg {

    /** 服务是否在运行（进程内标记） */
    @Volatile
    private var running = false

    /** 启动前台服务 */
    fun start(ctx: Context) {
        val app = ctx.applicationContext
        try {
            ContextCompat.startForegroundService(app, Intent(app, MoonboxFgService::class.java))
            running = true
        } catch (e: Exception) {
            // 后台启动限制 / 通知权限关闭：不抛给调用方
        }
    }

    /** 停止前台服务（只停服务，不杀进程；彻底退出走通知上的按钮） */
    fun stop(ctx: Context) {
        val app = ctx.applicationContext
        runCatching { app.stopService(Intent(app, MoonboxFgService::class.java)) }
        running = false
    }

    /**
     * 有新消息时刷新通知内容（可在任意线程调用）。
     * 服务没在跑时直接返回。
     */
    fun refresh(ctx: Context) {
        if (!running) return
        val app = ctx.applicationContext
        try {
            val nm = NotificationManagerCompat.from(app)
            // 通知权限被关：不崩，跳过
            if (!nm.areNotificationsEnabled()) return
            nm.notify(NOTIFY_ID, buildNotification(app))
        } catch (e: Exception) {
            // 刷新失败不影响主流程
        }
    }

    /** 服务是否在运行 */
    fun isRunning(): Boolean = running && MoonboxFgService.isAlive()
}
