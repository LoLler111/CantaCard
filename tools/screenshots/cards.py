"""Tessere di negozi inventati per gli screenshot del Play Store (nessun marchio reale).

Scrive cards.json nel formato dell'app (files/cards.json). Uso: python3 cards.py <file di uscita>
"""
import datetime
import json
import sys
import time

now = int(time.time() * 1000)
hour = 3_600_000
day = 24 * hour
expiry = (datetime.date.today() + datetime.timedelta(days=12)).isoformat()


def card(id, name, number, fmt, color, favorite=False, used_ago=None, uses=0, **extra):
    c = {
        "id": id, "name": name, "number": number, "format": fmt, "color": color,
        "favorite": favorite, "lastUsed": now - used_ago if used_ago is not None else 0,
        "useCount": uses, "createdAt": now - 30 * day, "updatedAt": now - 30 * day,
    }
    c.update(extra)
    return c


cards = [
    card("00000000-0000-4000-8000-000000000001", "Panetteria Rossi", "8012345004515", "EAN_13",
         "#C2410C", favorite=True, used_ago=2 * hour, uses=40, labels=["Spesa"]),
    card("00000000-0000-4000-8000-000000000002", "Caffè Centrale", "CC-2026-004512", "QR_CODE",
         "#7C3AED", favorite=True, used_ago=day, uses=25),
    card("00000000-0000-4000-8000-000000000003", "Libreria del Corso", "8007654321088", "EAN_13",
         "#1D4ED8", used_ago=3 * day, uses=8, labels=["Tempo libero"]),
    card("00000000-0000-4000-8000-000000000004", "Palestra Fit", "PF00451278", "CODE_128",
         "#15803D", used_ago=4 * day, uses=12, expiry=expiry, labels=["Tempo libero"]),
    card("00000000-0000-4000-8000-000000000005", "Ferramenta Bianchi", "8024680135793", "EAN_13",
         "#B91C1C", used_ago=6 * day, uses=5),
    card("00000000-0000-4000-8000-000000000006", "Farmacia Verde", "FV7788123", "CODE_128",
         "#0F766E", used_ago=9 * day, uses=6, labels=["Spesa"]),
    card("00000000-0000-4000-8000-000000000007", "Cinema Aurora", "8031415926533", "EAN_13",
         "#BE185D", used_ago=12 * day, uses=3, labels=["Tempo libero"]),
    card("00000000-0000-4000-8000-000000000008", "Ottica Luce", "OL-55102", "CODE_128",
         "#A16207", used_ago=20 * day, uses=2),
]

with open(sys.argv[1], "w", encoding="utf-8") as f:
    json.dump({"version": 1, "cards": cards, "deleted": []}, f, ensure_ascii=False, indent=1)
