package com.moonbox.app.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.moonbox.app.ui.MbIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

// ─────────────────────────────────────────────────────────────
// 全屏只读文档查看器（全局复用）
//   · txt / md / json / log 等纯文本：readText → 等宽字体 + 可选中复制 + 纵向滚动
//   · pdf：系统 PdfRenderer 逐页渲染成 Bitmap，顶部翻页条
//   · docx：ZipFile 读 word/document.xml，做最小化的标签 → 文本转换
//   · doc / 其它二进制：仅提示不支持，并给「用其他应用打开」兜底
// 全程只读：不出现任何输入框 / 编辑能力。
// ─────────────────────────────────────────────────────────────

/** 纯文本一次性显示的上限：超过就只显示前 20 万字符 */
private const val MAX_TEXT_CHARS = 200_000

/** 按扩展名直接判定为纯文本的后缀（其余未知后缀会"当作文本试读"） */
private val TEXT_EXTS = setOf(
    "txt", "text", "md", "markdown", "json", "log", "csv", "tsv",
    "xml", "yaml", "yml", "ini", "cfg", "conf", "properties", "toml",
    "html", "htm", "css", "js", "ts", "kt", "java", "py", "sh", "bat", "ps1",
    "sql", "pro", "gradle", "php", "c", "h", "cpp", "go", "rs", "swift", "rb", "lua", "tex", "rtf"
)

/** 明确是二进制、不适合当文本读的后缀（直接给"暂不支持预览"） */
private val BINARY_EXTS = setOf(
    "doc", "xls", "pptx", "xlsx", "epub",
    "zip", "rar", "7z", "gz", "tar", "jar", "class", "apk", "exe", "dll", "so", "bin", "dat", "db", "sqlite",
    "mp3", "wav", "flac", "aac", "mp4", "avi", "mov", "mkv", "webm",
    "png", "jpg", "jpeg", "gif", "webp", "bmp", "ttf", "otf", "woff", "woff2"
)

/**
 * 粗判文本内容是不是其实是二进制：前 4000 字符里出现 NUL，
 * 或控制字符占比超过 5%，就当二进制处理（避免把 exe/zip 当乱码文本铺出来）
 */
private fun looksBinary(s: String): Boolean {
    val head = s.length.coerceAtMost(4000)
    if (head == 0) return false
    var control = 0
    for (i in 0 until head) {
        val c = s[i]
        if (c == '\u0000') return true
        val isControl = (c < ' ' && c != '\n' && c != '\r' && c != '\t') || c == '\u007F'
        if (isControl) control++
    }
    return control * 20 > head // >5%
}

/** 文档种类：决定走哪条解析分支 */
private enum class DocKind { Text, Pdf, Docx, Unsupported }

/** 扩展名 → 文档种类（不区分大小写） */
private fun kindOf(ext: String): DocKind = when {
    ext == "pdf" -> DocKind.Pdf
    ext == "docx" -> DocKind.Docx
    ext in TEXT_EXTS -> DocKind.Text
    ext in BINARY_EXTS -> DocKind.Unsupported
    // 未知后缀（或没有后缀）：先按文本试读，失败再降级成"不支持"——比直接拒绝更有用
    else -> DocKind.Text
}

// ─────────────────────────────────────────────────────────────
// PDF 资源持有者
//   PdfRenderer 不能多线程同时使用，所以用一个 Mutex 把渲染串行化；
//   page / renderer / pfd 的生命周期交给 DisposableEffect 统一收尾。
// ─────────────────────────────────────────────────────────────
private class PdfHandle {
    /** 同一时刻只允许一个渲染任务碰 renderer */
    val rendererLock = Mutex()

    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null

    /** 当前打开着的页对象（下一个 Page 打开前先关掉它） */
    var page: PdfRenderer.Page? = null

    /** 按 page → renderer → pfd 的顺序关闭，任一步失败都不影响后面的释放 */
    fun release() {
        runCatching { page?.close() }
        page = null
        runCatching { renderer?.close() }
        renderer = null
        runCatching { pfd?.close() }
        pfd = null
    }
}

/** path 为 null 即关闭 */
@Composable
fun DocViewerDialog(path: String?, onDismiss: () -> Unit) {
    if (path == null) return

    Dialog(
        onDismissRequest = onDismiss,
        // 去掉平台默认宽度，让内容能铺满整屏
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        DocViewerContent(path = path, onDismiss = onDismiss)
    }
}

/** 文档查看器主体：顶栏 + 内容区（加载中 / 错误 / 正文 / PDF / 不支持） */
@Composable
private fun DocViewerContent(path: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current

    // 扩展名 / 文件名只跟 path 有关，缓存住避免每次重组都算
    val ext = remember(path) { path.substringAfterLast('.', "").lowercase(Locale.ROOT) }
    val fileName = remember(path) { path.substringAfterLast('/') }
    val kind = remember(path) { kindOf(ext) }

    // PDF 的 renderer / pfd / page 放在一个 remember 出来的单例里
    val pdf = remember(path) { PdfHandle() }

    // 解析状态：解析中 → 结果 / 错误提示
    var loading by remember(path) { mutableStateOf(true) }
    var textBody by remember(path) { mutableStateOf("") }
    var truncated by remember(path) { mutableStateOf(false) }
    var notice by remember(path) { mutableStateOf<String?>(null) }

    // PDF 状态：总页数 / 当前页（0 基）/ 当前页位图
    var pageCount by remember(path) { mutableStateOf(0) }
    var pageIndex by remember(path) { mutableStateOf(0) }
    // 位图用显式 MutableState，方便在 DisposableEffect 里拿到"最后一帧"做回收
    val bitmapState: MutableState<Bitmap?> = remember(path) { mutableStateOf(null) }

    // ① 解析：整体离开主线程，标题栏立刻可用，内容区显示进度圈
    LaunchedEffect(path) {
        loading = true
        notice = null
        textBody = ""
        truncated = false
        pageCount = 0
        pageIndex = 0
        bitmapState.value = null

        var parsedText: String? = null
        var parsedTruncated = false
        var parsedPages = 0
        var failure: String? = null

        withContext(Dispatchers.IO) {
            try {
                when (kind) {
                    DocKind.Text -> {
                        val file = File(path)
                        // 纯文本：常规大小一次读完；超过 4×上限的文件限量读，避免把内存打爆
                        val raw = if (file.length() > 4L * MAX_TEXT_CHARS) {
                            file.inputStream().use { ins ->
                                val buf = ByteArray(4 * MAX_TEXT_CHARS)
                                var read = 0
                                while (read < buf.size) {
                                    val n = ins.read(buf, read, buf.size - read)
                                    if (n <= 0) break
                                    read += n
                                }
                                String(buf, 0, read, Charsets.UTF_8)
                            }
                        } else {
                            file.readText()
                        }
                        // 未知后缀的文件先当文本试读：出现 NUL / 大量控制字符就判定成二进制
                        if (ext !in TEXT_EXTS && looksBinary(raw)) {
                            failure = "暂不支持预览该格式"
                        } else if (raw.length > MAX_TEXT_CHARS) {
                            parsedText = raw.substring(0, MAX_TEXT_CHARS)
                            parsedTruncated = true
                        } else {
                            parsedText = raw
                        }
                    }

                    DocKind.Pdf -> {
                        // PDF：ParcelFileDescriptor → PdfRenderer，只做"打开"，渲染交给内容区
                        val descriptor =
                            ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
                        val renderer = PdfRenderer(descriptor)
                        pdf.pfd = descriptor
                        pdf.renderer = renderer
                        parsedPages = renderer.pageCount
                        if (parsedPages <= 0) failure = "无法打开该 PDF"
                    }

                    DocKind.Docx -> parsedText = parseDocx(File(path))

                    DocKind.Unsupported -> failure = "暂不支持预览该格式"
                }
            } catch (t: Throwable) {
                // 加密 PDF、损坏 zip、无权限、文件不存在……统一在这里降级成提示文案
                failure = when (kind) {
                    DocKind.Pdf -> "无法打开该 PDF"
                    DocKind.Docx -> "无法解析该 Word 文档"
                    DocKind.Text -> "无法读取该文件"
                    DocKind.Unsupported -> "暂不支持预览该格式"
                }
            }
        }

        textBody = parsedText ?: ""
        truncated = parsedTruncated
        pageCount = parsedPages
        notice = failure
        loading = false
    }

    // ② 离开时释放：先回收 Bitmap，再按 page → renderer → pfd 关闭（避免内存泄漏 / 原生句柄泄漏）
    DisposableEffect(pdf) {
        onDispose {
            val bmp = bitmapState.value
            if (bmp != null && !bmp.isRecycled) runCatching { bmp.recycle() }
            bitmapState.value = null
            pdf.release()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // ── 顶栏：← 关闭 / 文件名 / 用其他应用打开 ──
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = MbIcons.ArrowBack,
                    contentDescription = "关闭",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "关闭",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = fileName,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            // 兜底按钮：所有格式都显示
            DocSmallButton(text = "用其他应用打开") { openWithOtherApp(ctx, path) }
        }

        // ── 内容区 ──
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }

            // PDF 当前页渲染：只有 PDF、有页、有可用宽度时才跑；
            // pageIndex / 宽度变化都会重渲；改状态 → 新的 LaunchedEffect 会取消上一帧并对齐最新页
            LaunchedEffect(kind, loading, pageCount, pageIndex, widthPx) {
                if (kind != DocKind.Pdf || loading || pageCount <= 0 || widthPx <= 0) return@LaunchedEffect
                val bmp = renderPdfPage(pdf, pageIndex, widthPx)
                if (bmp == null) {
                    notice = "无法打开该 PDF"
                } else {
                    // 旧位图不在这里 recycle（可能还挂在上一帧的绘制快照上），交给 GC；
                    // 当前位图在 DisposableEffect 里统一回收
                    bitmapState.value = bmp
                }
            }

            when {
                loading -> CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary
                )

                notice != null -> DocNotice(
                    message = notice.orEmpty(),
                    onOpenExternal = { openWithOtherApp(ctx, path) }
                )

                kind == DocKind.Pdf -> PdfBody(
                    pageCount = pageCount,
                    pageIndex = pageIndex,
                    bitmap = bitmapState.value,
                    onPrev = { if (pageIndex > 0) pageIndex -= 1 },
                    onNext = { if (pageIndex < pageCount - 1) pageIndex += 1 }
                )

                else -> TextBody(content = textBody, truncated = truncated)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// 纯文本正文：等宽字体、13sp / 20sp 行高、可选中复制、纵向滚动
// ─────────────────────────────────────────────────────────────
@Composable
private fun TextBody(content: String, truncated: Boolean) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp)
    ) {
        if (truncated) {
            Text(
                text = "（文件较大，仅显示前 20 万字符）",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }

        if (content.isEmpty()) {
            Text(
                text = "（文件为空）",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            SelectionContainer {
                Text(
                    text = content,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// PDF 正文：顶部翻页条 + 位图（长页可纵向滚动）
// ─────────────────────────────────────────────────────────────
@Composable
private fun PdfBody(
    pageCount: Int,
    pageIndex: Int,
    bitmap: Bitmap?,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        // 翻页条：左「上一页」/ 中「第 x / n 页」/ 右「下一页」
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DocSmallButton(text = "上一页", enabled = pageIndex > 0, onClick = onPrev)
            Text(
                text = "第 ${pageIndex + 1} / $pageCount 页",
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            DocSmallButton(text = "下一页", enabled = pageIndex < pageCount - 1, onClick = onNext)
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val bmp = bitmap
            if (bmp == null || bmp.isRecycled) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(30.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.FillWidth
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// 错误 / 不支持提示：一句文案 + 兜底按钮
// ─────────────────────────────────────────────────────────────
@Composable
private fun DocNotice(message: String, onOpenExternal: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Text(
            text = message,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        DocSmallButton(text = "用其他应用打开", onClick = onOpenExternal, primary = true)
    }
}

/** 查看器内部统一小按钮（实心 / 描边两种，禁用态置灰） */
@Composable
private fun DocSmallButton(
    text: String,
    enabled: Boolean = true,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        primary && enabled -> MaterialTheme.colorScheme.primary
        primary -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.outline
        primary -> Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

// ─────────────────────────────────────────────────────────────
// PDF 单页渲染（IO + Mutex 串行化）
//   宽度按屏幕宽，高度按 page.width / page.height 等比换算
// ─────────────────────────────────────────────────────────────
private suspend fun renderPdfPage(handle: PdfHandle, index: Int, targetWidthPx: Int): Bitmap? =
    // PdfRenderer 不是线程安全的：用 Mutex 保证同一时刻只有一个渲染任务在用它
    handle.rendererLock.withLock {
        withContext(Dispatchers.IO) {
            try {
                val renderer = handle.renderer ?: return@withContext null
                val safeIndex = index.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))

                // 先关上一页，同一时刻只允许一个 Page 处于打开状态
                runCatching { handle.page?.close() }
                handle.page = null

                val page = renderer.openPage(safeIndex)
                handle.page = page

                val w = targetWidthPx.coerceAtLeast(1)
                val h = (w.toFloat() * page.height.toFloat() / page.width.toFloat())
                    .toInt()
                    .coerceAtLeast(1)

                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                // PdfRenderer 不画背景：先铺白底，避免透明区域在深色主题下变黑
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            } catch (t: Throwable) {
                // 加密 PDF / 页数据损坏 / OOM：返回 null，由调用方显示"无法打开该 PDF"
                null
            }
        }
    }

// ─────────────────────────────────────────────────────────────
// docx 解析：ZipFile 读 word/document.xml → 去标签，保留段落与文字
//   <w:p>  → 换行（段落）
//   <w:t>  → 保留内部文字（并反转义）
//   <w:br> → 换行；<w:tab> → 制表符；<w:tc> 结束 → 制表符（表格单元格分隔）
//   其它标签一律丢弃
// ─────────────────────────────────────────────────────────────
private fun parseDocx(file: File): String {
    ZipFile(file).use { zip ->
        val entry = zip.getEntry("word/document.xml")
            ?: throw IllegalStateException("不是有效的 docx：缺少 word/document.xml")
        val xml = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val text = docxXmlToText(xml)
        // 一个字符都抽不出来时按解析失败处理，让界面走"无法解析该 Word 文档"
        if (text.isBlank()) throw IllegalStateException("docx 正文为空")
        return text
    }
}

/** 极简 docx XML → 纯文本（不引入任何 XML 库，手写扫描标签） */
private fun docxXmlToText(xml: String): String {
    val out = StringBuilder(xml.length / 4)
    var i = 0
    var inText = false // 是否处于 <w:t> 内部

    while (i < xml.length) {
        val ch = xml[i]
        if (ch == '<') {
            val end = xml.indexOf('>', i)
            if (end < 0) break
            val raw = xml.substring(i + 1, end).trim()
            val closing = raw.startsWith("/")
            // 取标签名：去掉 "/"、属性、自闭合的 "/"
            val name = raw.removePrefix("/").substringBefore(' ').substringBefore('/').trim()
            val selfClosing = raw.endsWith("/")

            when (name) {
                "w:t" -> inText = !closing && !selfClosing
                "w:br" -> out.append('\n')
                "w:tab" -> out.append('\t')
                "w:p" -> if (closing) out.append('\n')
                "w:tc" -> if (closing) out.append('\t')
            }
            if (closing && name == "w:t") inText = false

            i = end + 1
        } else {
            // 文本节点：只有落在 <w:t> 里才收（<w:instrText> 等一律丢弃）
            var next = xml.indexOf('<', i)
            if (next < 0) next = xml.length
            if (inText) out.append(unescapeXml(xml.substring(i, next)))
            i = next
        }
    }

    // 连续空段落压缩成一行空行，整体去掉首尾空白
    return out.toString()
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

/** XML 实体反转义（顺序：先还原子实体，最后 &amp;，否则 &amp;lt; 会被错误还原） */
private fun unescapeXml(s: String): String {
    if (s.indexOf('&') < 0) return s
    return s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}

// ─────────────────────────────────────────────────────────────
// 兜底：交给系统里能打开该文件的应用
//   authority 固定为 "<packageName>.fileprovider"（即 com.moonbox.app.fileprovider），
//   对应 AndroidManifest 中 FileProvider 的 android:authorities。
// ─────────────────────────────────────────────────────────────
private fun openWithOtherApp(ctx: Context, path: String) {
    val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
    try {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", File(path))
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(i, "用其他应用打开")
        // 非 Activity 上下文（如 Application）启动外部 Activity 需要 NEW_TASK
        if (ctx !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(chooser)
    } catch (e: ActivityNotFoundException) {
        toast(ctx, "没有可以打开该文件的应用")
    } catch (e: Exception) {
        // FileProvider 未注册 / 路径不在共享目录 / Activity 已销毁，都走同一句兜底提示
        toast(ctx, "没有可以打开该文件的应用")
    }
}

/** Toast 包一层，避免在极端时机（Activity 已销毁）抛异常打断点击流程 */
private fun toast(ctx: Context, message: String) {
    runCatching { Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show() }
}
