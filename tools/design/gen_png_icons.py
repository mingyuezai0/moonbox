# -*- coding: utf-8 -*-
"""月匣图标 v2：更简洁——细圆环 + 精致弯月 + 一颗星；底部改为环内短光带基线。"""
import os, sys
sys.stdout.reconfigure(encoding='utf-8')
from PIL import Image, ImageDraw, ImageFilter

BASE = r'D:\deepseek project\Q-Like\Moonbox\app\src\main\res'
DENS = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}

def draw_icon(size, round_corner=False):
    S = size * 4
    img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # 背景渐变
    bg = Image.new('RGBA', (S, S))
    bd = ImageDraw.Draw(bg)
    c1, c2, c3 = (18, 19, 42), (34, 39, 86), (24, 54, 68)
    for y in range(S):
        t = y / (S - 1)
        if t < 0.55:
            k = t / 0.55
            col = tuple(int(c1[i] + (c2[i] - c1[i]) * k) for i in range(3))
        else:
            k = (t - 0.55) / 0.45
            col = tuple(int(c2[i] + (c3[i] - c2[i]) * k) for i in range(3))
        bd.line([(0, y), (S, y)], fill=col + (255,))

    mask = Image.new('L', (S, S), 0)
    md = ImageDraw.Draw(mask)
    if round_corner:
        md.ellipse([0, 0, S - 1, S - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.22), fill=255)
    img.paste(bg, (0, 0), mask)

    cx = cy = S / 2

    # 细圆环（更大、更细、更暗）
    ring_r = S * 0.345
    d.ellipse([cx - ring_r, cy - ring_r, cx + ring_r, cy + ring_r],
              outline=(226, 240, 255, 90), width=max(2, int(S * 0.0045)))

    # 弯月：更小更精致
    moon_r = S * 0.180
    moon = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    mdraw = ImageDraw.Draw(moon)
    mcx, mcy = cx - S * 0.006, cy - S * 0.030
    mdraw.ellipse([mcx - moon_r, mcy - moon_r, mcx + moon_r, mcy + moon_r],
                  fill=(250, 244, 216, 255))
    cut_r = S * 0.149
    ccut_x = mcx + moon_r * 0.58
    ccut_y = mcy - moon_r * 0.34
    mdraw.ellipse([ccut_x - cut_r, ccut_y - cut_r, ccut_x + cut_r, ccut_y + cut_r],
                  fill=(0, 0, 0, 0))
    img.alpha_composite(moon)

    # 环内底部长短基线（"匣"的极简暗示）
    bw = S * 0.150
    by = cy + S * 0.205
    d.rounded_rectangle([cx - bw, by, cx + bw, by + S * 0.026],
                        radius=int(S * 0.014), fill=(167, 216, 255, 165))

    # 一颗主星 + 一颗微星
    sx, sy = cx + S * 0.235, cy - S * 0.245
    sr = S * 0.020
    d.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=(255, 255, 255, 235))
    sx2, sy2 = cx - S * 0.255, cy + S * 0.075
    sr2 = S * 0.010
    d.ellipse([sx2 - sr2, sy2 - sr2, sx2 + sr2, sy2 + sr2], fill=(255, 255, 255, 150))

    return img.resize((size, size), Image.LANCZOS)

for dens, px in DENS.items():
    outdir = os.path.join(BASE, f'mipmap-{dens}')
    os.makedirs(outdir, exist_ok=True)
    draw_icon(px, False).save(os.path.join(outdir, 'ic_launcher.png'))
    draw_icon(px, True).save(os.path.join(outdir, 'ic_launcher_round.png'))

draw_icon(512, False).save(r'D:\deepseek project\Q-Like\Moonbox\tools\icon_preview.png')
print('v2 完成')
