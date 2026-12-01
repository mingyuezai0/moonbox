package com.moonbox.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.moonbox.app.data.Repository

/**
 * 保活辅助。
 *
 * 前台服务只能提高优先级，国产 ROM 还会清理后台，所以这里再加三件事：
 *  1) AlarmManager 定时心跳（15 分钟）→ 若服务被清掉就重新拉起
 *  2) 开机自启（BOOT_COMPLETED）
 *  3) 从最近任务里划掉后立刻重启服务
 *
 * 真正的"完全关闭"只有通知栏的「完全关闭软件」——它会先 setBackgroundRun(false) 再杀进程，
 * 所以之后心跳与开机都不会再拉起。
 */
object KeepAlive {

    private const val CHECK_MS = 15 * 60 * 1000L
    private const val REQ = 0x4D4F4F42

    fun shouldRun(ctx: Context): Boolean = Repository.get(ctx).backgroundRun()

    /** 排下一次心跳（重复调用安全） */
    fun schedule(ctx: Context) {
        if (!shouldRun(ctx)) return
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                ctx, REQ, Intent(ctx, HeartbeatReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val at = SystemClock.elapsedRealtime() + CHECK_MS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            } else {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            }
        } catch (_: Throwable) { }
    }

    fun cancel(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                ctx, REQ, Intent(ctx, HeartbeatReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            am.cancel(pi)
        } catch (_: Throwable) { }
    }

    /** 服务被清理/划掉后，尝试重新拉起 */
    fun revive(ctx: Context) {
        if (!shouldRun(ctx)) return
        try {
            MoonboxFg.start(ctx)
        } catch (_: Throwable) { }
        schedule(ctx)
    }
}

/** 15 分钟心跳：服务没了就拉起来 */
class HeartbeatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        KeepAlive.revive(context)
    }
}

/** 开机自启 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            KeepAlive.revive(context)
        }
    }
}
