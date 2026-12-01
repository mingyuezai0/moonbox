# -*- coding: utf-8 -*-
"""月匣 UI 设计稿渲染：严格按 MainActivity/各 Screen 的真实布局参数绘制。"""
import os, sys, math
sys.stdout.reconfigure(encoding='utf-8')
from PIL import Image, ImageDraw, ImageFont, ImageFilter

OUT = r'D:\deepseek project\Q-Like\Moonbox\tools'
W, H = 420, 900
SCALE = 2  # 2x

FONT = r'C:\Windows\Fonts\msyh.ttc'
FONT_B = r'C:\Windows\Fonts\msyhbd.ttc'
def f(size, bold=False):
    return ImageFont.truetype(FONT_B if bold else FONT, int(size * SCALE))

# 主题（Light）
BG = (247, 248, 251)
SURFACE = (255, 255, 255)
ON_BG = (27, 28, 34)
ON_SURF_VAR = (92, 96, 112)
PRIMARY = (46, 53, 99)
PRIMARY_CONT = (227, 230, 245)
SECONDARY = (59, 124, 140)
OUTLINE = (211, 214, 224)
ERR = (186, 26, 26)
MOON_CREAM = (245, 237, 211)
DEEP = (35, 39, 82)
CYAN_DEEP = (27, 59, 74)
AVATARS = [(108,123,168),(127,166,160),(176,138,138),(138,136,184),(143,168,118),(179,154,110)]

def px(v): return int(v * SCALE)

def base():
    img = Image.new('RGB', (px(W), px(H)), BG)
    return img, ImageDraw.Draw(img)

def rounded(d, box, r, fill=None, outline=None, width=1):
    d.rounded_rectangle([px(box[0]), px(box[1]), px(box[2]), px(box[3])], radius=px(r),
                        fill=fill, outline=outline, width=px(width))

def text(d, xy, s, size, color=ON_BG, bold=False, anchor='la'):
    d.text((px(xy[0]), px(xy[1])), s, font=f(size, bold), fill=color, anchor=anchor)

def circle_avatar(img, cx, cy, r, color, label):
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([px(cx-r), px(cy-r), px(cx+r), px(cy+r)], radius=px(r*0.32), fill=color)
    d.text((px(cx), px(cy)), label, font=f(r*0.85, True), fill=(255,255,255), anchor='mm')

def status_bar(d):
    text(d, (18, 12), "9:41", 12, ON_BG, True)
    # 信号/wifi/电池 简画
    x = W - 68
    for i in range(4):
        h = 3 + i * 2
        d.rectangle([px(x+i*5), px(20-h), px(x+i*5+3), px(20)], fill=ON_BG)
    d.arc([px(x+26), px(14), px(x+38), px(24)], 200, 340, fill=ON_BG, width=px(1.2))
    d.rounded_rectangle([px(W-26), px(14), px(W-12), px(23)], radius=px(2), outline=ON_BG, width=px(1))
    d.rectangle([px(W-24), px(16), px(W-16), px(21)], fill=ON_BG)

def bottom_nav(d, active=0):
    top = H - 64
    d.rectangle([0, px(top), px(W), px(H)], fill=SURFACE)
    d.line([0, px(top), px(W), px(top)], fill=OUTLINE, width=px(1))
    labels = ["消息", "动态", "联系人"]
    for i, lb in enumerate(labels):
        cx = W * (1 + 2*i) / 6
        col = PRIMARY if i == active else ON_SURF_VAR
        # 图标简化
        cy = top + 20
        if i == 0:
            d.rounded_rectangle([px(cx-9), px(cy-8), px(cx+9), px(cy+5)], radius=px(3), outline=col, width=px(1.6))
        elif i == 1:
            d.ellipse([px(cx-9), px(cy-9), px(cx+9), px(cy+9)], outline=col, width=px(1.6))
            d.polygon([px(cx),px(cy-4),px(cx+4),px(cy),px(cx),px(cy+4),px(cx-4),px(cy)], outline=col)
        else:
            d.ellipse([px(cx-5), px(cy-9), px(cx+3), px(cy-1)], outline=col, width=px(1.5))
            d.arc([px(cx-9), px(cy-1), px(cx+3), px(cy+9)], 180, 360, fill=col, width=px(1.5))
            d.ellipse([px(cx+2), px(cy-8), px(cx+8), px(cy-2)], outline=col, width=px(1.4))
        text(d, (cx, top+36), lb, 10.5, col, i == active, anchor='ma')

def top_bar(d, title):
    text(d, (18, 52), title, 21, ON_BG, True)
    # 左上角头像/菜单
    d.rounded_rectangle([px(14), px(50), px(20), px(56)], radius=px(1), fill=ON_BG)  # placeholder replaced below
    ImageDraw.Draw(IMG_CUR).rectangle([px(14), px(50), px(20), px(56)], fill=BG)

def menu_icon(d, x, y):
    for i in range(3):
        d.line([px(x), px(y+i*5), px(x+20), px(y+i*5)], fill=ON_BG, width=px(1.8))

# ---------- 1. 消息列表 ----------
def screen_messages():
    global IMG_CUR
    img, d = base(); IMG_CUR = img
    status_bar(d)
    text(d, (18, 52), "消息", 21, ON_BG, True)
    menu_icon(d, 18, 96)
    # 右侧列表从顶栏下开始
    y = 120
    convs = [("林夕","林","晚点一起看月亮吗？","21:42",2,1,(108,123,168)),
             ("阿岚","阿","收到，明天见","20:15",0,0,(127,166,160)),
             ("小满","小","[图片]","18:03",1,0,(176,138,138)),
             ("书友会","书","这周的共读选《寂静的春天》","昨天",0,0,(138,136,184)),
             ("陈默","陈","文件已收到，谢谢","昨天",0,0,(143,168,118)),
             ("摄影同好","摄","周末去拍日出吗","周一",3,0,(179,154,110))]
    for name, ini, last, tm, unread, pin, col in convs:
        circle_avatar(img, 43, y+25, 25, col, ini)
        d = ImageDraw.Draw(img)
        if unread:
            d.ellipse([px(58), px(y+2), px(76), px(y+20)], fill=ERR)
            d.text((px(67), px(y+11)), str(unread), font=f(9, True), fill=(255,255,255), anchor='mm')
        text(d, (82, y+12), name, 15.5, ON_BG, True)
        text(d, (W-18, y+14), tm, 10.5, ON_SURF_VAR, anchor='ra')
        text(d, (82, y+34), last, 12.5, ON_SURF_VAR)
        d.line([px(82), px(y+58), px(W), px(y+58)], fill=(236,238,243), width=px(1))
        y += 62
    bottom_nav(d, 0)
    img.save(os.path.join(OUT, 'ui_messages.png'))

# ---------- 2. 侧边栏 ----------
def screen_drawer():
    global IMG_CUR
    img, d = base(); IMG_CUR = img
    # 遮罩
    # 抽屉宽 78%
    dw = 300
    d.rectangle([px(dw), 0, px(W), px(H)], fill=(0,0,0))
    # 抽屉面板
    d.rectangle([0, 0, px(dw), px(H)], fill=SURFACE)
    # 顶部渐变区
    grad = Image.new('RGB', (px(dw), px(150)))
    gd = ImageDraw.Draw(grad)
    c1, c2 = DEEP, CYAN_DEEP
    for x in range(px(dw)):
        t = x / px(dw)
        col = tuple(int(c1[i]+(c2[i]-c1[i])*t) for i in range(3))
        gd.line([(x,0),(x,px(150))], fill=col)
    img.paste(grad, (0,0))
    d = ImageDraw.Draw(img)
    status_bar(d)
    # 头像圆
    d.ellipse([px(20), px(44), px(76), px(100)], fill=MOON_CREAM)
    d.text((px(48), px(72)), "月", font=f(20, True), fill=DEEP, anchor='mm')
    text(d, (86, 50), "月下客", 16, (255,255,255), True)
    text(d, (86, 74), "月色与雪色之间，你是第三种绝色。", 10.5, (210,214,235))
    # 菜单项
    items = [("账号",'person'),("相册",'photo'),("收藏",'star'),("文件",'folder'),("设置",'gear')]
    y = 165
    for label, ic in items:
        # 图标
        ix, iy = 38, y+16
        cc = ON_SURF_VAR
        if ic=='person':
            d.ellipse([px(ix-7),px(iy-10),px(ix+3),px(iy)], outline=cc, width=px(1.6))
            d.arc([px(ix-10),px(iy-1),px(ix+6),px(iy+12)], 180, 360, fill=cc, width=px(1.6))
        elif ic=='photo':
            d.rounded_rectangle([px(ix-9),px(iy-8),px(ix+9),px(iy+8)], radius=px(2), outline=cc, width=px(1.6))
            d.line([px(ix-9),px(iy+5),px(ix-3),px(iy-1),px(ix+2),px(iy+4),px(ix+9),px(iy-1)], fill=cc, width=px(1.5))
        elif ic=='star':
            pts=[]
            for k in range(10):
                ang = -90 + k*36
                rr = 9 if k%2==0 else 4
                pts.append((px(ix+rr*math.cos(math.radians(ang))), px(iy+rr*math.sin(math.radians(ang)))))
            d.polygon(pts, outline=cc, width=px(1.5))
        elif ic=='folder':
            d.rounded_rectangle([px(ix-10),px(iy-6),px(ix+10),px(iy+8)], radius=px(2), outline=cc, width=px(1.6))
            d.line([px(ix-10),px(iy-6),px(ix-4),px(iy-6),px(ix-2),px(iy-8)], fill=cc, width=px(1.5))
        elif ic=='gear':
            d.ellipse([px(ix-4),px(iy-4),px(ix+4),px(iy+4)], outline=cc, width=px(1.6))
            for k in range(8):
                ang=math.radians(k*45)
                d.line([px(ix+6*math.cos(ang)),px(iy+6*math.sin(ang)),px(ix+9*math.cos(ang)),px(iy+9*math.sin(ang))], fill=cc, width=px(1.6))
        text(d, (62, y+8), label, 14.5, ON_BG)
        y += 50
    d.line([px(20), px(y+4), px(dw-20), px(y+4)], fill=(220,223,230), width=px(1))
    # 夜间切换
    y += 14
    d.arc([px(30), px(y+8), px(44), px(y+24)], 60, 300, fill=ON_SURF_VAR, width=px(1.6))
    text(d, (62, y+8), "切换到夜间", 14.5, ON_BG)
    # 底部版本
    text(d, (20, H-40), "月匣 · Moonbox  v0.1.0", 10.5, ON_SURF_VAR)
    img.save(os.path.join(OUT, 'ui_drawer.png'))

# ---------- 3. 动态（仅空间动态） ----------
def screen_discover():
    global IMG_CUR
    img, d = base(); IMG_CUR = img
    status_bar(d)
    text(d, (18, 52), "动态", 21, ON_BG, True)
    menu_icon(d, 18, 96)
    # 头部横幅
    banty = 118
    grad = Image.new('RGB', (px(W), px(54)))
    gd = ImageDraw.Draw(grad)
    for x in range(px(W)):
        t = x/px(W)
        col = tuple(int(DEEP[i]+(CYAN_DEEP[i]-DEEP[i])*t) for i in range(3))
        gd.line([(x,0),(x,px(54))], fill=col)
    img.paste(grad, (0, px(banty)))
    d = ImageDraw.Draw(img)
    d.ellipse([px(20), px(banty+17), px(38), px(banty+35)], outline=MOON_CREAM, width=px(1.6))
    d.polygon([px(29),px(banty+22),px(33),px(banty+26),px(29),px(banty+31),px(25),px(banty+26)], fill=MOON_CREAM)
    text(d, (48, banty+16), "空间动态", 16, (255,255,255), True)
    y = banty + 68
    moments = [("林夕","林","今天的晚霞把整片天都染成了橘子汽水的颜色。","22:10",12,3,(108,123,168)),
               ("小满","小","把阳台的薄荷救活了，绿油油一小盆。","19:40",8,1,(176,138,138)),
               ("陈默","陈","读完《寂静的春天》，很久说不出话。","昨天",25,6,(143,168,118))]
    for au, ini, ct, tm, lk, cm, col in moments:
        circle_avatar(img, 40, y+18, 20, col, ini)
        d = ImageDraw.Draw(img)
        text(d, (68, y+6), au, 14, ON_BG, True)
        text(d, (68, y+26), tm, 10.5, ON_SURF_VAR)
        # 正文换行
        text(d, (18, y+50), ct[:16], 13.5, ON_BG)
        if len(ct)>16: text(d, (18, y+70), ct[16:], 13.5, ON_BG)
        text(d, (18, y+96), f"赞 {lk}    评论 {cm}", 11.5, ON_SURF_VAR)
        d.line([0, px(y+120), px(W), px(y+120)], fill=(236,238,243), width=px(1))
        y += 128
    bottom_nav(d, 1)
    img.save(os.path.join(OUT, 'ui_discover.png'))

# ---------- 4. 联系人 ----------
def screen_contacts():
    global IMG_CUR
    img, d = base(); IMG_CUR = img
    status_bar(d)
    text(d, (18, 52), "联系人", 21, ON_BG, True)
    menu_icon(d, 18, 96)
    y = 120
    cons = [("阿岚","阿","山野与风",(127,166,160)),
            ("陈默","陈","读书、写字",(143,168,118)),
            ("林夕","林","晚风和你",(108,123,168)),
            ("摄影同好","摄","光影收藏家",(179,154,110)),
            ("书友会","书","一起读完这世界",(138,136,184)),
            ("苏晚","苏","愿你被世界温柔以待",(176,138,138)),
            ("小满","小","热爱可抵岁月长",(176,138,138)),
            ("周深","周","",(170,170,190))]
    for name, ini, sig, col in cons:
        circle_avatar(img, 40, y+22, 22, col, ini)
        d = ImageDraw.Draw(img)
        text(d, (74, y+10), name, 14.5, ON_BG, True)
        if sig: text(d, (74, y+30), sig, 11.5, ON_SURF_VAR)
        d.line([px(74), px(y+52), px(W), px(y+52)], fill=(236,238,243), width=px(1))
        y += 56
    bottom_nav(d, 2)
    img.save(os.path.join(OUT, 'ui_contacts.png'))

# ---------- 5. 聊天 ----------
def screen_chat():
    global IMG_CUR
    img, d = base(); IMG_CUR = img
    status_bar(d)
    # 顶栏 返回 + 名字
    d.line([px(20),px(62),px(34),px(54)], fill=ON_BG, width=px(1.8))
    d.line([px(20),px(62),px(34),px(70)], fill=ON_BG, width=px(1.8))
    text(d, (W/2, 54), "林夕", 16, ON_BG, True, anchor='ma')
    d.line([0, px(86), px(W), px(86)], fill=(236,238,243), width=px(1))
    y = 104
    msgs = [(False,"在吗？","21:30"),(True,"在的，怎么了","21:31"),(False,"今晚月亮特别圆","21:35"),
            (True,"我看看窗外","21:36"),(False,"晚点一起看月亮吗？","21:42")]
    for me, t, tm in msgs:
        tw = min(len(t)*13.5, 260)
        if me:
            x2 = W-18; x1 = x2 - tw - 24
            rounded(d, (x1, y, x2, y+34), 16, fill=PRIMARY_CONT)
            text(d, (x1+12, y+9), t, 13.5, ON_BG)
            text(d, (x2, y+37), tm, 9.5, ON_SURF_VAR, anchor='ra')
        else:
            x1 = 18; x2 = x1 + tw + 24
            rounded(d, (x1, y, x2, y+34), 16, fill=(238,240,245))
            text(d, (x1+12, y+9), t, 13.5, ON_BG)
            text(d, (x1, y+37), tm, 9.5, ON_SURF_VAR)
        y += 54
    # 输入栏
    iy = H-56
    d.rectangle([0, px(iy), px(W), px(H)], fill=SURFACE)
    rounded(d, (14, iy+11, W-64, iy+45), 22, fill=(245,246,250), outline=OUTLINE, width=1)
    text(d, (28, iy+22), "发消息…", 13, (150,153,165))
    d.ellipse([px(W-50), px(iy+13), px(W-18), px(iy+45)], fill=PRIMARY)
    d.polygon([px(W-40),px(iy+29),px(W-26),px(iy+22),px(W-31),px(iy+36)], fill=(255,255,255))
    img.save(os.path.join(OUT, 'ui_chat.png'))

print("渲染中...")
screen_messages()
screen_drawer()
screen_discover()
screen_contacts()
screen_chat()
print("完成：ui_messages / ui_drawer / ui_discover / ui_contacts / ui_chat")
