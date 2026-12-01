package com.moonbox.app

import android.app.Application
import com.moonbox.app.ai.LiveEngine
import com.moonbox.app.data.Repository

/**
 * 月匣 · Application。纯单机，不做任何网络初始化。
 * 这里只构建单例并启动实时引擎（进程级），数据库由开屏期间在 IO 线程预热。
 */
class MoonboxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val repo = Repository.get(this)
        // 实时驱动 AI 的主动消息与自主行为，App 在前台/后台都持续
        LiveEngine.start(repo)
    }
}
