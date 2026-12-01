package com.moonbox.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Changelog
import com.moonbox.app.data.ChangelogEntry
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons

/** 关于月匣：图标+名称+版本 → 简介 → 更新日志（可展开，按版本倒序） */
@Composable
fun AboutScreen(repo: Repository, onBack: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ver = com.moonbox.app.data.AppInfo.versionName(ctx)
    // 桌面同款图标：把 mipmap/ic_launcher 的 Drawable 画成位图，自适应图标也能正确渲染
    val logo = remember { com.moonbox.app.util.AppIcon.launcher(ctx, 252) }
    // 默认全部收起，点版本号才展开
    var expanded by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("关于月匣", onBack)
        LazyColumn(Modifier.fillMaxSize()) {
            // 头部
            item {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                    .padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    // 优先用与桌面一致的图标位图；拿不到再退回矢量（自适应图标不能用 painterResource，会崩）
                    if (logo != null) {
                        androidx.compose.foundation.Image(
                            bitmap = logo.asImageBitmap(),
                            contentDescription = "月匣图标",
                            modifier = Modifier.size(84.dp).clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(
                                id = com.moonbox.app.R.drawable.ic_app_logo),
                            contentDescription = "月匣图标",
                            modifier = Modifier.size(84.dp).clip(RoundedCornerShape(20.dp))
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("月匣", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Moonbox · v$ver", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // 简介
            item {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(18.dp)) {
                    Text("简介", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text("月匣是一款 AI 角色聊天应用。你可以创建拥有独立人设、记忆和关系设定的 AI 角色，" +
                            "与它们像朋友一样对话；也可以把多个 AI 邀请进同一个群，让它们围绕共同的世界观互动。" +
                            "所有数据保存在本机，对话内容仅发送至你自行配置的模型接口。",
                        fontSize = 13.5.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
            // 更新日志
            item {
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
                    Text("更新日志", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            items(Changelog.entries) { e ->
                ChangelogRow(e, expanded == e.version) { expanded = if (expanded == e.version) "" else e.version }
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
}

@Composable
private fun ChangelogRow(e: ChangelogEntry, open: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp))
                .background(if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline))
            Spacer(Modifier.width(12.dp))
            Text(e.version, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                color = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(8.dp))
            Text(e.date, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Icon(MbIcons.ChevronRight, null, Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(visible = open, enter = expandVertically(tween<androidx.compose.ui.unit.IntSize>(200)) + fadeIn(tween<Float>(200)),
            exit = shrinkVertically(tween<androidx.compose.ui.unit.IntSize>(200)) + fadeOut(tween<Float>(200))) {
            Column(Modifier.padding(start = 38.dp, end = 18.dp, bottom = 14.dp)) {
                if (e.added.isNotEmpty()) ChangeGroup("新增", e.added, Color(0xFF1A9B4D))
                if (e.fixed.isNotEmpty()) ChangeGroup("修复", e.fixed, Color(0xFFFF8A00))
                if (e.improved.isNotEmpty()) ChangeGroup("优化", e.improved, Color(0xFF2B7FFF))
            }
        }
        HorizontalDivider(Modifier.padding(start = 18.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
    }
}

@Composable
private fun ChangeGroup(title: String, items: List<String>, color: Color) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
            Spacer(Modifier.width(6.dp))
            Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = color)
        }
        Spacer(Modifier.height(4.dp))
        items.forEach { t ->
            Row(Modifier.padding(start = 12.dp, bottom = 3.dp)) {
                Text("· ", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(t, fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
