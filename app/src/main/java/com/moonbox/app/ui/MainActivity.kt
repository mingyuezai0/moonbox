package com.moonbox.app.ui

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.screens.MoonboxRoot
import com.moonbox.app.ui.screens.SplashScreen
import com.moonbox.app.ui.theme.MoonboxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = Repository.get(this)
        // 若开着「后台运行」但服务没在跑（比如被系统清掉），进来时重新拉起并补上通知
        if (repo.backgroundRun()) {
            try {
                if (!com.moonbox.app.service.MoonboxFg.isRunning()) {
                    com.moonbox.app.service.MoonboxFg.start(this)
                }
                com.moonbox.app.service.KeepAlive.schedule(this)
            } catch (_: Throwable) { }
        }
        setContent {
            var dark by remember { mutableStateOf(repo.isDarkTheme()) }
            // 开屏期间在 IO 线程把数据库/设置预热好，主界面第一帧就不卡
            var ready by remember { mutableStateOf(false) }
            var splash by remember { mutableStateOf(true) }

            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) { repo.warmUp() }
                ready = true
                // 打开 App 时让 AI 自己活动一下（内部有节流，不会每次都动）
                withContext(Dispatchers.IO) {
                    runCatching { com.moonbox.app.ai.AutonomyEngine.tick(repo) }
                    runCatching { com.moonbox.app.ai.ProactiveEngine.tick(repo) }
                }
            }

            // 状态栏 / 导航栏：开屏期跟随开屏底色，之后跟随主题
            LaunchedEffect(dark, splash) {
                val themeBg = if (dark) Color.parseColor("#111114") else Color.parseColor("#F2F3F7")
                val splashBg = if (dark) Color.BLACK else Color.parseColor("#2B7FFF")
                val bg = if (splash) splashBg else themeBg
                window.statusBarColor = bg
                window.navigationBarColor = bg
                // 开屏是深色底（蓝/黑）→ 用白色图标；之后日间模式才用深色图标
                val lightIcons = !splash && !dark
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    window.insetsController?.apply {
                        val mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                        setSystemBarsAppearance(if (lightIcons) mask else 0, mask)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    run {
                        var flags = window.decorView.systemUiVisibility
                        flags = if (lightIcons) flags or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        else flags and android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
                        window.decorView.systemUiVisibility = flags
                    }
                }
            }

            MoonboxTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        if (ready) {
                            MoonboxRoot(
                                repo = repo,
                                dark = dark,
                                onToggleTheme = {
                                    dark = !dark
                                    repo.setDarkTheme(dark)
                                }
                            )
                        }
                        if (splash) SplashScreen(ready = ready, dark = dark, onFinish = { splash = false })
                    }
                }
            }
        }
    }
}
