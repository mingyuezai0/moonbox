package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Repository
import com.moonbox.app.data.SearchResult
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView

/** 全局搜索页 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    repo: Repository,
    onBack: () -> Unit, onOpenChat: (Long) -> Unit, onOpenChar: (Long) -> Unit
) {
    var q by remember { mutableStateOf("") }
    val results = remember(q) { if (q.isBlank()) emptyList() else repo.search(q) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Column {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(MbIcons.ArrowBack, "返回", modifier = Modifier.size(22.dp)) }
                    OutlinedTextField(
                        value = q, onValueChange = { q = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("搜索好友、群聊、消息、文件、图片", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        leadingIcon = { Icon(MbIcons.Search, null, Modifier.size(18.dp)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            }
        }

        if (q.isBlank()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(MbIcons.Search, null, Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
                    Spacer(Modifier.height(10.dp))
                    Text("输入关键词开始搜索", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            val chars = results.filterIsInstance<SearchResult.CharHit>()
            val groups = results.filterIsInstance<SearchResult.GroupHit>()
            val msgs = results.filterIsInstance<SearchResult.MsgHit>()
            val files = results.filterIsInstance<SearchResult.FileHit>()
            val albums = results.filterIsInstance<SearchResult.AlbumHit>()

            LazyColumn(Modifier.fillMaxSize()) {
                if (chars.isNotEmpty()) {
                    item { SearchSection("好友") }
                    items(chars, key = { it.id }) { h ->
                        ResultRow(h.name, h.sub, MbIcons.Person) { onOpenChar(h.id) }
                    }
                }
                if (groups.isNotEmpty()) {
                    item { SearchSection("群聊") }
                    items(groups, key = { it.id }) { h ->
                        ResultRow(h.name, h.sub, MbIcons.Contacts) { onOpenChat(h.id) }
                    }
                }
                if (msgs.isNotEmpty()) {
                    item { SearchSection("消息") }
                    itemsIndexed(msgs) { i, h ->
                        ResultRow(h.convName, "${h.time}  ${h.text}", MbIcons.Chat) { onOpenChat(h.convId) }
                    }
                }
                if (files.isNotEmpty()) {
                    item { SearchSection("文件") }
                    itemsIndexed(files) { i, h -> ResultRow(h.name, h.size, MbIcons.Doc) { } }
                }
                if (albums.isNotEmpty()) {
                    item { SearchSection("图片/相册") }
                    itemsIndexed(albums) { i, h -> ResultRow(h.title, "${h.count} 张", MbIcons.Photo) { } }
                }
                if (results.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Text("没有找到「$q」相关内容", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSection(title: String) {
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
        .padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ResultRow(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(Modifier.padding(start = 66.dp), color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
}
