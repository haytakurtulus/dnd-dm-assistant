"""Zemin dokusu ve ana ekran görselini üretir (tamamen kodla çizilir, dış görsel yok).

  - res/drawable-nodpi/zemin_doku.png : 256x256, kenarları birleşen (tileable) silik parşömen lifi/benek dokusu.
    Uygulama bunu tüm ekran zeminine tekrar ederek çizer (ui/common/Decor.kt tavernBackground).
  - res/drawable-nodpi/hero_d20.png   : 1280x720, karanlık zeminde parlayan d20 (uygulama simgesiyle aynı geometri),
    kor kıvılcımları ve silik portolan (eski deniz haritası) çizgileri. Ana sayfadaki "Masaya hoş geldin" kartı.

Kullanım:  python tools/make_backdrops.py      (gerekli: numpy, opencv-python, pillow)
"""
import math
import os

import cv2
import numpy as np

KOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "drawable-nodpi")
rng = np.random.default_rng(20)


def tileable_blur(img, kx, ky=None):
    """Kenarları birleşen bulanıklaştırma: 3x3 döşe, bulanıklaştır, ortayı kes."""
    n = img.shape[0]
    b = cv2.GaussianBlur(np.tile(img, (3, 3)), (0, 0), sigmaX=kx, sigmaY=ky if ky is not None else kx)
    return b[n:2 * n, n:2 * n]


def doku():
    n = 256
    ince = rng.random((n, n)).astype(np.float32)
    orta = tileable_blur(rng.random((n, n)).astype(np.float32), 3)
    iri = tileable_blur(rng.random((n, n)).astype(np.float32), 12)
    # Lifler: yatay uzatılmış gürültü
    lif = tileable_blur(rng.random((n, n)).astype(np.float32), 9, 0.8)
    def norm(a):
        return (a - a.min()) / (a.max() - a.min() + 1e-6)
    m = 0.35 * norm(ince) + 0.25 * norm(orta) + 0.2 * norm(iri) + 0.2 * norm(lif)
    m = norm(m)
    alfa = np.clip((m - 0.35) / 0.65, 0, 1) ** 1.6 * 42  # en fazla ~%16, ortalama ~%5
    rgba = np.zeros((n, n, 4), np.uint8)
    rgba[..., 0], rgba[..., 1], rgba[..., 2] = 0xD2, 0xE7, 0xF3  # BGR: parşömen rengi
    rgba[..., 3] = alfa.astype(np.uint8)
    cv2.imwrite(os.path.join(KOK, "zemin_doku.png"), rgba)


def d20_yuzleri(cx, cy, r):
    v = [(cx + r * math.cos(math.radians(-90 + 60 * i)), cy + r * math.sin(math.radians(-90 + 60 * i)))
         for i in range(6)]
    h = r * 0.88
    t0 = (cx, cy - h * 2 / 3 + r * 0.04)
    t1 = (cx + h / math.sqrt(3), cy + h / 3 + r * 0.04)
    t2 = (cx - h / math.sqrt(3), cy + h / 3 + r * 0.04)
    return [
        ((v[5], v[0], t0), (0xF0, 0xD2, 0x8E)), ((v[0], v[1], t0), (0xE3, 0xC0, 0x7A)),
        ((v[1], t1, t0), (0xC9, 0xA3, 0x5E)), ((v[1], v[2], t1), (0xA9, 0x84, 0x3F)),
        ((v[2], v[3], t1), (0x8A, 0x6A, 0x30)), ((v[3], t2, t1), (0x9C, 0x7A, 0x3C)),
        ((v[3], v[4], t2), (0xB0, 0x8A, 0x45)), ((v[4], v[5], t2), (0xD9, 0xB2, 0x6A)),
        ((v[5], t0, t2), (0xE8, 0xC8, 0x87)), ((t0, t1, t2), (0xF6, 0xE2, 0xB4)),
    ]


def hero():
    W, H, S = 1280, 720, 2
    w, h = W * S, H * S
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    # Zemin: kırmızıya çalan koyu taş, ortada sıcak kor ışığı
    zemin = np.zeros((h, w, 3), np.float32)
    ust, alt = np.array([0x11, 0x11, 0x1B]), np.array([0x0B, 0x0B, 0x12])  # BGR
    t = (yy / h)[..., None]
    zemin[:] = ust * (1 - t) + alt * t
    cx, cy = w * 0.5, h * 0.31  # zar üstte: alttaki başlık yazısıyla çakışmasın
    d = np.sqrt((xx - cx) ** 2 + ((yy - cy) * 1.25) ** 2) / (w * 0.5)
    isik = np.clip(1 - d, 0, 1) ** 2.2
    zemin += isik[..., None] * np.array([0x20, 0x38, 0xB0]) * 0.55  # kızıl-turuncu
    img = np.clip(zemin, 0, 255).astype(np.uint8)

    # Silik portolan çizgileri (merkezden 16 yön)
    cizgi = np.zeros_like(img)
    for i in range(16):
        a = math.radians(i * 22.5)
        p2 = (int(cx + math.cos(a) * w), int(cy + math.sin(a) * w))
        cv2.line(cizgi, (int(cx), int(cy)), p2, (0x66, 0xB2, 0xDA), 2 * S, cv2.LINE_AA)
    for rr in (0.30, 0.42):
        cv2.circle(cizgi, (int(cx), int(cy)), int(h * rr), (0x66, 0xB2, 0xDA), 2 * S, cv2.LINE_AA)
    img = cv2.addWeighted(img, 1.0, cizgi, 0.07, 0)

    # d20 parıltısı (bulanık altın hale)
    r = h * 0.22
    yuz = d20_yuzleri(cx, cy, r)
    hale = np.zeros_like(img)
    poly = np.array([[int(x), int(y)] for x, y in [p for f, _ in yuz for p in f]], np.int32)
    cv2.fillConvexPoly(hale, cv2.convexHull(poly), (0x50, 0xA8, 0xF0), cv2.LINE_AA)
    hale = cv2.GaussianBlur(hale, (0, 0), 60 * S)
    img = cv2.add(img, (hale * 0.9).astype(np.uint8))

    # Kor kıvılcımları
    kor = np.zeros_like(img)
    for _ in range(140):
        x = rng.normal(cx, w * 0.22)
        y = rng.normal(cy + h * 0.05, h * 0.28)
        rad = rng.uniform(1.0, 3.2) * S
        renk = (0x40, int(rng.uniform(0x70, 0xC8)), 0xF0)
        cv2.circle(kor, (int(x), int(y)), int(rad), renk, -1, cv2.LINE_AA)
    kor = cv2.add(kor, cv2.GaussianBlur(kor, (0, 0), 5 * S))
    img = cv2.addWeighted(img, 1.0, kor, 0.55, 0)

    # d20 yüzleri
    for noktalar, (rr_, gg, bb) in yuz:
        pts = np.array([[int(x), int(y)] for x, y in noktalar], np.int32)
        cv2.fillConvexPoly(img, pts, (bb, gg, rr_), cv2.LINE_AA)
    for noktalar, _ in yuz:
        pts = np.array([[int(x), int(y)] for x, y in noktalar], np.int32)
        cv2.polylines(img, [pts], True, (0x12, 0x2A, 0x3A), 3 * S, cv2.LINE_AA)
    # Üst yüzde "20"
    t0, t1, t2 = yuz[9][0]
    mx, my = (t0[0] + t1[0] + t2[0]) / 3, (t0[1] + t1[1] + t2[1]) / 3 + r * 0.05
    # Cinzel (uygulamanın başlık yazı tipi) ile koyu kırmızı "20"
    from PIL import Image, ImageDraw, ImageFont
    font = ImageFont.truetype(os.path.join(KOK, "..", "font", "cinzel.ttf"), int(r * 0.42))
    font.set_variation_by_axes([800])
    pil = Image.fromarray(cv2.cvtColor(img, cv2.COLOR_BGR2RGB))
    ImageDraw.Draw(pil).text((mx, my), "20", font=font, fill=(0x7A, 0x1A, 0x1E), anchor="mm")
    img = cv2.cvtColor(np.array(pil), cv2.COLOR_RGB2BGR)

    # Vinyet
    vd = np.sqrt(((xx - w / 2) / (w / 2)) ** 2 + ((yy - h / 2) / (h / 2)) ** 2)
    vin = np.clip(1 - (vd - 0.55) * 0.9, 0.25, 1)
    img = (img.astype(np.float32) * vin[..., None]).astype(np.uint8)
    img = cv2.resize(img, (W, H), interpolation=cv2.INTER_AREA)
    cv2.imwrite(os.path.join(KOK, "hero_d20.png"), img)


if __name__ == "__main__":
    os.makedirs(KOK, exist_ok=True)
    doku()
    hero()
    print("tamam")
