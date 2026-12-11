"""
Karo içe aktarma hattı: büyük (ör. SD / LoRA ile üretilmiş 1024x1024) PNG'leri uygulamanın
karo kütüphanesine hazırlar.

Ne yapar:
  1) Ortadan kare kırpar, 128x128'e küçültür (uygulama karoları bu boyutta gösterir).
  2) Kalite kontrolleri yapar ve uyarır:
       - DİKİŞ: karonun sol-sağ ve üst-alt kenarları birbirine uyuyor mu? (uymuyorsa haritada
         yan yana konduğunda kare kare çizgiler görünür)
       - KONTRAST: duvar karoları zeminlerden belirgin şekilde koyu/sert mi? (değilse duvar zemin gibi
         görünür; uygulamadaki gölge efekti yardımcı olur ama resim de ayrışmalı)
  3) Önizleme sayfası üretir: her karo tek başına + 3x3 yan yana döşenmiş hali (dikişler gözle görülür).
  4) --uygula verilirse `app/src/main/assets/tiles/<tür>/<varyant>.png` olarak yazar. Uygulama bu
     klasörleri otomatik okur; kod değiştirmeye gerek yok.

Kullanım:
  python tools/import_tiles.py KAYNAK_KLASOR --tur zemin            # yalnızca kontrol + önizleme
  python tools/import_tiles.py KAYNAK_KLASOR --tur zemin --uygula   # karoları uygulamaya yaz
  Seçenekler: --onek yeni_   (varyant adlarının başına ek; mevcut karolarla çakışmasın)

Türler (klasör adları): zemin, duvar, kapi, su, orman, esya (yeni tür adı da verilebilir;
uygulamada adı TileCatalog.kt'deki tabloya eklenmezse klasör adıyla görünür).
"""
import argparse
import re
import unicodedata
from pathlib import Path

from PIL import Image, ImageDraw, ImageStat

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets" / "tiles"
PREVIEW_DIR = ROOT / "tools" / "tile_preview"
SIZE = 128

# Eşikler (0-255 parlaklık ölçeğinde). Deneme yanılmayla seçildi; yalnızca uyarı üretir.
SEAM_WARN = 18.0      # kenarlar arası ortalama fark bundan büyükse "dikiş görünebilir"
WALL_DARKER_BY = 25.0  # duvar, zemin ortalamasından en az bu kadar koyu olmalı
VIGNETTE_WARN = 8.0    # kenar şeridi ortadan bu kadar koyuysa yan yana dizince çizgili görünür


def safe_name(stem: str) -> str:
    """Dosya adını varyant adına çevirir: küçük harf, Türkçe karakterler sadeleşir, yalnızca a-z0-9_."""
    s = stem.lower().replace("ı", "i")
    s = unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode()
    s = re.sub(r"[^a-z0-9]+", "_", s).strip("_")
    return s or "karo"


def center_square(im: Image.Image) -> Image.Image:
    w, h = im.size
    side = min(w, h)
    left, top = (w - side) // 2, (h - side) // 2
    return im.crop((left, top, left + side, top + side))


def luminance(im: Image.Image) -> tuple[float, float]:
    """(ortalama parlaklık, kontrast=standart sapma). Şeffaf pikseller hesaba katılmaz."""
    gray = im.convert("L")
    mask = im.getchannel("A").point(lambda a: 255 if a > 32 else 0) if im.mode == "RGBA" else None
    st = ImageStat.Stat(gray, mask)
    return st.mean[0], st.stddev[0]


def seam_score(im: Image.Image) -> float:
    """Sol-sağ ve üst-alt kenar piksel şeritleri arasındaki ortalama fark (0 = kusursuz dikişsiz)."""
    g = im.convert("L")
    w, h = g.size
    px = g.load()
    diff, n = 0.0, 0
    for y in range(h):
        diff += abs(px[0, y] - px[w - 1, y]); n += 1
    for x in range(w):
        diff += abs(px[x, 0] - px[x, h - 1]); n += 1
    return diff / n


def vignette_score(im: Image.Image) -> float:
    """Kenar şeridinin (8 px) ortaya göre ne kadar koyu olduğu. Kenarlar birbirine uysa bile
    kararmış kenarlar yan yana konunca koyu çizgiler oluşturur (dikiş puanı bunu yakalamaz)."""
    g = im.convert("L")
    w, h = g.size
    b = max(2, w // 16)
    center = ImageStat.Stat(g.crop((w // 4, h // 4, 3 * w // 4, 3 * h // 4))).mean[0]
    strips = [g.crop((0, 0, b, h)), g.crop((w - b, 0, w, h)), g.crop((0, 0, w, b)), g.crop((0, h - b, w, h))]
    edge = sum(ImageStat.Stat(st).mean[0] for st in strips) / 4
    return center - edge


def existing_floor_mean() -> float | None:
    """Kütüphanedeki zemin karolarının ortalama parlaklığı (duvar kontrastı için referans)."""
    files = list((ASSETS / "zemin").glob("*.png"))
    if not files:
        return None
    return sum(luminance(Image.open(f).convert("RGBA"))[0] for f in files) / len(files)


def preview_sheet(items, out: Path, title: str):
    """Her satır: [tek karo] [3x3 döşeme] + ad ve uyarılar."""
    cell = SIZE
    row_h = cell * 3 + 24
    sheet = Image.new("RGB", (cell * 4 + 460, 30 + row_h * len(items)), (24, 22, 30))
    d = ImageDraw.Draw(sheet)
    d.text((10, 8), title, fill=(224, 182, 90))
    for i, (name, tile, notes) in enumerate(items):
        y0 = 30 + i * row_h
        bg = Image.new("RGBA", tile.size, (40, 40, 48, 255))
        flat = Image.alpha_composite(bg, tile).convert("RGB")
        sheet.paste(flat, (10, y0))
        for gy in range(3):
            for gx in range(3):
                sheet.paste(flat, (cell + 30 + gx * cell, y0 + gy * cell))
        d.text((cell * 4 + 50, y0 + 4), name, fill=(237, 227, 209))
        for k, note in enumerate(notes):
            d.text((cell * 4 + 50, y0 + 24 + k * 16), note, fill=(217, 118, 122) if note.startswith("!") else (180, 170, 150))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    return out


def main():
    ap = argparse.ArgumentParser(description="SD/LoRA karolarını uygulamaya hazırla")
    ap.add_argument("kaynak", type=Path, help="PNG'lerin bulunduğu klasör")
    ap.add_argument("--tur", required=True, help="hedef tür klasörü (zemin, duvar, kapi, su, orman, esya ...)")
    ap.add_argument("--onek", default="", help="varyant adlarının başına eklenecek önek (ör. yeni_)")
    ap.add_argument("--uygula", action="store_true", help="karoları assets klasörüne yaz")
    a = ap.parse_args()

    tur = safe_name(a.tur)
    files = sorted(p for p in a.kaynak.iterdir() if p.suffix.lower() == ".png")
    if not files:
        raise SystemExit(f"{a.kaynak} içinde PNG yok.")

    floor_mean = existing_floor_mean()
    items, warnings = [], 0
    for f in files:
        name = safe_name(a.onek + f.stem)
        tile = center_square(Image.open(f).convert("RGBA")).resize((SIZE, SIZE), Image.LANCZOS)
        mean, contrast = luminance(tile)
        seam = seam_score(tile)
        vig = vignette_score(tile)
        notes = [f"parlaklik {mean:.0f}  kontrast {contrast:.0f}  dikis {seam:.1f}  kenar {vig:.1f}"]
        if seam > SEAM_WARN:
            notes.append("! dikis gorunebilir (kenarlar uyusmuyor)")
        if vig > VIGNETTE_WARN:
            notes.append("! kenarlar kararmis (yan yana cizgili gorunur)")
        if tur == "duvar" and floor_mean is not None and mean > floor_mean - WALL_DARKER_BY:
            notes.append(f"! duvar zeminden yeterince koyu degil (zemin ort. {floor_mean:.0f})")
        warnings += sum(1 for n in notes if n.startswith("!"))
        items.append((f"{tur}/{name}", tile, notes))
        if a.uygula:
            dest = ASSETS / tur / f"{name}.png"
            dest.parent.mkdir(parents=True, exist_ok=True)
            tile.save(dest, optimize=True)

    out = preview_sheet(items, PREVIEW_DIR / f"{tur}_{safe_name(a.kaynak.name)}.png", f"{a.kaynak} -> {tur}")
    print(f"{len(items)} karo islendi, {warnings} uyari. Onizleme: {out}")
    for name, _, notes in items:
        flag = " ".join(n for n in notes if n.startswith("!"))
        print(f"  {name:40s} {notes[0]}  {flag}")
    print("Karolar assets klasorune YAZILDI." if a.uygula else "Kuru calisma: hicbir sey yazilmadi (yazmak icin --uygula).")


if __name__ == "__main__":
    main()
