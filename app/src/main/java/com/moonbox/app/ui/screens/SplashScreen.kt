package com.moonbox.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.AppInfo
import kotlinx.coroutines.delay

/**
 * 开屏界面：软件图标 + 软件名 + 版本号。
 * 显示约 1 秒后淡出并回调 onFinish；全程只在水绘阶段做缩放/透明动画，不抖动。
 */
@Composable
fun SplashScreen(ready: Boolean, dark: Boolean, onFinish: () -> Unit) {
    val ctx = LocalContext.current
    val ver = AppInfo.versionName(ctx)
    // 桌面同款图标：用 Drawable 画成位图，保证和启动器里显示的一模一样（自适应图标也能正确渲染）
    val logo = remember { com.moonbox.app.util.AppIcon.launcher(ctx, 288) }
    val readyNow by rememberUpdatedState(ready)

    var entered by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(true) }

    val appear by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(440),
        label = "splashAppear"
    )
    val fade by animateFloatAsState(
        targetValue = if (leaving) 0f else 1f,
        animationSpec = tween(360),
        label = "splashFade"
    )

    LaunchedEffect(Unit) {
        entered = true
        delay(1050)
        // 数据没预热好就再等一会儿，避免开屏结束后出现空白帧
        var guard = 0
        while (!readyNow && guard < 100) { delay(40); guard++ }
        leaving = true
        delay(400)
        visible = false
        onFinish()
    }

    if (!visible) return

    val darkTheme = dark
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade }
            .background(
                if (darkTheme) Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF0C0C10)))
                else Brush.verticalGradient(listOf(Color(0xFF14417F), Color(0xFF2B7FFF), Color(0xFF5F9BFF)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val s = 0.88f + 0.12f * appear
                scaleX = s
                scaleY = s
                alpha = appear
            }
        ) {
            if (logo != null) {
                // 优先显示与桌面一致的图标位图
                Image(
                    bitmap = logo.asImageBitmap(),
                    contentDescription = "月匣",
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                // 兜底：仍用矢量图标
                Image(
                    painter = painterResource(com.moonbox.app.R.drawable.ic_app_logo),
                    contentDescription = "月匣",
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(24.dp))
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "月匣", color = Color.White, fontSize = 30.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 8.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "M O O N B O X", color = Color(0xCCFFFFFF), fontSize = 11.5.sp,
                letterSpacing = 3.sp
            )
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(bottom = 40.dp).graphicsLayer { alpha = appear },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("v$ver", color = Color(0xE6FFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Text("AI 角色聊天 · 数据存于本机", color = Color(0x99FFFFFF), fontSize = 11.sp)
        }
    }
}
