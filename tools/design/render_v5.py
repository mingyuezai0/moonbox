# -*- coding: utf-8 -*-
"""月匣 v0.1.4 设计稿：长按消息菜单、更多面板、关于页更新日志、统一弹窗、角色主页精简。"""
import os, sys, math
sys.stdout.reconfigure(encoding='utf-8')
from PIL import Image, ImageDraw, ImageFont
OUT = r'D:\deepseek project\Q-Like\Moonbox\tools'
W, H = 420, 900; S = 2
FB = r'C:\Windows\Fonts\msyhbd.ttc'; FR = r'C:\Windows\Fonts\msyh.ttc'
def f(sz, b=False): return ImageFont.truetype(FB if b else FR, int(sz*S))
def px(v): return int(v*S)
BLUE=(43,127,255); BLUE_C=(227,238,255); BG=(242,243,247); SURF=(255,255,255)
ON=(24,24,27); ONV=(138,143,153); DIV=(230,232,238); RED=(255,77,79)
def base(): im=Image.new('RGB',(px(W),px(H)),BG); return im, ImageDraw.Draw(im)
def rr(d,box,r,fill=None,outline=None,w=1):
    d.rounded_rectangle([px(box[0]),px(box[1]),px(box[2]),px(box[3])],radius=px(r),fill=fill,outline=outline,width=px(w))
def tx(d,xy,s,sz,c=ON,b=False,anchor='la'): d.text((px(xy[0]),px(xy[1])),s,font=f(sz,b),fill=c,anchor=anchor)
def av(im,cx,cy,r,col,lab,round_=True):
    d=ImageDraw.Draw(im)
    if round_: d.ellipse([px(cx-r),px(cy-r),px(cx+r),px(cy+r)],fill=col)
    else: d.rounded_rectangle([px(cx-r),px(cy-r),px(cx+r),px(cy+r)],radius=px(r*0.3),fill=col)
    d.text((px(cx),px(cy)),lab[:1],font=f(r*0.8,True),fill=(255,255,255),anchor='mm')
def status(d,dark=False):
    c=(232,232,236) if dark else ON
    tx(d,(18,11),"9:41",12,c,True); x=W-66
    for i in range(4): d.rectangle([px(x+i*5),px(19-(3+i*2)),px(x+i*5+3),px(19)],fill=c)
    d.rounded_rectangle([px(W-26),px(12),px(W-12),px(21)],radius=px(2),outline=c,width=px(1))
def dim(d): d.rectangle([0,0,px(W),px(H)],fill=(0,0,0))

# 1 长按消息操作
def s_longpress():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"林夕",16.5,ON,True,anchor='ma'); d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    y=100
    av(im,30,y+18,19,(91,141,239),"林"); d=ImageDraw.Draw(im)
    rr(d,(54,y,230,y+38),14,fill=SURF); tx(d,(66,y+10),"今晚月亮特别圆",14,ON)
    # 遮罩
    d.rectangle([0,px(150),px(W),px(H)],fill=(0,0,0,0))  # 无alpha模拟，直接画弹窗
    # 弹窗
    dy=380
    rr(d,(22,dy,W-22,dy+180),18,fill=SURF)
    # 四个操作
    ops=[("复制","⧉"),("引用","❝"),("撤回","↶"),("重置","⟳")]
    for i,(lb,ic) in enumerate(ops):
        cx=W/8+i*W/4
        rr(d,(cx-23,dy+26,cx+23,dy+72),12,fill=(238,240,245))
        d.text((px(cx),px(dy+49)),ic,font=f(22),fill=BLUE,anchor='mm')
        tx(d,(cx,dy+82),lb,11.5,ONV,anchor='ma')
    d.line([px(22),px(dy+110),px(W-22),px(dy+110)],fill=DIV,width=px(0.6))
    tx(d,(W/2,dy+130),"取消",15,ONV,anchor='ma')
    im.save(os.path.join(OUT,'v5_longpress.png'))

# 2 更多面板
def s_more():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"林夕",16.5,ON,True,anchor='ma'); d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    # 更多面板
    py=H-56-110
    d.rectangle([0,px(py),px(W),px(H-56)],fill=(236,238,242))
    items=[("图片","▦"),("文件","▤"),("骰子","⚄"),("语音聊天","🎤")]
    for i,(lb,ic) in enumerate(items):
        cx=52+i*88
        rr(d,(cx-26,py+18,cx+26,py+70),14,fill=SURF)
        d.text((px(cx),px(py+44)),ic,font=f(24),fill=BLUE,anchor='mm')
        tx(d,(cx,py+80),lb,11.5,ONV,anchor='ma')
    # 输入栏
    iy=H-56; d.rectangle([0,px(iy),px(W),px(H)],fill=SURF)
    rr(d,(12,iy+9,W-104,iy+45),20,fill=(245,246,249),outline=DIV)
    tx(d,(26,iy+22),"发消息…",13,(150,153,165))
    # x 按钮
    d.ellipse([px(W-96),px(iy+11),px(W-60),px(iy+47)],fill=(225,228,235))
    d.line([px(W-86),px(iy+21),px(W-70),px(iy+37)],fill=ON,width=px(2))
    d.line([px(W-70),px(iy+21),px(W-86),px(iy+37)],fill=ON,width=px(2))
    # 发送
    d.ellipse([px(W-52),px(iy+11),px(W-16),px(iy+47)],fill=BLUE)
    d.polygon([px(W-42),px(iy+29),px(W-26),px(iy+20),px(W-32),px(iy+35)],fill=(255,255,255))
    im.save(os.path.join(OUT,'v5_more.png'))

# 3 关于页 + 更新日志
def s_about():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"关于月匣",17,ON,True,anchor='ma'); d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    # 头部
    d.rectangle([0,px(73),px(W),px(250)],fill=SURF)
    rr(d,(W/2-42,96,W/2+42,180),20,fill=(26,27,58)); d.text((px(W/2),px(138)),"月",font=f(38,True),fill=(245,237,211),anchor='mm')
    tx(d,(W/2,192),"月匣",22,ON,True,anchor='ma'); tx(d,(W/2,222),"Moonbox · v0.1.4",13,ONV,anchor='ma')
    # 简介
    d.rectangle([0,px(254),px(W),px(378)],fill=SURF)
    tx(d,(18,266),"简介",15,ON,True)
    for i,line in enumerate(["月匣是一款 AI 角色聊天应用。你可以创建拥有","独立人设、记忆和关系设定的 AI 角色，与它们像","朋友一样对话；也可以把多个 AI 邀请进同一个","群，围绕共同的世界观互动。"]):
        tx(d,(18,290+i*20),line,13,ONV)
    # 更新日志
    tx(d,(18,392),"更新日志",15,ON,True)
    y=416
    ver=[("v0.1.4","2026-12-01",True),("v0.1.3","2026-11-30",False),("v0.1.2","2026-11-29",False)]
    for v,dt,opened in ver:
        d.rectangle([0,px(y),px(W),px(y+(150 if opened else 44))],fill=SURF)
        d.ellipse([px(20),px(y+16),px(28),px(y+24)],fill=BLUE if opened else DIV)
        tx(d,(36,y+12),v,15,BLUE if opened else ON,True); tx(d,(88,y+15),dt,11,ONV)
        tx(d,(W-30,y+12),"›",15,ONV)
        if opened:
            groups=[("新增",(26,155,77),["三页统一搜索框","聊天更多面板","长按消息操作"]),
                    ("修复",(255,138,0),["左滑缺少置顶","图片编辑无缩放","动态按钮无效"]),
                    ("优化",(43,127,255),["弹窗改用月匣UI","滑动方向修正"])]
            yy=y+38
            for gname,gc,items in groups:
                d.ellipse([px(36),px(yy+5),px(42),px(yy+11)],fill=gc)
                tx(d,(48,yy),gname,11.5,gc,True)
                yy+=16
                for it in items:
                    tx(d,(58,yy),"· "+it,11,ONV); yy+=15
            y+=150
        else:
            y+=44
        d.line([0,px(y),px(W),px(y)],fill=DIV,width=px(0.6))
    im.save(os.path.join(OUT,'v5_about.png'))

# 4 角色主页（精简）
def s_char():
    im,d=base()
    # 头图
    g=Image.new('RGB',(px(W),px(230)))
    gd=ImageDraw.Draw(g)
    for yy in range(px(230)):
        tt=yy/px(230); c=tuple(int(BLUE[i]+(110-43)*tt) for i in range(3)); gd.line([(0,yy),(px(W),yy)],fill=c)
    im.paste(g,(0,0)); d=ImageDraw.Draw(im); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=(255,255,255),width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=(255,255,255),width=px(1.8))
    for i in range(3): d.ellipse([px(W-40+i*7),px(44),px(W-36+i*7),px(48)],fill=(255,255,255))
    av(im,52,180,34,(91,141,239),"林"); tx(d,(100,160),"林夕",22,(255,255,255),True); tx(d,(100,190),"晚风和你",12,(230,240,255))
    y=238
    for title,body in [("TA 的动态","今晚的月亮很圆。  · 21:42"),("主页留言","留言功能开发中，敬请期待～")]:
        d.rectangle([0,px(y),px(W),px(y+70)],fill=SURF)
        tx(d,(16,y+10),title,12.5,ONV,True); tx(d,(16,y+34),body,13.5,ON)
        d.line([0,px(y+70),px(W),px(y+70)],fill=DIV,width=px(0.6)); y+=76
    # 底部按钮
    rr(d,(16,H-72,120,H-28),24,outline=BLUE,w=1.6); tx(d,(68,H-60),"编辑",14,BLUE,True,anchor='ma')
    rr(d,(128,H-72,W-16,H-28),24,fill=BLUE); tx(d,((128+W-16)/2,H-60),"和林夕聊天",15,(255,255,255),True,anchor='ma')
    im.save(os.path.join(OUT,'v5_char.png'))

# 5 统一弹窗（自绘）
def s_dialog():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); tx(d,(W/2,40),"群设置",17,ON,True,anchor='ma')
    d.rectangle([0,px(72),px(W),px(H)],fill=(0,0,0))
    # 弹窗
    dy=250
    rr(d,(24,dy,W-24,dy+220),18,fill=SURF)
    tx(d,(44,dy+20),"解散群聊",17,ON,True)
    tx(d,(44,dy+54),"将删除该群聊及全部消息，无法恢复。",14,ONV)
    tx(d,(44,dy+82),"请稍候 2 秒…",12.5,ONV)
    rr(d,(44,dy+104,W-44,dy+108),2,fill=BLUE)
    d.line([px(44),px(dy+170),px(W-44),px(dy+170)],fill=DIV,width=px(0.6))
    tx(d,(W-150,dy+188),"取消",14.5,ONV,anchor='ma')
    rr(d,(W-108,dy+178,W-44,dy+206),10,fill=(190,70,70)); tx(d,((W-108+W-44)/2,dy+186),"2s",14.5,(255,255,255),True,anchor='ma')
    im.save(os.path.join(OUT,'v5_dialog.png'))

s_longpress(); s_more(); s_about(); s_char(); s_dialog()
print("v5 设计稿完成")
