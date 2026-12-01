package com.moonbox.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * 全局数据版本信号：库里有任何写入（新消息、新动态、AI 自主行为…）就 +1。
 * 所有列表/聊天页订阅它，因此 AI 在后台产生的消息会**实时**出现在界面上，
 * 不需要退出重进。
 */
object DataBus {
    var rev by mutableIntStateOf(0)
        private set

    fun bump() { rev++ }
}
