"""Fabrique la police et les icônes du style jeu vidéo à partir de dessins en pixels.

Usage : python3 tools/pixels.py   (depuis la racine du projet, sans dépendance)
"""
import struct

RES = "app/src/main/res/"

# Chaque lettre : une valeur hexadécimale par colonne, bit 0 = ligne du haut.
# Les capitales occupent les lignes 0 à 6, les minuscules 2 à 6, les jambages descendent en 7.
BASE = {
    "!": "5F", '"': "07 00 07", "#": "14 7F 14 7F 14", "$": "24 2A 7F 2A 12", "%": "23 13 08 64 62",
    "&": "36 49 56 20 50", "'": "07", "(": "1C 22 41", ")": "41 22 1C", "*": "2A 1C 7F 1C 2A",
    "+": "08 08 3E 08 08", ",": "80 60", "-": "08 08 08 08", ".": "60 60", "/": "20 10 08 04 02",
    "0": "3E 51 49 45 3E", "1": "42 7F 40", "2": "72 49 49 49 46", "3": "21 41 49 4D 33", "4": "18 14 12 7F 10",
    "5": "27 45 45 45 39", "6": "3C 4A 49 49 31", "7": "41 21 11 09 07", "8": "36 49 49 49 36", "9": "46 49 49 29 1E",
    ":": "24", ";": "80 64", "<": "08 14 22 41", "=": "14 14 14 14", ">": "41 22 14 08", "?": "02 01 59 09 06",
    "@": "3E 41 5D 59 4E", "A": "7C 12 11 12 7C", "B": "7F 49 49 49 36", "C": "3E 41 41 41 22", "D": "7F 41 41 41 3E",
    "E": "7F 49 49 49 41", "F": "7F 09 09 09 01", "G": "3E 41 41 51 73", "H": "7F 08 08 08 7F", "I": "41 7F 41",
    "J": "20 40 41 3F 01", "K": "7F 08 14 22 41", "L": "7F 40 40 40 40", "M": "7F 02 1C 02 7F", "N": "7F 04 08 10 7F",
    "O": "3E 41 41 41 3E", "P": "7F 09 09 09 06", "Q": "3E 41 51 21 5E", "R": "7F 09 19 29 46", "S": "26 49 49 49 32",
    "T": "01 01 7F 01 01", "U": "3F 40 40 40 3F", "V": "1F 20 40 20 1F", "W": "3F 40 38 40 3F", "X": "63 14 08 14 63",
    "Y": "03 04 78 04 03", "Z": "61 51 49 45 43", "_": "40 40 40 40 40",
    "a": "20 54 54 54 78", "b": "7F 48 44 44 38", "c": "38 44 44 44 28", "d": "38 44 44 48 7F", "e": "38 54 54 54 18",
    "f": "08 7E 09 02", "g": "18 A4 A4 A4 7C", "h": "7F 08 04 04 78", "i": "7D", "j": "80 84 7D", "k": "7F 10 28 44",
    "l": "3F 40", "m": "7C 04 78 04 78", "n": "7C 08 04 04 78", "o": "38 44 44 44 38", "p": "FC 24 24 24 18",
    "q": "18 24 24 24 FC", "r": "7C 08 04 04", "s": "48 54 54 54 24", "t": "04 3F 44 20", "u": "3C 40 40 20 7C",
    "v": "1C 20 40 20 1C", "w": "3C 40 30 40 3C", "x": "44 28 10 28 44", "y": "1C A0 A0 A0 7C", "z": "44 64 54 4C 44",
    "€": "14 3E 55 41 22", "«": "08 14 2A 14 22", "»": "22 14 2A 14 08", "°": "06 09 06", "’": "07", "…": "40 00 40 00 40",
    "–": "08 08 08 08", "—": "08 08 08 08 08", "œ": "38 44 7C 54 58", "Œ": "3E 41 7F 49 49", "\u0131": "00 7C 00",
}
# Accents : (colonne, ligne) sur 5 colonnes, la ligne 1 étant la plus proche de la lettre.
MARKS = {
    "´": [(3, 0), (2, 1)], "`": [(1, 0), (2, 1)], "^": [(2, 0), (1, 1), (3, 1)], "¨": [(1, 1), (3, 1)],
}
ACCENTED = {
    "´": ("eEaAiIoOuU", "éÉáÁíÍóÓúÚ"), "`": ("aAeEuU", "àÀèÈùÙ"),
    "^": ("aAeEiIoOuU", "âÂêÊîÎôÔûÛ"), "¨": ("aAeEiIoOuUyY", "äÄëËïÏöÖüÜÿŸ"),
}


def pixels(columns):
    return {(x, y) for x, c in enumerate(columns.split()) for y in range(8) if int(c, 16) >> y & 1}


def glyphs():
    out = {c: pixels(d) for c, d in BASE.items()}
    for mark, (bases, results) in ACCENTED.items():
        for base, char in zip(bases, results):
            body = pixels(BASE["\u0131" if base == "i" else base])
            shift = (max(x for x, _ in body) + min(x for x, _ in body)) // 2 - 2
            top = min(y for _, y in body)
            out[char] = body | {(x + shift, y + top - 3) for x, y in MARKS[mark]}
    for base, char in zip("cC", "çÇ"):
        out[char] = pixels(BASE[base]) | {(2, 7), (1, 8), (2, 8)}
    return out


def runs(px):
    """Bandes horizontales et verticales : leur recouvrement évite les fentes entre pixels."""
    boxes = []
    for swap in (False, True):
        cells = {(y, x) for x, y in px} if swap else px
        for a, b in sorted(cells, key=lambda c: (c[1], c[0])):
            if (a - 1, b) in cells:
                continue
            end = a
            while (end + 1, b) in cells:
                end += 1
            if not swap:
                boxes.append((a, b, end + 1, b + 1))
            elif end > a:
                boxes.append((b, a, b + 1, end + 1))
    return boxes


PX = 100  # 10 pixels par cadratin : à 20 sp, un pixel mesure 2 dp.


def glyf(px):
    if not px:
        return b"", 0, 0, 0
    left = min(x for x, _ in px)
    points, ends = [], []
    for x0, y0, x1, y1 in runs({(x - left, y) for x, y in px}):
        x0, x1, top, low = x0 * PX, x1 * PX, (7 - y0) * PX, (7 - y1) * PX
        points += [(x0, low), (x0, top), (x1, top), (x1, low)]
        ends.append(len(points) - 1)
    xs, ys = [p[0] for p in points], [p[1] for p in points]
    data = struct.pack(">hhhhh", len(ends), min(xs), min(ys), max(xs), max(ys))
    data += struct.pack(">%dH" % len(ends), *ends) + struct.pack(">H", 0) + b"\x01" * len(points)
    for axis in (xs, ys):
        last = 0
        for v in axis:
            data += struct.pack(">h", v - last)
            last = v
    return data + b"\0" * (-len(data) % 4), max(xs), len(points), len(ends)


def font(path):
    chars = dict(glyphs())
    for space in " \u00a0\u202f":
        chars[space] = set()
    order = sorted(chars)
    box = {(x, y) for x in range(5) for y in range(7) if x in (0, 4) or y in (0, 6)}
    table = [glyf(box)] + [glyf(chars[c]) for c in order]
    body, loca, hmtx = b"", [0], b""
    for data, width, _, _ in table:
        body += data
        loca.append(len(body))
        hmtx += struct.pack(">Hh", width + PX if width else 3 * PX, 0)
    widest = max(t[1] for t in table) + PX

    segments = [(ord(c), ord(c), i + 1 - ord(c) & 0xFFFF) for i, c in enumerate(order)] + [(0xFFFF, 0xFFFF, 1)]
    n = len(segments)
    log = n.bit_length() - 1
    sub = struct.pack(">HHHH", n * 2, 2 << log, log, n * 2 - (2 << log))
    sub += b"".join(struct.pack(">H", s[1]) for s in segments) + b"\0\0"
    sub += b"".join(struct.pack(">H", s[0]) for s in segments)
    sub += b"".join(struct.pack(">H", s[2]) for s in segments) + b"\0\0" * n
    cmap = struct.pack(">HHHHI", 0, 1, 3, 1, 12) + struct.pack(">HHH", 4, len(sub) + 6, 0) + sub

    names = [(1, "Resolutions Pixel"), (2, "Regular"), (3, "Resolutions Pixel 1"), (4, "Resolutions Pixel"), (5, "Version 1.0"), (6, "ResolutionsPixel")]
    strings, records = b"", b""
    for ident, text in names:
        raw = text.encode("utf-16-be")
        records += struct.pack(">HHHHHH", 3, 1, 0x409, ident, len(raw), len(strings))
        strings += raw
    tables = {
        "OS/2": struct.pack(">HhHHHhhhhhhhhhhh10sIIII4sHHHhhhHHIIhhHHH", 4, 500, 400, 5, 0, 650, 600, 0, 75, 650, 600, 0,
                            350, 50, 250, 0, bytes(10), 1, 0, 0, 0, b"RESO", 0x40, 32, 0xFFFD, 1000, -200, 0, 1000, 200,
                            1, 0, 500, 700, 0, 32, 1),
        "cmap": cmap, "glyf": body,
        "head": struct.pack(">IIIIHHQQhhhhHHhhh", 0x10000, 0x10000, 0, 0x5F0F3CF5, 3, 1000, 0, 0, 0, -200, widest, 1000, 0, 10, 2, 1, 0),
        "hhea": struct.pack(">IhhhHhhhhhhhhhhhH", 0x10000, 1000, -200, 0, widest, 0, 0, widest, 1, 0, 0, 0, 0, 0, 0, 0, len(table)),
        "hmtx": hmtx, "loca": struct.pack(">%dI" % len(loca), *loca),
        "maxp": struct.pack(">IHHHHHHHHHHHHHH", 0x10000, len(table), max(t[2] for t in table), max(t[3] for t in table), 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0),
        "name": struct.pack(">HHH", 0, len(names), 6 + len(records)) + records + strings,
        "post": struct.pack(">IIhhIIIII", 0x30000, 0, -100, 50, 0, 0, 0, 0, 0),
    }

    def checksum(raw):
        raw += b"\0" * (-len(raw) % 4)
        return sum(struct.unpack(">%dI" % (len(raw) // 4), raw)) & 0xFFFFFFFF

    def build():
        count = len(tables)
        log = count.bit_length() - 1
        head = struct.pack(">IHHHH", 0x10000, count, 16 << log, log, count * 16 - (16 << log))
        offset, data = 12 + 16 * count, b""
        for tag, raw in tables.items():
            head += struct.pack(">4sIII", tag.encode(), checksum(raw), offset + len(data), len(raw))
            data += raw + b"\0" * (-len(raw) % 4)
        return head + data

    adjust = 0xB1B0AFBA - checksum(build()) & 0xFFFFFFFF
    tables["head"] = tables["head"][:8] + struct.pack(">I", adjust) + tables["head"][12:]
    with open(path, "wb") as f:
        f.write(build())


ICONS = {
    "plus": "....##....|....##....|....##....|....##....|##########|##########|....##....|....##....|....##....|....##....",
    "minus": "..........|..........|..........|..........|##########|##########|..........|..........|..........|..........",
    "cross": "##......##|###....###|.###..###.|..######..|...####...|...####...|..######..|.###..###.|###....###|##......##",
    "chevron": "..........|..........|##......##|###....###|.###..###.|..######..|...####...|....##....|..........|..........",
    "today": "..........|.###..###.|##########|##########|##########|##########|.########.|..######..|...####...|....##....",
    "year": ".##.......|.#######..|.########.|.########.|.#######..|.##.......|.##.......|.##.......|.##.......|####......",
    "settings": "..........|..........|.########.|##########|##.####.##|#...##..##|##.####.##|##########|###....###|##......##",
}


def icons():
    for name, art in ICONS.items():
        px = {(x, y) for y, row in enumerate(art.split("|")) for x, c in enumerate(row) if c == "#"}
        path = "".join("M%d,%dH%dV%dH%dZ" % (a + 1, b + 1, c + 1, d + 1, a + 1) for a, b, c, d in runs(px))
        with open(RES + "drawable/px_%s.xml" % name, "w") as f:
            f.write(
                '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
                '    android:width="24dp" android:height="24dp" android:viewportWidth="12" android:viewportHeight="12">\n'
                '    <path android:fillColor="#000" android:pathData="%s" />\n</vector>\n' % path)


font(RES + "font/pixel.ttf")
icons()
