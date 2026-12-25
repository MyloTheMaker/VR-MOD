#!/usr/bin/env python3
"""Draws HeroVR's textures and writes its models, recipes and test structure. Run from the repo root.
Swap any texture for your own by replacing the PNG (then don't rerun this, or remove its line here)."""
import gzip, json, math, os, random, struct
from PIL import Image, ImageDraw

A, D = "src/main/resources/assets/herovr", "src/main/resources/data/herovr"

def path(p):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p

def js(p, o):
    with open(path(p), "w") as f:
        json.dump(o, f, indent=2)
        f.write("\n")

def shade(c, k): return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)

# ---------------------------------------------------------------- worn 3D models: four 8x8 swatches per item
SWATCH = {"a": (0, 0), "b": (8, 0), "c": (0, 8), "d": (8, 8)}

def material(name, a, b, c, d):
    random.seed(name)
    im = Image.new("RGBA", (16, 16))
    for (ox, oy), col in zip(SWATCH.values(), (a, b, c, d)):
        for x in range(8):
            for y in range(8):
                k = 1 + random.uniform(-0.06, 0.06) + (0.12 if y == 0 else -0.12 if y == 7 else 0)
                im.putpixel((ox + x, oy + y), shade(col, k))
    im.save(path(f"{A}/textures/item/worn/{name}.png"))

def box(f, t, s):
    u, v = SWATCH[s]
    size = [t[i] - f[i] for i in range(3)]
    def face(w, h): return {"uv": [u, v, u + max(1, min(8, w)), v + max(1, min(8, h))], "texture": "#m"}
    return {"from": f, "to": t, "faces": {
        "north": face(size[0], size[1]), "south": face(size[0], size[1]), "east": face(size[2], size[1]),
        "west": face(size[2], size[1]), "up": face(size[0], size[2]), "down": face(size[0], size[2])}}

def worn(name, *els):
    js(f"{A}/models/worn/{name}.json", {"textures": {"m": f"herovr:item/worn/{name}", "particle": f"herovr:item/worn/{name}"}, "elements": list(els)})

STEEL, DARK, WHITE = (128, 138, 150), (52, 58, 68), (232, 238, 244)
TEAL, AMBER, CYAN = (38, 150, 160), (255, 184, 60), (150, 240, 255)
COPPER, VIOLET, GREEN, YELLOW = (190, 112, 66), (92, 58, 140), (112, 214, 120), (232, 196, 60)

# lower y is towards the hand; -z is the back of the hand, +z the palm side
material("web_shooter", STEEL, DARK, TEAL, WHITE)
worn("web_shooter", box([5.6, 6.6, 5.6], [10.4, 7.8, 10.4], "b"), box([5.6, 8.8, 5.6], [10.4, 10, 10.4], "b"),
     box([5.4, 7, 6.6], [5.7, 9.6, 9.4], "a"), box([10.3, 7, 6.6], [10.6, 9.6, 9.4], "a"),
     box([6.6, 6.2, 5], [9.4, 10.2, 5.8], "a"), box([7.2, 7.2, 4.8], [8.8, 9.2, 5.1], "c"),
     box([6.4, 6.4, 10.2], [9.6, 10.2, 11], "a"), box([6.8, 7.4, 10.8], [7.7, 10, 11.5], "d"), box([8.3, 7.4, 10.8], [9.2, 10, 11.5], "d"),
     box([7.5, 5.2, 10.3], [8.5, 6.6, 11.1], "b"))
material("repulsor_gauntlet", COPPER, DARK, CYAN, STEEL)
worn("repulsor_gauntlet", box([5.6, 5.3, 5.6], [10.4, 9, 10.4], "a"), box([5.3, 9, 5.3], [10.7, 12.4, 10.7], "d"),
     box([5.1, 11.6, 5.1], [10.9, 12.6, 10.9], "b"), box([6.6, 5, 6.6], [9.4, 5.4, 9.4], "b"), box([7.1, 4.8, 7.1], [8.9, 5.2, 8.9], "c"),
     box([7, 9.6, 5], [9, 11, 5.4], "c"), box([7, 6, 10.3], [9, 8, 10.7], "c"))
material("ricochet_shield", STEEL, TEAL, GREEN, WHITE)
worn("ricochet_shield", box([3, -3, 8.2], [13, 7, 9], "a"), box([1, -1, 8.2], [15, 5, 9], "a"), box([5, -5, 8.2], [11, 9, 9], "a"),
     box([4, -2, 8.9], [12, 6, 9.4], "b"), box([5.6, -0.4, 9.3], [10.4, 4.4, 9.8], "d"), box([6.8, 0.8, 9.7], [9.2, 3.2, 10.2], "c"),
     box([7, -1, 7.8], [9, 5, 8.3], "b"))
material("levitation_cloak", VIOLET, (58, 36, 96), YELLOW, (120, 84, 170))
worn("levitation_cloak", box([3.6, -11, 8], [12.4, 8, 8.5], "a"), box([3.2, 6.8, 7.4], [12.8, 9.2, 9], "b"),
     box([3.4, -11.4, 7.9], [12.6, -10.4, 8.6], "c"), box([3.4, 6.6, 5], [5, 9, 8], "b"), box([11, 6.6, 5], [12.6, 9, 8], "b"),
     box([7.4, -10.4, 8.4], [8.6, 6.8, 8.6], "d"))
material("sense_mask", DARK, (30, 34, 42), AMBER, STEEL)
worn("sense_mask", box([3.6, 6.2, 3.6], [12.4, 9.8, 12.4], "a"), box([3.8, 5.8, 3.3], [12.2, 10, 3.7], "b"),
     box([4.6, 6.9, 3.1], [7.2, 8.9, 3.4], "c"), box([8.8, 6.9, 3.1], [11.4, 8.9, 3.4], "c"),
     box([3.3, 6.8, 7], [3.7, 9.2, 9.4], "d"), box([12.3, 6.8, 7], [12.7, 9.2, 9.4], "d"))
material("size_belt", DARK, STEEL, YELLOW, CYAN)
worn("size_belt", box([3.6, 7, 5.6], [12.4, 9, 10.4], "a"), box([6.4, 6.4, 5], [9.6, 9.6, 5.8], "b"), box([7.1, 7.1, 4.8], [8.9, 8.9, 5.2], "d"),
     box([4.4, 7.4, 5.3], [5.6, 8.6, 5.7], "c"), box([10.4, 7.4, 5.3], [11.6, 8.6, 5.7], "c"))

# ---------------------------------------------------------------- inventory icons
def icon(name, fn):
    im = Image.new("RGBA", (16, 16))
    fn(ImageDraw.Draw(im))
    # one-pixel dark outline
    out = im.copy()
    for x in range(16):
        for y in range(16):
            if im.getpixel((x, y))[3] == 0 and any(0 <= x + i < 16 and 0 <= y + j < 16 and im.getpixel((x + i, y + j))[3] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), (22, 26, 34, 255))
    out.save(path(f"{A}/textures/item/{name}.png"))
    js(f"{A}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"herovr:item/{name}"}})

def web_shooter(d):
    d.rectangle([2, 6, 13, 11], fill=DARK); d.rectangle([2, 6, 13, 6], fill=shade(DARK, 1.4))
    d.rectangle([4, 4, 10, 12], fill=STEEL); d.rectangle([4, 4, 10, 4], fill=shade(STEEL, 1.3)); d.rectangle([4, 12, 10, 12], fill=shade(STEEL, .7))
    d.rectangle([5, 6, 6, 10], fill=WHITE); d.rectangle([8, 6, 9, 10], fill=WHITE); d.point([(6, 10), (9, 10)], fill=shade(WHITE, .75))
    d.rectangle([7, 2, 7, 4], fill=TEAL); d.point((7, 1), fill=WHITE)
def repulsor(d):
    d.rectangle([3, 9, 12, 14], fill=STEEL); d.rectangle([3, 9, 12, 9], fill=shade(STEEL, 1.3)); d.rectangle([3, 14, 12, 14], fill=DARK)
    d.rectangle([3, 3, 12, 8], fill=COPPER); d.rectangle([3, 3, 12, 3], fill=shade(COPPER, 1.3)); d.line([(6, 1), (6, 3)], fill=COPPER); d.line([(9, 1), (9, 3)], fill=COPPER); d.line([(12, 2), (12, 4)], fill=COPPER); d.line([(3, 2), (3, 4)], fill=COPPER)
    d.rectangle([6, 4, 9, 7], fill=CYAN); d.rectangle([7, 5, 8, 6], fill=(255, 255, 255, 255)); d.line([(5, 11), (10, 11)], fill=CYAN)
def shield(d):
    d.polygon([(5, 1), (10, 1), (14, 5), (14, 10), (10, 14), (5, 14), (1, 10), (1, 5)], fill=STEEL)
    d.polygon([(6, 3), (9, 3), (12, 6), (12, 9), (9, 12), (6, 12), (3, 9), (3, 6)], fill=TEAL)
    d.rectangle([5, 5, 10, 10], fill=WHITE); d.rectangle([6, 6, 9, 9], fill=GREEN); d.rectangle([6, 6, 7, 7], fill=shade(GREEN, 1.3)); d.line([(5, 1), (1, 5)], fill=shade(STEEL, 1.35))
def cloak(d):
    d.polygon([(4, 2), (11, 2), (13, 14), (2, 14)], fill=VIOLET); d.rectangle([4, 1, 11, 3], fill=shade(VIOLET, .7)); d.rectangle([7, 2, 8, 3], fill=YELLOW)
    d.line([(6, 5), (5, 12)], fill=shade(VIOLET, 1.35)); d.line([(9, 5), (10, 12)], fill=shade(VIOLET, .75)); d.line([(2, 14), (13, 14)], fill=YELLOW)
def mask(d):
    d.rectangle([1, 5, 14, 10], fill=DARK); d.rectangle([1, 5, 14, 5], fill=shade(DARK, 1.6)); d.rectangle([6, 9, 9, 11], fill=DARK)
    d.polygon([(3, 6), (6, 7), (6, 9), (3, 9)], fill=AMBER); d.polygon([(12, 6), (9, 7), (9, 9), (12, 9)], fill=AMBER); d.point([(4, 7), (11, 7)], fill=(255, 240, 190, 255))
def belt(d):
    d.rectangle([1, 6, 14, 10], fill=DARK); d.rectangle([1, 6, 14, 6], fill=shade(DARK, 1.6)); d.rectangle([5, 4, 10, 12], fill=STEEL); d.rectangle([6, 6, 9, 10], fill=CYAN); d.rectangle([7, 7, 8, 9], fill=(255, 255, 255, 255))
    d.rectangle([2, 7, 3, 9], fill=YELLOW); d.rectangle([12, 7, 13, 9], fill=YELLOW)
for n, f in dict(web_shooter=web_shooter, repulsor_gauntlet=repulsor, ricochet_shield=shield, levitation_cloak=cloak, sense_mask=mask, size_belt=belt).items(): icon(n, f)

# ---------------------------------------------------------------- ability icons: 32x32, drawn at 4x
def glyph(name, fn):
    im = Image.new("RGBA", (128, 128))
    fn(ImageDraw.Draw(im))
    im.resize((32, 32), Image.LANCZOS).save(path(f"{A}/textures/ability/{name}.png"))

W, C, O, G = (240, 246, 250, 255), (127, 233, 255, 255), (255, 184, 60, 255), (140, 240, 122, 255)
def arrow(d, a, b, col, w=9, head=20):
    d.line([a, b], fill=col, width=w)
    t = math.atan2(b[1] - a[1], b[0] - a[0])
    d.polygon([(b[0] + head * .6 * math.cos(t), b[1] + head * .6 * math.sin(t))] + [(b[0] + head * math.cos(t + s * 2.4), b[1] + head * math.sin(t + s * 2.4)) for s in (1, -1)], fill=col)
def ring(d, x, y, r, col, w=8): d.ellipse([x - r, y - r, x + r, y + r], outline=col, width=w)
def dot(d, x, y, r, col): d.ellipse([x - r, y - r, x + r, y + r], fill=col)
def star(d, x, y, r, n, col, w=6):
    for i in range(n):
        t = i * math.pi * 2 / n
        d.line([(x, y), (x + r * math.cos(t), y + r * math.sin(t))], fill=col, width=w)
def g_swing(d):
    d.rectangle([12, 10, 116, 20], fill=(127, 233, 255, 140)); d.line([(94, 20), (48, 78)], fill=W, width=8); dot(d, 42, 86, 15, W)
    d.arc([14, 30, 122, 118], 25, 95, fill=C, width=9); d.polygon([(112, 74), (122, 100), (98, 94)], fill=C)
def g_zip(d):
    for i, y in enumerate((44, 64, 84)): d.line([(8 + 10 * (i % 2), y), (40, y)], fill=C, width=7)
    arrow(d, (46, 64), (98, 64), W, 13, 30)
def g_shot(d):
    star(d, 64, 64, 54, 8, W, 6)
    for r in (22, 42): d.polygon([(64 + r * math.cos(i * math.pi / 4), 64 + r * math.sin(i * math.pi / 4)) for i in range(8)], outline=W, width=5)
    dot(d, 64, 64, 10, C)
def g_yank(d):
    ring(d, 94, 34, 20, C); d.line([(80, 48), (54, 74)], fill=W, width=8); arrow(d, (62, 66), (30, 98), W, 13, 30)
def g_blast(d):
    ring(d, 34, 64, 22, C); dot(d, 34, 64, 11, W); d.polygon([(58, 52), (122, 42), (122, 86), (58, 76)], fill=(127, 233, 255, 150)); d.line([(56, 64), (122, 64)], fill=W, width=10)
def g_thrust(d):
    arrow(d, (64, 68), (64, 30), W, 14, 32); d.polygon([(44, 76), (84, 76), (64, 122)], fill=O); d.polygon([(54, 76), (74, 76), (64, 100)], fill=W)
def g_shield(d):
    ring(d, 64, 64, 32, W, 10); dot(d, 64, 64, 13, G); d.arc([10, 10, 118, 118], 200, 320, fill=C, width=8); d.polygon([(98, 10), (118, 34), (90, 36)], fill=C)
def g_levitate(d):
    d.polygon([(46, 28), (82, 28), (104, 92), (24, 92)], fill=W); d.line([(56, 40), (46, 84)], fill=(120, 84, 170, 255), width=6); d.line([(72, 40), (82, 84)], fill=(120, 84, 170, 255), width=6)
    d.arc([24, 92, 104, 122], 20, 160, fill=C, width=8)
def g_vision(d):
    d.chord([6, 26, 122, 130], 208, 332, fill=W); d.chord([6, -2, 122, 102], 28, 152, fill=W); dot(d, 64, 64, 22, O); dot(d, 64, 64, 10, (30, 34, 42, 255))
def g_shrink(d):
    for s in (1, -1): arrow(d, (64 + s * 54, 64 + s * 54), (64 + s * 28, 64 + s * 28), C, 11, 24); arrow(d, (64 + s * 54, 64 - s * 54), (64 + s * 28, 64 - s * 28), C, 11, 24)
    dot(d, 64, 64, 9, W)
def g_grow(d):
    d.rectangle([48, 48, 80, 80], fill=W)
    for s in (1, -1): arrow(d, (64 + s * 26, 64 + s * 26), (64 + s * 46, 64 + s * 46), O, 11, 24); arrow(d, (64 + s * 26, 64 - s * 26), (64 + s * 46, 64 - s * 46), O, 11, 24)
def g_powers(d):
    d.arc([22, 26, 106, 110], -55, 235, fill=W, width=13); d.line([(64, 12), (64, 62)], fill=C, width=13)
for n, f in dict(web_swing=g_swing, web_zip=g_zip, web_shot=g_shot, web_yank=g_yank, repulsor_blast=g_blast, repulsor_thrust=g_thrust, shield_throw=g_shield,
                 levitate=g_levitate, hero_vision=g_vision, shrink=g_shrink, grow=g_grow, powers=g_powers).items(): glyph(n, f)

# ---------------------------------------------------------------- recipes
def recipe(name, pattern, **key):
    js(f"{D}/recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": pattern,
        "key": {k: {"item": "minecraft:" + v} for k, v in key.items()}, "result": {"id": "herovr:" + name, "count": 1}})
recipe("web_shooter", ["ISI", "LRL", "ICI"], I="iron_ingot", S="string", L="leather", R="redstone", C="cobweb")
js(f"{D}/recipe/web_shooter_from_slime.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": ["ISI", "LRL", "IBI"],
    "key": {k: {"item": "minecraft:" + v} for k, v in dict(I="iron_ingot", S="string", L="leather", R="redstone", B="slime_ball").items()}, "result": {"id": "herovr:web_shooter", "count": 1}})
recipe("repulsor_gauntlet", ["CDC", "IRI", "CBC"], C="copper_ingot", D="diamond", I="iron_ingot", R="redstone_block", B="blaze_powder")
recipe("ricochet_shield", ["IDI", "DSD", "IEI"], I="iron_block", D="diamond", S="shield", E="slime_ball")
recipe("levitation_cloak", ["GPG", "WMW", "WFW"], G="gold_ingot", P="ender_pearl", W="purple_wool", M="phantom_membrane", F="feather")
recipe("sense_mask", ["LEL", "GSG"], L="leather", E="ender_eye", G="glowstone_dust", S="spider_eye")
recipe("size_belt", ["LPL", "RDR", "LBL"], L="leather", P="pufferfish", R="redstone", D="diamond", B="brown_mushroom")

# ---------------------------------------------------------------- an empty 9x7x24 room for the automated tests
def nbt_str(s): b = s.encode(); return struct.pack(">H", len(b)) + b
def tag(t, name, payload): return bytes([t]) + nbt_str(name) + payload
ints = lambda v: bytes([3]) + struct.pack(">i", len(v)) + b"".join(struct.pack(">i", i) for i in v)
air = tag(8, "Name", nbt_str("minecraft:air")) + b"\0"
root = tag(3, "DataVersion", struct.pack(">i", 3955)) + tag(9, "size", ints([9, 7, 24])) + tag(9, "palette", bytes([10]) + struct.pack(">i", 1) + air) \
    + tag(9, "blocks", bytes([10]) + struct.pack(">i", 0)) + tag(9, "entities", bytes([10]) + struct.pack(">i", 0)) + b"\0"
with open(path(f"{D}/structure/empty.nbt"), "wb") as f: f.write(gzip.compress(bytes([10]) + nbt_str("") + root, mtime=0))
