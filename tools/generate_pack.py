#!/usr/bin/env python3
"""Erzeugt das Cyberware-Resource-Pack (32x32 Item-Texturen, Modelle, ZIP). Aufruf: python3 tools/generate_pack.py"""
import hashlib, json, math, os, zipfile
from PIL import Image, ImageDraw, ImageFilter, ImageChops

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "resourcepack-src")
OUT = os.path.join(ROOT, "resourcepack", "Cyberware-Pack.zip")
NS = "cyberware"
S = 32

# Paletten: dunkel -> hell
STEEL = [(24, 27, 40), (52, 58, 78), (92, 102, 128), (150, 164, 190), (214, 226, 244)]
MAG = [(70, 8, 60), (170, 20, 130), (255, 45, 190), (255, 130, 225), (255, 220, 245)]
CYA = [(0, 50, 70), (0, 130, 170), (0, 229, 255), (130, 245, 255), (225, 252, 255)]
YEL = [(80, 55, 0), (190, 140, 0), (255, 220, 40), (255, 240, 130), (255, 252, 225)]
RED = [(70, 0, 8), (160, 10, 30), (255, 50, 60), (255, 130, 120), (255, 225, 215)]
GRN = [(0, 60, 30), (20, 150, 80), (60, 255, 130), (160, 255, 190), (230, 255, 240)]
PUR = [(40, 10, 80), (100, 50, 190), (170, 110, 255), (215, 175, 255), (245, 230, 255)]
OUTLINE = (9, 9, 18, 255)


def px(c, a=255):
    c = tuple(c)
    return c if len(c) == 4 else c + (a,)


class Sprite:
    def __init__(self):
        self.body = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        self.neon = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.body)
        self.n = ImageDraw.Draw(self.neon)

    def finish(self, glow_color, glow=0.9):
        merged = Image.alpha_composite(self.body, self.neon)
        # Glow: nur der Neon-Teil, weichgezeichnet
        g = self.neon.filter(ImageFilter.GaussianBlur(1.6))
        g = Image.merge("RGBA", (*g.split()[:3], g.split()[3].point(lambda v: int(min(255, v * glow)))))
        # Outline
        alpha = merged.split()[3].point(lambda v: 255 if v > 40 else 0)
        dil = alpha.filter(ImageFilter.MaxFilter(3))
        edge = ImageChops.subtract(dil, alpha)
        outline = Image.new("RGBA", (S, S), OUTLINE)
        outline.putalpha(edge)
        out = Image.alpha_composite(g, outline)
        out = Image.alpha_composite(out, merged)
        return out


def cyl(sp, x0, y0, x1, y1, ramp, vertical=True):
    """Zylinder mit Verlauf (Licht von links oben)."""
    w, h = x1 - x0 + 1, y1 - y0 + 1
    for i in range(w if vertical else h):
        t = i / max(1, (w if vertical else h) - 1)
        idx = [1, 3, 3, 2, 2, 1, 0][min(6, int(t * 7))]
        col = px(ramp[idx])
        if vertical: sp.d.line([(x0 + i, y0), (x0 + i, y1)], fill=col)
        else: sp.d.line([(x0, y0 + i), (x1, y0 + i)], fill=col)


def bevel(sp, x0, y0, x1, y1, ramp, layer="d"):
    dr = getattr(sp, layer)
    dr.rectangle([x0, y0, x1, y1], fill=px(ramp[2]))
    dr.line([(x0, y0), (x1, y0)], fill=px(ramp[3])); dr.line([(x0, y0), (x0, y1)], fill=px(ramp[3]))
    dr.line([(x0, y1), (x1, y1)], fill=px(ramp[1])); dr.line([(x1, y0), (x1, y1)], fill=px(ramp[1]))


def rivet(sp, x, y):
    sp.d.point((x, y), fill=px(STEEL[4])); sp.d.point((x + 1, y), fill=px(STEEL[1]))


def rotated(sp, angle):
    sp.body = sp.body.rotate(angle, resample=Image.NEAREST, center=(S / 2, S / 2))
    sp.neon = sp.neon.rotate(angle, resample=Image.NEAREST, center=(S / 2, S / 2))
    sp.d = ImageDraw.Draw(sp.body); sp.n = ImageDraw.Draw(sp.neon)


# ----------------------------------------------------------------- Chips

def mantis():
    sp = Sprite()
    for ox in (0, 10):
        sp.d.polygon([(7 + ox, 1), (11 + ox, 5), (11 + ox, 21), (7 + ox, 21)], fill=px(STEEL[3]))
        sp.d.polygon([(7 + ox, 1), (7 + ox, 21), (5 + ox, 21), (5 + ox, 7)], fill=px(STEEL[2]))
        sp.d.line([(11 + ox, 5), (11 + ox, 21)], fill=px(STEEL[1]))
        sp.d.line([(7 + ox, 2), (7 + ox, 20)], fill=px(STEEL[4]))
        sp.n.line([(5 + ox, 8), (5 + ox, 20)], fill=px(MAG[2]))
        sp.n.point((7 + ox, 1), fill=px(MAG[4]))
        bevel(sp, 4 + ox, 21, 12 + ox, 26, STEEL)
        rivet(sp, 6 + ox, 23)
    sp.d.rectangle([4, 25, 22, 27], fill=px(STEEL[1]))
    rotated(sp, -32)
    return sp.finish(MAG)


def gorilla():
    sp = Sprite()
    cyl(sp, 12, 21, 20, 30, STEEL)                                      # Unterarm
    sp.n.line([(13, 24), (19, 24)], fill=px(MAG[2]))
    bevel(sp, 7, 10, 25, 21, STEEL)                                     # Faust
    for k in range(4):
        x = 8 + k * 4
        bevel(sp, x, 6, x + 3, 11, STEEL)                               # Knoechel
        sp.d.point((x + 1, 7), fill=px(STEEL[4]))
    sp.d.rectangle([6, 14, 8, 20], fill=px(STEEL[2])); sp.d.line([(6, 14), (6, 20)], fill=px(STEEL[3]))  # Daumen
    sp.n.line([(10, 16), (23, 16)], fill=px(MAG[2])); sp.n.line([(10, 18), (23, 18)], fill=px(MAG[1]))
    rivet(sp, 22, 12); rivet(sp, 9, 20)
    return sp.finish(MAG)


def berserk():
    sp = Sprite()
    sp.d.rectangle([11, 7, 20, 26], fill=px((60, 90, 110, 140)))        # Glas
    for y in range(9, 26):
        t = (y - 9) / 16
        col = RED[2] if t < 0.5 else RED[1]
        sp.n.line([(12, y), (19, y)], fill=px(col))
    sp.d.line([(12, 9), (12, 25)], fill=px(STEEL[4], 150))               # Glanzstreifen
    sp.n.polygon([(16, 11), (13, 18), (15, 18), (14, 24), (19, 16), (16, 16)], fill=px(YEL[3]))
    bevel(sp, 10, 3, 21, 7, STEEL); bevel(sp, 10, 26, 21, 30, STEEL)
    sp.d.rectangle([14, 1, 17, 3], fill=px(STEEL[2]))
    return sp.finish(RED)


def titanium():
    sp = Sprite()
    # Knochen als metallischer Schaft mit Knubbeln, diagonal
    cyl(sp, 13, 8, 18, 24, STEEL)
    for (cx, cy) in ((13, 6), (18, 6), (13, 26), (18, 26)):
        sp.d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=px(STEEL[2]))
        sp.d.arc([cx - 3, cy - 3, cx + 3, cy + 3], 180, 270, fill=px(STEEL[4]))
    sp.n.line([(15, 10), (15, 22)], fill=px(CYA[2])); sp.n.point((15, 9), fill=px(CYA[4]))
    rivet(sp, 14, 13); rivet(sp, 14, 19)
    rotated(sp, 35)
    return sp.finish(CYA)


def tendons():
    sp = Sprite()
    # Feder aus gestapelten Ellipsen zwischen zwei Anschluessen
    bevel(sp, 10, 3, 21, 7, STEEL); bevel(sp, 10, 25, 21, 29, STEEL)
    for k in range(5):
        y = 8 + k * 3.5
        sp.d.ellipse([9, y, 22, y + 4], outline=px(STEEL[3]), width=1)
        sp.d.arc([9, y, 22, y + 4], 20, 160, fill=px(STEEL[1]))
    sp.n.line([(16, 8), (16, 24)], fill=px(CYA[2]))
    sp.n.point((16, 8), fill=px(CYA[4])); sp.n.point((16, 24), fill=px(CYA[4]))
    return sp.finish(CYA)


def ankles():
    sp = Sprite()
    cyl(sp, 11, 3, 18, 16, STEEL)                                        # Schaft
    sp.d.polygon([(10, 16), (19, 16), (19, 20), (28, 22), (28, 27), (6, 27), (6, 20), (10, 19)], fill=px(STEEL[2]))
    sp.d.line([(6, 27), (28, 27)], fill=px(STEEL[0])); sp.d.line([(6, 20), (10, 19)], fill=px(STEEL[3]))
    sp.d.rectangle([6, 25, 28, 27], fill=px(STEEL[1]))
    sp.n.line([(11, 12), (18, 12)], fill=px(CYA[2])); sp.n.line([(8, 23), (26, 23)], fill=px(CYA[2]))
    sp.d.ellipse([12, 14, 17, 19], fill=px(STEEL[3])); sp.d.point((13, 15), fill=px(STEEL[4]))
    return sp.finish(CYA)


def kiroshi():
    sp = Sprite()
    sp.d.ellipse([3, 3, 28, 28], fill=px(STEEL[1])); sp.d.arc([3, 3, 28, 28], 180, 300, fill=px(STEEL[3]))
    sp.d.ellipse([6, 6, 25, 25], fill=px(STEEL[0]))
    sp.n.ellipse([8, 8, 23, 23], outline=px(YEL[2]), width=2)
    sp.n.ellipse([11, 11, 20, 20], fill=px(YEL[1]))
    sp.n.ellipse([12, 12, 19, 19], fill=px((10, 10, 14)))
    sp.n.point((12, 12), fill=px(YEL[4])); sp.n.point((13, 12), fill=px(YEL[3]))
    for a in range(0, 360, 90):                                           # Zielmarken
        x = 15.5 + 12.5 * math.cos(math.radians(a)); y = 15.5 + 12.5 * math.sin(math.radians(a))
        sp.n.point((int(x), int(y)), fill=px(YEL[3]))
    return sp.finish(YEL)


def sandevistan():
    sp = Sprite()
    for k in range(3):                                                    # Wirbelsaeule
        bevel(sp, 12, 20 + k * 4, 19, 23 + k * 4, STEEL)
    sp.d.rectangle([15, 19, 16, 31], fill=px(STEEL[0]))
    sp.d.ellipse([5, 2, 26, 22], fill=px(STEEL[1])); sp.d.arc([5, 2, 26, 22], 190, 290, fill=px(STEEL[4]))
    sp.d.ellipse([8, 5, 23, 19], fill=px((10, 12, 22)))
    sp.n.ellipse([8, 5, 23, 19], outline=px(YEL[2]), width=1)
    for a in range(0, 360, 30):
        x = 15.5 + 6.5 * math.cos(math.radians(a)); y = 12 + 6.0 * math.sin(math.radians(a))
        sp.n.point((int(x), int(y)), fill=px(YEL[3]))
    sp.n.line([(15, 12), (15, 7)], fill=px(YEL[4])); sp.n.line([(15, 12), (19, 14)], fill=px(YEL[2]))
    return sp.finish(YEL)


def neuro():
    sp = Sprite()
    sp.d.ellipse([4, 6, 17, 22], fill=px(PUR[1])); sp.d.ellipse([14, 6, 27, 22], fill=px(PUR[1]))
    sp.d.ellipse([6, 8, 15, 18], fill=px(PUR[2])); sp.d.ellipse([16, 8, 25, 18], fill=px(PUR[2]))
    sp.d.arc([5, 7, 16, 20], 190, 270, fill=px(PUR[4])); sp.d.arc([15, 7, 26, 20], 270, 350, fill=px(PUR[3]))
    for pts in (((8, 12), (11, 10), (13, 13)), ((18, 11), (21, 13), (23, 10)), ((9, 16), (12, 15), (14, 17)), ((18, 16), (20, 15), (23, 17))):
        sp.n.line(list(pts), fill=px(YEL[3]))
    bevel(sp, 13, 22, 19, 29, STEEL)                                       # Pumpe
    sp.n.line([(16, 23), (16, 28)], fill=px(YEL[2]))
    sp.d.line([(16, 5), (16, 8)], fill=px(STEEL[3]))
    return sp.finish(PUR)


# ----------------------------------------------------------------- Extras

def stim():
    sp = Sprite()
    cyl(sp, 12, 8, 19, 22, STEEL)
    sp.d.rectangle([13, 10, 18, 21], fill=px((50, 90, 80, 150)))
    sp.n.rectangle([13, 14, 18, 21], fill=px(GRN[2])); sp.n.line([(13, 14), (18, 14)], fill=px(GRN[4]))
    bevel(sp, 9, 6, 22, 8, STEEL)
    sp.d.rectangle([15, 1, 16, 6], fill=px(STEEL[3])); bevel(sp, 12, 0, 19, 1, STEEL)
    sp.d.line([(15, 23), (15, 31)], fill=px(STEEL[4])); sp.d.line([(16, 23), (16, 29)], fill=px(STEEL[2]))
    rotated(sp, 40)
    return sp.finish(GRN)


def overclock():
    sp = Sprite()
    bevel(sp, 6, 6, 25, 25, STEEL)
    sp.d.rectangle([9, 9, 22, 22], fill=px((14, 16, 28)))
    for t in (8, 12, 16, 20, 24):
        sp.d.line([(t, 3), (t, 5)], fill=px((205, 170, 60))); sp.d.line([(t, 26), (t, 28)], fill=px((205, 170, 60)))
        sp.d.line([(3, t), (5, t)], fill=px((205, 170, 60))); sp.d.line([(26, t), (28, t)], fill=px((205, 170, 60)))
    for ox in (0, 5):
        sp.n.line([(11 + ox, 11), (15 + ox, 15), (11 + ox, 20)], fill=px(CYA[2]), width=2)
    sp.n.point((22, 9), fill=px(CYA[4]))
    return sp.finish(CYA)


def phase():
    sp = Sprite()
    sp.d.polygon([(16, 1), (24, 14), (16, 30), (8, 14)], fill=px(PUR[1]))
    sp.d.polygon([(16, 1), (8, 14), (16, 17)], fill=px(PUR[3]))
    sp.d.polygon([(16, 1), (24, 14), (16, 17)], fill=px(PUR[2]))
    sp.d.polygon([(16, 17), (8, 14), (16, 30)], fill=px(PUR[0]))
    sp.n.line([(16, 1), (16, 29)], fill=px(PUR[4])); sp.n.point((14, 8), fill=px(PUR[4]))
    return sp.finish(PUR)


def guide():
    sp = Sprite()
    bevel(sp, 5, 2, 26, 29, STEEL)
    sp.d.rectangle([8, 5, 23, 22], fill=px((8, 14, 24)))
    sp.n.rectangle([8, 5, 23, 22], outline=px(CYA[1]))
    for y in (8, 11, 14, 17):
        sp.n.line([(10, y), (21 - (y % 3) * 2, y)], fill=px(CYA[2]))
    sp.n.line([(10, 20), (14, 20)], fill=px(MAG[2]))
    sp.d.ellipse([13, 24, 18, 28], fill=px(STEEL[1])); sp.n.point((15, 26), fill=px(MAG[3]))
    return sp.finish(CYA)


def spawner():
    sp = Sprite()
    sp.d.ellipse([3, 17, 28, 29], fill=px(STEEL[1])); sp.d.ellipse([5, 18, 26, 27], fill=px(STEEL[0]))
    sp.d.arc([3, 17, 28, 29], 190, 260, fill=px(STEEL[4]))
    sp.n.ellipse([8, 20, 23, 26], outline=px(YEL[2]))
    sp.n.polygon([(16, 2), (23, 17), (9, 17)], fill=px((255, 225, 40, 90)))     # Projektionskegel
    sp.n.rectangle([14, 7, 17, 15], fill=px(YEL[3])); sp.n.ellipse([13, 4, 18, 8], fill=px(YEL[4]))
    return sp.finish(YEL)


def challenger():
    sp = Sprite()
    for ang in (-45, 45):
        layer = Sprite()
        layer.d.polygon([(14, 1), (18, 5), (18, 22), (14, 22)], fill=px(STEEL[3]))
        layer.d.line([(14, 1), (14, 22)], fill=px(STEEL[4])); layer.d.line([(18, 5), (18, 22)], fill=px(STEEL[1]))
        bevel(layer, 10, 22, 22, 24, STEEL)
        layer.d.rectangle([14, 24, 17, 29], fill=px(STEEL[1]))
        layer.n.line([(16, 4), (16, 20)], fill=px(RED[2]))
        rotated(layer, ang)
        sp.body = Image.alpha_composite(sp.body, layer.body); sp.neon = Image.alpha_composite(sp.neon, layer.neon)
    return sp.finish(RED)


def deck():
    sp = Sprite()
    sp.d.polygon([(4, 12), (27, 8), (28, 22), (5, 26)], fill=px(STEEL[1]))          # Armband-Gehaeuse
    sp.d.line([(4, 12), (27, 8)], fill=px(STEEL[3])); sp.d.line([(4, 12), (5, 26)], fill=px(STEEL[3]))
    sp.d.polygon([(7, 14), (24, 11), (25, 20), (8, 23)], fill=px((8, 14, 24)))
    sp.n.polygon([(7, 14), (24, 11), (25, 20), (8, 23)], outline=px(CYA[1]))
    for k, w in enumerate((12, 9, 11)):
        sp.n.line([(9, 16 + k * 2), (9 + w, 15 + k * 2 - 1)], fill=px(CYA[2]))
    sp.n.point((22, 14), fill=px(MAG[3]))
    sp.d.rectangle([2, 15, 4, 24], fill=px(STEEL[0])); sp.d.rectangle([27, 12, 30, 21], fill=px(STEEL[0]))
    return sp.finish(CYA)


CHIPS = {
    "chip_mantis_blades": mantis, "chip_gorilla_arms": gorilla, "chip_berserk": berserk,
    "chip_titanium_bones": titanium, "chip_reinforced_tendons": tendons, "chip_fortified_ankles": ankles,
    "chip_kiroshi_optics": kiroshi, "chip_sandevistan": sandevistan, "chip_neuro_pump": neuro,
    "stim": stim, "overclock": overclock, "phase": phase,
    "guide_book": guide, "deck": deck, "spawner": spawner, "challenger": challenger,
}


def build():
    tex_dir = os.path.join(SRC, "assets", NS, "textures", "item")
    mod_dir = os.path.join(SRC, "assets", NS, "models", "item")
    def_dir = os.path.join(SRC, "assets", NS, "items")
    for p in (tex_dir, mod_dir, def_dir): os.makedirs(p, exist_ok=True)
    images = {}
    for name, fn in CHIPS.items():
        im = fn(); images[name] = im
        im.save(os.path.join(tex_dir, name + ".png"))
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{name}"}},
                  open(os.path.join(mod_dir, name + ".json"), "w"), indent=2)
        json.dump({"model": {"type": "minecraft:model", "model": f"{NS}:item/{name}"}},
                  open(os.path.join(def_dir, name + ".json"), "w"), indent=2)
    json.dump({"pack": {"description": "Cyberware - Cyberpunk Items", "pack_format": 75,
                        "supported_formats": {"min_inclusive": 46, "max_inclusive": 99}}},
              open(os.path.join(SRC, "pack.mcmeta"), "w"), indent=2)
    names = list(CHIPS)
    cols = 4; rows = (len(names) + cols - 1) // cols; cell = 160
    sheet = Image.new("RGBA", (cols * cell, rows * cell), (22, 24, 36, 255))
    for i, n in enumerate(names):
        big = images[n].resize((144, 144), Image.NEAREST)
        sheet.paste(big, ((i % cols) * cell + 8, (i // cols) * cell + 8), big)
    sheet.save(os.path.join(ROOT, "tools", "preview.png"))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    files = []
    for base, _, fs in os.walk(SRC):
        for f in fs:
            full = os.path.join(base, f); files.append((os.path.relpath(full, SRC).replace(os.sep, "/"), full))
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as z:
        for arc, full in sorted(files):
            zi = zipfile.ZipInfo(arc, (2026, 1, 1, 0, 0, 0)); zi.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(zi, open(full, "rb").read())
    sha1 = hashlib.sha1(open(OUT, "rb").read()).hexdigest()
    print("SHA1", sha1)
    open(os.path.join(ROOT, "resourcepack", "Cyberware-Pack.sha1"), "w").write(sha1 + "\n")


if __name__ == "__main__":
    build()
