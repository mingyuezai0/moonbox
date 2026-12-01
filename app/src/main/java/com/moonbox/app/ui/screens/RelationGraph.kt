package com.moonbox.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Character
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons
import com.moonbox.app.util.AvatarView
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 关系网里一个周围节点的「已排好版」快照。
 * 坐标是像素，原点在正方形画布的左上角；alpha 是入场动画的进度（0~1）。
 */
private data class GraphNode(
    val character: Character,
    val label: String,
    val x: Float,
    val y: Float,
    val alpha: Float
)

/** 关系名最多 14 个字（中文按字符算），超了才截断并加 "…"；最多显示两行 */
private const val MAX_RELATION_CHARS = 14

/** 连线上的关系文字：超过 14 个字才截断 */
private fun shortenRelation(label: String): String {
    val t = label.trim()
    if (t.isEmpty()) return ""
    return if (t.length > MAX_RELATION_CHARS) t.take(MAX_RELATION_CHARS) + "…" else t
}

/**
 * 关系网：中心角色 + 沿圆周排布的周围角色，自绘连线与关系标签。
 * 点周围头像即可把它切成新的中心，切换时有转动 / 收缩 / 淡入的过渡动画。
 */
@Composable
fun RelationGraphPage(repo: Repository, centerId: Long, onBack: () -> Unit) {
    // 「用户」在关系网里的节点 id（负数，避免和角色 id 冲突）
    val userId = -1L
    // 当前中心：默认是「用户」
    var center by remember { mutableStateOf(userId) }
    var refresh by remember { mutableStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }

    // 整张关系网的平移 / 缩放（作用于画布容器，不影响节点内部点击）
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableStateOf(1f) }

    // 「用户」这个虚拟节点
    val userChar = remember(refresh, com.moonbox.app.data.ProfileState.rev) {
        Character(
            id = userId,
            name = repo.nickname().ifBlank { "我" },
            initial = "月",
            avatarPath = repo.myAvatar(),
            signature = repo.signature()
        )
    }

    // 中心角色每次都用 repo 重新取，保证切中心后名字同步
    val centerChar = remember(center, refresh, userChar) {
        if (center == userId) userChar else repo.character(center)
    }

    // 周围节点：以用户为中心时=所有角色；以角色为中心时=相关角色 + 用户
    val neighbors: List<Pair<Character, String>> = remember(center, refresh, userChar) {
        val seen = HashSet<Long>()
        val out = ArrayList<Pair<Character, String>>()
        if (center == userId) {
            repo.characters().forEach { ch ->
                if (seen.add(ch.id)) {
                    val label = when {
                        !repo.canDmAi(ch.id) -> "已取消好友"
                        ch.relationship.isNotBlank() -> ch.relationship
                        else -> "好友"
                    }
                    out.add(ch to label)
                }
            }
        } else {
            for (e in repo.relationsOf(center)) {
                val other = if (e.aId == center) e.bId else if (e.bId == center) e.aId else center
                if (other == center) continue
                if (!seen.add(other)) continue
                val ch = repo.character(other) ?: continue
                out.add(ch to e.label)
                if (out.size >= 7) break
            }
            // 补上「用户」这条边（放在最前面）
            val me = repo.character(center)
            if (seen.add(userId)) {
                out.add(0, userChar to (me?.relationship?.ifBlank { "好友" } ?: "好友"))
            }
        }
        out.take(8)
    }

    // ── 角度动画：记录每个角色上一次的目标角度，切中心时从旧角度滑到新角度 ──
    val angleStore = remember { mutableStateMapOf<Long, Float>() }
    val count = neighbors.size
    val targets: Map<Long, Float> = remember(neighbors, count) {
        val out = HashMap<Long, Float>(count)
        neighbors.forEachIndexed { i, p ->
            out[p.first.id] = -90f + i * (360f / count.coerceAtLeast(1))
        }
        out
    }
    val starts: Map<Long, Float> = remember(center, targets) {
        targets.mapValues { (id, a) -> angleStore[id] ?: (a - 34f) }
    }

    // 0 → 1 的整段布局过渡（≥ 260ms，实测 380ms）
    val motion = remember { Animatable(1f) }
    LaunchedEffect(center, count) {
        motion.snapTo(0f)
        motion.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        // 动画结束后把目标角度存起来，下次切中心当作起点
        targets.forEach { (id, a) -> angleStore[id] = a }
    }

    // 中心头像的淡出淡入 + 轻微缩放
    var centerVisible by remember { mutableStateOf(true) }
    LaunchedEffect(center) {
        centerVisible = false
        delay(100)   // 先淡出一下，再淡入 → 切换瞬间中心头像有一次明显的呼吸
        centerVisible = true
    }
    val centerAlpha by animateFloatAsState(
        targetValue = if (centerVisible) 1f else 0.25f,
        animationSpec = tween(durationMillis = 320),
        label = "centerAlpha"
    )
    val centerScale by animateFloatAsState(
        targetValue = if (centerVisible) 1f else 0.88f,
        animationSpec = tween(durationMillis = 320),
        label = "centerScale"
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DetailTopBar("关系网", onBack, action = {
            // DetailTopBar 的 action 槽宽 56dp，两个按钮各压到 26dp 才能并排放下
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { center = userId; refresh++ },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(MbIcons.Refresh, "重置为中心角色", Modifier.size(19.dp))
                }
                IconButton(
                    onClick = { zoom = 1f; pan = Offset.Zero },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(MbIcons.Close, "复位视图", Modifier.size(19.dp))
                }
            }
        })

        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val side = minOf(maxWidth, maxHeight)
            val sidePx = with(density) { side.toPx() }.coerceAtLeast(1f)
            val centerPx = sidePx / 2f
            // 目标半径 = 画布边长 × 0.34；切换瞬间略微外扩再收回，形成"甩"过去的手感
            val radiusPx = sidePx * (0.34f + 0.10f * (1f - motion.value))

            val nodeWidth = 88.dp
            val nodeWidthPx = with(density) { nodeWidth.toPx() }
            val avatarHalfPx = with(density) { 26.dp.toPx() }   // 52dp 头像的一半

            // 标签宽度上限 112dp（两行），高度由内容决定，居中靠 onSizeChanged 实测值
            val labelMaxWidth = 112.dp

            // 算出每个周围节点此刻的坐标（角度插值 + 错峰淡入）
            val placed: List<GraphNode> = neighbors.mapIndexed { i, pair ->
                val id = pair.first.id
                val tgt = targets[id] ?: 0f
                val st = starts[id] ?: (tgt - 34f)
                var delta = tgt - st
                while (delta > 180f) delta -= 360f
                while (delta < -180f) delta += 360f
                val angle = st + delta * motion.value
                val rad = Math.toRadians(angle.toDouble())
                val x = centerPx + radiusPx * cos(rad).toFloat()
                val y = centerPx + radiusPx * sin(rad).toFloat()
                val delayRatio = (i * 0.06f).coerceAtMost(0.42f)
                val alpha = ((motion.value - delayRatio) / (1f - delayRatio)).coerceIn(0f, 1f)
                GraphNode(pair.first, pair.second, x, y, alpha)
            }

            if (neighbors.isEmpty()) {
                // 空状态：没有关系数据
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "还没有关系数据",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    MbTextButton("添加关系", primary = true) { showAdd = true }
                }
            } else {
                Box(
                    Modifier
                        .size(side)
                        // 拖动手势放在外层容器：节点自己的 clickable 在内层，单击不受影响
                        .pointerInput(sidePx) {
                            detectTransformGestures { _, panChange, zoomChange, _ ->
                                val nextZoom = (zoom * zoomChange).coerceIn(0.6f, 3f)
                                zoom = nextZoom
                                // 平移范围随缩放一起放大，避免把整张网拖出屏幕
                                val limitX = sidePx * nextZoom
                                val limitY = sidePx * nextZoom
                                pan = Offset(
                                    (pan.x + panChange.x).coerceIn(-limitX, limitX),
                                    (pan.y + panChange.y).coerceIn(-limitY, limitY)
                                )
                            }
                        }
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan.x
                            translationY = pan.y
                        }
                ) {
                    // ① 连线（中心圆心 → 周围节点圆心）
                    Canvas(Modifier.fillMaxSize()) {
                        placed.forEach { nd ->
                            drawLine(
                                color = Color(0x552B7FFF),
                                start = Offset(centerPx, centerPx),
                                end = Offset(nd.x, nd.y),
                                strokeWidth = 1.6.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // ② 连线中点上的关系标签：背景透明（不挡连线），按实测宽高居中于中点
                    placed.forEach { nd ->
                        val label = shortenRelation(nd.label)
                        if (label.isNotEmpty()) {
                            key(nd.character.id) {
                                RelationLabel(
                                    label = label,
                                    midX = (centerPx + nd.x) / 2f,
                                    midY = (centerPx + nd.y) / 2f,
                                    labelAlpha = nd.alpha,
                                    maxWidth = labelMaxWidth
                                )
                            }
                        }
                    }

                    // ③ 周围节点：头像 + 名字，点击切中心
                    placed.forEach { nd ->
                        Box(
                            Modifier
                                .offset {
                                    IntOffset(
                                        (nd.x - nodeWidthPx / 2f).roundToInt(),
                                        (nd.y - avatarHalfPx).roundToInt()
                                    )
                                }
                                .width(nodeWidth)
                                .graphicsLayer {
                                    alpha = nd.alpha
                                    val s = 0.72f + 0.28f * nd.alpha
                                    scaleX = s
                                    scaleY = s
                                }
                                .clickable { center = nd.character.id },
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AvatarView(
                                    nd.character.initial, 52, nd.character.id.toInt(),
                                    nd.character.avatarPath
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    nd.character.name,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // ④ 中心节点：和周围节点同尺寸的头像（52dp）+ 名字，无外圈
                    if (centerChar != null) {
                        Box(Modifier.align(Alignment.Center), contentAlignment = Alignment.TopCenter) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.graphicsLayer {
                                        alpha = centerAlpha
                                        scaleX = centerScale
                                        scaleY = centerScale
                                    }
                                ) {
                                    AvatarView(
                                        centerChar.initial, 52, centerChar.id.toInt(),
                                        centerChar.avatarPath
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    centerChar.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            "点周围的头像，可以切换到 TA 的关系网。",
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }

    // 添加关系弹窗（只用 MbDialog 家族）
    if (showAdd) {
        var nameInput by remember { mutableStateOf("") }
        var labelInput by remember { mutableStateOf("") }
        var err by remember { mutableStateOf("") }
        MbDialog(
            onDismiss = { showAdd = false },
            title = "添加关系",
            content = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it; err = "" },
                    label = { Text("角色名字") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    label = { Text("关系描述") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (err.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(err, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            },
            buttons = {
                MbTextButton("取消") { showAdd = false }
                MbTextButton("保存", primary = true) {
                    val query = nameInput.trim()
                    if (query.isEmpty()) {
                        err = "请输入角色名字"
                    } else {
                        // 按名字模糊匹配已有角色
                        val all = repo.characters().filter { it.id != center }
                        val hit = all.firstOrNull { it.name.trim() == query }
                            ?: all.firstOrNull { it.name.contains(query) }
                        if (hit == null) {
                            err = "没有这个角色"
                        } else if (center == userId) {
                            // 以「用户」为中心时，改的是「你与 TA 的关系」
                            repo.updateCharacter(hit.copy(
                                relationship = labelInput.trim().ifBlank { "好友" }
                            ))
                            err = ""
                            showAdd = false
                            refresh++
                        } else {
                            repo.upsertRelation(
                                center, hit.id,
                                labelInput.trim().ifBlank { "认识" }
                            )
                            err = ""
                            showAdd = false
                            refresh++
                        }
                    }
                }
            }
        )
    }
}

/**
 * 连线中点上的关系标签。
 *
 * - 外层容器透明、无边框：底下的连线可以正常穿过标签。
 * - 文字自己垫一层半透明白（深色模式半透明黑），保证压在连线上也读得清。
 * - 宽度上限 [maxWidth]（112dp），最多两行；高度随内容变化，
 *   因此用 onSizeChanged 记录「实际宽高」，再以它的 1/2 计算偏移，做到真正的居中。
 * - 没有 clickable / pointerInput，不拦截任何点击。
 */
@Composable
private fun RelationLabel(
    label: String,
    midX: Float,
    midY: Float,
    labelAlpha: Float,
    maxWidth: Dp
) {
    val dark = isSystemInDarkTheme()
    // 首帧还没量到尺寸时先透明，避免标签从左上角"蹦"到中点
    var size by remember { mutableStateOf(IntSize.Zero) }
    val shownAlpha = if (size == IntSize.Zero) 0f else labelAlpha
    Box(
        Modifier
            .offset {
                // 连线中点 - 标签实际宽高的一半 → 标签正中对齐中点
                IntOffset(
                    (midX - size.width / 2f).roundToInt(),
                    (midY - size.height / 2f).roundToInt()
                )
            }
            .onSizeChanged { size = it }
            .graphicsLayer { alpha = shownAlpha }
            .widthIn(max = maxWidth)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            softWrap = true,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .background(
                    if (dark) Color(0x33000000) else Color(0x66FFFFFF),
                    RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 5.dp, vertical = 1.5.dp)
        )
    }
}
