package com.moonbox.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * 个人资料（昵称/签名/头像/主页背景）的全局刷新信号。
 *
 * 侧边栏、顶栏等位于不同组合树的组件都读这个 Snapshot 状态，
 * 所以账号页一改资料，侧边栏当帧就变，不需要退出重进软件。
 */
object ProfileState {
    var rev by mutableIntStateOf(0)
        private set

    fun bump() { rev++ }
}
