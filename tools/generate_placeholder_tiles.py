"""
D&D DM Asistani — Gelismis Kusbakisi (Top-Down) RPG Karo Uretici (128x128 PNG)
Tum karolar kusbakisi D&D savas haritasi (battlemap) estetigine uygun olarak
cok katmanli doku (perlin/fbm benzeri gurultu), isik/golge (bevel + drop shadow),
derz/damar detaylari ve zengin renk paletiyle uretilir.

Calistirma: python tools/generate_placeholder_tiles.py            (hepsi)
            python tools/generate_placeholder_tiles.py esya       (yalnizca verilen turler)

Esya karolari SEFFAF arka planlidir: uygulamada herhangi bir zeminin ustune "ust katman" olarak konur.
"""
import math
import os
import random
import sys
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "tiles"))
S = 128


def clamp(v):
    return max(0, min(255, int(v)))


def rgb(r, g, b):
    return (clamp(r), clamp(g), clamp(b))


def mix(c1, c2, t):
    return rgb(
        c1[0] * (1 - t) + c2[0] * t,
        c1[1] * (1 - t) + c2[1] * t,
        c1[2] * (1 - t) + c2[2] * t,
    )


def scale_color(c, f):
    return rgb(c[0] * f, c[1] * f, c[2] * f)


def value_noise_2d(width, height, scale, seed):
    """Bilinear enterpolasyonlu yumusak 2B gurultu matrisi (0.0 .. 1.0)."""
    rnd = random.Random(seed)
    gw = max(2, width // scale + 3)
    gh = max(2, height // scale + 3)
    grid = [[rnd.random() for _ in range(gw)] for _ in range(gh)]
    out = [[0.0] * width for _ in range(height)]
    for y in range(height):
        gy = y / scale
        iy = int(gy)
        fy = gy - iy
        sy = fy * fy * (3 - 2 * fy)
        for x in range(width):
            gx = x / scale
            ix = int(gx)
            fx = gx - ix
            sx = fx * fx * (3 - 2 * fx)
            v00 = grid[iy][ix]
            v10 = grid[iy][ix + 1]
            v01 = grid[iy + 1][ix]
            v11 = grid[iy + 1][ix + 1]
            top = v00 * (1 - sx) + v10 * sx
            bot = v01 * (1 - sx) + v11 * sx
            out[y][x] = top * (1 - sy) + bot * sy
    return out


def fbm_noise(width, height, seed):
    """3 oktavli dogal doku gurultusu (0.0 .. 1.0)."""
    n1 = value_noise_2d(width, height, 16, seed)
    n2 = value_noise_2d(width, height, 6, seed + 101)
    n3 = value_noise_2d(width, height, 2, seed + 202)
    out = [[0.0] * width for _ in range(height)]
    for y in range(height):
        for x in range(width):
            out[y][x] = n1[y][x] * 0.5 + n2[y][x] * 0.32 + n3[y][x] * 0.18
    return out


def apply_vignette(img, strength=0.18):
    """Karo kenarlarina hafif derinlik golgesi verir."""
    px = img.load()
    cx, cy = S / 2.0, S / 2.0
    max_d = math.hypot(cx, cy)
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - cx, y - cy) / max_d
            f = 1.0 - strength * (d ** 1.8)
            r, g, b = px[x, y][:3]
            px[x, y] = rgb(r * f, g * f, b * f)


# ==================== 1. ZEMIN KAROLARI ====================

def make_stone_floor(seed=1):
    """Zindan tas doseme: derzli, koseleri yuvarlatilmis, hafif yosunlu ve catlakli."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n = fbm_noise(S, S, seed)
    rnd = random.Random(seed)

    # 4x4 asimetrik tas bloklari
    row_heights = [32, 32, 32, 32]
    for ry in range(4):
        y0 = ry * 32
        y1 = y0 + 32
        offset = 16 if ry % 2 == 1 else 0
        cols = [-offset, 32 - offset, 64 - offset, 96 - offset, 128 - offset, 160 - offset]
        for cx_i in range(len(cols) - 1):
            x0, x1 = cols[cx_i], cols[cx_i + 1]
            stone_tint = rnd.uniform(0.88, 1.12)
            warm = rnd.randint(-6, 6)
            base_c = (118 * stone_tint + warm, 120 * stone_tint, 126 * stone_tint - warm)
            for y in range(max(0, y0), min(S, y1)):
                for x in range(max(0, x0), min(S, x1)):
                    # Derz mesafesi
                    dx = min(x - x0, x1 - 1 - x)
                    dy = min(y - y0, y1 - 1 - y)
                    edge = min(dx, dy)
                    nv = (n[y][x] - 0.5) * 42
                    if edge == 0:
                        # Derin harc/derz
                        c = rgb(38 + nv * 0.4, 39 + nv * 0.4, 44 + nv * 0.4)
                    elif edge == 1:
                        # Ust/sol isik, alt/sag golge (3D bevel)
                        is_hi = (x - x0 <= 1) or (y - y0 <= 1)
                        f = 1.18 if is_hi else 0.68
                        c = rgb(base_c[0] * f + nv, base_c[1] * f + nv, base_c[2] * f + nv)
                    elif edge == 2:
                        is_hi = (x - x0 <= 2) or (y - y0 <= 2)
                        f = 1.07 if is_hi else 0.85
                        c = rgb(base_c[0] * f + nv, base_c[1] * f + nv, base_c[2] * f + nv)
                    else:
                        c = rgb(base_c[0] + nv, base_c[1] + nv, base_c[2] + nv)
                    px[x, y] = c

    # Ince catlaklar ve derz arasi hafif yosun dokunusu
    d = ImageDraw.Draw(img)
    for _ in range(5):
        cx, cy = rnd.randint(15, 110), rnd.randint(15, 110)
        pts = [(cx, cy)]
        for _ in range(4):
            cx += rnd.randint(-10, 10)
            cy += rnd.randint(-10, 10)
            pts.append((cx, cy))
        d.line(pts, fill=(48, 50, 55), width=1)
    apply_vignette(img, 0.14)
    return img


def make_wood_floor(seed=2):
    """Han/oda ahsap parke: damarli kalaslar, derzler ve civi baslari."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n = fbm_noise(S, S, seed)
    grain = value_noise_2d(S, S, 4, seed + 55)
    rnd = random.Random(seed)

    plank_h = 21
    num_planks = S // plank_h + 1
    for p in range(num_planks):
        y0 = p * plank_h
        y1 = min(S, y0 + plank_h)
        joint_x = rnd.randint(28, 100)
        tint1 = rnd.uniform(0.90, 1.08)
        tint2 = rnd.uniform(0.88, 1.10)
        for y in range(y0, y1):
            for x in range(S):
                tint = tint1 if x < joint_x else tint2
                base = (146 * tint, 98 * tint, 54 * tint)
                # Yatay agac damari
                w = math.sin((y * 0.9 + grain[y][x] * 10.0)) * 12 + (n[y][x] - 0.5) * 24
                dy = min(y - y0, (y0 + plank_h - 1) - y)
                dx = abs(x - joint_x)
                if dy == 0 or dx == 0:
                    px[x, y] = rgb(52, 32, 16)
                elif dy == 1 or dx == 1:
                    hi = 1.14 if (y - y0 == 1) else 0.76
                    px[x, y] = rgb(base[0] * hi + w, base[1] * hi + w, base[2] * hi + w)
                else:
                    px[x, y] = rgb(base[0] + w, base[1] + w, base[2] + w)

        # Civi baslari
        d = ImageDraw.Draw(img)
        for nx in (joint_x - 5, joint_x + 4):
            if 4 <= nx < S - 4 and y0 + 5 < S - 4:
                for ny in (y0 + 5, min(S - 3, y0 + plank_h - 6)):
                    d.ellipse([nx - 1, ny - 1, nx + 1, ny + 1], fill=(55, 42, 30))
    apply_vignette(img, 0.14)
    return img


def make_dirt_floor(seed=3):
    """Magara/patika toprak zemini: cakil taslari, organik girintiler ve kok izleri."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n = fbm_noise(S, S, seed)
    rnd = random.Random(seed)
    c_dark = (82, 56, 36)
    c_mid = (122, 86, 56)
    c_light = (152, 112, 76)

    for y in range(S):
        for x in range(S):
            v = n[y][x]
            if v < 0.5:
                c = mix(c_dark, c_mid, v * 2)
            else:
                c = mix(c_mid, c_light, (v - 0.5) * 2)
            speck = rnd.randint(-7, 7)
            px[x, y] = rgb(c[0] + speck, c[1] + speck, c[2] + speck)

    d = ImageDraw.Draw(img)
    # Kucuk cakil taslari (golgeli + aydinlikli)
    for _ in range(38):
        x, y = rnd.randint(6, S - 10), rnd.randint(6, S - 10)
        rw, rh = rnd.randint(3, 7), rnd.randint(2, 5)
        d.ellipse([x + 1, y + 1, x + rw + 1, y + rh + 1], fill=(58, 38, 24))
        tone = rnd.randint(120, 155)
        d.ellipse([x, y, x + rw, y + rh], fill=(tone, int(tone * 0.85), int(tone * 0.68)))
    apply_vignette(img, 0.16)
    return img


def make_sand_floor(seed=4):
    """Col/sahil kumu: ruzgar dalgalari (ripples) ve ince kum tanecikleri."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n = fbm_noise(S, S, seed)
    rnd = random.Random(seed)

    for y in range(S):
        for x in range(S):
            # Diyagonal ruzgar kum dalgasi
            wave = math.sin((x * 0.35 + y * 0.85 + n[y][x] * 6.0) * 0.45) * 0.5 + 0.5
            v = wave * 0.55 + n[y][x] * 0.45
            c = mix((186, 158, 98), (235, 212, 152), v)
            grain = rnd.randint(-6, 6)
            px[x, y] = rgb(c[0] + grain, c[1] + grain, c[2] + grain)

    d = ImageDraw.Draw(img)
    for _ in range(20):
        x, y = rnd.randint(4, S - 6), rnd.randint(4, S - 6)
        d.ellipse([x, y, x + 2, y + 2], fill=(160, 132, 78))
    apply_vignette(img, 0.12)
    return img


# ==================== 2. DUVAR KAROLARI ====================

def make_brick_wall(seed=5):
    """Kirmizi/kahve zindan tugla duvari: derin harc, eskitilmis tuglalar ve 3B bevel."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n = fbm_noise(S, S, seed)
    rnd = random.Random(seed)

    row_h = 16
    brick_w = 32
    for ry in range(S // row_h):
        y0 = ry * row_h
        y1 = y0 + row_h
        off = (brick_w // 2) if (ry % 2 == 1) else 0
        for bx in range(-1, S // brick_w + 2):
            x0 = bx * brick_w + off
            x1 = x0 + brick_w
            tint = rnd.uniform(0.82, 1.15)
            red_shift = rnd.randint(-12, 12)
            base = (152 * tint + red_shift, 64 * tint, 52 * tint)
            for y in range(max(0, y0), min(S, y1)):
                for x in range(max(0, x0), min(S, x1)):
                    dx = min(x - x0, x1 - 1 - x)
                    dy = min(y - y0, y1 - 1 - y)
                    edge = min(dx, dy)
                    nv = (n[y][x] - 0.5) * 35
                    if edge <= 1:
                        px[x, y] = rgb(44 + nv * 0.3, 40 + nv * 0.3, 38 + nv * 0.3)
                    elif edge == 2:
                        hi = 1.22 if ((x - x0 == 2) or (y - y0 == 2)) else 0.65
                        px[x, y] = rgb(base[0] * hi + nv, base[1] * hi + nv, base[2] * hi + nv)
                    else:
                        px[x, y] = rgb(base[0] + nv, base[1] + nv, base[2] + nv)
    apply_vignette(img, 0.20)
    return img


def make_rock_wall(seed=6):
    """Dogal magara kaya duvari: voronoi benzeri sert kaya yuzeyleri ve yariklar."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n = fbm_noise(S, S, seed)
    rnd = random.Random(seed)

    pts = [(rnd.randint(8, S - 8), rnd.randint(8, S - 8), rnd.uniform(0.82, 1.18)) for _ in range(18)]
    for y in range(S):
        for x in range(S):
            # Voronoi hucre mesafesi
            wx = x + (n[y][x] - 0.5) * 14
            wy = y + (n[(y + 37) % S][(x + 19) % S] - 0.5) * 14
            dists = sorted(((math.hypot(wx - px0, wy - py0), t) for px0, py0, t in pts), key=lambda z: z[0])
            d1, t1 = dists[0]
            d2, _ = dists[1]
            diff = d2 - d1
            nv = (n[y][x] - 0.5) * 36
            if diff < 2.2:
                # Kaya yarigi
                px[x, y] = rgb(30 + nv * 0.3, 32 + nv * 0.3, 36 + nv * 0.3)
            elif diff < 4.5:
                px[x, y] = rgb(62 * t1 + nv, 65 * t1 + nv, 72 * t1 + nv)
            else:
                # Ust-sol egim aydinlatmasi
                px[x, y] = rgb(96 * t1 + nv, 100 * t1 + nv, 108 * t1 + nv)
    apply_vignette(img, 0.22)
    return img


def make_wood_wall(seed=7):
    """Kutuk/kalas tahkimat duvari: yuvarlak tomruk kesitleri ve koyu golgeli oluklar."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n = fbm_noise(S, S, seed)
    log_w = 16
    for y in range(S):
        for x in range(S):
            lx = x % log_w
            # Silindirik tomruk aydinlatmasi (ortasi yuksek ve parlak, kenarlari yuvarlak golgeli)
            norm = (lx - log_w / 2.0) / (log_w / 2.0)
            cyl = math.sqrt(max(0.05, 1.0 - norm * norm))
            nv = (n[y][x] - 0.5) * 26
            grain = math.sin(y * 0.25 + n[y][x] * 8.0) * 8
            if lx == 0 or lx == log_w - 1:
                px[x, y] = rgb(32, 20, 10)
            else:
                r = 122 * cyl + nv + grain
                g = 80 * cyl + nv * 0.8 + grain * 0.7
                b = 44 * cyl + nv * 0.5 + grain * 0.4
                px[x, y] = rgb(r, g, b)

    # Yatay demir kusak ve percinler
    d = ImageDraw.Draw(img)
    for by in (22, 102):
        d.rectangle([0, by, S, by + 6], fill=(55, 58, 64), outline=(30, 32, 36))
        for rx in range(8, S, 16):
            d.ellipse([rx - 2, by + 1, rx + 2, by + 5], fill=(130, 135, 145))
    apply_vignette(img, 0.18)
    return img


def make_castle_wall(seed=8):
    """Agir kale sur duvari: kesme tas bloklar, mazgal disleri ve ic avluya dusen golge."""
    img = make_stone_floor(seed + 40)
    px = img.load()
    # Sur taslarini daha acik/kesme kale graniti tonuna cek
    for y in range(S):
        for x in range(S):
            r, g, b = px[x, y]
            px[x, y] = rgb(r * 1.15 + 10, g * 1.15 + 10, b * 1.18 + 12)

    d = ImageDraw.Draw(img)
    # Ust ve alt kenarda agir kale parapet/mazgal taslari (kusbakisi)
    d.rectangle([0, 0, S - 1, 26], fill=(86, 90, 98), outline=(40, 42, 48), width=2)
    d.rectangle([0, 26, S - 1, 32], fill=(45, 47, 52))
    for c in range(4, S, 32):
        # Yuksek mazgal burcu (crenellation)
        d.rectangle([c, 2, c + 20, 22], fill=(158, 162, 172), outline=(52, 55, 62), width=2)
        d.line([(c + 2, 4), (c + 18, 4)], fill=(205, 210, 220), width=2)

    # Alt kenar ince sur siniri
    d.rectangle([0, S - 14, S - 1, S - 1], fill=(86, 90, 98), outline=(40, 42, 48), width=2)
    apply_vignette(img, 0.16)
    return img


# ==================== 3. SU KAROLARI ====================

def make_water_tile(mode, seed):
    """mode: 'sig', 'dalga', 'derin' — kostik isik aglari ve kopuklu dalgalar."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n1 = value_noise_2d(S, S, 14, seed)
    n2 = value_noise_2d(S, S, 7, seed + 33)

    if mode == "sig":
        c_deep, c_mid, c_hi = (38, 118, 185), (72, 168, 224), (175, 235, 255)
    elif mode == "dalga":
        c_deep, c_mid, c_hi = (24, 78, 162), (48, 128, 212), (210, 242, 255)
    else:  # derin
        c_deep, c_mid, c_hi = (12, 32, 88), (26, 68, 148), (95, 160, 235)

    for y in range(S):
        for x in range(S):
            w1 = math.sin(x * 0.14 + y * 0.10 + n1[y][x] * 7.0)
            w2 = math.cos(x * 0.09 - y * 0.16 + n2[y][x] * 7.0)
            caustic = abs(w1 + w2) * 0.5  # 0..1
            v = n1[y][x] * 0.55 + (1.0 - caustic) * 0.45
            c = mix(c_deep, c_mid, min(1.0, v * 1.25))
            # Kostik parlak ag cizgileri
            if caustic < 0.16:
                t = (0.16 - caustic) / 0.16
                c = mix(c, c_hi, t * (0.75 if mode != "derin" else 0.45))
            if mode == "dalga":
                crest = math.sin(y * 0.28 + math.sin(x * 0.12) * 2.5 + n2[y][x] * 3.0)
                if crest > 0.82:
                    c = mix(c, (240, 250, 255), (crest - 0.82) / 0.18)
            if mode == "derin":
                # Merkez girdap koyulugu
                d = math.hypot(x - 64, y - 64) / 90.0
                c = mix((8, 18, 56), c, min(1.0, d * 0.85 + 0.25))
            px[x, y] = c

    apply_vignette(img, 0.12)
    return img


# ==================== 4. ORMAN KAROLARI ====================

def make_grass_base(seed):
    """Zengin orman/cayir tabani: toprak lekeleri ve ince cim dokusu."""
    img = Image.new("RGB", (S, S))
    px = img.load()
    n = fbm_noise(S, S, seed)
    rnd = random.Random(seed)
    for y in range(S):
        for x in range(S):
            v = n[y][x]
            c = mix((34, 78, 32), (76, 134, 52), v)
            blade = rnd.randint(-8, 8)
            px[x, y] = rgb(c[0] + blade, c[1] + blade * 1.2, c[2] + blade * 0.6)
    return img


def draw_foliage_cluster(img, cx, cy, radius, base_green, seed):
    """Kusbakisi agac/cali taci: yere dusen golge + yaprak kumeleri + tepe aydinlatmasi."""
    rnd = random.Random(seed)
    # 1. Yere dusen yumusak golge
    px = img.load()
    sx_off, sy_off = int(radius * 0.22), int(radius * 0.25)
    for y in range(max(0, cy - radius - 4), min(S, cy + radius + sy_off + 6)):
        for x in range(max(0, cx - radius - 4), min(S, cx + radius + sx_off + 6)):
            d = math.hypot(x - (cx + sx_off), y - (cy + sy_off))
            if d < radius * 1.05:
                f = 0.52 + 0.48 * (d / (radius * 1.05))
                r, g, b = px[x, y]
                px[x, y] = rgb(r * f, g * f, b * f)

    d = ImageDraw.Draw(img)
    dark_g = scale_color(base_green, 0.55)
    mid_g = base_green
    light_g = rgb(base_green[0] * 1.35 + 18, base_green[1] * 1.28 + 20, base_green[2] * 1.15 + 8)
    hi_g = rgb(light_g[0] + 28, light_g[1] + 32, light_g[2] + 12)

    # 2. Alt koyu yaprak halkasi
    lobes = 10
    for i in range(lobes):
        ang = (2 * math.pi * i) / lobes + rnd.uniform(-0.2, 0.2)
        dist = radius * rnd.uniform(0.45, 0.65)
        lx = cx + math.cos(ang) * dist
        ly = cy + math.sin(ang) * dist
        lr = radius * rnd.uniform(0.42, 0.55)
        d.ellipse([lx - lr, ly - lr, lx + lr, ly + lr], fill=dark_g, outline=(18, 42, 16))

    # 3. Orta yaprak kumeleri
    for i in range(lobes):
        ang = (2 * math.pi * i) / lobes + 0.3
        dist = radius * rnd.uniform(0.25, 0.50)
        lx = cx + math.cos(ang) * dist
        ly = cy + math.sin(ang) * dist
        lr = radius * rnd.uniform(0.38, 0.50)
        d.ellipse([lx - lr, ly - lr, lx + lr, ly + lr], fill=mid_g)

    # 4. Ust-sol gunes alan yaprak kumeleri
    for _ in range(7):
        lx = cx - radius * 0.15 + rnd.uniform(-radius * 0.35, radius * 0.25)
        ly = cy - radius * 0.15 + rnd.uniform(-radius * 0.35, radius * 0.25)
        lr = radius * rnd.uniform(0.22, 0.36)
        d.ellipse([lx - lr, ly - lr, lx + lr, ly + lr], fill=light_g)

    for _ in range(4):
        lx = cx - radius * 0.22 + rnd.uniform(-radius * 0.18, radius * 0.15)
        ly = cy - radius * 0.22 + rnd.uniform(-radius * 0.18, radius * 0.15)
        lr = radius * rnd.uniform(0.12, 0.20)
        d.ellipse([lx - lr, ly - lr, lx + lr, ly + lr], fill=hi_g)


def make_forest_tile(pattern, seed):
    img = make_grass_base(seed)
    rnd = random.Random(seed)
    if pattern == "agac":
        # Ortasinda gorkemli bir mese agaci + kucuk kok/cali
        draw_foliage_cluster(img, 64, 62, 42, (42, 128, 46), seed + 1)
    elif pattern == "fidan":
        pts = [(36, 38, 22), (92, 42, 20), (58, 90, 24)]
        for i, (x, y, r) in enumerate(pts):
            draw_foliage_cluster(img, x, y, r, (72, 158, 56), seed + i * 7)
    elif pattern == "kalin":
        pts = [(28, 30, 28), (96, 28, 27), (32, 96, 27), (96, 94, 28), (64, 62, 32)]
        for i, (x, y, r) in enumerate(pts):
            draw_foliage_cluster(img, x, y, r, (30, 104, 38), seed + i * 11)
    else:  # calilik
        for i in range(9):
            x = rnd.randint(18, S - 20)
            y = rnd.randint(18, S - 20)
            r = rnd.randint(10, 15)
            draw_foliage_cluster(img, x, y, r, (88, 146, 48), seed + i * 5)
            # Kucuk orman meyveleri/cicek benekleri
            d = ImageDraw.Draw(img)
            if i % 2 == 0:
                d.ellipse([x - 2, y - 2, x + 1, y + 1], fill=(215, 65, 55))
    apply_vignette(img, 0.15)
    return img


# ==================== 5. KAPI KAROLARI (Kusbakisi / Top-Down) ====================

def make_door_tile(pattern, seed):
    """Tas zemin uzerinde kusbakisi duvar esigi ve detayli kapi kanadi."""
    img = make_stone_floor(seed + 100)
    d = ImageDraw.Draw(img)

    # Kapi esigi golgesi
    d.rectangle([6, 44, S - 6, 88], fill=(32, 33, 38))
    # Yan duvar sutunlari (jambs)
    for sx0, sx1 in ((0, 24), (S - 24, S)):
        d.rectangle([sx0, 38, sx1, 90], fill=(78, 80, 88), outline=(36, 38, 44), width=2)
        d.rectangle([sx0 + 3, 42, sx1 - 3, 86], fill=(104, 108, 118))

    # Tas esik (threshold)
    d.rectangle([24, 46, S - 24, 82], fill=(92, 94, 102), outline=(50, 52, 58), width=1)

    if pattern == "ahsap":
        # Ahsap kapi kanadi + demir mentese kusaklari
        d.rectangle([24, 54, S - 24, 74], fill=(138, 84, 42), outline=(54, 30, 12), width=2)
        for x in range(36, S - 28, 14):
            d.line([(x, 56), (x, 72)], fill=(92, 54, 24), width=2)
        # Demir menteseler ve altin kapi halkasi
        d.rectangle([25, 58, 42, 64], fill=(55, 58, 64))
        d.rectangle([25, 65, 42, 71], fill=(55, 58, 64))
        d.ellipse([S - 38, 59, S - 28, 69], fill=(235, 195, 65), outline=(120, 90, 20))

    elif pattern == "cift":
        # Cift kanatli buyuk salon kapisi
        mid = S // 2
        d.rectangle([24, 52, mid - 1, 76], fill=(124, 72, 36), outline=(48, 26, 10), width=2)
        d.rectangle([mid + 1, 52, S - 24, 76], fill=(124, 72, 36), outline=(48, 26, 10), width=2)
        # Altin islemeli orta tokmaklar
        d.ellipse([mid - 10, 60, mid - 3, 68], fill=(235, 195, 65), outline=(110, 80, 15))
        d.ellipse([mid + 3, 60, mid + 10, 68], fill=(235, 195, 65), outline=(110, 80, 15))
        d.rectangle([25, 60, 36, 68], fill=(55, 58, 64))
        d.rectangle([S - 36, 60, S - 25, 68], fill=(55, 58, 64))

    elif pattern == "demir":
        # Zindan demir parmaklikli kapi (portcullis)
        d.rectangle([24, 56, S - 24, 72], fill=(64, 68, 76), outline=(30, 32, 38), width=2)
        for x in range(32, S - 26, 12):
            d.rectangle([x - 3, 50, x + 3, 78], fill=(135, 142, 154), outline=(38, 40, 46))
            d.ellipse([x - 1, 62, x + 1, 66], fill=(210, 218, 230))

    else:  # gizli
        # Duvar gibi gorunen ama ince gizli donme izi ve aralik isigi olan gizli gecit
        d.rectangle([24, 42, S - 24, 86], fill=(90, 92, 100), outline=(44, 46, 52), width=2)
        d.arc([26, 40, S - 26, 110], start=200, end=340, fill=(58, 60, 66), width=2)
        d.line([(26, 64), (S - 26, 64)], fill=(40, 42, 48), width=2)
        # Ince gizemli anahtar izi
        d.ellipse([61, 61, 67, 67], fill=(180, 155, 70), outline=(50, 40, 15))

    return img


# ==================== 6. ESYA KAROLARI (seffaf, ust katman) ====================

SHADOW = (0, 0, 0, 110)  # yari saydam yere dusen golge: alttaki zemin gorunur


def make_prop_tile(pattern, seed):
    """Seffaf arka planli kusbakisi esya. Uygulamada zemin karosunun USTUNE cizilir."""
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    if pattern == "sandik":
        # Yere dusen golge
        d.rounded_rectangle([24, 40, 110, 98], radius=6, fill=SHADOW)
        # Ahsap hazine sandigi govdesi
        d.rounded_rectangle([20, 34, 104, 92], radius=6, fill=(142, 84, 34), outline=(48, 26, 10), width=3)
        # Bombeli kapak aydinlatmasi
        d.rectangle([24, 48, 100, 74], fill=(168, 104, 46))
        d.line([(24, 62), (100, 62)], fill=(52, 28, 10), width=3)
        # Altin/pirinc kusaklar
        for bx in (26, 58, 90):
            bw = 8 if bx != 58 else 10
            d.rectangle([bx, 35, bx + bw, 91], fill=(218, 178, 56), outline=(108, 82, 18))
        # On kilit aynasi
        d.rectangle([55, 56, 71, 72], fill=(245, 210, 78), outline=(95, 70, 14), width=2)
        d.ellipse([61, 62, 65, 66], fill=(40, 30, 10))

    elif pattern == "masa":
        # Golge
        d.rounded_rectangle([18, 28, 114, 104], radius=5, fill=SHADOW)
        # Tabureler (ust ve altta)
        for sx in (36, 82):
            d.ellipse([sx - 10, 12, sx + 10, 30], fill=(112, 68, 32), outline=(46, 26, 10), width=2)
            d.ellipse([sx - 10, 98, sx + 10, 116], fill=(112, 68, 32), outline=(46, 26, 10), width=2)
        # Ahsap han masasi
        d.rounded_rectangle([14, 24, 110, 98], radius=4, fill=(138, 86, 42), outline=(52, 28, 12), width=3)
        for py in range(36, 92, 14):
            d.line([(17, py), (107, py)], fill=(96, 56, 24), width=2)
        # Masanin ustunde parsimen harita ve kupa
        d.rectangle([34, 42, 74, 76], fill=(232, 216, 175), outline=(140, 118, 78), width=1)
        d.line([(40, 52), (66, 52)], fill=(150, 125, 85), width=2)
        d.line([(40, 60), (60, 60)], fill=(150, 125, 85), width=2)
        # Bira kupasi
        d.ellipse([82, 50, 98, 66], fill=(195, 145, 50), outline=(70, 45, 15), width=2)
        d.ellipse([85, 53, 95, 63], fill=(245, 230, 175))

    elif pattern == "fiski":
        # Golge
        d.ellipse([26, 28, 108, 110], fill=SHADOW)
        # Kusbakisi ahsap fici
        d.ellipse([20, 20, 104, 104], fill=(134, 82, 38), outline=(46, 24, 10), width=3)
        # Demir cember
        d.ellipse([25, 25, 99, 99], outline=(68, 72, 80), width=4)
        d.ellipse([31, 31, 93, 93], fill=(156, 98, 48), outline=(52, 28, 12), width=2)
        # Fici ust tahtalari ve tipasi
        for y in (46, 62, 78):
            d.line([(33, y), (91, y)], fill=(88, 50, 20), width=2)
        d.ellipse([68, 50, 78, 60], fill=(58, 34, 14), outline=(35, 18, 6))

    else:  # mesale (Kusbakisi demir ates canagi / brazier + sicak isik halkasi)
        px = img.load()
        # Zemine yayilan sicak turuncu ates isigi
        for y in range(S):
            for x in range(S):
                dist = math.hypot(x - 64, y - 64)
                if dist < 58:
                    glow = ((58 - dist) / 58.0) ** 1.5
                    # Zemin bilinmiyor: isik halkasi yari saydam turuncu olarak cizilir
                    px[x, y] = (255, 150, 40, int(150 * glow))
        d = ImageDraw.Draw(img)
        # Demir ayaklik ve canak
        for ang in (0.78, 2.35, 3.92, 5.49):
            ax = int(64 + math.cos(ang) * 34)
            ay = int(64 + math.sin(ang) * 34)
            d.line([(64, 64), (ax, ay)], fill=(42, 44, 50), width=6)
        d.ellipse([34, 34, 94, 94], fill=(52, 54, 62), outline=(24, 26, 30), width=3)
        d.ellipse([40, 40, 88, 88], fill=(95, 32, 12))
        # Kor ve alev katmanlari
        d.ellipse([44, 44, 84, 84], fill=(225, 88, 18))
        d.ellipse([50, 50, 78, 78], fill=(252, 168, 32))
        d.ellipse([56, 56, 72, 72], fill=(255, 242, 135))

    return img


TILES = [
    ("zemin", "tas_01", make_stone_floor(1)),
    ("zemin", "tahta_01", make_wood_floor(2)),
    ("zemin", "toprak_01", make_dirt_floor(3)),
    ("zemin", "kum_01", make_sand_floor(4)),
    ("duvar", "tugla_01", make_brick_wall(5)),
    ("duvar", "kaya_01", make_rock_wall(6)),
    ("duvar", "ahsap_01", make_wood_wall(7)),
    ("duvar", "kale_01", make_castle_wall(8)),
    ("su", "sig_01", make_water_tile("sig", 9)),
    ("su", "dalga_01", make_water_tile("dalga", 10)),
    ("su", "derin_01", make_water_tile("derin", 11)),
    ("orman", "agac_01", make_forest_tile("agac", 12)),
    ("orman", "fidan_01", make_forest_tile("fidan", 13)),
    ("orman", "kalin_01", make_forest_tile("kalin", 14)),
    ("orman", "calilik_01", make_forest_tile("calilik", 15)),
    ("kapi", "ahsap_01", make_door_tile("ahsap", 16)),
    ("kapi", "cift_01", make_door_tile("cift", 17)),
    ("kapi", "demir_01", make_door_tile("demir", 18)),
    ("kapi", "gizli_01", make_door_tile("gizli", 19)),
    ("esya", "sandik_01", make_prop_tile("sandik", 20)),
    ("esya", "masa_01", make_prop_tile("masa", 21)),
    ("esya", "fiski_01", make_prop_tile("fiski", 22)),
    ("esya", "mesale_01", make_prop_tile("mesale", 23)),
]

only = set(sys.argv[1:])
for tur, ad, img in TILES:
    if only and tur not in only:
        continue
    folder = os.path.join(OUT, tur)
    os.makedirs(folder, exist_ok=True)
    img.save(os.path.join(folder, ad + ".png"))
print(len(TILES), "detayli kusbakisi RPG karosu uretildi ->", os.path.abspath(OUT))
