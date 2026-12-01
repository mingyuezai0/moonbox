package com.moonbox.app.ai

import com.moonbox.app.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 实时引擎：App 进程活着就在跑，负责驱动所有"AI 自己的行为"。
 *
 * 每 15 秒一轮：
 *  - 主动消息（按每个角色自己的 nextProAt）
 *  - 自主行为（看动态/点赞评论/发动态/加好友/私聊/建群），引擎内部另有节流
 *
 * 所有写入都会 bump [com.moonbox.app.data.DataBus]，界面订阅它，
 * 所以 AI 在后台产生的消息会直接出现在当前页面上，不需要退出重进。
 */
object LiveEngine {

    private const val INTERVAL_MS = 15_000L

    private var job: Job? = null

    fun start(repo: Repository) {
        if (job?.isActive == true) return
        job = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            while (isActive) {
                runCatching { ProactiveEngine.realtimeTick(repo) }
                runCatching { AutonomyEngine.tick(repo) }
                runCatching { AutonomyEngine.groupTick(repo) }
                runCatching { com.moonbox.app.service.MoonboxFg.refresh(repo.context()) }
                delay(INTERVAL_MS)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
