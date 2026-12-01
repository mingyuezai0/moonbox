# -*- coding: utf-8 -*-
"""
月匣 v0.1.6 视觉预览（按源码布局参数还原，非截图）：
 1) 开屏界面   2) 全屏图片编辑器   3) 新弹窗 / 新下拉菜单 / 动态评论
"""
import os
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.dirname(os.path.abspath(__file__))
F = "C:/Windows/Fonts/msyh.ttc"
FB = "C:/Windows/Fonts/msyhbd.ttc"

def font(sz, bold=False):
    try:
        return ImageFont.truetype(FB if bold else F, sz)
    except Exception:
        return ImageFont.load_default()

def vgrad(w, h, stops):
    img = Image.new("RGB", (1, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        for i in range(len(stops) - 1):
            a, ca = stops[i]; b, cb = stops[i + 1]
            if a <= t <= b:
                k = (t - a) / max(1e-6, (b - a))
                c = tuple(int(ca[j] + (cb[j] - ca[j]) * k) for j in range(3))
                d.point((0, y), c)
                break
    return img.resize((w, h))

def rrect(d, box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)

def ctext(d, cx, y, text, f, fill, spacing=0):
    if spacing <= 0:
        w = d.textlength(text, font=f)
        d.text((cx - w / 2, y), text, font=f, fill=fill)
        return
    widths = [d.textlength(ch, font=f) for ch in text]
    total = sum(widths) + spacing * (len(text) - 1)
    x = cx - total / 2
    for ch, w in zip(text, widths):
        d.text((x, y), ch, font=f, fill=fill)
        x += w + spacing

PW, PH = 380, 780
GAP = 26
LABEL = 46
W = PW * 3 + GAP * 4
H = PH + LABEL + GAP

canvas = Image.new("RGB", (W, H), (232, 234, 240))
cd = ImageDraw.Draw(canvas)

def panel(i):
    x = GAP + i * (PW + GAP)
    return x, GAP

titles = ["① 开屏界面（图标+名称+版本）", "② 全屏图片编辑器（缩放/拖动/裁切）", "③ 新弹窗 / 下拉菜单 / 评论"]

# ───────────────── 面板 1：开屏 ─────────────────
x0, y0 = panel(0)
p1 = vgrad(PW, PH, [(0.0, (20, 65, 127)), (0.55, (43, 127, 255)), (1.0, (95, 155, 255))])
d = ImageDraw.Draw(p1)

logo_sz = 104
lx = (PW - logo_sz) // 2
ly = 236
# 图标底座
rrect(d, (lx, ly, lx + logo_sz, ly + logo_sz), 26, fill=(43, 127, 255))
# 上半高光
top = Image.new("RGBA", (logo_sz, logo_sz), (0, 0, 0, 0))
td = ImageDraw.Draw(top)
td.rounded_rectangle((0, 0, logo_sz, logo_sz), radius=26, fill=(255, 255, 255, 46))
top = top.crop((0, 0, logo_sz, logo_sz // 2))
p1.paste(Image.alpha_composite(p1.crop((lx, ly, lx + logo_sz, ly + logo_sz // 2)).convert("RGBA"), top).convert("RGB"), (lx, ly))
# 弯月
moon = Image.new("RGBA", (logo_sz, logo_sz), (0, 0, 0, 0))
md = ImageDraw.Draw(moon)
c = logo_sz / 2
md.ellipse((c - 28, c - 28, c + 28, c + 28), fill=(246, 236, 201, 255))
md.ellipse((c - 18, c - 32, c + 38, c + 22), fill=(0, 0, 0, 0))
p1.paste(Image.alpha_composite(p1.crop((lx, ly, lx + logo_sz, ly + logo_sz)).convert("RGBA"), moon).convert("RGB"), (lx, ly))
d = ImageDraw.Draw(p1)
# 星光
d.ellipse((lx + 74, ly + 28, lx + 78, ly + 32), fill=(255, 255, 255, 230))
d.ellipse((lx + 26, ly + 58, lx + 29, ly + 61), fill=(255, 255, 255, 150))
# 文字
ctext(d, PW / 2, ly + logo_sz + 24, "月匣", font(34, True), (255, 255, 255), 10)
ctext(d, PW / 2, ly + logo_sz + 82, "MOONBOX", font(13), (255, 255, 255, 210), 6)
ctext(d, PW / 2, PH - 88, "v0.1.6", font(14, True), (255, 255, 255))
ctext(d, PW / 2, PH - 64, "AI 角色聊天 · 数据存于本机", font(12), (235, 240, 255))
canvas.paste(p1, (x0, y0))

# ───────────────── 面板 2：图片编辑器 ─────────────────
x1, _ = panel(1)
p2 = Image.new("RGB", (PW, PH), (11, 11, 14))
d = ImageDraw.Draw(p2)
d.text((16, 18), "取消", font=font(15), fill=(201, 205, 214))
ctext(d, PW / 2, 15, "编辑图片", font(17, True), (255, 255, 255))
rrect(d, (PW - 84, 12, PW - 16, 48), 10, fill=(43, 127, 255))
ctext(d, PW - 50, 19, "完成", font(15, True), (255, 255, 255))

# 裁切框 4:3
cw = PW - 44
chh = int(cw * 3 / 4)
cx0 = (PW - cw) // 2
cy0 = 150
# 假照片（示意：晚霞）
photo = vgrad(cw, chh, [(0.0, (250, 176, 110)), (0.45, (243, 128, 108)), (1.0, (86, 68, 128))])
ph = ImageDraw.Draw(photo)
ph.ellipse((cw * 0.55, chh * 0.42, cw * 0.55 + 70, chh * 0.42 + 70), fill=(255, 233, 190))
ph.rectangle((0, chh * 0.82, cw, chh), fill=(60, 48, 82))
p2.paste(photo, (cx0, cy0))
d = ImageDraw.Draw(p2)
d.rectangle((cx0, cy0, cx0 + cw, cy0 + chh), outline=(255, 255, 255), width=2)
for i in (1, 2):
    gx = cx0 + cw * i / 3
    gy = cy0 + chh * i / 3
    d.line((gx, cy0, gx, cy0 + chh), fill=(255, 255, 255, 120), width=1)
    d.line((cx0, gy, cx0 + cw, gy), fill=(255, 255, 255, 120), width=1)

ctext(d, PW / 2, cy0 + chh + 22, "双指缩放 / 单指拖动 / 白框内即裁切结果", font(12), (138, 143, 153))

by = cy0 + chh + 62
def circle(cx, cy, r, label, fs=18):
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(28, 31, 38))
    bb = d.textbbox((0, 0), label, font=font(fs))
    d.text((cx - (bb[2] - bb[0]) / 2 - bb[0], cy - (bb[3] - bb[1]) / 2 - bb[1]), label, font=font(fs), fill=(255, 255, 255))

circle(PW / 2 - 118, by, 21, "－")
ctext(d, PW / 2 - 64, by - 10, "1.4×", font(13, True), (255, 255, 255))
circle(PW / 2 - 18, by, 21, "＋")

def rotate_icon(cx, cy, mirror=False):
    r = 9
    d.arc((cx - r, cy - r, cx + r, cy + r), start=140, end=400, fill=(255, 255, 255), width=2)
    # 箭头
    if not mirror:
        d.polygon([(cx + 8, cy - 5), (cx + 13, cy + 1), (cx + 6, cy + 3)], fill=(255, 255, 255))
    else:
        d.polygon([(cx - 8, cy - 5), (cx - 13, cy + 1), (cx - 6, cy + 3)], fill=(255, 255, 255))

rotate_icon(PW / 2 + 42, by, mirror=True)
rotate_icon(PW / 2 + 92, by)
rrect(d, (PW / 2 - 34, by + 40, PW / 2 + 34, by + 68), 14, fill=(28, 31, 38))
ctext(d, PW / 2, by + 45, "重置", font(12), (201, 205, 214))
canvas.paste(p2, (x1, y0))

# ───────────────── 面板 3：弹窗 / 菜单 / 评论 ─────────────────
x2, _ = panel(2)
p3 = Image.new("RGB", (PW, PH), (242, 243, 247))
d = ImageDraw.Draw(p3)

# 下拉菜单卡片
mx, my, mw = 178, 22, 184
mh = 168
rrect(d, (mx + 2, my + 4, mx + mw + 2, my + mh + 4), 16, fill=(214, 218, 226))
rrect(d, (mx, my, mx + mw, my + mh), 16, fill=(255, 255, 255))

def menu_item(y, label, sub, icon):
    rrect(d, (mx + 12, y, mx + 42, y + 30), 9, fill=(226, 238, 255))
    bb = d.textbbox((0, 0), icon, font=font(15, True))
    d.text((mx + 27 - (bb[2] - bb[0]) / 2 - bb[0], y + 15 - (bb[3] - bb[1]) / 2 - bb[1]),
           icon, font=font(15, True), fill=(43, 127, 255))
    d.text((mx + 52, y + 1), label, font=font(14), fill=(24, 26, 30))
    d.text((mx + 52, y + 19), sub, font=font(11), fill=(140, 146, 156))

menu_item(my + 14, "创建群聊", "把多个 AI 拉到一起", "＋")
d.line((mx + 52, my + 58, mx + mw - 12, my + 58), fill=(236, 238, 242), width=1)
menu_item(my + 66, "添加好友", "创建一个新的 AI 角色", "☺")
d.line((mx + 52, my + 110, mx + mw - 12, my + 110), fill=(236, 238, 242), width=1)
menu_item(my + 118, "搜索", "好友 / 群聊 / 消息 / 文件", "⌕")

# 评论卡片
cy = 214
rrect(d, (18, cy, PW - 18, cy + 132), 10, fill=(236, 238, 243))
d.text((28, cy + 10), "小满：", font=font(12, True), fill=(43, 127, 255))
d.text((74, cy + 10), "啊啊啊我也看到了！像一杯打翻的汽水", font=font(12), fill=(24, 26, 30))
d.text((PW - 74, cy + 10), "22:14", font=font(10), fill=(140, 146, 156))
d.text((28, cy + 32), "苏晚：", font=font(12, True), fill=(43, 127, 255))
d.text((74, cy + 32), "你最近心情不错的样子，真好", font=font(12), fill=(24, 26, 30))
d.text((PW - 74, cy + 32), "22:36", font=font(10), fill=(140, 146, 156))
d.text((28, cy + 60), "查看全部 3 条评论", font=font(12), fill=(43, 127, 255))
rrect(d, (18, cy + 88, PW - 18, cy + 88 + 34), 17, fill=(255, 255, 255))
d.text((34, cy + 98), "写评论…", font=font(12), fill=(150, 156, 166))
d.ellipse((PW - 62, cy + 92, PW - 30, cy + 124), fill=(43, 127, 255))
d.polygon([(PW - 53, cy + 100), (PW - 39, cy + 108), (PW - 53, cy + 116), (PW - 49, cy + 108)],
          fill=(255, 255, 255))

# 弹窗
dx0, dy0, dx1, dy1 = 38, 386, PW - 38, 700
rrect(d, (dx0 + 3, dy0 + 6, dx1 + 3, dy1 + 6), 20, fill=(206, 211, 221))
rrect(d, (dx0, dy0, dx1, dy1), 20, fill=(255, 255, 255))
d.text((dx0 + 22, dy0 + 20), "修改昵称", font=font(17, True), fill=(20, 22, 26))
rrect(d, (dx0 + 22, dy0 + 58, dx1 - 22, dy0 + 116), 12, outline=(140, 146, 156), width=1)
d.text((dx0 + 34, dy0 + 76), "月下客", font=font(14), fill=(20, 22, 26))
# 评论输入示意 + 按钮
rrect(d, (dx1 - 96, dy1 - 52, dx1 - 22, dy1 - 20), 12, fill=(43, 127, 255))
ctext(d, dx1 - 59, dy1 - 46, "保存", font(14, True), (255, 255, 255))
d.text((dx1 - 148, dy1 - 44), "取消", font=font(14), fill=(110, 116, 126))
canvas.paste(p3, (x2, y0))

# 说明文字
for i, t in enumerate(titles):
    x = GAP + i * (PW + GAP)
    cd.text((x + 2, y0 + PH + 14), t, font=font(15, True), fill=(40, 44, 52))

out = os.path.join(OUT, "v7_preview.png")
canvas.save(out)
print(out, canvas.size)
