"""Uygulama simgesini (pirinç madalyon içinde d20) üretir.

Tek bir geometri tanımından iki çıktı:
  - res/drawable/ic_launcher_background.xml ve ic_launcher_foreground.xml (adaptive icon, API 26+)
  - res/mipmap-*/ic_launcher.webp ve ic_launcher_round.webp (API 24-25 için)

Kullanım:  python tools/make_app_icon.py
"""
import math
import os
from PIL import Image, ImageDraw

KOK = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")

# 108x108 adaptive icon tuvali, güvenli bölge ortadaki 66x66.
C = 54.0
R_HEX = 25.0
R_RING = 31.5

def hex_kose(i):
    a = math.radians(-90 + 60 * i)
    return (C + R_HEX * math.cos(a), C + R_HEX * math.sin(a))

V = [hex_kose(i) for i in range(6)]
# İç üçgen (yukarıyı gösteren), eşkenar.
T_H = 22.0
T0 = (C, C - T_H * 2 / 3 + 1.0)
T1 = (C + T_H / math.sqrt(3), C + T_H / 3 + 1.0)
T2 = (C - T_H / math.sqrt(3), C + T_H / 3 + 1.0)

# (köşeler, renk) — ışık sol üstten geliyor.
YUZLER = [
    ((V[5], V[0], T0), "#F0D28E"),
    ((V[0], V[1], T0), "#E3C07A"),
    ((V[1], T1, T0), "#C9A35E"),
    ((V[1], V[2], T1), "#A9843F"),
    ((V[2], V[3], T1), "#8A6A30"),
    ((V[3], T2, T1), "#9C7A3C"),
    ((V[3], V[4], T2), "#B08A45"),
    ((V[4], V[5], T2), "#D9B26A"),
    ((V[5], T0, T2), "#E8C887"),
    ((T0, T1, T2), "#F6E2B4"),
]
CIZGI = "#3A2A12"
HALKA = "#D9B26A"
ZEMIN_IC = "#5A1A1E"
ZEMIN_DIS = "#140A0B"


def f(x):
    return f"{x:.2f}"


def yol(noktalar):
    p = noktalar
    s = f"M{f(p[0][0])},{f(p[0][1])}"
    for q in p[1:]:
        s += f" L{f(q[0])},{f(q[1])}"
    return s + " Z"


def vektor_on_plan():
    parcalar = []
    # Madalyon halkası (çift çizgi).
    for r, w, a in ((R_RING, 1.6, "FF"), (R_RING - 2.6, 0.6, "99")):
        parcalar.append(
            f'    <path android:strokeColor="#{a}{HALKA[1:]}" android:strokeWidth="{w}" '
            f'android:fillColor="#00000000" android:pathData="M{f(C - r)},{f(C)} '
            f'a{f(r)},{f(r)} 0 1,0 {f(2 * r)},0 a{f(r)},{f(r)} 0 1,0 {f(-2 * r)},0" />'
        )
    for noktalar, renk in YUZLER:
        parcalar.append(
            f'    <path android:fillColor="{renk}" android:strokeColor="{CIZGI}" '
            f'android:strokeWidth="0.9" android:strokeLineJoin="round" android:pathData="{yol(noktalar)}" />'
        )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<!-- tools/make_app_icon.py tarafından üretildi; elle düzenleme. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp" android:height="108dp"\n'
        '    android:viewportWidth="108" android:viewportHeight="108">\n'
        + "\n".join(parcalar)
        + "\n</vector>\n"
    )


def vektor_arka_plan():
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<!-- tools/make_app_icon.py tarafından üretildi; elle düzenleme. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    xmlns:aapt="http://schemas.android.com/aapt"\n'
        '    android:width="108dp" android:height="108dp"\n'
        '    android:viewportWidth="108" android:viewportHeight="108">\n'
        '    <path android:pathData="M0,0h108v108h-108z">\n'
        '        <aapt:attr name="android:fillColor">\n'
        '            <gradient android:type="radial" android:centerX="54" android:centerY="44"\n'
        '                android:gradientRadius="70">\n'
        f'                <item android:offset="0" android:color="{ZEMIN_IC}" />\n'
        f'                <item android:offset="1" android:color="{ZEMIN_DIS}" />\n'
        '            </gradient>\n'
        '        </aapt:attr>\n'
        '    </path>\n'
        '</vector>\n'
    )


def renk(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def bitmap(boyut, yuvarlak):
    """Eski cihazlar için PNG/WebP: 108'lik tuvalin ortadaki 72'lik kısmı (adaptive ile aynı görünüm)."""
    S = 4  # süper örnekleme
    N = boyut * S
    olcek = N / 72.0
    kay = 18.0  # 108 -> 72 kırpma

    def p(pt):
        return ((pt[0] - kay) * olcek, (pt[1] - kay) * olcek)

    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    # Radyal zemin.
    zemin = Image.new("RGBA", (N, N))
    ic, dis = renk(ZEMIN_IC), renk(ZEMIN_DIS)
    px = zemin.load()
    cx, cy, rr = (54 - kay) * olcek, (44 - kay) * olcek, 70 * olcek
    for y in range(N):
        for x in range(N):
            t = min(1.0, math.hypot(x - cx, y - cy) / rr)
            px[x, y] = tuple(int(ic[k] + (dis[k] - ic[k]) * t) for k in range(3)) + (255,)
    maske = Image.new("L", (N, N), 0)
    md = ImageDraw.Draw(maske)
    if yuvarlak:
        md.ellipse((0, 0, N - 1, N - 1), fill=255)
    else:
        md.rounded_rectangle((0, 0, N - 1, N - 1), radius=int(N * 0.18), fill=255)
    img.paste(zemin, (0, 0), maske)

    d = ImageDraw.Draw(img)
    for r, w, a in ((R_RING, 1.6, 255), (R_RING - 2.6, 0.6, 150)):
        rp = r * olcek
        c = (C - kay) * olcek
        d.ellipse((c - rp, c - rp, c + rp, c + rp), outline=renk(HALKA) + (a,), width=max(1, int(w * olcek)))
    for noktalar, rk in YUZLER:
        d.polygon([p(q) for q in noktalar], fill=renk(rk) + (255,))
    for noktalar, _ in YUZLER:
        pts = [p(q) for q in noktalar]
        d.line(pts + [pts[0]], fill=renk(CIZGI) + (255,), width=max(1, int(0.9 * olcek)), joint="curve")
    return img.resize((boyut, boyut), Image.LANCZOS)


def main():
    with open(os.path.join(KOK, "drawable", "ic_launcher_foreground.xml"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write(vektor_on_plan())
    with open(os.path.join(KOK, "drawable", "ic_launcher_background.xml"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write(vektor_arka_plan())
    for klasor, boyut in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        d = os.path.join(KOK, f"mipmap-{klasor}")
        bitmap(boyut, False).save(os.path.join(d, "ic_launcher.webp"), "WEBP", quality=95)
        bitmap(boyut, True).save(os.path.join(d, "ic_launcher_round.webp"), "WEBP", quality=95)
    on = bitmap(512, False)
    on.save(os.path.join(os.path.dirname(__file__), "tile_preview", "simge_onizleme.png"))
    print("tamam")


if __name__ == "__main__":
    main()
