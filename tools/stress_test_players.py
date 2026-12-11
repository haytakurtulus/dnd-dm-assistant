"""
Çoklu oyuncu eşzamanlılık testi (yük testi).

Gerçek cihazlarda (DM + oyuncu telefonları) masa açıkken, N tane "test botu" oyuncuyu
aynı lobiye bağlar ve hepsinin tokenını aynı anda rastgele yürütür. Böylece 1 DM + 4-5 oyuncu
masasında Firestore dinleyicilerinin ve Canvas'ın takılıp takılmadığı gözle kontrol edilir.

Botlar uygulamanın yaptığının aynısını yapar (Firestore REST API ile):
  1) Anonim giriş (Firebase Auth)            -> oyuncunun "Oyuncu olarak katıl" adımı
  2) lobbies/{kod}/players/{uid} oluşturma   -> lobiye katılma
  3) maps/{harita}.tokens.{uid} yazma        -> kendi tokenını koyma ve sürükleyip bırakma (onDragEnd)
Bitince kendi tokenını, oyuncu belgesini ve anonim hesabını siler (iz bırakmaz).
Güvenlik kuralları botlara da aynen uygulanır: botlar yalnızca kendi tokenlarını değiştirebilir.

Kullanım:
  python tools/stress_test_players.py LOBI_KODU [--bots 4] [--seconds 60] [--interval 1.0]

Kota: 4 bot x 60 sn x 1 hamle/sn ~ 240 yazma. Spark planı günde 20.000 yazmaya izin verir.
"""
import argparse
import json
import random
import statistics
import threading
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CONFIG = json.loads((ROOT / "app" / "google-services.json").read_text(encoding="utf-8"))
PROJECT = CONFIG["project_info"]["project_id"]
API_KEY = CONFIG["client"][0]["api_key"][0]["current_key"]
DOCS = f"https://firestore.googleapis.com/v1/projects/{PROJECT}/databases/(default)/documents"


def http(method, url, body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            raw = r.read()
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        raise RuntimeError(f"{method} {url.split('?')[0][-60:]} -> {e.code}: {e.read().decode()[:300]}")


def token_fields(name, x, y):
    return {"mapValue": {"fields": {
        "name": {"stringValue": name},
        "type": {"stringValue": "PC"},
        "x": {"integerValue": str(x)},
        "y": {"integerValue": str(y)},
        "isHidden": {"booleanValue": False},
        "movedSquares": {"integerValue": "0"},
        "movedTurn": {"integerValue": "-1"},
    }}}


class Bot(threading.Thread):
    def __init__(self, idx, code, map_id, width, height, seconds, interval):
        super().__init__(daemon=True)
        self.idx, self.code, self.map_id = idx, code, map_id
        self.w, self.h, self.seconds, self.interval = width, height, seconds, interval
        self.latencies, self.errors = [], []
        self.uid = self.id_token = None

    def run(self):
        try:
            auth = http("POST", f"https://identitytoolkit.googleapis.com/v1/accounts:signUp?key={API_KEY}",
                        {"returnSecureToken": True})
            self.uid, self.id_token = auth["localId"], auth["idToken"]
            name = f"Test Botu {self.idx}"
            # Lobiye katıl
            http("PATCH", f"{DOCS}/lobbies/{self.code}/players/{self.uid}"
                          "?updateMask.fieldPaths=displayName&updateMask.fieldPaths=isOnline",
                 {"fields": {"displayName": {"stringValue": name}, "isOnline": {"booleanValue": True}}},
                 self.id_token)
            # Hamleler: her seferinde yalnızca tokens.<uid> alanı yazılır (uygulamadaki onDragEnd gibi)
            x, y = random.randrange(self.w), random.randrange(self.h)
            end = time.time() + self.seconds
            while time.time() < end:
                x = min(self.w - 1, max(0, x + random.choice((-1, 0, 1))))
                y = min(self.h - 1, max(0, y + random.choice((-1, 0, 1))))
                t0 = time.time()
                try:
                    http("PATCH", f"{DOCS}/lobbies/{self.code}/maps/{self.map_id}"
                                  f"?updateMask.fieldPaths=tokens.{self.uid}",
                         {"fields": {"tokens": {"mapValue": {"fields": {self.uid: token_fields(name, x, y)}}}}},
                         self.id_token)
                    self.latencies.append((time.time() - t0) * 1000)
                except RuntimeError as e:
                    self.errors.append(str(e))
                time.sleep(max(0.0, self.interval * random.uniform(0.7, 1.3)))
        except Exception as e:  # noqa: BLE001 - test betiği: hatayı raporla, çökme
            self.errors.append(str(e))
        finally:
            self.cleanup()

    def cleanup(self):
        if not self.id_token:
            return
        for step in (
            # tokenı sil: alan maskede var ama gövdede yok -> alan silinir
            lambda: http("PATCH", f"{DOCS}/lobbies/{self.code}/maps/{self.map_id}"
                                  f"?updateMask.fieldPaths=tokens.{self.uid}", {"fields": {}}, self.id_token),
            lambda: http("DELETE", f"{DOCS}/lobbies/{self.code}/players/{self.uid}", None, self.id_token),
            lambda: http("POST", f"https://identitytoolkit.googleapis.com/v1/accounts:delete?key={API_KEY}",
                         {"idToken": self.id_token}),
        ):
            try:
                step()
            except RuntimeError as e:
                self.errors.append("temizlik: " + str(e))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("code")
    ap.add_argument("--bots", type=int, default=4)
    ap.add_argument("--seconds", type=int, default=60)
    ap.add_argument("--interval", type=float, default=1.0)
    a = ap.parse_args()

    # Aktif haritayı ve boyutunu öğrenmek için bir okuyucu bot gerekir (lobi okuma üyelik ister),
    # bu yüzden ilk bot önce katılır; harita bilgisi ondan alınır.
    probe = http("POST", f"https://identitytoolkit.googleapis.com/v1/accounts:signUp?key={API_KEY}",
                 {"returnSecureToken": True})
    tok = probe["idToken"]
    http("PATCH", f"{DOCS}/lobbies/{a.code}/players/{probe['localId']}?updateMask.fieldPaths=displayName",
         {"fields": {"displayName": {"stringValue": "Test Botu (okuyucu)"}}}, tok)
    try:
        lobby = http("GET", f"{DOCS}/lobbies/{a.code}", None, tok)["fields"]
        map_id = lobby["activeMapId"]["stringValue"]
        m = http("GET", f"{DOCS}/lobbies/{a.code}/maps/{map_id}?mask.fieldPaths=width&mask.fieldPaths=height",
                 None, tok)["fields"]
        width, height = int(m["width"]["integerValue"]), int(m["height"]["integerValue"])
    finally:
        http("DELETE", f"{DOCS}/lobbies/{a.code}/players/{probe['localId']}", None, tok)
        http("POST", f"https://identitytoolkit.googleapis.com/v1/accounts:delete?key={API_KEY}", {"idToken": tok})

    print(f"Lobi {a.code}, harita {map_id} ({width}x{height}); {a.bots} bot, {a.seconds} sn, ~{a.interval} sn aralık")
    bots = [Bot(i + 1, a.code, map_id, width, height, a.seconds, a.interval) for i in range(a.bots)]
    for b in bots:
        b.start()
    for b in bots:
        b.join()

    all_lat = [l for b in bots for l in b.latencies]
    print(f"Toplam başarılı hamle: {len(all_lat)}")
    if all_lat:
        all_lat.sort()
        print(f"Yazma süresi (ms): ortalama {statistics.mean(all_lat):.0f}, "
              f"medyan {statistics.median(all_lat):.0f}, %95 {all_lat[int(len(all_lat) * 0.95) - 1]:.0f}, "
              f"en kötü {all_lat[-1]:.0f}")
    for b in bots:
        print(f"  Bot {b.idx}: {len(b.latencies)} hamle, {len(b.errors)} hata")
        for e in b.errors[:3]:
            print("    -", e)


if __name__ == "__main__":
    main()
