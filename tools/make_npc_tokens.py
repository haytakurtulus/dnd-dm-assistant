"""
NPC token üretici: beyaz arka planlı yaratık görsellerinden masada kullanılacak yuvarlak tokenlar yapar.

Kullanım:
    python tools/make_npc_tokens.py GIRIS_KLASORU            # önizleme: tools/tile_preview/npc_onizleme.png
    python tools/make_npc_tokens.py GIRIS_KLASORU --uygula   # app/src/main/assets/npc/<id>.png yazar

Giriş klasöründe şablon kimliğiyle adlandırılmış görseller olmalı (goblin.png, ork.jpg ...).
Adımlar: kenardan başlayarak beyaz arka planı sil -> yaratığı ortala -> koyu madalyonun içine yerleştir
-> pirinç renkli halka -> 256x256 şeffaf PNG.
"""
import sys
from pathlib import Path

import cv2
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "app/src/main/assets/npc"
PREVIEW = ROOT / "tools/tile_preview/npc_onizleme.png"
SIZE = 256
IDS = [
    "koylu", "kobold", "dev_sican", "haydut", "muhafiz", "tarikatci", "goblin", "kurt", "iskelet", "zombi",
    "ork", "hobgoblin", "gnoll", "kabadayi", "bugbear", "dev_orumcek", "gulyabani", "dev_kurt", "boz_ayi",
    "haydut_reisi", "ogre", "kara_ejder_yavrusu", "baykusayi",
]


def cutout(img: np.ndarray) -> np.ndarray:
    """Beyaz arka planı saydam yapar: kenara bağlı açık renkli bölgeyi doldurma ile bulur (yaratığın içindeki beyazlar kalır)."""
    h, w = img.shape[:2]
    near_white = (img.min(axis=2) > 225).astype(np.uint8)
    mask = np.zeros((h + 2, w + 2), np.uint8)
    bg = np.zeros((h, w), np.uint8)
    for x, y in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1), (w // 2, 0), (w // 2, h - 1), (0, h // 2), (w - 1, h // 2)]:
        if near_white[y, x]:
            m = mask.copy()
            cv2.floodFill(near_white.copy(), m, (x, y), 2, 0, 0, flags=4 | (255 << 8) | cv2.FLOODFILL_MASK_ONLY)
            bg |= m[1:-1, 1:-1]
    # Kenara değmeyen ama arka planla aynı saf beyaz kapalı bölgeler (kaburga arası, kol arası boşluk)
    pure = (img.min(axis=2) > 246).astype(np.uint8)
    n, labels, stats, _ = cv2.connectedComponentsWithStats(pure, connectivity=4)
    for i in range(1, n):
        if stats[i, cv2.CC_STAT_AREA] > h * w * 0.0015:
            bg[labels == i] = 1
    alpha = 255 - (bg > 0).astype(np.uint8) * 255
    alpha = cv2.erode(alpha, np.ones((3, 3), np.uint8))          # beyaz hale kalmasın
    alpha = cv2.GaussianBlur(alpha, (3, 3), 0)                   # yumuşak kenar
    return np.dstack([img, alpha])


def token(rgba: np.ndarray) -> np.ndarray:
    ys, xs = np.where(rgba[:, :, 3] > 20)
    crop = rgba[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    s = SIZE * 4  # yüksek çözünürlükte çiz, sonra küçült (yumuşak kenarlar)
    c = s / 2
    r = s * 0.47
    yy, xx = np.mgrid[0:s, 0:s]
    dist = np.hypot(xx - c, yy - c)
    disc = (dist <= r).astype(np.float32)

    # Madalyon zemini: ortası sıcak, kenarı koyu
    t = np.clip(dist / r, 0, 1)[..., None]
    inner = np.array([58, 64, 78], np.float32)   # BGR: koyu sıcak kahve
    outer = np.array([20, 18, 24], np.float32)
    base = inner * (1 - t) + outer * t

    # Yaratık: diskin içine sığacak şekilde ölçekle, biraz yukarıda dursun (baş daha görünür)
    ch, cw = crop.shape[:2]
    k = (r * 1.75) / max(ch, cw)
    nw, nh = max(1, int(cw * k)), max(1, int(ch * k))
    sprite = cv2.resize(crop, (nw, nh), interpolation=cv2.INTER_AREA)
    canvas = np.zeros((s, s, 4), np.float32)
    x0 = int(c - nw / 2)
    y0 = int(c - nh / 2 - r * 0.02)
    xa, ya = max(0, x0), max(0, y0)
    xb, yb = min(s, x0 + nw), min(s, y0 + nh)
    canvas[ya:yb, xa:xb] = sprite[ya - y0:yb - y0, xa - x0:xb - x0]
    a = canvas[:, :, 3:] / 255.0 * disc[..., None]
    rgb = base * (1 - a) + canvas[:, :, :3] * a

    # Pirinç halka
    ring = ((dist > r - s * 0.035) & (dist <= r)).astype(np.float32)[..., None]
    gold = np.array([106, 178, 217], np.float32)   # BGR #D9B26A
    rgb = rgb * (1 - ring) + gold * ring
    out = np.dstack([rgb, disc * 255]).astype(np.uint8)
    return cv2.resize(out, (SIZE, SIZE), interpolation=cv2.INTER_AREA)


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    src = Path(sys.argv[1])
    apply = "--uygula" in sys.argv
    tiles, missing = [], []
    for tid in IDS:
        f = next((p for ext in (".png", ".jpg", ".jpeg", ".webp") if (p := src / f"{tid}{ext}").exists()), None)
        if f is None:
            missing.append(tid)
            continue
        img = cv2.imread(str(f), cv2.IMREAD_COLOR)
        out = token(cutout(img))
        tiles.append(out)
        if apply:
            OUT_DIR.mkdir(parents=True, exist_ok=True)
            cv2.imwrite(str(OUT_DIR / f"{tid}.png"), out)
    if tiles:
        cols = 6
        rows = (len(tiles) + cols - 1) // cols
        sheet = np.full((rows * SIZE, cols * SIZE, 3), (60, 60, 60), np.uint8)
        for i, t in enumerate(tiles):
            y, x = (i // cols) * SIZE, (i % cols) * SIZE
            a = t[:, :, 3:] / 255.0
            sheet[y:y + SIZE, x:x + SIZE] = (sheet[y:y + SIZE, x:x + SIZE] * (1 - a) + t[:, :, :3] * a).astype(np.uint8)
        PREVIEW.parent.mkdir(parents=True, exist_ok=True)
        cv2.imwrite(str(PREVIEW), sheet)
    print(f"{len(tiles)} token" + (" yazıldı" if apply else " (önizleme)") + f"; eksik: {missing or 'yok'}")


if __name__ == "__main__":
    main()
