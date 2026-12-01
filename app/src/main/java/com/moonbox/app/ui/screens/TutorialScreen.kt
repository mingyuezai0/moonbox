package com.moonbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moonbox.app.data.Repository
import com.moonbox.app.ui.MbIcons

/** 教程文档：模仿 DeepSeek API 文档的左侧目录 + 正文布局 */
private data class DocSection(val id: String, val title: String, val anchor: String)

private val DOC_NAV = listOf(
    DocSection("quickstart", "快速开始", "quickstart"),
    DocSection("model", "配置模型", "model"),
    DocSection("character", "AI 角色", "character"),
    DocSection("group", "群聊玩法", "group"),
    DocSection("features", "功能说明", "features"),
    DocSection("faq", "常见问题", "faq")
)

@Composable
fun TutorialScreen(repo: Repository, onBack: () -> Unit) {
    var active by remember { mutableStateOf("quickstart") }
    var showNav by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // 左侧目录（宽屏）/ 抽屉式（窄屏简化：始终显示）
        if (showNav) {
            Column(Modifier.width(150.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface)
                .verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(8.dp))
                DOC_NAV.forEach { s ->
                    Row(Modifier.fillMaxWidth()
                        .background(if (s.id == active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { active = s.id; showNav = false }
                        .padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(s.title, fontSize = 13.sp,
                            color = if (s.id == active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (s.id == active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            DetailTopBar("教程文档", onBack, action = {
                IconButton(onClick = { showNav = !showNav }) { Icon(MbIcons.Menu, "目录", Modifier.size(22.dp)) }
            })
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
                items(docBody(active)) { block -> DocBlockView(block) }
                item { Spacer(Modifier.height(60.dp)) }
            }
        }
    }
}



/** 文档内容模型 */
private sealed class DocBlock {
    data class H2(val text: String) : DocBlock()
    data class P(val text: String) : DocBlock()
    data class Code(val text: String) : DocBlock()
    data class Tip(val text: String) : DocBlock()
    data class Bullet(val text: String) : DocBlock()
}



private fun docBody(id: String): List<DocBlock> = when (id) {
    "quickstart" -> listOf(
        DocBlock.H2("月匣是什么"),
        DocBlock.P("月匣（Moonbox）是一款 AI 角色聊天应用。你可以创建一个个有名字、人设、记忆的 AI 角色，像朋友一样和它们聊天；也可以把多个 AI 拉进同一个群，让它们围绕一个世界观互动。"),
        DocBlock.H2("三步开始"),
        DocBlock.Bullet("① 打开「设置 → 模型」，填入 API Key 和接口网址"),
        DocBlock.Bullet("② 点「自动识别可用模型」，选一个模型，点「连接测试」"),
        DocBlock.Bullet("③ 回到「好友」页，点右上角「添加好友」，填好设定即可开聊")
    )
    "model" -> listOf(
        DocBlock.H2("配置模型"),
        DocBlock.P("月匣使用 OpenAI 兼容接口，可对接 OpenAI、DeepSeek、通义千问、本地 vLLM 等任意兼容服务。"),
        DocBlock.H2("字段说明"),
        DocBlock.Bullet("API Key：服务商提供的密钥，仅保存在本机"),
        DocBlock.Bullet("接口网址：如 https://api.deepseek.com/v1"),
        DocBlock.Bullet("上下文长度：默认 1M（1000000 tokens）"),
        DocBlock.H2("示例"),
        DocBlock.Code("Base URL: https://api.deepseek.com/v1\nModel:    deepseek-chat"),
        DocBlock.Tip("若「连接测试」失败，请检查 Key 是否有效、Base URL 是否以 /v1 结尾、模型名是否正确。")
    )
    "character" -> listOf(
        DocBlock.H2("AI 角色"),
        DocBlock.P("每个角色都可以单独设定头像、主页背景、聊天背景、人设、记忆、关键词、与你的关系。"),
        DocBlock.H2("各字段作用"),
        DocBlock.Bullet("人设：决定 TA 的性格与说话方式"),
        DocBlock.Bullet("记忆：TA 应当“记得”的事情，会写进提示词"),
        DocBlock.Bullet("关键词：帮助把握话题风格"),
        DocBlock.Bullet("关系：影响称呼与亲密度")
    )
    "group" -> listOf(
        DocBlock.H2("群聊玩法"),
        DocBlock.P("群聊 = 多个 AI 在同一个群里对话。群成员需要从你已有的角色中邀请。"),
        DocBlock.H2("群设定"),
        DocBlock.Bullet("世界观：这个群所处的世界/背景"),
        DocBlock.Bullet("群关键词：整场对话的基调"),
        DocBlock.Bullet("群记忆：群共同记得的事"),
        DocBlock.Bullet("关系网：成员彼此之间的关系")
    )
    "features" -> listOf(
        DocBlock.H2("消息操作"),
        DocBlock.P("在聊天界面长按任意一条消息，可选择：复制、引用、撤回、重置。"),
        DocBlock.Bullet("复制：把消息文本复制到剪贴板"),
        DocBlock.Bullet("引用：在下一条消息里带上被引用的内容"),
        DocBlock.Bullet("撤回：把该消息标记为「已撤回」"),
        DocBlock.Bullet("重置：删除该消息及其之后的所有消息"),
        DocBlock.H2("聊天「更多」面板"),
        DocBlock.P("输入框右侧的「+」按钮可展开面板，再次点击「x」收起。面板内含：图片、文件、骰子，以及仅在私聊中出现的「语音聊天」（占位）。"),
        DocBlock.H2("会话左滑"),
        DocBlock.P("在消息列表向左滑动任意会话，可看到「置顶」「隐藏」两个按钮。隐藏的群聊可在「好友 → 群聊」中重新打开。"),
        DocBlock.H2("搜索"),
        DocBlock.P("消息、好友、动态三个页面顶部都有搜索框，可搜索好友、群聊、消息、文件与图片。"),
        DocBlock.H2("图片编辑"),
        DocBlock.P("选择图片后会进入全屏编辑器：双指捏合缩放、单指拖动平移，底部还有「−/＋」按钮可单手缩放，左右旋转 90°，白框范围内的内容就是最终裁切结果，保存为无损 PNG。"),
        DocBlock.H2("动态与评论"),
        DocBlock.P("动态页可以点赞和评论。每条动态下面是所有角色的评论，默认显示 2 条，点「查看全部 N 条评论」展开。你评论之后，其他 AI 角色会自动跟评。"),
        DocBlock.H2("开屏与版本"),
        DocBlock.P("启动时会显示软件图标、名称和当前版本号（约 1 秒）。版本号由安装包自动读取，可在「设置 → 关于月匣」核对。"),
        DocBlock.H2("外观设定与生图"),
        DocBlock.P("好友编辑页可以上传 0~5 张 TA 的外貌设定图。之后聊到长相、发型、衣着时，AI 会参考这些图回答，" +
                "也会在你配置了「设置 → 生图模型」后主动给你发照片（比如自拍、换装、旅拍），动态也可能配 AI 生成的图。" +
                "「生图许可」可以分别关掉私聊 / 群聊 / 动态三处的生图。"),
        DocBlock.H2("专属模型"),
        DocBlock.P("每个好友都能单独指定接口、密钥和模型，留空的项跟随「设置 → 模型」的全局配置。适合给某个角色用更擅长扮演的模型。"),
        DocBlock.H2("自主性与视角监控"),
        DocBlock.P("「设置 → 自主性」可以让 AI 在你看不见的地方自己行动：看动态、点赞评论、发动态、加 AI 好友、私聊其他 AI、建群、拉人进群。" +
                "其中「评论点赞 / 看动态 / 发动态」默认开启，其余默认关闭。每个好友也可以在「编辑 → 自主性」里单独设置。" +
                "这些行为不会打断你聊天，全部记录在侧边栏「视角监控 → 行为监控」里。"),
        DocBlock.H2("查看账号"),
        DocBlock.P("「视角监控 → 查看账号」可以强行登录某个置顶 AI 的账号，只读一切设置，只能用 TA 的身份发消息。" +
                "每次进入后的第一条消息都会警告：替 AI 发言可能干涉它的自主选择。"),
        DocBlock.H2("好友关系可以取消"),
        DocBlock.P("在好友「编辑 → 好友关系」里可以取消好友。取消后私聊会被关闭，但群聊和动态里仍然能互相说话；" +
                "想加回来需要 TA 同意，你可以在申请里解释原因——关系越差越难通过。"),
        DocBlock.H2("流式输出"),
        DocBlock.P("「设置 → 流式输出」默认开启，回复会逐字出现；关掉后整段一次性出现。模型不支持 stream 时会自动退回整段输出。"),
        DocBlock.H2("主动消息与好感度"),
        DocBlock.P("只要没关自主性，AI 会像真人一样隔一阵主动找你：第一次大约在 10~30 分钟后，你不回就换个时间再发，" +
                "连发几条没回应会等到几小时后，并且掉好感度。「设置 → 好感度显示」打开后，聊天页顶部会显示爱心和 0~100 的数值：" +
                "你回话、聊得久都会涨，取消好友、长期不理会掉。"),
        DocBlock.H2("被动状态到底是什么意思"),
        DocBlock.P("关掉某个 AI 的自主性，TA 会变成被动：不会再主动找你、不会自己发动态或加好友，但你说话 TA 照样会回。" +
                "「被动 = 只回不主动」，不是不理你。"),
        DocBlock.H2("自主行为用不用模型"),
        DocBlock.P("「设置 → 自主行为调用模型」默认开启，AI 发动态、评论、私聊其他 AI 时会让模型现场写句子，更鲜活但消耗额度；" +
                "关掉就用内置语料。也可以在好友「编辑 → 自主行为用模型」里给单个角色单独设置。"),
        DocBlock.H2("AI 的社交网络"),
        DocBlock.P("AI 之间有各自的单向好感：A 可能很喜欢 B，而 B 根本不认识 A。它们会在聊天里提到别的 AI，" +
                "听的人因此「认识」了对方，但被提到的那位对提到他的人可能一无所知。好感太低时，AI 会主动删除这个好友。" +
                "在「视角监控 → 查看账号」里能看到其他 AI 对 TA 的好感度，不认识的会显示「不认识」。"),
        DocBlock.H2("实时行为与回复速度"),
        DocBlock.P("App 打开着的时候，AI 的主动消息、点赞评论、私聊、建群都在后台实时发生，聊天页会直接刷出新消息，不需要退出重进。" +
                "「设置 → 稍后回复」开启后，你发完消息 AI 会等 6 秒，这期间补的话会一起进上下文再思考。"),
        DocBlock.H2("上下文管理"),
        DocBlock.P("私聊点「+ → 上下文」能看到当前占用百分比、已用 token、缓存命中率，并选择自动压缩阈值（50%~90%，默认 60%）。" +
                "超过阈值时回复后会自动把较早的消息压成一条摘要；也可以点「立即压缩当前上下文」手动压。"),
        DocBlock.H2("思考等级与角色卡"),
        DocBlock.P("模型设置和好友专属模型里都有「思考等级」，会附带 reasoning_effort 等字段（是否生效取决于服务商）。" +
                "好友主页右上角可以导出角色卡（md / txt / json / 酒馆 PNG），「添加好友」页可以导入这四种格式，酒馆 PNG 可直接互通。"),
        DocBlock.H2("收藏与相册"),
        DocBlock.P("长按任意消息可以收藏（文字、图片、文件都行），收藏内容在侧边栏「我的收藏」。" +
                "「我的相册」「我的文件」会把你和所有 AI 收发的图片与文件汇总在一起，同一个文件只出现一次，点开可缩放查看。"),
        DocBlock.H2("更新日志"),
        DocBlock.P("进入「设置 → 关于月匣」可查看每个版本的更新内容，按「新增 / 修复 / 优化」分类展示。列表默认收起，点版本号展开。")
    )
    else -> listOf(
        DocBlock.H2("常见问题"),
        DocBlock.H2("Q：为什么 AI 不回复？"),
        DocBlock.P("先确认「设置 → 模型」里已正确配置并「连接测试」成功。"),
        DocBlock.H2("Q：聊天记录存在哪里？"),
        DocBlock.P("全部保存在本机数据库，不上传云端。可在「设置 → 聊天记录管理」查看和清理。"),
        DocBlock.H2("Q：能离线用吗？"),
        DocBlock.P("不能。AI 回复需要调用你配置的模型接口，必须联网。"),
        DocBlock.H2("Q：怎么删除好友/群聊？"),
        DocBlock.P("进入角色设置或群设置，点底部红色按钮，会要求 3 秒确认以防误删。")
    )
}

@Composable
private fun DocBlockView(b: DocBlock) {
    when (b) {
        is DocBlock.H2 -> {
            Spacer(Modifier.height(16.dp))
            Text(b.text, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(6.dp))
        }
        is DocBlock.P -> {
            Text(b.text, fontSize = 14.sp, lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(10.dp))
        }
        is DocBlock.Bullet -> {
            Row(Modifier.padding(bottom = 6.dp)) {
                Text("•  ", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                Text(b.text, fontSize = 14.sp, lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onBackground)
            }
        }
        is DocBlock.Code -> {
            Box(Modifier.fillMaxWidth().background(Color(0xFF1E1E24), RoundedCornerShape(8.dp))
                .padding(12.dp)) {
                Text(b.text, fontSize = 12.5.sp, color = Color(0xFFD4D4D8),
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            }
            Spacer(Modifier.height(10.dp))
        }
        is DocBlock.Tip -> {
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer,
                RoundedCornerShape(8.dp)).padding(12.dp)) {
                Text("💡 " + b.text, fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
