"""
琉璃音乐 · 内置图片生成脚本（纯程序绘制，无需联网 / AI 模型）
输出到 app/src/main/res/drawable-nodpi/：
  cover_gf_1..5   古风默认封面（歌曲没有封面时随机用）
  style_*         风格推荐封面（与风格主题对应）
  banner_1..4     个人主页头图
用法：python tools/gen_art.py
"""
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "drawable-nodpi")
os.makedirs(OUT, exist_ok=True)


# ---------------------------------------------------------------- 基础工具

def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def gradient(w, h, stops):
    """stops: [(pos, '#rrggbb'), ...] 纵向渐变"""
    arr = np.zeros((h, w, 4), dtype=np.uint8)
    cols = [(p, hexc(c)) for p, c in stops]
    for y in range(h):
        t = y / (h - 1)
        for i in range(len(cols) - 1):
            p0, c0 = cols[i]
            p1, c1 = cols[i + 1]
            if p0 <= t <= p1:
                k = (t - p0) / max(p1 - p0, 1e-6)
                arr[y, :] = lerp(c0, c1, k)
                break
    return Image.fromarray(arr, "RGBA")


def layer(w, h, white=False):
    # 浅色图层用“透明白”做底，模糊时边缘不会发灰
    return Image.new("RGBA", (w, h), (255, 255, 255, 0) if white else (0, 0, 0, 0))


def glow_circle(img, cx, cy, r, color, glow=2.6, glow_alpha=120):
    w, h = img.size
    g = layer(w, h, white=True)
    d = ImageDraw.Draw(g)
    d.ellipse([cx - r * glow, cy - r * glow, cx + r * glow, cy + r * glow], fill=color[:3] + (glow_alpha,))
    g = g.filter(ImageFilter.GaussianBlur(r * 1.1))
    img.alpha_composite(g)
    c = layer(w, h, white=True)
    ImageDraw.Draw(c).ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)
    img.alpha_composite(c.filter(ImageFilter.GaussianBlur(1.2)))


def ridge(w, base_y, amp, rough, seed, steps=9):
    """中点位移生成山脊线"""
    rnd = random.Random(seed)
    pts = [base_y + rnd.uniform(-amp, amp), base_y + rnd.uniform(-amp, amp)]
    disp = amp
    for _ in range(steps):
        new = []
        for i in range(len(pts) - 1):
            new.append(pts[i])
            new.append((pts[i] + pts[i + 1]) / 2 + rnd.uniform(-disp, disp))
        new.append(pts[-1])
        pts = new
        disp *= rough
    xs = np.linspace(0, w, len(pts))
    return list(zip(xs, pts))


def mountains(img, layers, seed=1):
    """layers: [(base_y, amp, color, blur)]，由远及近"""
    w, h = img.size
    for i, (by, amp, col, blur) in enumerate(layers):
        m = layer(w, h)
        line = ridge(w, by, amp, 0.55, seed * 31 + i)
        poly = [(0, h)] + line + [(w, h)]
        ImageDraw.Draw(m).polygon(poly, fill=col)
        if blur:
            m = m.filter(ImageFilter.GaussianBlur(blur))
        img.alpha_composite(m)
        # 山间薄雾
        mist = layer(w, h, white=True)
        md = ImageDraw.Draw(mist)
        md.rectangle([0, by + amp * 0.2, w, by + amp * 1.6], fill=(255, 255, 255, 38))
        img.alpha_composite(mist.filter(ImageFilter.GaussianBlur(amp * 0.9 + 6)))


def petals(img, n, color, seed, size=(6, 12)):
    w, h = img.size
    rnd = random.Random(seed)
    p = layer(w, h)
    for _ in range(n):
        s = rnd.uniform(*size)
        x, y = rnd.uniform(0, w), rnd.uniform(0, h)
        pet = layer(int(s * 3), int(s * 3))
        ImageDraw.Draw(pet).ellipse([s * 0.5, s, s * 2.5, s * 2], fill=color[:3] + (rnd.randint(150, 235),))
        pet = pet.rotate(rnd.uniform(0, 360), resample=Image.BICUBIC)
        p.alpha_composite(pet, (int(x), int(y)))
    img.alpha_composite(p.filter(ImageFilter.GaussianBlur(0.6)))


def blossom_branch(img, x0, y0, ang, length, depth, color, flower, seed):
    w, h = img.size
    rnd = random.Random(seed)
    br = layer(w, h)
    fl = layer(w, h)
    bd = ImageDraw.Draw(br)
    fd = ImageDraw.Draw(fl)

    def grow(x, y, a, l, d, wid):
        if d == 0 or l < 6:
            for _ in range(3):
                fx, fy = x + rnd.uniform(-10, 10), y + rnd.uniform(-10, 10)
                r = rnd.uniform(5, 10)
                for k in range(5):
                    t = k * 2 * math.pi / 5 + rnd.random()
                    px, py = fx + math.cos(t) * r * 0.8, fy + math.sin(t) * r * 0.8
                    fd.ellipse([px - r * 0.6, py - r * 0.6, px + r * 0.6, py + r * 0.6], fill=flower)
                fd.ellipse([fx - 2, fy - 2, fx + 2, fy + 2], fill=(255, 230, 150, 255))
            return
        x2 = x + math.cos(a) * l
        y2 = y + math.sin(a) * l
        bd.line([x, y, x2, y2], fill=color, width=max(1, int(wid)))
        n = rnd.choice([1, 2, 2, 3])
        for _ in range(n):
            grow(x2, y2, a + rnd.uniform(-0.7, 0.7), l * rnd.uniform(0.6, 0.8), d - 1, wid * 0.7)
        if rnd.random() < 0.5:
            fx, fy = x2, y2
            r = rnd.uniform(4, 8)
            fd.ellipse([fx - r, fy - r, fx + r, fy + r], fill=flower)

    grow(x0, y0, ang, length, depth, 9)
    img.alpha_composite(br.filter(ImageFilter.GaussianBlur(0.5)))
    img.alpha_composite(fl.filter(ImageFilter.GaussianBlur(0.4)))


def bamboo(img, x, top, bottom, width, color, seed, leaves=True):
    w, h = img.size
    rnd = random.Random(seed)
    b = layer(w, h)
    d = ImageDraw.Draw(b)
    d.rectangle([x - width / 2, top, x + width / 2, bottom], fill=color)
    y = bottom
    while y > top:
        seg = rnd.uniform(60, 110)
        y -= seg
        d.rectangle([x - width / 2 - 1.5, y - 2, x + width / 2 + 1.5, y + 2], fill=lerp(color, (0, 0, 0, 255), 0.25))
        if leaves and rnd.random() < 0.6:
            side = rnd.choice([-1, 1])
            for k in range(rnd.randint(2, 4)):
                lx = x + side * width / 2
                ly = y + k * 6
                L = rnd.uniform(45, 85)
                a = math.radians(rnd.uniform(15, 55)) * side
                ex, ey = lx + math.cos(a) * L * side * side, ly + math.sin(abs(a)) * L * 0.6
                mx, my = (lx + ex) / 2, (ly + ey) / 2
                nx, ny = -(ey - ly) * 0.12, (ex - lx) * 0.12
                d.polygon([(lx, ly), (mx + nx, my + ny), (ex, ey), (mx - nx, my - ny)], fill=color)
    img.alpha_composite(b)


def pavilion(img, cx, base, s, color):
    w, h = img.size
    p = layer(w, h)
    d = ImageDraw.Draw(p)
    # 台基
    d.rectangle([cx - s * 1.1, base - s * 0.12, cx + s * 1.1, base], fill=color)
    # 柱子
    for k in (-0.8, -0.3, 0.3, 0.8):
        d.rectangle([cx + k * s - s * 0.04, base - s * 0.9, cx + k * s + s * 0.04, base - s * 0.1], fill=color)
    # 两层飞檐屋顶
    for level, (yy, ww) in enumerate([(base - s * 0.9, 1.35), (base - s * 1.45, 0.95)]):
        roof = []
        steps = 24
        for i in range(steps + 1):
            t = i / steps
            xx = cx - s * ww + t * 2 * s * ww
            curve = (abs(t - 0.5) * 2) ** 3
            roof.append((xx, yy - s * 0.32 + curve * s * 0.22 - (1 - abs(t - 0.5) * 2) * s * 0.08))
        roof += [(cx + s * ww * 0.85, yy), (cx - s * ww * 0.85, yy)]
        d.polygon(roof, fill=color)
        if level == 0:
            d.rectangle([cx - s * 0.6, yy - s * 0.55, cx + s * 0.6, yy - s * 0.25], fill=color)
    d.polygon([(cx, base - s * 2.05), (cx - s * 0.05, base - s * 1.75), (cx + s * 0.05, base - s * 1.75)], fill=color)
    img.alpha_composite(p)


def birds(img, n, color, seed, area):
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    x0, y0, x1, y1 = area
    for _ in range(n):
        x, y = rnd.uniform(x0, x1), rnd.uniform(y0, y1)
        s = rnd.uniform(5, 11)
        d.line([(x - s, y - s * 0.4), (x, y), (x + s, y - s * 0.5)], fill=color, width=2)


def lantern(img, cx, cy, s):
    w, h = img.size
    glow_circle(img, cx, cy, s * 0.9, (255, 140, 60, 0), glow=2.8, glow_alpha=110)
    l = layer(w, h)
    d = ImageDraw.Draw(l)
    d.line([cx, cy - s * 2.2, cx, cy - s], fill=(60, 30, 20, 255), width=2)
    d.rectangle([cx - s * 0.45, cy - s * 1.1, cx + s * 0.45, cy - s * 0.9], fill=(90, 50, 30, 255))
    d.ellipse([cx - s * 0.85, cy - s, cx + s * 0.85, cy + s], fill=(230, 60, 50, 255))
    d.ellipse([cx - s * 0.45, cy - s * 0.85, cx + s * 0.45, cy + s * 0.85], fill=(255, 120, 80, 255))
    d.rectangle([cx - s * 0.45, cy + s * 0.9, cx + s * 0.45, cy + s * 1.1], fill=(90, 50, 30, 255))
    d.line([cx, cy + s * 1.1, cx, cy + s * 1.7], fill=(230, 180, 60, 255), width=3)
    img.alpha_composite(l)


def snow(img, n, seed):
    w, h = img.size
    rnd = random.Random(seed)
    s = layer(w, h)
    d = ImageDraw.Draw(s)
    for _ in range(n):
        x, y, r = rnd.uniform(0, w), rnd.uniform(0, h), rnd.uniform(1, 3.4)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255, rnd.randint(120, 230)))
    img.alpha_composite(s.filter(ImageFilter.GaussianBlur(0.8)))


def stars(img, n, seed, ymax=0.6):
    w, h = img.size
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    for _ in range(n):
        x, y = rnd.uniform(0, w), rnd.uniform(0, h * ymax)
        r = rnd.choice([0.6, 0.8, 1.0, 1.4])
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255, rnd.randint(90, 230)))


def bokeh(img, n, colors, seed, rmin=10, rmax=40):
    w, h = img.size
    rnd = random.Random(seed)
    b = layer(w, h)
    d = ImageDraw.Draw(b)
    for _ in range(n):
        x, y, r = rnd.uniform(0, w), rnd.uniform(0, h), rnd.uniform(rmin, rmax)
        c = hexc(rnd.choice(colors), rnd.randint(40, 110))
        d.ellipse([x - r, y - r, x + r, y + r], fill=c)
    img.alpha_composite(b.filter(ImageFilter.GaussianBlur(3)))


def water(img, y0, color, seed):
    w, h = img.size
    rnd = random.Random(seed)
    wl = layer(w, h)
    d = ImageDraw.Draw(wl)
    d.rectangle([0, y0, w, h], fill=color)
    for _ in range(int((h - y0) / 3)):
        y = rnd.uniform(y0, h)
        x = rnd.uniform(-50, w)
        L = rnd.uniform(30, 160)
        d.line([x, y, x + L, y], fill=(255, 255, 255, rnd.randint(10, 45)), width=1)
    img.alpha_composite(wl)


def reflection(img, cx, y0, r, color):
    w, h = img.size
    l = layer(w, h)
    d = ImageDraw.Draw(l)
    for i in range(14):
        yy = y0 + 8 + i * (r * 0.22)
        ww = r * (1.0 - i * 0.05)
        d.line([cx - ww, yy, cx + ww, yy], fill=color[:3] + (max(20, 150 - i * 9),), width=3)
    img.alpha_composite(l.filter(ImageFilter.GaussianBlur(1.5)))


def grain(img, amount=10, seed=0):
    w, h = img.size
    rng = np.random.default_rng(seed)
    arr = np.array(img).astype(np.int16)
    noise = rng.integers(-amount, amount + 1, (h, w, 1))
    arr[..., :3] = np.clip(arr[..., :3] + noise, 0, 255)
    return Image.fromarray(arr.astype(np.uint8), "RGBA")


def vignette(img, strength=0.45):
    w, h = img.size
    yy, xx = np.mgrid[0:h, 0:w]
    d = np.sqrt(((xx - w / 2) / (w / 2)) ** 2 + ((yy - h / 2) / (h / 2)) ** 2)
    v = np.clip(1 - strength * (d ** 2) / 2, 0, 1)
    arr = np.array(img).astype(np.float32)
    arr[..., :3] *= v[..., None]
    return Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGBA")


def save(img, name, q=86):
    img = grain(img, 6, hash(name) & 0xffff)
    img.convert("RGB").save(os.path.join(OUT, name + ".jpg"), quality=q, optimize=True, progressive=True)
    print("saved", name)


# ---------------------------------------------------------------- 古风封面 ×5

def gf_moon_bamboo(w, h, seed=11):
    img = gradient(w, h, [(0, "#0f1f3d"), (0.55, "#2d4f7c"), (1, "#a9c3d9")])
    stars(img, 70, seed)
    glow_circle(img, w * 0.66, h * 0.28, w * 0.13, hexc("#fff6dc"), glow=2.4, glow_alpha=90)
    mountains(img, [(h * 0.60, h * 0.06, hexc("#3d5d84"), 1.5), (h * 0.70, h * 0.05, hexc("#27426a"), 0.8)], seed)
    for i, x in enumerate([w * 0.08, w * 0.17, w * 0.86, w * 0.95]):
        bamboo(img, x, -20, h, w * 0.022, hexc("#0c1a2c"), seed + i)
    petals(img, 18, hexc("#dfe9ff"), seed, (3, 6))
    return vignette(img)


def gf_jiangnan_rain(w, h, seed=22):
    img = gradient(w, h, [(0, "#c9d6d3"), (0.6, "#e7ece6"), (1, "#9fb7b3")])
    mountains(img, [(h * 0.42, h * 0.08, hexc("#b4c5c2", 200), 2), (h * 0.52, h * 0.07, hexc("#8ea6a3", 220), 1.5),
                    (h * 0.62, h * 0.05, hexc("#5e7a78"), 1)], seed)
    water(img, h * 0.70, hexc("#7f9c99", 230), seed)
    # 小船与蓑衣人
    d = ImageDraw.Draw(img)
    bx, by = w * 0.42, h * 0.80
    d.polygon([(bx - 60, by), (bx + 70, by), (bx + 50, by + 14), (bx - 45, by + 14)], fill=hexc("#2b3a3a"))
    d.polygon([(bx - 8, by - 34), (bx + 18, by - 8), (bx - 30, by - 8)], fill=hexc("#2b3a3a"))
    d.line([bx + 40, by - 2, bx + 110, by - 60], fill=hexc("#2b3a3a"), width=2)
    # 雨丝
    rnd = random.Random(seed)
    rain = layer(w, h)
    rd = ImageDraw.Draw(rain)
    for _ in range(260):
        x, y = rnd.uniform(0, w), rnd.uniform(0, h)
        rd.line([x, y, x - 6, y + 26], fill=(255, 255, 255, 70), width=1)
    img.alpha_composite(rain)
    blossom_branch(img, w * 1.02, h * 0.05, math.radians(160), w * 0.22, 5, hexc("#3b2a26"), hexc("#f3c6cf", 230), seed)
    return vignette(img, 0.3)


def gf_peach_blossom(w, h, seed=33):
    img = gradient(w, h, [(0, "#ffd9e2"), (0.5, "#ffeef0"), (1, "#f6c1cf")])
    glow_circle(img, w * 0.28, h * 0.30, w * 0.16, hexc("#fff1e6"), glow=2.0, glow_alpha=120)
    mountains(img, [(h * 0.72, h * 0.05, hexc("#e9b5c4", 200), 2), (h * 0.80, h * 0.04, hexc("#d996ab", 220), 1)], seed)
    blossom_branch(img, -10, h * 0.18, math.radians(-15), w * 0.30, 6, hexc("#5a3a3a"), hexc("#ff9fbd", 235), seed)
    blossom_branch(img, w + 10, h * 0.62, math.radians(200), w * 0.26, 5, hexc("#5a3a3a"), hexc("#ffc2d4", 235), seed + 1)
    petals(img, 60, hexc("#ff9fbd"), seed)
    return vignette(img, 0.25)


def gf_snow_lantern(w, h, seed=44):
    img = gradient(w, h, [(0, "#1b2340"), (0.6, "#3a4a72"), (1, "#c7d2e6")])
    mountains(img, [(h * 0.58, h * 0.07, hexc("#dfe6f3", 230), 1.5), (h * 0.70, h * 0.05, hexc("#b9c6dc"), 1)], seed)
    pavilion(img, w * 0.5, h * 0.86, w * 0.17, hexc("#141a2e"))
    d = ImageDraw.Draw(img)
    d.rectangle([0, h * 0.86, w, h], fill=hexc("#e9eef7"))
    lantern(img, w * 0.22, h * 0.36, w * 0.045)
    lantern(img, w * 0.78, h * 0.32, w * 0.05)
    snow(img, 320, seed)
    return vignette(img)


def gf_sunset_pavilion(w, h, seed=55):
    img = gradient(w, h, [(0, "#3b1f4a"), (0.45, "#c2556b"), (0.75, "#f5a35c"), (1, "#f7d28c")])
    glow_circle(img, w * 0.5, h * 0.62, w * 0.14, hexc("#ffe3a3"), glow=3.0, glow_alpha=140)
    mountains(img, [(h * 0.64, h * 0.07, hexc("#7a3a55", 230), 1.5), (h * 0.74, h * 0.05, hexc("#4a2340"), 1)], seed)
    water(img, h * 0.80, hexc("#5a2a44", 240), seed)
    reflection(img, w * 0.5, h * 0.80, w * 0.12, hexc("#ffd28a"))
    pavilion(img, w * 0.2, h * 0.80, w * 0.11, hexc("#24112a"))
    birds(img, 7, hexc("#2a1530"), seed, (w * 0.45, h * 0.15, w * 0.9, h * 0.4))
    return vignette(img)


# ---------------------------------------------------------------- 风格封面 ×12

def st_guofeng(w, h):
    img = gf_sunset_pavilion(w, h, 101)
    petals(img, 30, hexc("#ffc2d4"), 102)
    return img


def st_healing(w, h, seed=201):
    img = gradient(w, h, [(0, "#bfe3ff"), (0.6, "#fff0f5"), (1, "#ffe0c2")])
    glow_circle(img, w * 0.7, h * 0.25, w * 0.12, hexc("#fffbe6"), glow=3, glow_alpha=150)
    rnd = random.Random(seed)
    cl = layer(w, h, white=True)
    d = ImageDraw.Draw(cl)
    for _ in range(9):
        x, y, r = rnd.uniform(0, w), rnd.uniform(h * 0.35, h * 0.7), rnd.uniform(40, 90)
        d.ellipse([x - r * 1.6, y - r, x + r * 1.6, y + r], fill=(255, 255, 255, 210))
    img.alpha_composite(cl.filter(ImageFilter.GaussianBlur(14)))
    # 小花丛
    fd = ImageDraw.Draw(img)
    for _ in range(40):
        x, y = rnd.uniform(0, w), rnd.uniform(h * 0.8, h)
        c = hexc(rnd.choice(["#ff9fbd", "#ffd36b", "#a8d8ff", "#ffffff"]))
        r = rnd.uniform(4, 8)
        fd.line([x, y, x, y + 30], fill=hexc("#7cbf8e"), width=2)
        fd.ellipse([x - r, y - r, x + r, y + r], fill=c)
    return img


def st_focus(w, h, seed=301):
    img = gradient(w, h, [(0, "#0e1a33"), (1, "#24406b")])
    stars(img, 60, seed, 0.5)
    glow_circle(img, w * 0.72, h * 0.22, w * 0.08, hexc("#f6f1d8"), glow=2.4, glow_alpha=80)
    d = ImageDraw.Draw(img)
    # 窗框
    d.rectangle([w * 0.1, h * 0.08, w * 0.9, h * 0.62], outline=hexc("#0a1222"), width=14)
    d.line([w * 0.5, h * 0.08, w * 0.5, h * 0.62], fill=hexc("#0a1222"), width=10)
    # 书桌 + 台灯光晕 + 书
    d.rectangle([0, h * 0.74, w, h], fill=hexc("#1a1410"))
    glow_circle(img, w * 0.3, h * 0.68, w * 0.05, hexc("#ffd58a"), glow=4, glow_alpha=120)
    d = ImageDraw.Draw(img)
    d.polygon([(w * 0.22, h * 0.70), (w * 0.38, h * 0.70), (w * 0.33, h * 0.62), (w * 0.27, h * 0.62)], fill=hexc("#e8b75c"))
    d.line([w * 0.30, h * 0.70, w * 0.30, h * 0.74], fill=hexc("#c9a050"), width=4)
    for i, c in enumerate(["#c25b5b", "#5b8bc2", "#e6c35c", "#6cb38a"]):
        d.rectangle([w * 0.55 + i * 22, h * 0.60 + i * 3, w * 0.55 + i * 22 + 18, h * 0.74], fill=hexc(c))
    return vignette(img)


def st_night(w, h, seed=401):
    img = gradient(w, h, [(0, "#120b2a"), (0.6, "#3b2466"), (1, "#7a3f7a")])
    stars(img, 90, seed)
    glow_circle(img, w * 0.25, h * 0.2, w * 0.09, hexc("#fff3d6"), glow=2.5, glow_alpha=90)
    d = ImageDraw.Draw(img)
    d.ellipse([w * 0.25 - w * 0.06, h * 0.2 - w * 0.11, w * 0.25 + w * 0.12, h * 0.2 + w * 0.05], fill=hexc("#1d1340"))
    rnd = random.Random(seed)
    x = 0
    while x < w:
        bw = rnd.uniform(30, 70)
        bh = rnd.uniform(h * 0.15, h * 0.45)
        d.rectangle([x, h - bh, x + bw, h], fill=hexc("#0c0820"))
        for wy in range(int(h - bh + 10), int(h - 10), 16):
            for wx in range(int(x + 6), int(x + bw - 6), 12):
                if rnd.random() < 0.3:
                    d.rectangle([wx, wy, wx + 5, wy + 7], fill=hexc(rnd.choice(["#ffd27a", "#ffb3d1", "#a8d8ff"]), 220))
        x += bw + 2
    return vignette(img)


def st_sport(w, h, seed=501):
    img = gradient(w, h, [(0, "#ff512f"), (1, "#f09819")])
    rnd = random.Random(seed)
    l = layer(w, h)
    d = ImageDraw.Draw(l)
    for _ in range(26):
        y = rnd.uniform(-h * 0.2, h * 1.2)
        d.line([-50, y, w + 50, y - w * 0.6], fill=(255, 255, 255, rnd.randint(30, 110)), width=rnd.randint(2, 14))
    img.alpha_composite(l.filter(ImageFilter.GaussianBlur(1)))
    d = ImageDraw.Draw(img)
    for r, a in [(w * 0.32, 60), (w * 0.22, 90), (w * 0.12, 140)]:
        d.ellipse([w * 0.62 - r, h * 0.62 - r, w * 0.62 + r, h * 0.62 + r], outline=(255, 255, 255, a), width=8)
    return img


def st_electronic(w, h, seed=601):
    img = gradient(w, h, [(0, "#0b0221"), (0.55, "#2b0b4f"), (1, "#0b0221")])
    # 合成器太阳
    sun = layer(w, h)
    sd = ImageDraw.Draw(sun)
    cx, cy, r = w / 2, h * 0.48, w * 0.24
    for y in range(int(cy - r), int(cy + r)):
        t = (y - (cy - r)) / (2 * r)
        half = math.sqrt(max(r * r - (y - cy) ** 2, 0))
        if t > 0.5 and int(y) % 14 < 4 + (t - 0.5) * 10:
            continue
        sd.line([cx - half, y, cx + half, y], fill=lerp(hexc("#ffd23f"), hexc("#ff3c8e"), t))
    img.alpha_composite(sun)
    glow_circle(img, cx, cy, r * 0.5, hexc("#ff3c8e", 0), glow=3.5, glow_alpha=70)
    # 透视网格
    d = ImageDraw.Draw(img)
    hy = h * 0.62
    d.rectangle([0, hy, w, h], fill=hexc("#12032b"))
    for i in range(-12, 13):
        d.line([w / 2 + i * 12, hy, w / 2 + i * 90, h], fill=hexc("#ff3cf2", 160), width=2)
    y = hy
    k = 6
    while y < h:
        d.line([0, y, w, y], fill=hexc("#3cf2ff", 150), width=2)
        y += k
        k *= 1.35
    return img


def st_folk(w, h, seed=701):
    img = gradient(w, h, [(0, "#f7b267"), (0.5, "#f4845f"), (1, "#7d4e57")])
    glow_circle(img, w * 0.7, h * 0.52, w * 0.1, hexc("#fff0c9"), glow=3, glow_alpha=150)
    mountains(img, [(h * 0.62, h * 0.04, hexc("#a8584f", 230), 1), (h * 0.72, h * 0.03, hexc("#5e3640"), 0.5)], seed)
    d = ImageDraw.Draw(img)
    # 一棵孤树
    tx, ty = w * 0.26, h * 0.74
    d.line([tx, ty, tx, ty - h * 0.22], fill=hexc("#2a1a1e"), width=8)
    rnd = random.Random(seed)
    for _ in range(40):
        x, y, r = tx + rnd.uniform(-60, 60), ty - h * 0.25 + rnd.uniform(-40, 30), rnd.uniform(14, 30)
        d.ellipse([x - r, y - r, x + r, y + r], fill=hexc("#2a1a1e"))
    birds(img, 5, hexc("#3a2228"), seed, (w * 0.45, h * 0.15, w * 0.95, h * 0.38))
    return vignette(img)


def st_jazz(w, h, seed=801):
    img = gradient(w, h, [(0, "#2b1a12"), (1, "#5a3420")])
    bokeh(img, 40, ["#ffb35c", "#ffd88a", "#ff8a5c"], seed, 10, 45)
    d = ImageDraw.Draw(img)
    cx, cy, r = w * 0.55, h * 0.58, w * 0.34
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=hexc("#0d0b0a"))
    for k in range(10, int(r * 0.9), 6):
        d.ellipse([cx - k, cy - k, cx + k, cy + k], outline=(255, 255, 255, 14), width=1)
    d.ellipse([cx - r * 0.3, cy - r * 0.3, cx + r * 0.3, cy + r * 0.3], fill=hexc("#c9873c"))
    d.ellipse([cx - 5, cy - 5, cx + 5, cy + 5], fill=hexc("#1a1410"))
    return vignette(img, 0.5)


def st_acg(w, h, seed=901):
    img = gradient(w, h, [(0, "#7ec8ff"), (0.6, "#c9e8ff"), (1, "#ffe3f1")])
    rnd = random.Random(seed)
    cl = layer(w, h, white=True)
    d = ImageDraw.Draw(cl)
    for _ in range(14):
        x, y, r = rnd.uniform(-40, w + 40), rnd.uniform(h * 0.45, h * 0.9), rnd.uniform(40, 80)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255, 235))
    img.alpha_composite(cl.filter(ImageFilter.GaussianBlur(4)))
    # 闪光星
    sp = ImageDraw.Draw(img)
    for _ in range(14):
        x, y, s = rnd.uniform(0, w), rnd.uniform(0, h * 0.5), rnd.uniform(4, 11)
        sp.polygon([(x, y - s * 2), (x + s * 0.4, y - s * 0.4), (x + s * 2, y), (x + s * 0.4, y + s * 0.4),
                    (x, y + s * 2), (x - s * 0.4, y + s * 0.4), (x - s * 2, y), (x - s * 0.4, y - s * 0.4)], fill=(255, 255, 255, 230))
    blossom_branch(img, -10, h * 0.1, math.radians(-10), w * 0.25, 5, hexc("#6b4a4a"), hexc("#ffb7cf", 240), seed)
    petals(img, 45, hexc("#ffa8c8"), seed)
    return img


def st_rap(w, h, seed=1001):
    img = gradient(w, h, [(0, "#111111"), (1, "#2a2a2a")])
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    for _ in range(600):
        x, y, r = rnd.gauss(w * 0.5, w * 0.25), rnd.gauss(h * 0.5, h * 0.25), rnd.uniform(1, 4)
        d.ellipse([x - r, y - r, x + r, y + r], fill=hexc(rnd.choice(["#ffd23f", "#ff3c6e", "#3cf2ff"]), 150))
    # 声波条
    bars = 18
    for i in range(bars):
        bh = (math.sin(i * 0.8) * 0.5 + 0.6) * h * 0.35 * rnd.uniform(0.6, 1.1)
        x = w * 0.1 + i * (w * 0.8 / bars)
        d.rounded_rectangle([x, h * 0.62 - bh, x + w * 0.8 / bars * 0.6, h * 0.62], radius=4, fill=hexc("#ffd23f"))
    d.rectangle([0, h * 0.62, w, h * 0.64], fill=hexc("#ffd23f"))
    return vignette(img, 0.5)


def st_light(w, h, seed=1101):
    img = gradient(w, h, [(0, "#dfe7f2"), (1, "#b8c7db")])
    rnd = random.Random(seed)
    # 雨滴玻璃
    l = layer(w, h)
    d = ImageDraw.Draw(l)
    for _ in range(70):
        x, y, r = rnd.uniform(0, w), rnd.uniform(0, h * 0.6), rnd.uniform(3, 10)
        d.ellipse([x - r, y - r * 1.2, x + r, y + r * 1.2], fill=(255, 255, 255, 120), outline=(120, 140, 170, 90))
    img.alpha_composite(l)
    # 钢琴键
    d = ImageDraw.Draw(img)
    ky = h * 0.66
    kw = w / 9
    for i in range(9):
        d.rectangle([i * kw + 1, ky, (i + 1) * kw - 1, h], fill=hexc("#fbfbfd"))
    for i in [0, 1, 3, 4, 5, 7, 8]:
        d.rectangle([i * kw + kw * 0.68, ky, i * kw + kw * 1.32, ky + (h - ky) * 0.6], fill=hexc("#22252c"))
    return img


def st_rock(w, h, seed=1201):
    img = gradient(w, h, [(0, "#0a0000"), (0.7, "#4a0a0a"), (1, "#120000")])
    beams = layer(w, h)
    bd = ImageDraw.Draw(beams)
    for x0, c in [(w * 0.2, "#ff5a3c"), (w * 0.8, "#ffd23f"), (w * 0.5, "#ffffff")]:
        bd.polygon([(x0 - 10, 0), (x0 + 10, 0), (x0 + w * 0.25, h), (x0 - w * 0.25, h)], fill=hexc(c, 45))
    img.alpha_composite(beams.filter(ImageFilter.GaussianBlur(12)))
    d = ImageDraw.Draw(img)
    cx = w * 0.5
    bolt = [(cx + 10, h * 0.12), (cx - 50, h * 0.52), (cx - 5, h * 0.50), (cx - 30, h * 0.88), (cx + 60, h * 0.40), (cx + 12, h * 0.42), (cx + 50, h * 0.12)]
    glow = layer(w, h)
    ImageDraw.Draw(glow).polygon(bolt, fill=hexc("#ffd23f", 200))
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(14)))
    d.polygon(bolt, fill=hexc("#fff1a8"))
    return vignette(img, 0.4)


# ---------------------------------------------------------------- 主页头图 ×4

def banner_lake(w, h):
    img = gradient(w, h, [(0, "#0d1630"), (0.6, "#2c3f6e"), (1, "#5d74a3")])
    stars(img, 140, 3)
    glow_circle(img, w * 0.75, h * 0.3, h * 0.12, hexc("#fff6dc"), glow=2.6, glow_alpha=90)
    mountains(img, [(h * 0.5, h * 0.08, hexc("#34507e"), 2), (h * 0.6, h * 0.06, hexc("#1f3358"), 1)], 4)
    water(img, h * 0.68, hexc("#18284a", 245), 5)
    reflection(img, w * 0.75, h * 0.68, h * 0.12, hexc("#fff0c8"))
    pavilion(img, w * 0.18, h * 0.70, h * 0.14, hexc("#0b1226"))
    return vignette(img, 0.35)


def banner_sakura(w, h):
    img = gradient(w, h, [(0, "#ffd6e3"), (0.7, "#fff3f6"), (1, "#ffe2ea")])
    glow_circle(img, w * 0.5, h * 0.4, h * 0.2, hexc("#fff8ee"), glow=2.4, glow_alpha=140)
    mountains(img, [(h * 0.72, h * 0.06, hexc("#f0b7c8", 200), 2)], 6)
    blossom_branch(img, -20, h * 0.1, math.radians(-8), h * 0.55, 7, hexc("#5a3a3a"), hexc("#ff9fbd", 235), 7)
    blossom_branch(img, w + 20, h * 0.25, math.radians(190), h * 0.5, 6, hexc("#5a3a3a"), hexc("#ffc2d4", 235), 8)
    petals(img, 90, hexc("#ff9fbd"), 9)
    return img


def banner_snow(w, h):
    img = gradient(w, h, [(0, "#1a2140"), (0.7, "#45568a"), (1, "#c9d4ea")])
    mountains(img, [(h * 0.55, h * 0.1, hexc("#e3e9f5", 230), 2), (h * 0.7, h * 0.06, hexc("#aebcd6"), 1)], 10)
    pavilion(img, w * 0.62, h * 0.9, h * 0.22, hexc("#121831"))
    d = ImageDraw.Draw(img)
    d.rectangle([0, h * 0.9, w, h], fill=hexc("#edf1f8"))
    for x in (0.2, 0.36, 0.85):
        lantern(img, w * x, h * 0.32, h * 0.06)
    snow(img, 500, 11)
    return vignette(img, 0.35)


def banner_sunset(w, h):
    img = gf_sunset_pavilion(w, h, 12)
    birds(img, 10, hexc("#2a1530"), 13, (w * 0.4, h * 0.1, w * 0.95, h * 0.4))
    return img


def main():
    gf = [gf_moon_bamboo, gf_jiangnan_rain, gf_peach_blossom, gf_snow_lantern, gf_sunset_pavilion]
    for i, f in enumerate(gf, 1):
        save(f(600, 600), f"cover_gf_{i}")
    styles = {
        "guofeng": st_guofeng, "healing": st_healing, "focus": st_focus, "night": st_night,
        "sport": st_sport, "electronic": st_electronic, "folk": st_folk, "jazz": st_jazz,
        "acg": st_acg, "rap": st_rap, "light": st_light, "rock": st_rock,
    }
    for k, f in styles.items():
        save(f(480, 480), f"style_{k}", q=84)
    for i, f in enumerate([banner_lake, banner_sakura, banner_snow, banner_sunset], 1):
        save(f(1080, 600), f"banner_{i}", q=84)


if __name__ == "__main__":
    main()
