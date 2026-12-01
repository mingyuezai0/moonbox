# -*- coding: utf-8 -*-
"""生成月匣所需的极简线性图标（24dp 矢量），不依赖 material-icons-extended。"""
import os, sys
sys.stdout.reconfigure(encoding='utf-8')

OUT = r'D:\deepseek project\Q-Like\Moonbox\app\src\main\res\drawable'
os.makedirs(OUT, exist_ok=True)

def vec(name, paths, stroke=False):
    """paths: list of (pathData, mode) mode='fill'|'stroke'"""
    body = []
    for d, mode in paths:
        if mode == 'stroke' or stroke:
            body.append(
                '    <path android:pathData="%s" android:strokeColor="#FF000000" '
                'android:strokeWidth="1.8" android:strokeLineCap="round" '
                'android:strokeLineJoin="round" android:fillColor="#00000000"/>' % d)
        else:
            body.append('    <path android:pathData="%s" android:fillColor="#FF000000"/>' % d)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
           '    android:width="24dp" android:height="24dp"\n'
           '    android:viewportWidth="24" android:viewportHeight="24"\n'
           '    android:tint="?attr/colorControlNormal">\n'
           + '\n'.join(body) + '\n</vector>\n')
    # tint attr may not resolve; use no tint (Compose applies tint)
    xml = xml.replace('\n    android:tint="?attr/colorControlNormal"', '')
    open(os.path.join(OUT, name + '.xml'), 'w', encoding='utf-8').write(xml)

# 消息：气泡
vec('ic_chat', [("M4,5 h16 a1,1 0 0 1 1,1 v10 a1,1 0 0 1 -1,1 h-9 l-4,3 v-3 h-3 a1,1 0 0 1 -1,-1 v-10 a1,1 0 0 1 1,-1 z", 'stroke'),
                ("M7.5,10 h9 M7.5,13 h6", 'stroke')])

# 动态：指南针
vec('ic_explore', [("M12,3 a9,9 0 1 0 0.01,0", 'stroke'),
                   ("M15.2,8.8 L13.4,13.4 L8.8,15.2 L10.6,10.6 Z", 'stroke')])

# 联系人：两人
vec('ic_contacts', [("M9,11 a3.2,3.2 0 1 0 0.01,0", 'stroke'),
                    ("M3.5,19.5 c0,-3 2.5,-5 5.5,-5 s5.5,2 5.5,5", 'stroke'),
                    ("M16,11.2 a2.6,2.6 0 1 0 0.01,0", 'stroke'),
                    ("M15,14.6 c2.4,0.2 4.5,2 4.5,4.9", 'stroke')])

# 菜单
vec('ic_menu', [("M4,7 h16 M4,12 h16 M4,17 h16", 'stroke')])

# 账号：单人
vec('ic_person', [("M12,11.5 a3.5,3.5 0 1 0 0.01,0", 'stroke'),
                  ("M5,19.5 c0,-3.3 3.1,-5.5 7,-5.5 s7,2.2 7,5.5", 'stroke')])

# 相册
vec('ic_photo', [("M4,5 h16 a1,1 0 0 1 1,1 v12 a1,1 0 0 1 -1,1 h-16 a1,1 0 0 1 -1,-1 v-12 a1,1 0 0 1 1,-1 z", 'stroke'),
                 ("M4,16 l5,-5 4,4 3,-3 4,4", 'stroke'),
                 ("M16.5,9 a1.3,1.3 0 1 0 0.01,0", 'stroke')])

# 收藏：星
vec('ic_star', [("M12,4 l2.4,5 5.6,0.6 -4.1,3.8 1.1,5.5 -5,-2.8 -5,2.8 1.1,-5.5 -4.1,-3.8 5.6,-0.6 z", 'stroke')])

# 文件：文件夹
vec('ic_folder', [("M3.5,6.5 h6 l2,2.2 h9 a1,1 0 0 1 1,1 v8.8 a1,1 0 0 1 -1,1 h-17 a1,1 0 0 1 -1,-1 v-11 a1,1 0 0 1 1,-1 z", 'stroke')])

# 设置：齿轮（简化）
vec('ic_settings', [("M12,9 a3,3 0 1 0 0.01,0", 'stroke'),
                    ("M12,3.2 v2.2 M12,18.6 v2.2 M20.8,12 h-2.2 M5.4,12 h-2.2 M18.2,5.8 l-1.6,1.6 M7.4,16.6 l-1.6,1.6 M18.2,18.2 l-1.6,-1.6 M7.4,7.4 l-1.6,-1.6", 'stroke')])

# 右箭头（chevron）
vec('ic_chevron_right', [("M9.5,6 l6,6 -6,6", 'stroke')])

# 返回
vec('ic_arrow_back', [("M19,12 h-14 M11,5 l-7,7 7,7", 'stroke')])

# 发送
vec('ic_send', [("M4.5,11.2 l15.5,-6.7 -5.5,15.6 -3,-6.1 z", 'stroke'),
                ("M11.5,14 l8.5,-9.5", 'stroke')])

# 夜间：月
vec('ic_moon', [("M20,14.2 a8,8 0 1 1 -9.6,-9.7 a6.6,6.6 0 0 0 9.6,9.7 z", 'stroke')])

# 日间：太阳
vec('ic_sun', [("M12,8 a4,4 0 1 0 0.01,0", 'stroke'),
               ("M12,2.5 v2.2 M12,19.3 v2.2 M2.5,12 h2.2 M19.3,12 h2.2 M5.2,5.2 l1.6,1.6 M17.2,17.2 l1.6,1.6 M18.8,5.2 l-1.6,1.6 M6.8,17.2 l-1.6,1.6", 'stroke')])

# 文档
vec('ic_doc', [("M7,3.5 h7 l4,4 v13 a1,1 0 0 1 -1,1 h-10 a1,1 0 0 1 -1,-1 v-16 a1,1 0 0 1 1,-1 z", 'stroke'),
               ("M14,3.5 v4 h4", 'stroke'),
               ("M9,13 h6 M9,16 h6", 'stroke')])

print('生成 %d 个图标' % len([f for f in os.listdir(OUT) if f.endswith('.xml')]))
