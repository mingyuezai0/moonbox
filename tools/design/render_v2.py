# -*- coding: utf-8 -*-
"""月匣 v0.1.1 UI 设计稿：三栏配色 + 新功能页面。"""
import os, sys, math
sys.stdout.reconfigure(encoding='utf-8')
from PIL import Image, ImageDraw, ImageFont

OUT = r'D:\deepseek project\Q-Like\Moonbox\tools'
W, H = 420, 900
S = 2
FB = r'C:\Windows\Fonts\msyhbd.ttc'
FR = r'C:\Windows\Fonts\msyh.ttc'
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

def topbar(d,title,avatar=True,action=None):
    if avatar:
        d.ellipse([px(12),px(32),px(46),px(66)],fill=BLUE)
        d.text((px(29),px(49)),"月",font=f(13,True),fill=(255,255,255),anchor='mm')
        tx(d,(54,38),title,19,ON,True)
    else:
        tx(d,(18,38),title,19,ON,True)
    if action=='plus':
        d.line([px(W-34),px(43),px(W-34),px(57)],fill=BLUE,width=px(2.2))
        d.line([px(W-41),px(50),px(W-27),px(50)],fill=BLUE,width=px(2.2))
    elif action=='camera':
        rr(d,(W-44,36,W-24,56),4,outline=BLUE,w=1.6)
        d.ellipse([px(W-38),px(41),px(W-30),px(49)],outline=BLUE,width=px(1.5))
    elif action=='group':
        d.ellipse([px(W-40),px(38),px(W-32),px(46)],outline=BLUE,width=px(1.5))
        d.arc([px(W-44),px(45),px(W-28),px(58)],180,360,fill=BLUE,width=px(1.5))
        d.line([px(W-26),px(42),px(W-26),px(48)],fill=BLUE,width=px(1.6))
        d.line([px(W-29),px(45),px(W-23),px(45)],fill=BLUE,width=px(1.6))
    d.line([0,px(70),px(W),px(70)],fill=DIV,width=px(0.6))

def bottomnav(d,act=0):
    top=H-56
    d.rectangle([0,px(top),px(W),px(H)],fill=SURF)
    d.line([0,px(top),px(W),px(top)],fill=DIV,width=px(0.6))
    lbs=["消息","动态","联系人"]
    for i,lb in enumerate(lbs):
        cx=W*(1+2*i)/6; col=BLUE if i==act else ONV; cy=top+18
        if i==0:
            rr(d,(cx-9,cy-8,cx+9,cy+5),3,outline=col,w=1.6)
            d.polygon([px(cx-4),px(cy+5),px(cx-1),px(cy+5),px(cx-4),px(cy+9)],fill=col)
        elif i==1:
            d.ellipse([px(cx-9),px(cy-9),px(cx+9),px(cy+9)],outline=col,width=px(1.6))
            d.polygon([px(cx),px(cy-4),px(cx+4),px(cy),px(cx),px(cy+4),px(cx-4),px(cy)],outline=col,width=px(1.4))
        else:
            d.ellipse([px(cx-6),px(cy-9),px(cx+2),px(cy-1)],outline=col,width=px(1.5))
            d.arc([px(cx-10),px(cy-1),px(cx+2),px(cy+9)],180,360,fill=col,width=px(1.5))
            d.ellipse([px(cx+2),px(cy-8),px(cx+8),px(cy-2)],outline=col,width=px(1.4))
        tx(d,(cx,top+33),lb,10.5,col,i==act,anchor='ma')

# 1 消息
def s_msg():
    im,d=base(); status(d); topbar(d,"消息",action='plus')
    convs=[("林夕","林","晚点一起看月亮吗？","21:42",2,0,False,(91,141,239)),
           ("月读会","月","陈默：这周的共读选《寂静的春天》","20:58",5,12,True,(76,154,255)),
           ("阿岚","阿","收到，明天见","20:15",0,0,False,(72,183,168)),
           ("小满","小","[图片]","18:03",1,0,False,(224,134,154)),
           ("摄影同好","摄","苏晚：周末去拍日出吗","昨天",3,28,True,(76,154,255)),
           ("陈默","陈","文件已收到，谢谢","昨天",0,0,False,(124,168,92))]
    y=78
    for name,ini,last,tm,un,mc,grp,col in convs:
        d.rectangle([0,px(y),px(W),px(y+64)],fill=SURF)
        av(im,40,y+32,25,col,ini)
        d=ImageDraw.Draw(im)
        if un: d.ellipse([px(55),px(y+11),px(73),px(y+29)],fill=RED); d.text((px(64),px(y+20)),str(un),font=f(9,True),fill=(255,255,255),anchor='mm')
        nm=name+("  (%d)"%mc if grp else "")
        if grp:
            tx(d,(78,y+12),name,15.5,ON,True)
            w=d.textlength(name,font=f(15.5,True))/S
            tx(d,(78+w+5,y+15),"(%d)"%mc,10.5,ONV)
        else: tx(d,(78,y+12),name,15.5,ON,True)
        tx(d,(W-14,y+14),tm,10.5,ONV,anchor='ra')
        tx(d,(78,y+35),last,12.5,ONV)
        d.line([px(78),px(y+64),px(W),px(y+64)],fill=DIV,width=px(0.6))
        y+=64
    bottomnav(d,0); im.save(os.path.join(OUT,'v2_messages.png'))

# 2 群聊
def s_groupchat():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"月读会",16.5,ON,True,anchor='ma'); tx(d,(W/2,60),"12 人",10.5,ONV,anchor='ma')
    for i in range(3): d.ellipse([px(W-42+i*7),px(44),px(W-38+i*7),px(48)],fill=ONV)
    d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    y=90
    # 系统
    msg = "你已加入群聊「月读会」"
    tw=d.textlength(msg,font=f(11))/S
    rr(d,((W-tw)/2-8,y,(W+tw)/2+8,y+20),8,fill=(232,234,240)); tx(d,((W-tw)/2,y+4),msg,11,ONV)
    y+=34
    msgs=[(False,"陈默","陈","这周的共读选《寂静的春天》怎么样？","20:41",(124,168,92)),
          (False,"小满","小","赞成，我刚好有纸质版","20:45",(224,134,154)),
          (True,"月下客","月","那我也去找一本","20:52",None),
          (False,"陈默","陈","这周的共读选《寂静的春天》","20:58",(124,168,92))]
    for me,sn,si,t,tm,col in msgs:
        if me:
            tw=min(d.textlength(t,font=f(14.5))/S+24,262); x2=W-52; x1=x2-tw
            rr(d,(x1,y,x2,y+36),14,fill=BLUE); tx(d,(x1+12,y+9),t,14.5,(255,255,255))
            tx(d,(x1-5,y+28),tm,9.5,ONV,anchor='ra'); av(im,W-26,y+16,18,(91,141,239),"月")
        else:
            av(im,30,y+16,19,col,si)
            tx(d,(54,y-2),sn,10.5,ONV)
            tw=min(d.textlength(t,font=f(14.5))/S+24,262)
            rr(d,(54,y+12,54+tw,y+48),14,fill=SURF); tx(d,(66,y+21),t,14.5,ON)
            tx(d,(54+tw+6,y+40),tm,9.5,ONV)
        y+=68
    # 输入
    iy=H-56; d.rectangle([0,px(iy),px(W),px(H)],fill=SURF)
    rr(d,(12,iy+9,W-58,iy+45),20,fill=(245,246,249),outline=DIV)
    tx(d,(26,iy+22),"发消息…",13,(150,153,165))
    d.ellipse([px(W-50),px(iy+11),px(W-14),px(iy+47)],fill=BLUE)
    d.polygon([px(W-40),px(iy+29),px(W-24),px(iy+20),px(W-30),px(iy+35)],fill=(255,255,255))
    im.save(os.path.join(OUT,'v2_groupchat.png'))

# 3 群设置
def s_groupsettings():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"群聊设置",17,ON,True,anchor='ma')
    d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    y=80
    d.rectangle([0,px(y),px(W),px(y+158)],fill=SURF)
    tx(d,(16,y+10),"群成员（6）",12.5,ONV)
    members=[("月","月下客",True),("林","林夕",False),("陈","陈默",False),("小","小满",False),("苏","苏晚",False),("阿","阿岚",False)]
    for i,(ini,nm,own) in enumerate(members):
        col=(91,141,239) if own else AVC[i%6]
        cx=30+ (i%6)*62
        d.ellipse([px(cx-20),px(y+38),px(cx+20),px(y+78)],fill=col)
        d.text((px(cx),px(y+58)),ini,font=f(16,True),fill=(255,255,255),anchor='mm')
        tx(d,(cx,y+84),nm[:4],9.5,BLUE if own else ON,anchor='ma')
    y+=166
    d.rectangle([0,px(y),px(W),px(y+64)],fill=SURF)
    tx(d,(16,y+10),"群公告",12.5,ONV)
    tx(d,(16,y+32),"本周共读《寂静的春天》，周日晚 8 点",13.5,ON)
    tx(d,(16,y+50),"线上讨论。",13.5,ON)
    y+=72
    rows=[("群聊名称","月读会",None),("群主","月下客",None)]
    for t,v,_ in rows:
        d.rectangle([0,px(y),px(W),px(y+44)],fill=SURF); tx(d,(16,y+13),t,14.5,ON)
        tx(d,(W-28,y+14),v,12.5,ONV,anchor='ra'); tx(d,(W-18,y+13),"›",15,ONV); d.line([px(16),px(y+44),px(W),px(y+44)],fill=DIV,width=px(0.6)); y+=44
    # 开关
    for t,on in [("消息免打扰",False),("置顶聊天",True)]:
        d.rectangle([0,px(y),px(W),px(y+48)],fill=SURF); tx(d,(16,y+15),t,14.5,ON)
        rr(d,(W-56,y+13,W-16,y+35),11,fill=BLUE if on else (200,203,210))
        d.ellipse([px(W-33 if on else W-53),px(y+16),px(W-19 if on else W-39),px(y+32)],fill=(255,255,255))
        d.line([px(16),px(y+48),px(W),px(y+48)],fill=DIV,width=px(0.6)); y+=48
    y+=20
    rr(d,(16,y,W-16,y+44),8,fill=(255,235,235)); tx(d,(W/2,y+13),"删除并退出群聊",14.5,(214,48,48),anchor='ma')
    im.save(os.path.join(OUT,'v2_groupsettings.png'))

# 4 好友主页
def s_friend():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"详细资料",17,ON,True,anchor='ma')
    for i in range(3): d.ellipse([px(W-40+i*7),px(44),px(W-36+i*7),px(48)],fill=ON)
    d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    d.rectangle([0,px(80),px(W),px(180)],fill=SURF)
    av(im,52,130,32,(91,141,239),"林")
    tx(d,(98,104),"林夕",20,ON,True)
    tx(d,(98,132),"晚风和你",12.5,ONV)
    y=188
    for t,v in [("备注","未设置"),("地区","上海"),("个性签名","晚风和你")]:
        d.rectangle([0,px(y),px(W),px(y+46)],fill=SURF); tx(d,(16,y+14),t,14.5,ON)
        tx(d,(W-24,y+15),v,13,ONV,anchor='ra'); d.line([px(16),px(y+46),px(W),px(y+46)],fill=DIV,width=px(0.6)); y+=46
    y+=24
    rr(d,(16,y,W-16,y+48),10,fill=BLUE); tx(d,(W/2,y+14),"发消息",15,(255,255,255),True,anchor='ma')
    im.save(os.path.join(OUT,'v2_friend.png'))

# 5 发布动态
def s_publish():
    im,d=base(); status(d)
    d.line([px(20),px(52),px(32),px(44)],fill=ON,width=px(1.8)); d.line([px(20),px(52),px(32),px(60)],fill=ON,width=px(1.8))
    tx(d,(W/2,40),"发布动态",17,ON,True,anchor='ma')
    tx(d,(W-18,40),"发布",14.5,BLUE,True,anchor='ra')
    d.line([0,px(72),px(W),px(72)],fill=DIV,width=px(0.6))
    d.rectangle([0,px(80),px(W),px(300)],fill=SURF)
    tx(d,(16,96),"这一刻的想法…",15,(170,173,180))
    y=320
    for i,(lb,) in enumerate([("图片",),("拍照",),("位置",)]):
        cx=40+i*70
        rr(d,(cx-22,y,cx+22,y+44),10,fill=(240,242,247),outline=DIV)
        tx(d,(cx,y+52),lb,11,ONV,anchor='ma')
    im.save(os.path.join(OUT,'v2_publish.png'))

# 6 侧边栏
def s_drawer():
    im,d=base()
    dw=290
    d.rectangle([px(dw),0,px(W),px(H)],fill=(0,0,0))
    d.rectangle([0,0,px(dw),px(H)],fill=SURF)
    # 头部渐变
    g=Image.new('RGB',(px(dw),px(130)))
    gd=ImageDraw.Draw(g)
    for x in range(px(dw)):
        t=x/px(dw); c=tuple(int(BLUE[i]+(BLUE_D[i]-BLUE[i])*t) for i in range(3)); gd.line([(x,0),(x,px(130))],fill=c)
    im.paste(g,(0,0)); d=ImageDraw.Draw(im)
    status(d)
    d.ellipse([px(18),px(42),px(74),px(98)],fill=(255,255,255))
    d.text((px(46),px(70)),"月",font=f(20,True),fill=BLUE,anchor='mm')
    tx(d,(86,48),"月下客",17,(255,255,255),True)
    tx(d,(86,72),"月色与雪色之间，你是第三种绝色。",10.5,(230,238,255))
    items=[("我的相册","photo"),("我的收藏","star"),("我的文件","folder"),("设置","gear")]
    y=145
    for lb,ic in items:
        ix,iy=36,y+15; cc=ONV
        if ic=='photo': rr(d,(ix-9,iy-8,ix+9,iy+8),2,outline=cc,w=1.6)
        elif ic=='star':
            pts=[]
            for k in range(10):
                a=math.radians(-90+k*36); rr_=9 if k%2==0 else 4
                pts.append((px(ix+rr_*math.cos(a)),px(iy+rr_*math.sin(a))))
            d.polygon(pts,outline=cc,width=px(1.5))
        elif ic=='folder': rr(d,(ix-10,iy-6,ix+10,iy+8),2,outline=cc,w=1.6)
        elif ic=='gear':
            d.ellipse([px(ix-4),px(iy-4),px(ix+4),px(iy+4)],outline=cc,width=px(1.6))
        tx(d,(60,y+7),lb,14.5,ON)
        y+=52
    d.line([px(18),px(y+2),px(dw-18),px(y+2)],fill=DIV,width=px(0.6)); y+=12
    d.arc([px(28),px(y+8),px(42),px(y+24)],60,300,fill=ONV,width=px(1.6))
    tx(d,(60,y+8),"切换到夜间",14.5,ON)
    tx(d,(18,H-38),"月匣 · Moonbox  v0.1.1",10.5,ONV)
    im.save(os.path.join(OUT,'v2_drawer.png'))

s_msg(); s_groupchat(); s_groupsettings(); s_friend(); s_publish(); s_drawer()
print("v2 设计稿完成")
