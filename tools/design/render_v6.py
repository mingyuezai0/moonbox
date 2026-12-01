# -*- coding: utf-8 -*-
"""v0.1.4.1 设计稿：侧栏（无二维码 + 齿轮设置）、自绘下拉菜单、动态评论。"""
import os, sys, math
sys.stdout.reconfigure(encoding='utf-8')
from PIL import Image, ImageDraw, ImageFont
OUT = r'D:\deepseek project\Q-Like\Moonbox\tools'
W, H = 420, 900; S = 2
FB = r'C:\Windows\Fonts\msyhbd.ttc'; FR = r'C:\Windows\Fonts\msyh.ttc'
def f(sz, b=False): return ImageFont.truetype(FB if b else FR, int(sz*S))
def px(v): return int(v*S)
BLUE=(43,127,255); BLUE_D=(27,95,217); SURF=(255,255,255); BG=(242,243,247)
ON=(24,24,27); ONV=(138,143,153); DIV=(230,232,238); RED=(255,77,79)
def rr(d,box,r,fill=None,outline=None,w=1):
    d.rounded_rectangle([px(box[0]),px(box[1]),px(box[2]),px(box[3])],radius=px(r),fill=fill,outline=outline,width=px(w))
def tx(d,xy,s,sz,c=ON,b=False,anchor='la'): d.text((px(xy[0]),px(xy[1])),s,font=f(sz,b),fill=c,anchor=anchor)
def gear(d,cx,cy,r,col):
    # 真正的齿轮：外圈梯形齿 + 内孔，8 齿
    import math as _m
    teeth=8
    pts=[]
    for k in range(teeth*2):
        a=_m.radians(k*180/teeth - 90)
        rr_ = r if k%2==0 else r*0.72
        pts.append((px(cx+rr_*_m.cos(a)), px(cy+rr_*_m.sin(a))))
    d.polygon(pts, fill=col)
    d.ellipse([px(cx-r*0.30),px(cy-r*0.30),px(cx+r*0.30),px(cy+r*0.30)],fill=(255,255,255))

# 侧栏
def s_drawer():
    im=Image.new('RGB',(px(W),px(H)),BG); d=ImageDraw.Draw(im)
    dw=290
    d.rectangle([0,0,px(dw),px(H)],fill=SURF)
    g=Image.new('RGB',(px(dw),px(128))); gd=ImageDraw.Draw(g)
    for x in range(px(dw)):
        tt=x/px(dw); c=tuple(int(BLUE[i]+(BLUE_D[i]-BLUE[i])*tt) for i in range(3)); gd.line([(x,0),(x,px(128))],fill=c)
    im.paste(g,(0,0)); d=ImageDraw.Draw(im)
    tx(d,(18,14),"9:41",12,(255,255,255),True)
    d.ellipse([px(18),px(44),px(74),px(100)],fill=(255,255,255))
    d.text((px(46),px(72)),"月",font=f(20,True),fill=BLUE,anchor='mm')
    tx(d,(86,52),"月下客",17,(255,255,255),True)
    tx(d,(86,76),"月色与雪色之间，你是第三种绝色。",10,(230,238,255))
    # 注意：右上角无二维码
    items=[("我的相册","photo"),("我的收藏","star"),("我的文件","folder"),("教程文档","book")]
    y=150
    for lb,ic in items:
        ix,iy=36,y+15
        if ic=='photo': rr(d,(ix-9,iy-8,ix+9,iy+8),2,outline=ONV,w=1.6)
        elif ic=='star':
            pts=[]
            for k in range(10):
                a=math.radians(-90+k*36); rr_=9 if k%2==0 else 4
                pts.append((px(ix+rr_*math.cos(a)),px(iy+rr_*math.sin(a))))
            d.polygon(pts,outline=ONV,width=px(1.5))
        elif ic=='folder': rr(d,(ix-10,iy-6,ix+10,iy+8),2,outline=ONV,w=1.6)
        elif ic=='book': rr(d,(ix-9,iy-9,ix+9,iy+9),2,outline=ONV,w=1.6); d.line([px(ix),px(iy-9),px(ix),px(iy+9)],fill=ONV,width=px(1.4))
        tx(d,(60,y+7),lb,14.5,ON); y+=52
    # 底部
    by=H-96
    d.line([px(18),px(by-10),px(dw-18),px(by-10)],fill=DIV,width=px(0.6))
    # 左：齿轮 + 设置
    gear(d,40,by+22,11,ONV)
    tx(d,(62,by+12),"设置",14,ON)
    # 右：太阳/月亮 + 夜间
    sx=150
    d.ellipse([px(sx-6),px(by+16),px(sx+6),px(by+28)],outline=ONV,width=px(1.5))
    for k in range(8):
        a=math.radians(k*45)
        d.line([px(sx+8*math.cos(a)),px(by+22+8*math.sin(a)),px(sx+12*math.cos(a)),px(by+22+12*math.sin(a))],fill=ONV,width=px(1.5))
    tx(d,(sx+22,by+12),"夜间",14,ON)
    tx(d,(18,H-34),"月匣 · Moonbox  v0.1.4",10,ONV)
    im.save(os.path.join(OUT,'v6_drawer.png'))

# 自绘下拉菜单
def s_dropdown():
    im=Image.new('RGB',(px(W),px(H)),BG); d=ImageDraw.Draw(im)
    d.ellipse([px(12),px(32),px(46),px(66)],fill=BLUE); d.text((px(29),px(49)),"月",font=f(13,True),fill=(255,255,255),anchor='mm')
    tx(d,(54,38),"消息",19,ON,True)
    d.line([px(W-34),px(43),px(W-34),px(57)],fill=BLUE,width=px(2.2)); d.line([px(W-41),px(50),px(W-27),px(50)],fill=BLUE,width=px(2.2))
    d.line([0,px(70),px(W),px(70)],fill=DIV,width=px(0.6))
    # 搜索行
    d.rectangle([0,px(71),px(W),px(122)],fill=SURF); rr(d,(12,80,W-12,114),17,fill=(245,246,249))
    tx(d,(36,90),"搜索好友、群聊、消息、文件、图片",12,ONV)
    # 自绘菜单卡片（锚定 + 下方）
    mx=W-172; my=62
    d.rectangle([px(mx+3),px(my+3),px(mx+166),px(my+150)],fill=(210,214,222))  # 阴影
    rr(d,(mx,my,mx+163,my+146),14,fill=SURF)
    items=[("创建群聊","+"),("添加好友","人"),("占位功能","…")]
    for i,(lb,ic) in enumerate(items):
        yy=my+12+i*44
        d.text((px(mx+18),px(yy+8)),ic,font=f(14,True),fill=BLUE if i<2 else ONV,anchor='la')
        tx(d,(mx+40,yy+9),lb,14,ON if i<2 else ONV)
    im.save(os.path.join(OUT,'v6_dropdown.png'))

# 动态评论
def s_comment():
    im=Image.new('RGB',(px(W),px(H)),BG); d=ImageDraw.Draw(im)
    d.ellipse([px(12),px(32),px(46),px(66)],fill=BLUE); d.text((px(29),px(49)),"月",font=f(13,True),fill=(255,255,255),anchor='mm')
    tx(d,(54,38),"动态",19,ON,True)
    d.line([0,px(70),px(W),px(70)],fill=DIV,width=px(0.6))
    d.rectangle([0,px(71),px(W),px(122)],fill=SURF); rr(d,(12,80,W-12,114),17,fill=(245,246,249))
    tx(d,(36,90),"搜索好友、群聊、消息、文件、图片",12,ONV)
    # 动态卡
    y=124
    rr(d,(0,y,W,y+40),0,fill=BLUE)
    tx(d,(18,y+11),"空间动态",15,(255,255,255),True); y+=48
    d.rectangle([0,px(y),px(W),px(y+320)],fill=SURF)
    d.ellipse([px(18),px(y+14),px(60),px(y+56)],fill=(91,141,239)); d.text((px(39),px(y+35)),"林",font=f(17,True),fill=(255,255,255),anchor='mm')
    tx(d,(72,y+16),"林夕",14,BLUE,True); tx(d,(72,y+38),"22:10",10.5,ONV)
    tx(d,(18,y+70),"今天的晚霞把整片天都染成了橘子汽水的颜色。",13.5,ON)
    # 点赞(红) + 评论
    ry=y+104
    rr(d,(W-120,ry,W-64,ry+28),14,fill=(255,236,236))
    d.polygon([(px(W-106),px(ry+18)),(px(W-100),px(ry+8)),(px(W-92),px(ry+14)),(px(W-84),px(ry+6)),(px(W-78),px(ry+16)),(px(W-80),px(ry+20)),(px(W-104),px(ry+20))],fill=RED)
    tx(d,(W-74,ry+7),"12",12,RED)
    rr(d,(W-58,ry,W-14,ry+28),14,fill=(238,240,245))
    tx(d,(W-50,ry+7),"3",12,ONV)
    # 评论列表
    rr(d,(14,ry+38,W-14,ry+96),8,fill=(245,246,250))
    tx(d,(24,ry+46),"林夕：",12.5,BLUE,True); tx(d,(62,ry+46),"太好看了吧！",12.5,ON)
    tx(d,(24,ry+68),"小满：",12.5,BLUE,True); tx(d,(62,ry+68),"求原图～",12.5,ON)
    # 评论输入
    iy=ry+106
    rr(d,(14,iy,W-58,iy+40),20,fill=(245,246,250),outline=DIV)
    tx(d,(28,iy+12),"写评论…",13,ONV)
    d.ellipse([px(W-52),px(iy+2),px(W-14),px(iy+40)],fill=BLUE)
    d.polygon([px(W-42),px(iy+20),px(W-26),px(iy+11),px(W-32),px(iy+26)],fill=(255,255,255))
    im.save(os.path.join(OUT,'v6_comment.png'))

s_drawer(); s_dropdown(); s_comment()
print("v6 设计稿完成")
