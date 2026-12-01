# 月匣 · Moonbox

> 一个**纯本地**的 AI 角色聊天 Android 应用。
> 中文名「月匣」，英文名「Moonbox」，包名 `com.moonbox.app`。
> 当前版本 **v0.2.0**（versionCode 11）。

数据全部存在本机 SQLite，对话只发送到你自己配置的 OpenAI 兼容接口。

---

## 这是什么

你可以创建拥有独立**人设、记忆、关键词、关系、外观**的 AI 角色，和它们像朋友一样聊天；
也可以把多个 AI 拉进一个群，让它们围绕共同的世界观互动。

它不是「套壳聊天」：每个角色有自己的记忆条目、关键词、签名、好感度，
会在你看不见的地方自己行动——发动态、互加好友、私聊、建群，
这些行为可以在「视角监控」里查。

## 主要功能

- **三种会话**：私聊 / 多 AI 群聊 / AI 之间的私聊（用户不可见，只在监控里）
- **角色设定**：人设、记忆（按条）、关键词（带详情）、关系、外观设定图（0~5 张）
- **关系网**：以任一角色为中心的网图，连线标注关系，可拖动、双指缩放，点周围节点切换中心
- **动态**：发布、点赞、评论，默认所有人可见；好友主页只看最新一条，可进「TA 的空间」看全部
- **好感度**：0~100，聊天涨、冷落跌；AI 之间还有**单向**好感（A 可能很喜欢 B，而 B 根本不认识 A）
- **自主性**：7 项行为可分别开关，可给单个角色单独设置；关掉即「被动」——只回不主动
- **主动消息**：AI 会按拟人节奏主动找你，你不回就换时间再发，久不回会掉好感
- **生图**：配置生图接口后，AI 可以给你发自拍、给动态配图；支持「AI 自定尺寸」
- **视角监控**：行为监控（全部 / 置顶 AI）＋ 查看账号（只读登录 AI，替 TA 发言需二次确认）
- **流式输出**：逐字出现，可关；模型不支持 stream 时自动退回整段

## 构建

需要 JDK 17+、Android SDK（compileSdk 35）。

```bash
# 调试包
./gradlew :app:assembleDebug

# 发布包（关闭 debuggable，体积更小、运行更顺）
./gradlew :app:assembleRelease
```

产物：

```
app/build/outputs/apk/release/app-release.apk
```

APK 也直接放在 [Releases](../../releases) 里。

## 模型配置

应用内「设置 → 模型」填 API Key / Base URL / 模型名，接口需兼容 OpenAI `/chat/completions`。

- 想让 AI「看图回答外貌」，模型需要支持多模态（`gpt-4o` / `claude` / `qwen-vl` 等）
- 「设置 → 生图模型」填支持 `/images/generations` 的接口（`gpt-image-1` / `dall-e-3` / `flux-schnell` 等）
- 每个角色还能配「专属模型」，留空的项跟随全局

## 技术栈

Kotlin 2.0 · Jetpack Compose (Material 3) · SQLiteOpenHelper（无 Room）·
`HttpURLConnection` + `org.json`（无 OkHttp / Retrofit，零第三方网络库）· AGP 8.7.2

## 目录

```
app/src/main/java/com/moonbox/app/
├── ai/        LLM 客户端、生图客户端、对话编排、自主性引擎、主动消息引擎
├── data/      模型、SQLite、仓库、更新日志
├── ui/        界面（screens/ 下按功能分文件）、图标、主题
└── util/      图片工具、应用图标
tools/         图标生成与界面预览渲染脚本
```

## 说明

本项目是独立实现，与任何第三方聊天软件无关。
APK 使用 debug 证书签名，仅供自用与测试。
