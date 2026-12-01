package com.moonbox.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas

/**
 * 取「和桌面图标完全一致」的应用图标位图。
 *
 * 关键点：不能对 mipmap/ic_launcher 用 painterResource 或 BitmapFactory.decodeResource ——
 * API 26+ 上这个 id 会解析成 <adaptive-icon> XML，两者都会失败或崩溃。
 * 正确做法是拿 Drawable 再 draw 到 Bitmap 上，这样自适应图标也能正确渲染
 * （系统桌面显示的就是这个 Drawable 本身，所以外观、前景/背景层、蒙版裁剪逻辑全部一致）。
 */
object AppIcon {

    /** 缓存：同一个进程内成功取到一次就不再重复解码/绘制 */
    @Volatile
    private var cached: Bitmap? = null

    /** 缓存位图的边长，用来判断请求尺寸是否与缓存一致 */
    @Volatile
    private var cachedSize: Int = 0

    /**
     * 取桌面图标的方形位图。
     *
     * @param ctx    任意 Context（内部只用 applicationContext，不会泄露 Activity）
     * @param sizePx 输出位图的边长（像素），默认 192；输出一定是 sizePx × sizePx 的正方形
     * @return 失败（资源不存在、Drawable 为 null、OOM 等）时返回 null，由调用方决定兜底
     */
    fun launcher(ctx: Context, sizePx: Int = 192): Bitmap? {
        val size = if (sizePx > 0) sizePx else 192

        // 命中缓存：尺寸一致就直接复用（自适应图标是矢量/分层绘制，重绘成本不低）
        val hit = cached
        if (hit != null && cachedSize == size && !hit.isRecycled) return hit

        return try {
            val app = ctx.applicationContext ?: ctx

            // 先取标准图标，自适应图标在这里会被解析成 AdaptiveIconDrawable
            var d = androidx.core.content.ContextCompat.getDrawable(
                app, com.moonbox.app.R.mipmap.ic_launcher
            )
            // 兜底：老设备只有圆形图标资源时也能拿到
            if (d == null) {
                d = androidx.core.content.ContextCompat.getDrawable(
                    app, com.moonbox.app.R.mipmap.ic_launcher_round
                )
            }
            if (d == null) return null

            // 固定画成正方形：自适应图标会被系统按 bounds 铺满，等比裁掉多余部分，不拉伸
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            d.setBounds(0, 0, size, size)
            d.draw(canvas)

            cached = bmp
            cachedSize = size
            bmp
        } catch (t: Throwable) {
            // 任何异常（含 OOM、资源解析失败）都只当拿不到图标，绝不崩
            null
        }
    }
}
