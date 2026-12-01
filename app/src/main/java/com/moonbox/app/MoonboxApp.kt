package com.moonbox.app

import android.app.Application
import com.moonbox.app.data.Repository

/**
 * 月匣 · Application。纯单机，不做任何网络初始化。
 * 这里只构建单例，不碰数据库 —— 数据库在开屏期间由 MainActivity 在 IO 线程预热，
 * 避免启动时主线程读盘造成的首帧卡顿。
 */
class MoonboxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repository.get(this)
    }
}
