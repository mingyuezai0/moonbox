# -*- coding: utf-8 -*-
"""月匣 v0.1.2 设计稿：AI 角色软件 —— 角色编辑、群设定、模型设置、时间规则。"""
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

def base():
    im=Image.new('RGB',(px(W),px(H)),BG); return im, ImageDraw.Draw(im)
def rr(d,box,r,fill=None,outline=None,w=1):
    d.rounded_rectangle([px(box[0]),px(box[1]),px(box[2]),px(box[3])],radius=px(r),fill=fill,outline=outline,width=px(w))
def tx(d,xy,s,sz,c=ON,b=False,anchor='la'):
    d.text((px(xy[0]),px(xy[1])),s,font=f(sz,b),fill=c,anchor=anchor)
def av(im,cx,cy,r,col,lab):
    d=ImageDraw.Draw(im)
    d.rounded_rectangle([px(cx-r),px(cy-r),px(cx+r),px(cy+r)],radius=px(r*0.28),fill=col)
    d.text((px(cx),px(cy)),lab[:1],font=f(r*0.8,True),fill=(255,255,255),anchor='mm')
def status(d):
    tx(d,(18,11),"9:41",12,ON,True)
    x=W-66
    for i in range(4): d.rectangle([px(x+i*5),px(19-(3+i*2)),px(x+i*5+3),px(19)],fill=ON)
    d.rounded_rectangle([px(W-26),px(12),px(W-12),px(21)],radius=px(2),outline=ON,width=px(1))
    d.rectangle([px(W-24),px(14),px(W-16),px(19)],fill=ON)
def detailbar(d,title,action=None):
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),title,17,ON,True,anchor='ma')
    if action: tx(d,(W-18,40),action,14.5,BLUE,True,anchor='ra')
    d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))

# ── 1. 聊天页：时间规则（5分钟）──
def s_chat_time():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"林夕",16.5,ON,True,anchor='ma'); tx(d,(W/2,60),"恋人未满的邻居",10.5,ONV,anchor='ma')
    for i in range(3): d.ellipse([px(W-42+i*7),px(44),px(W-38+i*7),px(48)],fill=ONV)
    d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    y=88
    # 时间分隔（中间一行）
    tx(d,(W/2,y),"21:00",11,ONV,anchor='ma'); y+=26
    msgs=[(False,"林","在吗？",(91,141,239)),(True,"月","在的，怎么了",None),
          # 5分钟内 -> 不显示时间
          (False,"林","今晚月亮特别圆",(91,141,239))]
    for me,ini,t,col in msgs:
        if me:
            tw=min(d.textlength(t,font=f(14.5))/S+24,262); x2=W-52; x1=x2-tw
            rr(d,(x1,y,x2,y+36),14,fill=BLUE); tx(d,(x1+12,y+9),t,14.5,(255,255,255)); av(im,W-26,y+18,18,(91,141,239),"月")
        else:
            av(im,30,y+18,19,col or (91,141,239),ini); tw=min(d.textlength(t,font=f(14.5))/S+24,262)
            rr(d,(54,y,x2:=54+tw,y+36),14,fill=SURF); tx(d,(66,y+9),t,14.5,ON)
        y+=52
    # 隔了 >5 分钟 -> 新时间分隔
    y+=6; tx(d,(W/2,y),"21:38",11,ONV,anchor='ma'); y+=26
    for me,ini,t in [(False,"林","晚点一起看月亮吗？"),(True,"月","好呀，天台见")]:
        if me:
            tw=min(d.textlength(t,font=f(14.5))/S+24,262); x2=W-52; x1=x2-tw
            rr(d,(x1,y,x2,y+36),14,fill=BLUE); tx(d,(x1+12,y+9),t,14.5,(255,255,255)); av(im,W-26,y+18,18,(91,141,239),"月")
        else:
            av(im,30,y+18,19,(91,141,239),ini); tw=min(d.textlength(t,font=f(14.5))/S+24,262)
            rr(d,(54,y,54+tw,y+36),14,fill=SURF); tx(d,(66,y+9),t,14.5,ON)
        y+=52
    iy=H-56; d.rectangle([0,px(iy),px(W),px(H)],fill=SURF)
    rr(d,(12,iy+9,W-58,iy+45),20,fill=(245,246,249),outline=DIV); tx(d,(26,iy+22),"发消息…",13,(150,153,165))
    d.ellipse([px(W-50),px(iy+11),px(W-14),px(iy+47)],fill=BLUE)
    d.polygon([px(W-40),px(iy+29),px(W-24),px(iy+20),px(W-30),px(iy+35)],fill=(255,255,255))
    im.save(os.path.join(OUT,'v3_chat_time.png'))

# ── 2. 角色编辑 ──
def s_char_edit():
    im,d=base(); status(d); detailbar(d,"角色设置")
    y=80
    # 头像
    d.rectangle([0,px(y),px(W),px(y+80)],fill=SURF); av(im,48,y+40,30,(91,141,239),"林")
    tx(d,(96,y+22),"头像",15,ON,True); tx(d,(96,y+46),"点击更换图片",12,ONV)
    tx(d,(W-30,y+34),"›",16,ONV); y+=80; d.line([0,px(y),px(W),px(y)],fill=DIV,width=px(0.6))
    rows=[("名字","林夕"),("关系","恋人未满的邻居"),("主页背景","未设置"),("聊天背景","未设置")]
    for t,v in rows:
        d.rectangle([0,px(y),px(W),px(y+44)],fill=SURF); tx(d,(16,y+13),t,15,ON)
        tx(d,(W-34,y+14),v,13,ONV,anchor='ra'); tx(d,(W-22,y+13),"›",15,ONV)
        d.line([0,px(y+44),px(W),px(y+44)],fill=DIV,width=px(0.6)); y+=44
    y+=8; tx(d,(16,y),"角色设定",12,ONV); y+=22
    for t,v in [("签名","住在隔壁的温柔姑娘"),("人设","25岁，插画师，说话轻柔…"),("记忆","我们是认识三年的邻居…"),("关键词","月亮,画画,深夜,温柔")]:
        d.rectangle([0,px(y),px(W),px(y+44)],fill=SURF); tx(d,(16,y+13),t,15,ON)
        tx(d,(W-34,y+14),v[:10],12.5,ONV,anchor='ra'); tx(d,(W-22,y+13),"›",15,ONV)
        d.line([0,px(y+44),px(W),px(y+44)],fill=DIV,width=px(0.6)); y+=44
    y+=24; rr(d,(16,y,W-16,y+44),8,fill=(255,235,235)); tx(d,(W/2,y+13),"删除角色",14.5,(214,48,48),anchor='ma')
    im.save(os.path.join(OUT,'v3_char_edit.png'))

# ── 3. 角色主页 ──
def s_char_profile():
    im,d=base()
    # 头图
    g=Image.new('RGB',(px(W),px(220)))
    gd=ImageDraw.Draw(g)
    for yy in range(px(220)):
        tt=yy/px(220); c=tuple(int(BLUE[i]+(110-43)*tt) for i in range(3)); gd.line([(0,yy),(px(W),yy)],fill=c)
    im.paste(g,(0,0)); d=ImageDraw.Draw(im)
    status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=(255,255,255),width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=(255,255,255),width=px(1.8))
    for i in range(3): d.ellipse([px(W-42+i*7),px(44),px(W-38+i*7),px(48)],fill=(255,255,255))
    av(im,50,160,34,(91,141,239),"林")
    tx(d,(100,150),"林夕",22,(255,255,255),True); tx(d,(100,180),"恋人未满的邻居",12,(230,240,255))
    y=230
    for t,v in [("签名","住在隔壁的温柔姑娘"),("人设","25岁，插画师，说话轻柔，喜欢在深夜画画和看月亮。"),("记忆","我们是认识三年的邻居，经常一起在天台看月亮。"),("关键词","月亮,画画,深夜,温柔"),("关系","恋人未满的邻居")]:
        d.rectangle([0,px(y),px(W),px(y+ (56 if len(v)>18 else 44))],fill=SURF)
        tx(d,(16,y+8),t,12,ONV); tx(d,(16,y+24),v[:20],13.5,ON)
        hh=56 if len(v)>18 else 44; d.line([0,px(y+hh),px(W),px(y+hh)],fill=DIV,width=px(0.6)); y+=hh+4
    # 底部按钮
    rr(d,(16,H-72,W-16,H-28),24,fill=BLUE); tx(d,(W/2,H-62),"和 林夕 聊天",15,(255,255,255),True,anchor='ma')
    im.save(os.path.join(OUT,'v3_char_profile.png'))

# ── 4. 模型设置 ──
def s_model():
    im,d=base(); status(d); detailbar(d,"模型设置")
    y=80
    d.rectangle([0,px(y),px(W),px(y+100)],fill=SURF)
    tx(d,(16,y+10),"API Key",12,ONV)
    rr(d,(16,y+30,W-16,y+70),10,outline=DIV,w=1.4); tx(d,(28,y+43),"sk-••••••••••••••••",13,ON)
    y+=100; d.line([0,px(y),px(W),px(y)],fill=DIV,width=px(0.6))
    d.rectangle([0,px(y),px(W),px(y+112)],fill=SURF)
    tx(d,(16,y+10),"接口网址 (Base URL)",12,ONV)
    rr(d,(16,y+30,W-16,y+68),10,outline=DIV,w=1.4); tx(d,(28,y+42),"https://api.deepseek.com/v1",12.5,ON)
    tx(d,(16,y+80),"兼容 OpenAI 格式的任意服务",10.5,ONV)
    y+=112; d.line([0,px(y),px(W),px(y)],fill=DIV,width=px(0.6))
    y+=8; tx(d,(16,y),"模型",12,ONV); y+=20
    for t,v in [("当前模型","deepseek-chat"),("上下文长度","1M")]:
        d.rectangle([0,px(y),px(W),px(y+44)],fill=SURF); tx(d,(16,y+13),t,15,ON)
        tx(d,(W-34,y+14),v,13,ONV,anchor='ra'); tx(d,(W-22,y+13),"›",15,ONV)
        d.line([0,px(y+44),px(W),px(y+44)],fill=DIV,width=px(0.6)); y+=44
    y+=12
    rr(d,(16,y,W-16,y+44),10,fill=BLUE); tx(d,(W/2,y+13),"自动识别可用模型",14.5,(255,255,255),True,anchor='ma')
    y+=56
    rr(d,(16,y,W-16,y+44),10,fill=(76,154,255)); tx(d,(W/2,y+13),"连接测试",14.5,(255,255,255),True,anchor='ma')
    y+=56
    rr(d,(16,y,W-16,y+40),10,fill=(230,247,236)); tx(d,(30,y+12),"✓ 连接成功，模型回复：pong",12.5,(26,155,77))
    im.save(os.path.join(OUT,'v3_model.png'))

# ── 5. 群设置（世界观等）──
def s_group():
    im,d=base(); status(d); detailbar(d,"群设置")
    y=80
    d.rectangle([0,px(y),px(W),px(y+130)],fill=SURF)
    tx(d,(16,y+10),"群成员（3）",12.5,ONV); tx(d,(W-16,y+10),"邀请 AI",12.5,BLUE,anchor='ra')
    mem=[("陈","陈默",True),("林","林夕",False),("苏","苏晚",False)]
    for i,(ini,nm,own) in enumerate(mem):
        col=(91,141,239) if own else AVC[i%6]; cx=40+i*68
        d.ellipse([px(cx-22),px(y+36),px(cx+22),px(y+80)],fill=col)
        d.text((px(cx),px(y+58)),ini,font=f(17,True),fill=(255,255,255),anchor='mm')
        tx(d,(cx,y+88),nm,10,BLUE if own else ON,anchor='ma')
    y+=138
    for t,v in [("群名称","月读会"),("群头像/背景","未设置"),("群公告","本周共读《寂静的春天》…")]:
        d.rectangle([0,px(y),px(W),px(y+44)],fill=SURF); tx(d,(16,y+13),t,15,ON)
        tx(d,(W-34,y+14),v[:10],12.5,ONV,anchor='ra'); tx(d,(W-22,y+13),"›",15,ONV)
        d.line([0,px(y+44),px(W),px(y+44)],fill=DIV,width=px(0.6)); y+=44
    y+=10; tx(d,(16,y),"　AI 群设定",12,ONV); y+=22
    for t,v in [("世界观","一群人组成的线上读书会"),("群关键词","共读,寂静的春天"),("群记忆","上个月共读《百年孤独》"),("关系网","陈默是主持人…")]:
        d.rectangle([0,px(y),px(W),px(y+44)],fill=SURF); tx(d,(16,y+13),t,15,ON)
        tx(d,(W-34,y+14),v[:9],12.5,ONV,anchor='ra'); tx(d,(W-22,y+13),"›",15,ONV)
        d.line([0,px(y+44),px(W),px(y+44)],fill=DIV,width=px(0.6)); y+=44
    im.save(os.path.join(OUT,'v3_group.png'))

s_chat_time(); s_char_edit(); s_char_profile(); s_model(); s_group()
print("v3 设计稿完成")
