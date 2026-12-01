# -*- coding: utf-8 -*-
"""月匣 v0.1.7 关系网图预览（按 RelationGraph.kt 的布局参数还原）"""
import os, math
from PIL import Image, ImageDraw, ImageFont

F = "C:/Windows/Fonts/msyh.ttc"
FB = "C:/Windows/Fonts/msyhbd.ttc"
def font(sz, bold=False):
    try: return ImageFont.truetype(FB if bold else F, sz)
    except Exception: return ImageFont.load_default()

PW, PH = 400, 780
img = Image.new("RGB", (PW, PH), (242, 243, 247))
d = ImageDraw.Draw(img)

# 顶栏
d.rectangle((0, 0, PW, 56), fill=(255, 255, 255))
d.polygon([(22, 28), (34, 20), (34, 36)], fill=(30, 34, 42))
d.text((PW / 2 - d.textlength("关系网", font=font(17, True)) / 2, 18), "关系网", font=font(17, True), fill=(30, 34, 42))
d.arc((PW - 44, 20, PW - 24, 40), 140, 400, fill=(43, 127, 255), width=2)
d.line((0, 56, PW, 56), fill=(232, 234, 238), width=1)

# 画布
side = PW - 32
cx0, cy0 = 16, 90
d.rounded_rectangle((cx0, cy0, cx0 + side, cy0 + side), 16, fill=(250, 250, 252))
cx, cy = cx0 + side / 2, cy0 + side / 2
R = side * 0.34

nodes = [("陈默", "书友"), ("阿岚", "看过同一场日出"), ("小满", "邻居"),
         ("苏晚", "互相倾诉"), ("周深", "同一个月亮")]

def circle(cx_, cy_, r, fill, outline=None, w=2):
    d.ellipse((cx_ - r, cy_ - r, cx_ + r, cy_ + r), fill=fill, outline=outline, width=w)

def label_at(mx, my, text, deg):
    f = font(10)
    if len(text) > 6: text = text[:6] + "…"
    tw = d.textlength(text, font=f)
    pad = 5
    bw, bh = tw + pad * 2, 16
    box = Image.new("RGBA", (int(bw) + 4, bh + 4), (0, 0, 0, 0))
    bd = ImageDraw.Draw(box)
    bd.rounded_rectangle((2, 2, 2 + bw, 2 + bh), 6, fill=(236, 238, 243, 255))
    bd.text((2 + pad, 2 + 3), text, font=f, fill=(110, 116, 126))
    if 90 <= deg % 360 <= 270:
        deg += 180
    rot = box.rotate(-deg, expand=True, resample=Image.BICUBIC)
    img.paste(rot, (int(mx - rot.width / 2), int(my - rot.height / 2)), rot)

for i, (name, rel) in enumerate(nodes):
    ang = math.radians(-90 + i * 360 / len(nodes))
    nx, ny = cx + R * math.cos(ang), cy + R * math.sin(ang)
    d.line((cx, cy, nx, ny), fill=(190, 205, 235), width=2)
    mx, my = (cx + nx) / 2, (cy + ny) / 2
    label_at(mx, my, rel, math.degrees(math.atan2(ny - cy, nx - cx)))

for i, (name, rel) in enumerate(nodes):
    ang = math.radians(-90 + i * 360 / len(nodes))
    nx, ny = cx + R * math.cos(ang), cy + R * math.sin(ang)
    circle(nx, ny, 26, (91, 141, 239))
    t = name[0]
    tw = d.textlength(t, font=font(17, True))
    d.text((nx - tw / 2, ny - 12), t, font=font(17, True), fill=(255, 255, 255))
    nw = d.textlength(name, font=font(11))
    d.text((nx - nw / 2, ny + 30), name, font=font(11), fill=(60, 64, 72))

# 中心节点
circle(cx, cy, 52, (43, 127, 255, 40) if False else (222, 234, 255))
circle(cx, cy, 52, None, (43, 127, 255), 2)
circle(cx, cy, 42, (43, 127, 255))
t = "林"
tw = d.textlength(t, font=font(26, True))
d.text((cx - tw / 2, cy - 18), t, font=font(26, True), fill=(255, 255, 255))
nw = d.textlength("林夕", font=font(14, True))
d.text((cx - nw / 2, cy + 60), "林夕", font=font(14, True), fill=(26, 28, 34))

d.text((PW / 2 - d.textlength("点周围头像可切换中心角色", font=font(11)) / 2, cy0 + side + 24),
       "点周围头像可切换中心角色", font=font(11), fill=(150, 156, 166))

out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "v8_relation.png")
img.save(out)
print(out, img.size)
