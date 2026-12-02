package com.moonbox.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.ProfileState
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 底部三栏：消息 / 好友 / 动态（左中右） */
enum class Nav(val index: Int) {
    MESSAGES(0), CONTACTS(1), DISCOVER(2)
}

sealed class Detail {
    data class Chat(val convId: Long) : Detail()
    data class GroupSettings(val convId: Long) : Detail()
    data class CharacterDetail(val characterId: Long) : Detail()
    data class CharacterSettings(val characterId: Long) : Detail()
    data object Account : Detail()
    data object Album : Detail()
    data object Favorite : Detail()
    data object File : Detail()
    data object Settings : Detail()
    data object ModelSettings : Detail()
    data object ChatHistory : Detail()
    data object About : Detail()
    data object CreateGroup : Detail()
    data object AddFriend : Detail()
    data object PublishMoment : Detail()
    data object Search : Detail()
    data object Tutorial : Detail()
    /** 人设 / 群世界观（同一页面，isGroup 区分） */
    data class Persona(val ownerId: Long, val isGroup: Boolean, val title: String) : Detail()
    /** 记忆条目管理 */
    data class Memory(val ownerId: Long, val isGroup: Boolean, val title: String) : Detail()
    /** 关键词管理 */
    data class Keywords(val ownerId: Long, val isGroup: Boolean, val title: String) : Detail()
    /** 关系网图，以某个角色为中心 */
    data class RelationGraph(val characterId: Long) : Detail()
    /** 外观设定 + 生图许可 */
    data class Appearance(val characterId: Long) : Detail()
    /** 角色专属模型 */
    data class CharacterModel(val characterId: Long) : Detail()
    /** 某个角色的动态空间（全部动态） */
    data class MomentSpace(val characterId: Long) : Detail()
    /** 生图模型设置 */
    data object ImageModel : Detail()
    /** 自主性设置（全局） */
    data object Autonomy : Detail()
    /** 单个角色的自主性 */
    data class CharAutonomy(val characterId: Long) : Detail()
    /** 视角监控：行为监控 + 查看账号 */
    data object Monitor : Detail()
    /** 强行登录某个 AI 的账号 */
    data class AiAccount(val characterId: Long) : Detail()
    /** 上下文详情 / 压缩 */
    data class Context(val convId: Long) : Detail()
    /** 好友主页「三个点」的独立页面 */
    data class CharMore(val characterId: Long) : Detail()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoonboxRoot(repo: Repository, dark: Boolean, onToggleTheme: () -> Unit) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var nav by remember { mutableStateOf(Nav.MESSAGES) }
    var stack by remember { mutableStateOf<List<Detail>>(emptyList()) }
    var animOn by remember { mutableStateOf(repo.animationsEnabled()) }
    var tick by remember { mutableStateOf(0) }
    // 从侧边栏进入功能页时先收起抽屉（否则会盖住内容），返回时再自动展开
    var reopenDrawer by remember { mutableStateOf(false) }

    LaunchedEffect(stack.size, drawerState.isOpen) {
        if (stack.isEmpty() && reopenDrawer && !drawerState.isOpen) {
            reopenDrawer = false
            drawerState.open()
        }
    }

    fun push(d: Detail) { stack = stack + d }
    fun pop() { if (stack.isNotEmpty()) stack = stack.dropLast(1) }

    BackHandler(enabled = stack.isNotEmpty()) { pop() }

    val current = stack.lastOrNull()
    val navMs = if (animOn) 220 else 0
    val detailMs = if (animOn) 260 else 0

    // ── 详情页：只在绘制阶段做位移，不随每帧重组 ──
    var holdDetail by remember { mutableStateOf<Detail?>(null) }
    if (current != null && holdDetail != current) holdDetail = current
    val slide by animateFloatAsState(
        targetValue = if (current != null) 0f else 1f,
        animationSpec = tween(detailMs),
        label = "detailSlide"
    )
    LaunchedEffect(current) {
        if (current == null) {
            delay(if (animOn) (detailMs + 40).toLong() else 0L)
            holdDetail = null
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = current == null,
        drawerContent = {
            DrawerContent(repo, dark,
                // 进功能页时先关抽屉（不遮挡内容），返回后自动重新展开
                onOpenAccount = {
                    scope.launch { drawerState.close() }
                    reopenDrawer = true
                    push(Detail.Account)
                },
                onOpen = { d ->
                    scope.launch { drawerState.close() }
                    reopenDrawer = true
                    push(d)
                },
                onToggleTheme = onToggleTheme)
        }
    ) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {

                // ── 三栏切换：方向感知的横向滑入 + 淡入 ──
                AnimatedContent(
                    targetState = nav,
                    transitionSpec = {
                        val dir = if (targetState.index > initialState.index) 1 else -1
                        if (navMs == 0) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (
                                slideInHorizontally(tween(navMs)) { w -> dir * w / 4 } +
                                    fadeIn(tween(navMs))
                                ) togetherWith (
                                slideOutHorizontally(tween(navMs)) { w -> -dir * w / 4 } +
                                    fadeOut(tween(navMs / 2))
                                )
                        }
                    },
                    label = "nav"
                ) { n ->
                    when (n) {
                        Nav.MESSAGES -> MessagesScreen(repo, tick,
                            onOpenChat = { push(Detail.Chat(it)) },
                            onMenu = { scope.launch { drawerState.open() } },
                            onAvatar = { scope.launch { drawerState.open() } },
                            onSearch = { push(Detail.Search) },
                            onCreateGroup = { push(Detail.CreateGroup) },
                            onAddFriend = { push(Detail.AddFriend) },
                            onChanged = { tick++ })
                        Nav.CONTACTS -> ContactsScreen(repo, tick,
                            onMenu = { scope.launch { drawerState.open() } },
                            onOpenCharacter = { push(Detail.CharacterDetail(it)) },
                            onOpenGroup = { push(Detail.Chat(it)) },
                            onAddFriend = { push(Detail.AddFriend) },
                            onCreateGroup = { push(Detail.CreateGroup) },
                            onAvatar = { scope.launch { drawerState.open() } },
                            onSearch = { push(Detail.Search) })
                        Nav.DISCOVER -> DiscoverScreen(repo, tick,
                            onMenu = { scope.launch { drawerState.open() } },
                            onPublish = { push(Detail.PublishMoment) },
                            onAvatar = { scope.launch { drawerState.open() } },
                            onSearch = { push(Detail.Search) },
                            onLikeChanged = { tick++ })
                    }
                }

                // ── 详情页覆盖层：整个屏幕一层，只做一次位移，进出丝滑且不吞帧 ──
                val shown = current ?: holdDetail
                if (shown != null) {
                    // 页面边缘右滑退出（覆盖所有详情页，含设置各页）
                    Box(Modifier.fillMaxHeight().width(24.dp).pointerInput(Unit) {
                        var acc = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { acc = 0f },
                            onDragEnd = { if (acc > 130f) pop() },
                            onDragCancel = { acc = 0f }
                        ) { change, drag ->
                            if (change.position.x < 100f) acc += drag else acc = 0f
                        }
                    })
                    Surface(
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            translationX = slide * size.width
                            alpha = 1f - slide * 0.15f
                        },
                        color = MaterialTheme.colorScheme.background
                    ) {
                        key(shown) {
                            DetailHost(repo, shown, onBack = { pop() }, onPush = { push(it) },
                                onChanged = { tick++ }, animOn = animOn)
                        }
                    }
                }
            }
        }

        if (current == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                BottomNavBar(nav) { nav = it }
            }
        }
    }
}

@Composable
private fun BottomNavBar(nav: Nav, onSelect: (Nav) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
            Row(Modifier.fillMaxWidth().height(56.dp).navigationBarsPadding(),
                verticalAlignment = Alignment.CenterVertically) {
                NavItem("消息", MbIcons.Chat, nav == Nav.MESSAGES) { onSelect(Nav.MESSAGES) }
                NavItem("好友", MbIcons.Contacts, nav == Nav.CONTACTS) { onSelect(Nav.CONTACTS) }
                NavItem("动态", MbIcons.Compass, nav == Nav.DISCOVER) { onSelect(Nav.DISCOVER) }
            }
        }
    }
}

@Composable
private fun RowScope.NavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                             selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.5.sp, color = tint,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** 三个主页共用的顶栏：头像 + 标题 + 右侧动作 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MbHomeTopBar(
    repo: Repository, title: String, onAvatarClick: () -> Unit, onMenuClick: () -> Unit,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector? = null, onAction: (() -> Unit)? = null
) {
    // 订阅全局资料版本：改头像后顶栏立刻跟着变
    val rev = ProfileState.rev
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(Modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val myAvatar = remember(rev) { repo.myAvatar() }
                val bmp = remember(myAvatar, rev) { com.moonbox.app.util.ImageUtil.load(myAvatar) }
                Box(Modifier.size(34.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF2B7FFF), Color(0xFF6AA8FF))))
                    .clickable(onClick = onAvatarClick), contentAlignment = Alignment.Center) {
                    if (bmp != null) androidx.compose.foundation.Image(bmp.asImageBitmap(), null,
                        Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    else Text("月", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.width(12.dp))
                Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                if (actionIcon != null && onAction != null) {
                    IconButton(onClick = onAction) {
                        Icon(actionIcon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                    }
                } else {
                    IconButton(onClick = onMenuClick) {
                        Icon(MbIcons.Menu, "菜单", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), thickness = 0.6.dp)
        }
    }
}

/** 3 秒确认（保留旧名，内部改用月匣弹窗） */
@Composable
fun ConfirmDialog3s(
    title: String, message: String, confirmText: String = "确认删除",
    onDismiss: () -> Unit, onConfirm: () -> Unit
) = MbConfirmDialog(title, message, confirmText, countdown = 3, onDismiss = onDismiss, onConfirm = onConfirm)
