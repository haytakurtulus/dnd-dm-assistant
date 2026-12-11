"""
D&D DM Asistani — Seffaf Arka Planli (RGBA, 128x128) Karakter & Sinif Avatar Uretici
Yuksek cozunurlukte (256x256) cizilip LANCZOS anti-aliasing ile 128x128'e indirgenir.
Masadaki BoardCanvas uzerinde seffaf koseli, altin/gumus rozet cerceveli RPG karakter
portre/tokenlari olarak gorunur.

Uretilen konumlar:
  1) app/src/main/assets/avatars/<sinif>.png  (uygulama icinden erisim icin)
  2) tools/generated_avatars/<sinif>.png      (emulatore/telefona atip galeriden secmek icin)
"""
import math
import os
from PIL import Image, ImageDraw

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
OUT_ASSETS = os.path.join(ROOT, "app", "src", "main", "assets", "avatars")
OUT_TOOLS = os.path.join(ROOT, "tools", "generated_avatars")
W = 256  # Supersampling boyutu (sonunda 128x128'e kucultulur)


def make_badge_base(bg_top, bg_bot, rim_outer, rim_inner):
    """Metalik cerceveli, ic radyal gradyanli seffaf RPG madalyon token tabani."""
    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    px = img.load()
    cx, cy = W / 2.0, W / 2.0
    r_max = 120.0
    r_in = 102.0

    for y in range(W):
        for x in range(W):
            dx, dy = x - cx, y - cy
            d = math.hypot(dx, dy)
            if d > r_max + 4:
                continue
            elif d > r_max:
                # Yumusak dis golge
                a = int(140 * (1.0 - (d - r_max) / 4.0))
                px[x, y] = (0, 0, 0, max(0, a))
            elif d >= r_in:
                # Metalik bevel cerceve
                t = (d - r_in) / (r_max - r_in)
                light = 1.25 - 0.55 * ((dx + dy) / (2 * r_max) + 0.5)
                base = rim_outer if t > 0.45 else rim_inner
                # Ince oluk
                if 0.40 <= t <= 0.50:
                    light *= 0.65
                px[x, y] = (
                    max(0, min(255, int(base[0] * light))),
                    max(0, min(255, int(base[1] * light))),
                    max(0, min(255, int(base[2] * light))),
                    255,
                )
            else:
                # Ic portre arka plan gradyani
                ty = (y - (cy - r_in)) / (2 * r_in)
                rad = d / r_in
                r = int((bg_top[0] * (1 - ty) + bg_bot[0] * ty) * (1.08 - 0.35 * rad))
                g = int((bg_top[1] * (1 - ty) + bg_bot[1] * ty) * (1.08 - 0.35 * rad))
                b = int((bg_top[2] * (1 - ty) + bg_bot[2] * ty) * (1.08 - 0.35 * rad))
                px[x, y] = (max(0, min(255, r)), max(0, min(255, g)), max(0, min(255, b)), 255)

    # Cerceve uzerinde 4 elmas percin
    d = ImageDraw.Draw(img)
    for vx, vy in ((128, 17), (128, 239), (17, 128), (239, 128)):
        d.polygon([(vx, vy - 6), (vx + 6, vy), (vx, vy + 6), (vx - 6, vy)], fill=(255, 240, 185, 255), outline=(70, 50, 20, 255))
    return img


def draw_savasci():
    """Savasci / Sovayle: Gorkemli tolga, kirmizi sorguc ve capraz kilic."""
    img = make_badge_base((135, 32, 32), (55, 12, 16), (212, 172, 72), (145, 110, 38))
    d = ImageDraw.Draw(img)
    # Kirmizi sorguc (plume)
    d.polygon([(128, 30), (100, 44), (112, 78), (144, 78), (156, 44)], fill=(215, 42, 42), outline=(90, 14, 14), width=3)
    # Omuz zirhlari (pauldrons)
    d.chord([44, 152, 212, 252], start=180, end=360, fill=(142, 150, 164), outline=(42, 46, 54), width=4)
    d.line([(128, 156), (128, 218)], fill=(215, 178, 74), width=5)
    # Celik tolga govdesi
    d.rounded_rectangle([76, 66, 180, 182], radius=38, fill=(176, 184, 198), outline=(42, 46, 54), width=4)
    # Sol yanak aydinlatmasi
    d.rounded_rectangle([84, 76, 124, 172], radius=24, fill=(206, 214, 226))
    # Altin haç/burun koruyucu
    d.rectangle([121, 78, 135, 174], fill=(228, 188, 78), outline=(92, 68, 18), width=2)
    d.polygon([(82, 118), (174, 118), (168, 134), (88, 134)], fill=(228, 188, 78), outline=(92, 68, 18), width=2)
    # Karanlik goz yariklari + parlayan bakis
    d.polygon([(88, 110), (120, 116), (120, 124), (88, 120)], fill=(22, 24, 30))
    d.polygon([(168, 110), (136, 116), (136, 124), (168, 120)], fill=(22, 24, 30))
    # Nefes delikleri
    for y in (148, 160):
        for dx in (-24, -14, 14, 24):
            d.ellipse([128 + dx - 3, y - 3, 128 + dx + 3, y + 3], fill=(42, 46, 54))
    return img


def draw_buyucu():
    """Buyucu / Sihirbaz: Sivri buyucu sapkasi, altin rünler, beyaz sakal ve parlayan asa küresi."""
    img = make_badge_base((44, 28, 112), (18, 10, 52), (188, 152, 240), (112, 78, 176))
    d = ImageDraw.Draw(img)
    # Pelerin
    d.chord([46, 152, 210, 250], start=180, end=360, fill=(58, 34, 128), outline=(24, 12, 58), width=4)
    # Yuz ve uzun beyaz sakal
    d.ellipse([88, 96, 168, 172], fill=(236, 198, 164), outline=(90, 62, 44), width=3)
    d.polygon([(86, 134), (170, 134), (154, 206), (128, 222), (102, 206)], fill=(238, 242, 248), outline=(140, 148, 164), width=3)
    # Parlayan mavi buyucu gozleri
    d.ellipse([102, 114, 118, 126], fill=(120, 235, 255), outline=(25, 70, 110), width=2)
    d.ellipse([138, 114, 154, 126], fill=(120, 235, 255), outline=(25, 70, 110), width=2)
    # Sivri buyucu sapkasi
    d.polygon([(128, 26), (78, 102), (178, 102)], fill=(72, 42, 156), outline=(26, 14, 64), width=4)
    d.rectangle([82, 92, 174, 104], fill=(235, 192, 68), outline=(110, 82, 18), width=2)
    d.ellipse([54, 96, 202, 118], fill=(56, 32, 126), outline=(26, 14, 64), width=3)
    # Asa ve parlayan kristal kure
    d.line([(186, 104), (176, 216)], fill=(128, 78, 36), width=8)
    d.ellipse([168, 82, 204, 118], fill=(110, 235, 255), outline=(255, 255, 255), width=3)
    d.ellipse([176, 90, 194, 108], fill=(235, 255, 255))
    return img


def draw_okcu():
    """Kolcu / Okcu: Zümrüt kukuleta, deri zirh, yay ve sadak."""
    img = make_badge_base((26, 92, 48), (12, 42, 22), (178, 148, 82), (112, 88, 42))
    d = ImageDraw.Draw(img)
    # Sirtta sadak ve ok tuyu + yay
    d.arc([50, 48, 208, 212], start=295, end=65, fill=(158, 102, 46), width=7)
    d.line([(168, 60), (168, 200)], fill=(225, 225, 215), width=2)
    # Deri omuzluk ve pelerin
    d.chord([48, 154, 208, 250], start=180, end=360, fill=(42, 108, 54), outline=(18, 48, 24), width=4)
    # Kukuleta (hood) dis katman
    d.polygon([(128, 38), (68, 92), (72, 180), (128, 196), (184, 180), (188, 92)], fill=(36, 118, 58), outline=(16, 52, 24), width=4)
    # Kukuleta ic golge ve yuz
    d.polygon([(128, 58), (86, 98), (90, 166), (128, 178), (166, 166), (170, 98)], fill=(20, 44, 26))
    d.ellipse([96, 104, 160, 168], fill=(228, 188, 152))
    # Yesil maske/bandana ve keskin gozler
    d.polygon([(94, 134), (162, 134), (154, 168), (128, 176), (102, 168)], fill=(28, 84, 42), outline=(14, 42, 20), width=2)
    d.polygon([(102, 116), (120, 120), (104, 124)], fill=(245, 250, 220))
    d.polygon([(154, 116), (136, 120), (152, 124)], fill=(245, 250, 220))
    return img


def draw_asas():
    """Hirsiz / Asas (Rogue): Koyu kukuleta, kirmizi gozlu gölge maskesi ve capraz hançerler."""
    img = make_badge_base((54, 58, 72), (18, 20, 28), (164, 172, 188), (96, 102, 116))
    d = ImageDraw.Draw(img)
    # Capraz hancerler (arkada)
    for x0, x1 in ((56, 200), (200, 56)):
        d.line([(x0, 56), (x1, 200)], fill=(195, 205, 220), width=7)
    # Koyu pelerin ve kukuleta
    d.chord([48, 156, 208, 250], start=180, end=360, fill=(38, 40, 50), outline=(14, 16, 22), width=4)
    d.polygon([(128, 36), (68, 88), (74, 182), (128, 198), (182, 182), (188, 88)], fill=(46, 48, 60), outline=(16, 18, 24), width=4)
    d.polygon([(128, 56), (86, 96), (90, 170), (128, 182), (166, 170), (170, 96)], fill=(16, 16, 22))
    # Kirmizi yakut tokali yüz maskesi ve parlayan gozler
    d.polygon([(88, 130), (168, 130), (158, 174), (128, 184), (98, 174)], fill=(32, 34, 44), outline=(90, 95, 110), width=2)
    d.polygon([(98, 112), (120, 118), (102, 124)], fill=(255, 72, 72))
    d.polygon([(158, 112), (136, 118), (154, 124)], fill=(255, 72, 72))
    d.polygon([(128, 182), (138, 192), (128, 202), (118, 192)], fill=(220, 38, 48), outline=(255, 210, 120), width=2)
    return img


def draw_ruhani():
    """Ruhani / Paladin (Cleric): Altin gunes halesi, beyaz-altin zirh ve kutsal gürz/sembol."""
    img = make_badge_base((185, 142, 42), (88, 58, 14), (245, 215, 110), (175, 138, 48))
    d = ImageDraw.Draw(img)
    # Arkada kutsal gunes halesi
    d.ellipse([62, 44, 194, 176], outline=(255, 238, 152), width=5)
    for i in range(12):
        ang = i * math.pi / 6
        x1 = 128 + math.cos(ang) * 66
        y1 = 110 + math.sin(ang) * 66
        x2 = 128 + math.cos(ang) * 80
        y2 = 110 + math.sin(ang) * 80
        d.line([(x1, y1), (x2, y2)], fill=(255, 238, 152), width=4)
    # Beyaz-altin omuz zirhi
    d.chord([44, 152, 212, 252], start=180, end=360, fill=(235, 238, 245), outline=(145, 115, 38), width=4)
    # Kutsal sövalye basligi / taci
    d.ellipse([86, 72, 170, 164], fill=(238, 202, 168), outline=(110, 78, 48), width=3)
    d.polygon([(82, 96), (102, 64), (128, 82), (154, 64), (174, 96)], fill=(245, 208, 82), outline=(120, 86, 18), width=3)
    d.polygon([(128, 66), (135, 80), (128, 94), (121, 80)], fill=(110, 225, 255))
    # Gozler ve kutsal sembol
    d.ellipse([104, 112, 118, 124], fill=(65, 115, 185))
    d.ellipse([138, 112, 152, 124], fill=(65, 115, 185))
    d.line([(128, 172), (128, 216)], fill=(245, 205, 75), width=7)
    d.line([(108, 190), (148, 190)], fill=(245, 205, 75), width=7)
    return img


def draw_barbar():
    """Barbar: Boynuzlu savas migferi, savas boyasi ve dev cift tarafli balta."""
    img = make_badge_base((148, 58, 24), (64, 22, 10), (196, 132, 74), (126, 78, 38))
    d = ImageDraw.Draw(img)
    # Kurklu omuzluk
    d.chord([44, 150, 212, 252], start=180, end=360, fill=(112, 76, 48), outline=(46, 28, 16), width=4)
    # Fildisi boynuzlar
    d.polygon([(78, 92), (34, 48), (48, 34), (92, 74)], fill=(238, 228, 202), outline=(88, 72, 48), width=3)
    d.polygon([(178, 92), (222, 48), (208, 34), (164, 74)], fill=(238, 228, 202), outline=(88, 72, 48), width=3)
    # Yuz, kirmizi savas boyasi ve sakal
    d.ellipse([84, 78, 172, 174], fill=(224, 174, 136), outline=(88, 54, 34), width=3)
    d.polygon([(88, 112), (168, 112), (164, 128), (92, 128)], fill=(195, 36, 28))
    d.polygon([(84, 138), (172, 138), (158, 196), (128, 210), (98, 196)], fill=(92, 48, 24), outline=(44, 22, 10), width=3)
    # Bronz alinlikli migfer
    d.chord([80, 62, 176, 138], start=180, end=360, fill=(138, 104, 64), outline=(54, 38, 20), width=4)
    d.ellipse([102, 114, 116, 126], fill=(255, 240, 200))
    d.ellipse([140, 114, 154, 126], fill=(255, 240, 200))
    return img


def draw_ozan():
    """Ozan (Bard): Tüylü sapka, mor/altin kiyafet ve lavta (lute)."""
    img = make_badge_base((128, 34, 96), (52, 12, 42), (232, 188, 86), (156, 118, 42))
    d = ImageDraw.Draw(img)
    # Pelerin ve altin yaka
    d.chord([48, 154, 208, 250], start=180, end=360, fill=(146, 38, 108), outline=(58, 14, 42), width=4)
    # Yuz
    d.ellipse([88, 88, 168, 172], fill=(238, 198, 166), outline=(92, 62, 44), width=3)
    d.ellipse([104, 116, 116, 128], fill=(48, 88, 64))
    d.ellipse([140, 116, 152, 128], fill=(48, 88, 64))
    d.arc([112, 136, 144, 156], start=10, end=170, fill=(140, 62, 52), width=3)
    # Tuylu sapka
    d.polygon([(58, 96), (128, 58), (198, 88), (176, 108), (74, 108)], fill=(112, 26, 82), outline=(46, 10, 34), width=3)
    d.polygon([(148, 76), (204, 32), (214, 52), (166, 88)], fill=(248, 214, 76), outline=(130, 95, 20), width=3)
    # Lavta (on planda)
    d.ellipse([142, 148, 204, 212], fill=(176, 108, 48), outline=(68, 38, 14), width=3)
    d.ellipse([162, 168, 184, 190], fill=(58, 32, 12))
    return img


def draw_canavar_goblin():
    """NPC / Canavar (Goblin / Ork): Sivri kulaklar, yesil deri, sari gozler ve disler."""
    img = make_badge_base((78, 24, 24), (30, 8, 10), (140, 52, 48), (82, 28, 26))
    d = ImageDraw.Draw(img)
    # Sivri kulaklar
    d.polygon([(82, 104), (30, 82), (44, 124), (84, 134)], fill=(96, 158, 54), outline=(36, 68, 18), width=3)
    d.polygon([(174, 104), (226, 82), (212, 124), (172, 134)], fill=(96, 158, 54), outline=(36, 68, 18), width=3)
    # Kafa
    d.ellipse([78, 72, 178, 184], fill=(108, 172, 62), outline=(36, 68, 18), width=4)
    # Kizgin sari/kirmizi gozler
    d.polygon([(92, 104), (122, 114), (96, 124)], fill=(255, 215, 40), outline=(40, 20, 0), width=2)
    d.polygon([(164, 104), (134, 114), (160, 124)], fill=(255, 215, 40), outline=(40, 20, 0), width=2)
    # Agiz ve disler
    d.rounded_rectangle([96, 144, 160, 168], radius=8, fill=(42, 18, 18), outline=(28, 48, 14), width=2)
    d.polygon([(104, 166), (112, 148), (120, 166)], fill=(245, 240, 220))
    d.polygon([(136, 166), (144, 148), (152, 166)], fill=(245, 240, 220))
    return img


def draw_paladin():
    """Paladin: Altin kanatli tolga, mavi-altin zirh ve parlayan kutsal kilic."""
    img = make_badge_base((28, 74, 138), (12, 32, 68), (242, 208, 92), (168, 132, 42))
    d = ImageDraw.Draw(img)
    # Omuz zirhi (mavi & altin)
    d.chord([44, 150, 212, 252], start=180, end=360, fill=(215, 224, 238), outline=(140, 108, 32), width=4)
    d.polygon([(110, 152), (146, 152), (156, 232), (100, 232)], fill=(36, 92, 172), outline=(235, 198, 78), width=3)
    # Altin kanatlar (tolga yanlarinda)
    d.polygon([(78, 118), (34, 62), (52, 54), (82, 92)], fill=(248, 214, 86), outline=(120, 86, 18), width=3)
    d.polygon([(178, 118), (222, 62), (204, 54), (174, 92)], fill=(248, 214, 86), outline=(120, 86, 18), width=3)
    # Parlak gumus-altin tolga
    d.rounded_rectangle([78, 64, 178, 178], radius=36, fill=(224, 230, 242), outline=(92, 72, 24), width=4)
    d.polygon([(128, 56), (140, 112), (172, 118), (140, 126), (128, 176), (116, 126), (84, 118), (116, 112)],
              fill=(245, 208, 82), outline=(118, 84, 18), width=2)
    # Parlayan mavi-beyaz gozler
    d.polygon([(90, 106), (116, 112), (92, 116)], fill=(120, 230, 255))
    d.polygon([(166, 106), (140, 112), (164, 116)], fill=(120, 230, 255))
    return img


def draw_iskelet():
    """NPC / Canavar (Iskelet Savasci): Kuru kafa, parlayan kirmizi goz cukurlari ve pasli migfer."""
    img = make_badge_base((48, 26, 64), (18, 8, 26), (132, 138, 152), (72, 76, 88))
    d = ImageDraw.Draw(img)
    # Pasli omuz zirhi
    d.chord([48, 156, 208, 250], start=180, end=360, fill=(76, 68, 64), outline=(32, 28, 26), width=4)
    # Kafatasi
    d.ellipse([78, 68, 178, 162], fill=(232, 224, 204), outline=(74, 68, 58), width=4)
    d.rounded_rectangle([96, 138, 160, 184], radius=10, fill=(222, 214, 194), outline=(74, 68, 58), width=4)
    # Goz cukurlari + kirmizi necromancy pariltisi
    d.ellipse([92, 102, 120, 128], fill=(24, 18, 24))
    d.ellipse([136, 102, 164, 128], fill=(24, 18, 24))
    d.ellipse([102, 112, 110, 120], fill=(255, 58, 58))
    d.ellipse([146, 112, 154, 120], fill=(255, 58, 58))
    # Burun boslugu ve disler
    d.polygon([(128, 124), (120, 142), (136, 142)], fill=(32, 26, 28))
    for tx in range(106, 156, 10):
        d.line([(tx, 156), (tx, 180)], fill=(74, 68, 58), width=3)
    d.line([(98, 168), (158, 168)], fill=(74, 68, 58), width=3)
    return img


AVATARS = [
    ("savasci", draw_savasci()),
    ("paladin", draw_paladin()),
    ("buyucu", draw_buyucu()),
    ("okcu", draw_okcu()),
    ("asas", draw_asas()),
    ("ruhani", draw_ruhani()),
    ("barbar", draw_barbar()),
    ("ozan", draw_ozan()),
    ("goblin", draw_canavar_goblin()),
    ("iskelet", draw_iskelet()),
]

os.makedirs(OUT_ASSETS, exist_ok=True)
os.makedirs(OUT_TOOLS, exist_ok=True)

for name, hi_img in AVATARS:
    final_img = hi_img.resize((128, 128), Image.Resampling.LANCZOS)
    final_img.save(os.path.join(OUT_ASSETS, name + ".png"))
    final_img.save(os.path.join(OUT_TOOLS, name + ".png"))

print(len(AVATARS), "seffaf RGBA (128x128) karakter avatari uretildi:")
print(" ->", os.path.abspath(OUT_ASSETS))
print(" ->", os.path.abspath(OUT_TOOLS))
