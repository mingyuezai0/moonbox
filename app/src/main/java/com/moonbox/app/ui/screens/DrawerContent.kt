package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons

@Composable
fun DrawerContent(
    repo: Repository,
    dark: Boolean,
    onOpenAccount: () -> Unit,
    onOpen: (Detail) -> Unit,
    onToggleTheme: () -> Unit
) {
    ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surface, modifier = Modifier.width(290.dp)) {
        // 顶部账号卡（点击进入个人主页）
        // 订阅全局资料版本：账号页一改背景，侧边栏当帧同步，无需重进软件
        val rev = com.moonbox.app.data.ProfileState.rev
        val myBgPath = remember(rev) { repo.myBg() }
        val myBgBmp = remember(myBgPath, rev) {
            com.moonbox.app.util.ImageUtil.load(myBgPath)
        }
        Box(Modifier.fillMaxWidth().clickable(onClick = onOpenAccount)) {
            // 背景层
            if (myBgBmp != null) {
                androidx.compose.foundation.Image(
                    myBgBmp.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
                // 半透明遮罩保证文字可读
                Box(Modifier.matchParentSize().background(Color(0x66000000)))
            } else {
                Box(Modifier.matchParentSize().background(
                    Brush.linearGradient(listOf(Color(0xFF2B7FFF), Color(0xFF1B5FD9)))))
            }
            // 内容层
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val avatarPath = remember(rev) { repo.myAvatar() }
                val avatarBmp = remember(avatarPath, rev) {
                    com.moonbox.app.util.ImageUtil.load(avatarPath)
                }
                Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    if (avatarBmp != null)
                        androidx.compose.foundation.Image(avatarBmp.asImageBitmap(), null,
                            Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    else Text("月", color = Color(0xFF2B7FFF), fontWeight = FontWeight.Bold, fontSize = 24.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(repo.nickname(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(repo.signature(), color = Color(0xE6FFFFFF), fontSize = 12.sp, maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        SideEntry("视角监控", MbIcons.EyeOff) { onOpen(Detail.Monitor) }
        SideEntry("我的相册", MbIcons.Photo) { onOpen(Detail.Album) }
        SideEntry("我的收藏", MbIcons.Star) { onOpen(Detail.Favorite) }
        SideEntry("我的文件", MbIcons.Folder) { onOpen(Detail.File) }
        SideEntry("教程文档", MbIcons.Book) { onOpen(Detail.Tutorial) }

        Spacer(Modifier.weight(1f))

        HorizontalDivider(Modifier.padding(horizontal = 18.dp),
            color = MaterialTheme.colorScheme.outlineVariant)

        // 底部并排：左「设置」，右「夜间/日间」
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            DrawerBottomItem(androidx.compose.material.icons.Icons.Filled.Settings, "设置",
                Modifier.weight(1f)) { onOpen(Detail.Settings) }
            Spacer(Modifier.width(6.dp))
            DrawerBottomItem(if (dark) MbIcons.Sun else MbIcons.Moon,
                if (dark) "日间" else "夜间", Modifier.weight(1f), onClick = onToggleTheme)
        }
        Text("月匣 · Moonbox  v" + com.moonbox.app.data.AppInfo.versionName(
            androidx.compose.ui.platform.LocalContext.current),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp, modifier = Modifier.padding(start = 20.dp, bottom = 16.dp))
    }
}

@Composable
private fun SideEntry(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    NavigationDrawerItem(
        icon = { Icon(icon, contentDescription = label) },
        label = { Text(label, fontSize = 15.sp) },
        selected = false, onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}
@Composable
private fun DrawerBottomItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String,
                             mod: Modifier, onClick: () -> Unit) {
    Row(mod.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
        .clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}