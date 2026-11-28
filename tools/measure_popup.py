#!/usr/bin/env python3
"""量弹窗卡片与信息行的左右留白。

卡片是 #2C2C2C 的圆角胶囊，宽度远大于背景噪声，所以用"连续同色长段"
来定位卡片：逐行找长度 >= 200px 的连续 (44,44,44) 段，取并集。
用法: measure_popup.py <png> [min_run_px]
"""
import sys
from PIL import Image

p = sys.argv[1]
MIN_RUN = int(sys.argv[2]) if len(sys.argv) > 2 else 200

im = Image.open(p).convert("RGB")
W, H = im.size
px = im.load()

TOL = 4
def isc(c):
    return abs(c[0] - 44) <= TOL and abs(c[1] - 44) <= TOL and abs(c[2] - 44) <= TOL

minx, miny, maxx, maxy = W, H, -1, -1
for y in range(H):
    run = 0
    start = None
    for x in range(W):
        if isc(px[x, y]):
            if run == 0:
                start = x
            run += 1
        else:
            if run >= MIN_RUN:
                if start < minx: minx = start
                if x - 1 > maxx: maxx = x - 1
                if y < miny: miny = y
                if y > maxy: maxy = y
            run = 0
    if run >= MIN_RUN:
        if start < minx: minx = start
        if W - 1 > maxx: maxx = W - 1
        if y < miny: miny = y
        if y > maxy: maxy = y

if maxx < 0:
    print("没找到卡片（没有足够长的 #2C2C2C 连续段）")
    sys.exit(1)

cw, chh = maxx - minx + 1, maxy - miny + 1
print(f"card bbox: x {minx}..{maxx} (w={cw}), y {miny}..{maxy} (h={chh})")
print(f"px/dp = {cw/336:.3f} (若 336dp 宽应≈{(cw/336):.2f})，卡片中心 x={(minx+maxx)/2:.0f}，屏幕中心 x={W/2:.0f}")

# 信息行：卡片高 84dp，文字行中心在约 74% 高；只取 62%~84% 的窄带，
# 并避开左右圆角外的图像（那里会露出桌面/应用内容，被误判成文字）
y0 = miny + int(chh * 0.62)
y1 = miny + int(chh * 0.84)
x_lo = minx + int(cw * 0.06)
x_hi = maxx - int(cw * 0.06)

def is_text(c):
    lum = 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]
    return lum > 44 + 45 and max(c) - min(c) < 60

lx, rx = W, -1
for y in range(y0, y1):
    for x in range(x_lo, x_hi):
        if is_text(px[x, y]):
            if x < lx: lx = x
            if x > rx: rx = x

if rx < 0:
    print("没找到文字像素")
    sys.exit(1)

dp = cw / 336.0
left_pad, right_pad = lx - minx, maxx - rx
print(f"text bbox: x {lx}..{rx} (w={rx-lx+1})")
print(f"left pad  = {left_pad:4d}px ({left_pad/dp:5.1f}dp)")
print(f"right pad = {right_pad:4d}px ({right_pad/dp:5.1f}dp)")
print(f"diff      = {abs(left_pad-right_pad):4d}px ({abs(left_pad-right_pad)/dp:5.1f}dp)")
