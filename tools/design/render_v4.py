# -*- coding: utf-8 -*-
"""月匣 v0.1.3 设计稿：搜索行、左滑操作、好友/群聊Tab、下拉菜单、教程文档、设置。"""
import os, sys, math
sys.stdout.reconfigure(encoding='utf-8')
from PIL import Image, ImageDraw, ImageFont
OUT = r'D:\deepseek project\Q-Like\Moonbox\tools'
W, H = 420, 900; S = 2
FB = r'C:\Windows\Fonts\msyhbd.ttc'; FR = r'C:\Windows\Fonts\msyh.ttc'
def f(sz, b=False): return ImageFont.truetype(FB if b else FR, int(sz*S))
def px(v): return int(v*S)
BLUE=(43,127,255); BLUE_D=(27,95,217); BLUE_C=(227,238,255)
BG=(242,243,247); SURF=(255,255,255); ON=(24,24,27); ONV=(138,143,153)
DIV=(230,232,238); RED=(255,77,79)
AVC=[(91,141,239),(72,183,168),(224,134,154),(139,127,214),(124,168,92),(217,160,91)]
def base(): im=Image.new('RGB',(px(W),px(H)),BG); return im, ImageDraw.Draw(im)
def rr(d,box,r,fill=None,outline=None,w=1):
    d.rounded_rectangle([px(box[0]),px(box[1]),px(box[2]),px(box[3])],radius=px(r),fill=fill,outline=outline,width=px(w))
def tx(d,xy,s,sz,c=ON,b=False,anchor='la'): d.text((px(xy[0]),px(xy[1])),s,font=f(sz,b),fill=c,anchor=anchor)
def av(im,cx,cy,r,col,lab,round_=True):
    d=ImageDraw.Draw(im)
    if round_: d.ellipse([px(cx-r),px(cy-r),px(cx+r),px(cy+r)],fill=col)
    else: d.rounded_rectangle([px(cx-r),px(cy-r),px(cx+r),px(cy+r)],radius=px(r*0.32),fill=col)
    d.text((px(cx),px(cy)),lab[:1],font=f(r*0.8,True),fill=(255,255,255),anchor='mm')
def status(d):
    tx(d,(18,11),"9:41",12,ON,True); x=W-66
    for i in range(4): d.rectangle([px(x+i*5),px(19-(3+i*2)),px(x+i*5+3),px(19)],fill=ON)
    d.rounded_rectangle([px(W-26),px(12),px(W-12),px(21)],radius=px(2),outline=ON,width=px(1))
    d.rectangle([px(W-24),px(14),px(W-16),px(19)],fill=ON)
def topbar(d,title,action='plus'):
    d.ellipse([px(12),px(32),px(46),px(66)],fill=BLUE); d.text((px(29),px(49)),"月",font=f(13,True),fill=(255,255,255),anchor='mm')
    tx(d,(54,38),title,19,ON,True)
    if action=='plus':
        d.line([px(W-34),px(43),px(W-34),px(57)],fill=BLUE,width=px(2.2)); d.line([px(W-41),px(50),px(W-27),px(50)],fill=BLUE,width=px(2.2))
    elif action=='person':
        d.ellipse([px(W-38),px(40),px(W-32),px(46)],outline=BLUE,width=px(1.5))
        d.arc([px(W-41),px(46),px(W-29),px(58)],180,360,fill=BLUE,width=px(1.5))
    d.line([0,px(70),px(W),px(70)],fill=DIV,width=px(0.6))

def bottomnav(d,act=0):
    top=H-56; d.rectangle([0,px(top),px(W),px(H)],fill=SURF); d.line([0,px(top),px(W),px(top)],fill=DIV,width=px(0.6))
    lbs=[("消息",0),("好友",1),("动态",2)]
    for lb,i in lbs:
        cx=W*(1+2*i)/6; col=BLUE if i==act else ONV; cy=top+18
        if i==0: rr(d,(cx-9,cy-8,cx+9,cy+5),3,outline=col,w=1.6)
        elif i==1:
            d.ellipse([px(cx-6),px(cy-9),px(cx+2),px(cy-1)],outline=col,width=px(1.5))
            d.arc([px(cx-10),px(cy-1),px(cx+2),px(cy+9)],180,360,fill=col,width=px(1.5))
        else:
            d.ellipse([px(cx-9),px(cy-9),px(cx+9),px(cy+9)],outline=col,width=px(1.6))
        tx(d,(cx,top+33),lb,10.5,col,i==act,anchor='ma')

# 1 消息页：搜索行 + 左滑操作
def s_messages():
    im,d=base(); status(d); topbar(d,"消息")
    # 搜索行
    d.rectangle([0,px(71),px(W),px(122)],fill=SURF)
    rr(d,(12,80,W-12,114),17,fill=(245,246,249))
    d.ellipse([px(22),px(91),px(30),px(99)],outline=ONV,width=px(1.4))
    tx(d,(36,90),"搜索好友、群聊、消息、文件、图片",12,ONV)
    d.line([0,px(122),px(W),px(122)],fill=DIV,width=px(0.6))
    y=124
    # 普通行
    for name,ini,tm,last,un in [("林夕","林","21:42","晚点一起看月亮吗？",2),("月读会","月","20:58","陈默：这周的共读…",5)]:
        d.rectangle([0,px(y),px(W),px(y+72)],fill=SURF)
        round_ = not name=="月读会"
        av(im,40,y+36,25,(91,141,239) if round_ else (76,154,255),ini,round_)
        d=ImageDraw.Draw(im)
        if un: d.ellipse([px(55),px(y+18),px(73),px(y+36)],fill=RED); d.text((px(64),px(y+27)),str(un),font=f(9,True),fill=(255,255,255),anchor='mm')
        tx(d,(78,y+15),name,16,ON,True)
        if name=="月读会": tx(d,(78+d.textlength(name,font=f(16,True))/S+6,y+18),"3个AI",11,ONV)
        tx(d,(W-14,y+17),tm,11,ONV,anchor='ra')
        tx(d,(78,y+42),last,13,ONV)
        d.line([px(78),px(y+72),px(W),px(y+72)],fill=DIV,width=px(0.6)); y+=72
    # 左滑行（露出置顶/隐藏）
    d.rectangle([0,px(y),px(W),px(y+72)],fill=SURF)
    # 底层按钮
    d.rectangle([px(W-168),px(y),px(W-84),px(y+72)],fill=(255,176,32))
    d.text((px(W-126),px(y+28)),"置顶",font=f(11),fill=(255,255,255),anchor='mm')
    d.rectangle([px(W-84),px(y),px(W),px(y+72)],fill=(154,160,170))
    d.text((px(W-42),px(y+28)),"隐藏",font=f(11),fill=(255,255,255),anchor='mm')
    # 前景行 左移 -168
    ox=-168
    d.rectangle([px(ox),px(y),px(W+ox),px(y+72)],fill=SURF)
    av(im,40+ox,y+36,25,(72,183,168),"阿",True)
    d=ImageDraw.Draw(im)
    tx(d,(78+ox,y+15),"阿岚",16,ON,True); tx(d,(W-14+ox,y+17),"20:15",11,ONV,anchor='ra')
    tx(d,(78+ox,y+42),"收到，明天见",13,ONV)
    y+=72
    d.rectangle([0,px(y),px(W),px(y+72)],fill=SURF)
    av(im,40,y+36,25,(224,134,154),"小",True); d=ImageDraw.Draw(im)
    tx(d,(78,y+15),"小满",16,ON,True); tx(d,(W-14,y+17),"18:03",11,ONV,anchor='ra'); tx(d,(78,y+42),"[图片]",13,ONV)
    bottomnav(d,0); im.save(os.path.join(OUT,'v4_messages.png'))

# 2 右上角下拉菜单
def s_menu():
    im,d=base(); status(d); topbar(d,"消息")
    d.rectangle([0,px(71),px(W),px(122)],fill=SURF)
    rr(d,(12,80,W-12,114),17,fill=(245,246,249)); tx(d,(36,90),"搜索好友、群聊、消息、文件、图片",12,ONV)
    # 下拉菜单
    mx=W-150; my=68
    rr(d,(mx,my,mx+140,my+138),10,fill=SURF)
    for i,(lb,ic) in enumerate([("创建群聊","+"),("添加好友","人"),("占位功能","…")]):
        yy=my+10+i*42
        tx(d,(mx+16,yy+6),ic,13,BLUE,True)
        tx(d,(mx+38,yy+6),lb,14,ON)
    im.save(os.path.join(OUT,'v4_menu.png'))

# 3 好友页两个Tab
def s_contacts():
    im,d=base(); status(d); topbar(d,"好友",'person')
    # Tab
    d.rectangle([0,px(71),px(W),px(115)],fill=SURF)
    tx(d,(W*0.28,84),"好友 (6)",14,BLUE,True,anchor='ma')
    tx(d,(W*0.72,84),"群聊 (2)",14,ONV,anchor='ma')
    d.rectangle([px(W*0.1),px(108),px(W*0.46),px(112)],fill=BLUE)
    y=117
    d.rectangle([0,px(y),px(W),px(y+64)],fill=SURF)
    rr(d,(16,y+11,58,y+53),12,fill=(76,154,255)); d.text((px(37),px(y+32)),"+",font=f(20,True),fill=(255,255,255),anchor='mm')
    tx(d,(70,y+24),"创建群聊",15.5,ON,True); y+=64
    for name,ini,rel,star in [("林夕","林","恋人未满的邻居",1),("陈默","陈","书友",0),("阿岚","阿","一起上过山",1),("小满","小","邻家妹妹",0)]:
        d.rectangle([0,px(y),px(W),px(y+58)],fill=SURF)
        av(im,44,y+29,22,AVC[len(name)%6],ini,True); d=ImageDraw.Draw(im)
        tx(d,(78,y+12),name,15.5,ON,True)
        if star:
            w=d.textlength(name,font=f(15.5,True))/S; d.polygon([(px(78+w+12),px(y+12)),(px(78+w+16),px(y+18)),(px(78+w+22),px(y+18)),(px(78+w+18),px(y+22)),(px(78+w+20),px(y+28)),(px(78+w+16),px(y+24)),(px(78+w+10),px(y+28)),(px(78+w+12),px(y+22)),(px(78+w+8),px(y+18)),(px(78+w+14),px(y+18))],fill=(255,184,0))
        tx(d,(78,y+34),rel,11.5,ONV)
        if star: pass
        d.line([px(78),px(y+58),px(W),px(y+58)],fill=DIV,width=px(0.6)); y+=58
    bottomnav(d,1); im.save(os.path.join(OUT,'v4_contacts.png'))

# 4 教程文档
def s_tutorial():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"教程文档",17,ON,True,anchor='ma')
    for i in range(3): d.line([px(W-36),px(44+i*5),px(W-22),px(44+i*5)],fill=ON,width=px(1.6))
    d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    y=90
    tx(d,(18,y),"月匣是什么",18,ON,True); y+=30
    for line in ["月匣（Moonbox）是一款 AI 角色聊天应用。", "你可以创建有名字、人设、记忆的 AI 角色，", "像朋友一样聊天；也可以把多个 AI 拉进同一个群。"]:
        tx(d,(18,y),line,14,ON); y+=24
    y+=14; tx(d,(18,y),"三步开始",18,ON,True); y+=30
    for n,t in [("①","打开「设置 → 模型」，填 API Key 和接口网址"),("②","点「自动识别可用模型」，选一个模型"),("③","点「连接测试」，回「好友」页添加好友")]:
        tx(d,(18,y),n+" "+t,14,ON); y+=26
    y+=10
    tx(d,(18,y),"配置模型",18,ON,True); y+=30
    tx(d,(18,y),"月匣使用 OpenAI 兼容接口，可对接 DeepSeek、",14,ON); y+=24
    tx(d,(18,y),"通义千问、本地 vLLM 等任意兼容服务。",14,ON); y+=30
    # 代码块
    rr(d,(18,y,W-18,y+64),8,fill=(30,30,36))
    tx(d,(30,y+12),"Base URL: https://api.deepseek.com/v1",12.5,(212,212,216))
    tx(d,(30,y+34),"Model:    deepseek-chat",12.5,(212,212,216))
    y+=76
    # Tip
    rr(d,(18,y,W-18,y+44),8,fill=BLUE_C)
    tx(d,(30,y+14),"💡 若连接测试失败，检查 Key 与 Base URL",12.5,(20,60,140))
    im.save(os.path.join(OUT,'v4_tutorial.png'))

# 5 设置页（头像形状）
def s_settings():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"设置",17,ON,True,anchor='ma'); d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    y=80
    for t,v in [("模型","deepseek-chat"),("界面动画","开"),("消息通知","开"),("字体大小","标准")]:
        d.rectangle([0,px(y),px(W),px(y+44)],fill=SURF); tx(d,(16,y+13),t,15,ON)
        tx(d,(W-28,y+14),v,13,ONV,anchor='ra'); tx(d,(W-18,y+13),"›",15,ONV)
        d.line([0,px(y+44),px(W),px(y+44)],fill=DIV,width=px(0.6)); y+=44
    y+=8; tx(d,(16,y),"　头像形状",12,ONV); y+=22
    # 好友头像 圆形/方形
    d.rectangle([0,px(y),px(W),px(y+52)],fill=SURF); tx(d,(16,y+17),"好友头像",15,ON)
    rr(d,(W-116,y+13,W-64,y+39),13,fill=BLUE); tx(d,(W-90,y+19),"圆形",12.5,(255,255,255),anchor='ma')
    rr(d,(W-60,y+13,W-12,y+39),13,fill=(238,240,245)); tx(d,(W-36,y+19),"方形",12.5,ONV,anchor='ma')
    d.line([0,px(y+52),px(W),px(y+52)],fill=DIV,width=px(0.6)); y+=52
    d.rectangle([0,px(y),px(W),px(y+52)],fill=SURF); tx(d,(16,y+17),"群头像",15,ON)
    rr(d,(W-116,y+13,W-64,y+39),13,fill=BLUE); tx(d,(W-90,y+19),"圆形",12.5,(255,255,255),anchor='ma')
    rr(d,(W-60,y+13,W-12,y+39),13,fill=(238,240,245)); tx(d,(W-36,y+19),"方形",12.5,ONV,anchor='ma')
    d.line([0,px(y+52),px(W),px(y+52)],fill=DIV,width=px(0.6)); y+=52
    y+=8
    for t,v in [("聊天记录管理","128 条消息"),("存储空间","342 KB"),("关于月匣","v0.1.3")]:
        d.rectangle([0,px(y),px(W),px(y+44)],fill=SURF); tx(d,(16,y+13),t,15,ON)
        tx(d,(W-28,y+14),v,13,ONV,anchor='ra'); tx(d,(W-18,y+13),"›",15,ONV)
        d.line([0,px(y+44),px(W),px(y+44)],fill=DIV,width=px(0.6)); y+=44
    im.save(os.path.join(OUT,'v4_settings.png'))

s_messages(); s_menu(); s_contacts(); s_tutorial(); s_settings()
print("v4 设计稿完成")
