# -*- coding: utf-8 -*-
"""
生成「月匣 Moonbox」自适应图标矢量资源。
设计：深夜蓝紫渐变背景 + 月光乳白弯月 + 一道细光晕 + 底部极简匣子光带。
输出自适应图标 XML（API 26+）与兼容用的 mipmap 位图（API 24-25 由 adaptive icon 之外的 PNG 兜底）。
"""
import os, sys, math
sys.stdout.reconfigure(encoding='utf-8')

BASE = r'D:\deepseek project\Q-Like\Moonbox\app\src\main\res'

# ---- 自适应图标：前景矢量（108x108 viewport，安全区 66x66 居中）----
FG = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">

    <!-- 外圈柔和光环 -->
    <path
        android:fillColor="#00000000"
        android:strokeColor="#66E8F4FF"
        android:strokeWidth="1.6"
        android:strokeAlpha="0.45"
        android:pathData="M54,22 a32,32 0 1,0 0.01,0" />

    <!-- 弯月主体：大圆减去偏移小圆 -->
    <path
        android:fillColor="#FFF6ECC9"
        android:fillAlpha="0.98"
        android:pathData="M54,26
            A28,28 0 1,0 54,82
            A22,22 0 1,1 54,26 Z" />

    <!-- 月牙内侧高光 -->
    <path
        android:fillColor="#B3FFFFFF"
        android:fillAlpha="0.55"
        android:pathData="M50,34
            A20,20 0 0,1 50,74
            A16,16 0 0,0 50,34 Z" />

    <!-- 匣子：底部发光横带（极简几何）-->
    <path
        android:fillColor="#B3A7D8FF"
        android:pathData="M38,88 h32 a2,2 0 0,1 0,4 h-32 a2,2 0 0,1 0,-4 Z" />

    <!-- 星光两点 -->
    <path android:fillColor="#E6FFFFFF" android:pathData="M74,34 m-1.6,0 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0" />
    <path android:fillColor="#99FFFFFF" android:pathData="M30,62 m-1.1,0 a1.1,1.1 0 1,0 2.2,0 a1.1,1.1 0 1,0 -2.2,0" />
</vector>
'''

# ---- 背景矢量：深夜蓝紫渐层 ----
BG = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0 h108 v108 h-108 Z">
        <aapt:attr xmlns:aapt="http://schemas.android.com/aapt" name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0" android:startY="0"
                android:endX="108" android:endY="108"
                android:startColor="#FF14152E"
                android:centerColor="#FF252A5C"
                android:endColor="#FF1B3B4A" />
        </aapt:attr>
    </path>
</vector>
'''

# ---- 自适应图标描述 ----
ADAPTIVE = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
'''

open(os.path.join(BASE, 'drawable', 'ic_launcher_foreground.xml'), 'w', encoding='utf-8').write(FG)
open(os.path.join(BASE, 'drawable', 'ic_launcher_background.xml'), 'w', encoding='utf-8').write(BG)
open(os.path.join(BASE, 'mipmap-anydpi-v26', 'ic_launcher.xml'), 'w', encoding='utf-8').write(ADAPTIVE)
open(os.path.join(BASE, 'mipmap-anydpi-v26', 'ic_launcher_round.xml'), 'w', encoding='utf-8').write(ADAPTIVE)
print('矢量图标已生成')
