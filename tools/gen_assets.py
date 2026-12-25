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

def shade(c, k): return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (c[3] if len(c) > 3 else 255,)

# ---------------------------------------------------------------- worn 3D models: four 8x8 swatches per item.
# a = main, b = trim and c = glow are painted white and tinted in game with the item's colors (GearColors); d keeps its color.
SWATCH = {"a": (0, 0), "b": (8, 0), "c": (0, 8), "d": (8, 8)}
TINT = {"a": 1, "b": 2, "c": 3}
STEEL, DARK, WHITE = (128, 138, 150), (52, 58, 68), (232, 238, 244)
PALE = (232, 232, 232)

def material(name, d):
    random.seed(name)
    im = Image.new("RGBA", (16, 16))
    for (ox, oy), col in zip(SWATCH.values(), (PALE, PALE, (250, 250, 250), d)):
        for x in range(8):
            for y in range(8):
                k = 1 + random.uniform(-0.06, 0.06) + (0.1 if y == 0 else -0.12 if y == 7 else 0)
                im.putpixel((ox + x, oy + y), shade(col, k))
    im.save(path(f"{A}/textures/item/worn/{name}.png"))

def box(f, t, s):
    u, v = SWATCH[s]
    size = [round(t[i] - f[i], 3) for i in range(3)]
    def face(w, h):
        o = {"uv": [u, v, u + max(1, min(8, w)), v + max(1, min(8, h))], "texture": "#m"}
        if s in TINT: o["tintindex"] = TINT[s]
        return o
    return {"from": f, "to": t, "faces": {
        "north": face(size[0], size[1]), "south": face(size[0], size[1]), "east": face(size[2], size[1]),
        "west": face(size[2], size[1]), "up": face(size[0], size[2]), "down": face(size[0], size[2])}}

def worn(name, neutral, *els):
    material(name, neutral)
    js(f"{A}/models/worn/{name}.json", {"textures": {"m": f"herovr:item/worn/{name}", "particle": f"herovr:item/worn/{name}"}, "elements": list(els)})

# lower y is towards the hand; -z is the back of the hand, +z the palm side
worn("web_shooter", DARK, box([5.6, 6.6, 5.6], [10.4, 7.8, 10.4], "d"), box([5.6, 8.8, 5.6], [10.4, 10, 10.4], "d"),
     box([5.4, 7, 6.6], [5.7, 9.6, 9.4], "a"), box([10.3, 7, 6.6], [10.6, 9.6, 9.4], "a"),
     box([6.6, 6.2, 5], [9.4, 10.2, 5.8], "a"), box([7.2, 7.2, 4.8], [8.8, 9.2, 5.1], "b"),
     box([6.4, 6.4, 10.2], [9.6, 10.2, 11], "a"), box([6.8, 7.4, 10.8], [7.7, 10, 11.5], "c"), box([8.3, 7.4, 10.8], [9.2, 10, 11.5], "c"),
     box([7.5, 5.2, 10.3], [8.5, 6.6, 11.1], "d"))
worn("repulsor_gauntlet", DARK, box([5.6, 5.3, 5.6], [10.4, 9, 10.4], "a"), box([5.3, 9, 5.3], [10.7, 12.4, 10.7], "b"),
     box([5.1, 11.6, 5.1], [10.9, 12.6, 10.9], "d"), box([6.6, 5, 6.6], [9.4, 5.4, 9.4], "d"), box([7.1, 4.8, 7.1], [8.9, 5.2, 8.9], "c"),
     box([7, 9.6, 5], [9, 11, 5.4], "c"), box([7, 6, 10.3], [9, 8, 10.7], "c"))
# strapped to the forearm; its middle is (8, 10, 4.4)
worn("ricochet_shield", WHITE, box([3, 5, 4], [13, 15, 4.8], "a"), box([1, 7, 4], [15, 13, 4.8], "a"), box([5, 3, 4], [11, 17, 4.8], "a"),
     box([4, 6, 3.6], [12, 14, 4.1], "b"), box([5.6, 7.6, 3.2], [10.4, 12.4, 3.7], "d"), box([6.8, 8.8, 2.8], [9.2, 11.2, 3.3], "c"),
     box([5.6, 7.4, 4.7], [6.4, 8.4, 10.4], "b"), box([9.6, 7.4, 4.7], [10.4, 8.4, 10.4], "b"), box([5.6, 7.4, 10], [10.4, 8.4, 10.6], "b"))
worn("levitation_cloak", DARK, box([3.6, -11, 8], [12.4, 8, 8.5], "a"), box([3.2, 6.8, 7.4], [12.8, 9.2, 9], "b"),
     box([3.4, -11.4, 7.9], [12.6, -10.4, 8.6], "c"), box([3.4, 6.6, 5], [5, 9, 8], "b"), box([11, 6.6, 5], [12.6, 9, 8], "b"),
     box([7.4, -10.4, 8.4], [8.6, 6.8, 8.6], "b"), box([7.2, 7.4, 7.2], [8.8, 8.8, 7.5], "c"))
worn("sense_mask", (30, 34, 42), box([3.6, 6.2, 3.6], [12.4, 9.8, 12.4], "a"), box([3.8, 5.8, 3.3], [12.2, 10, 3.7], "d"),
     box([4.6, 6.9, 3.1], [7.2, 8.9, 3.4], "c"), box([8.8, 6.9, 3.1], [11.4, 8.9, 3.4], "c"),
     box([3.3, 6.8, 7], [3.7, 9.2, 9.4], "b"), box([12.3, 6.8, 7], [12.7, 9.2, 9.4], "b"))
worn("size_belt", DARK, box([3.6, 7, 5.6], [12.4, 9, 10.4], "a"), box([6.4, 6.4, 5], [9.6, 9.6, 5.8], "b"), box([7.1, 7.1, 4.8], [8.9, 8.9, 5.2], "c"),
     box([4.4, 7.4, 5.3], [5.6, 8.6, 5.7], "c"), box([10.4, 7.4, 5.3], [11.6, 8.6, 5.7], "c"))
worn("strength_bracer", DARK, box([5.5, 6.4, 5.5], [10.5, 12, 10.5], "b"), box([5.2, 6.8, 5.2], [10.8, 8, 10.8], "a"), box([5.2, 10.4, 5.2], [10.8, 11.6, 10.8], "a"),
     box([6.4, 7.6, 4.9], [9.6, 10.8, 5.6], "a"), box([7.2, 8.4, 4.7], [8.8, 10, 5], "c"), box([5.4, 5.2, 5], [10.6, 6.4, 6.6], "a"),
     box([5.8, 5, 4.7], [6.8, 6.2, 5.1], "c"), box([7.5, 5, 4.7], [8.5, 6.2, 5.1], "c"), box([9.2, 5, 4.7], [10.2, 6.2, 5.1], "c"))
worn("gravity_glove", DARK, box([5.6, 5.3, 5.6], [10.4, 9.6, 10.4], "a"), box([5.3, 9.6, 5.3], [10.7, 10.8, 10.7], "b"),
     box([6.2, 6, 4.8], [9.8, 9, 5.6], "b"), box([7, 6.7, 4.5], [9, 8.3, 4.9], "c"), box([5.2, 6.6, 7.2], [5.6, 8.4, 8.8], "c"), box([10.4, 6.6, 7.2], [10.8, 8.4, 8.8], "c"),
     box([7, 5, 7], [9, 5.4, 9], "c"))
worn("spell_tome", (236, 224, 196), box([5, 4.5, 7.2], [11, 12, 7.7], "a"), box([5, 4.5, 9], [11, 12, 9.5], "a"), box([4.7, 4.5, 7.2], [5.3, 12, 9.5], "a"),
     box([5.3, 4.8, 7.6], [10.7, 11.7, 9.1], "d"), box([10, 11, 7], [11.2, 12.2, 9.7], "b"), box([10, 4.3, 7], [11.2, 5.5, 9.7], "b"),
     box([7, 7.2, 9.4], [9.2, 9.4, 9.8], "c"), box([10.8, 7.6, 7.4], [11.3, 8.9, 9.3], "b"))

# ---------------------------------------------------------------- inventory icons: layer 0 keeps its colors, 1 to 3 are tinted
def icon(name, fn):
    none = (0, 0, 0, 0)
    def layer(p, s, g, keep):
        im = Image.new("RGBA", (16, 16))
        fn(ImageDraw.Draw(im), p, s, g, (lambda c: c) if keep else (lambda c: none))
        return im
    full = layer(PALE, PALE, PALE, True)
    out = layer(none, none, none, True)
    for x in range(16):  # one-pixel dark outline
        for y in range(16):
            if full.getpixel((x, y))[3] == 0 and any(0 <= x + i < 16 and 0 <= y + j < 16 and full.getpixel((x + i, y + j))[3] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), (22, 26, 34, 255))
    ims = [out, layer(PALE, none, none, False), layer(none, PALE, none, False), layer(none, none, (250, 250, 250), False)]
    for i, im in enumerate(ims): im.save(path(f"{A}/textures/item/{name}{'' if i == 0 else '_' + str(i)}.png"))
    js(f"{A}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {f"layer{i}": f"herovr:item/{name}{'' if i == 0 else '_' + str(i)}" for i in range(4)}})

# p, s, g = main, trim, glow; k(color) = a color that never changes
def web_shooter(d, p, s, g, k):
    d.rectangle([2, 6, 13, 11], fill=k(DARK)); d.rectangle([2, 6, 13, 6], fill=k(shade(DARK, 1.4)))
    d.rectangle([4, 4, 10, 12], fill=p); d.rectangle([4, 4, 10, 4], fill=shade(p, 1.1)); d.rectangle([4, 12, 10, 12], fill=shade(p, .7))
    d.rectangle([5, 6, 6, 10], fill=g); d.rectangle([8, 6, 9, 10], fill=g); d.point([(6, 10), (9, 10)], fill=shade(g, .75))
    d.rectangle([7, 2, 7, 4], fill=s); d.point((7, 1), fill=g)
def repulsor(d, p, s, g, k):
    d.rectangle([3, 9, 12, 14], fill=s); d.rectangle([3, 9, 12, 9], fill=shade(s, 1.1)); d.rectangle([3, 14, 12, 14], fill=k(DARK))
    d.rectangle([3, 3, 12, 8], fill=shade(p, .9)); d.rectangle([3, 3, 12, 3], fill=shade(p, 1.1))
    for x, y in ((6, 1), (9, 1), (12, 2), (3, 2)): d.line([(x, y), (x, y + 2)], fill=p)
    d.rectangle([6, 4, 9, 7], fill=g); d.rectangle([7, 5, 8, 6], fill=k((255, 255, 255, 255))); d.line([(5, 11), (10, 11)], fill=g)
def shield(d, p, s, g, k):
    d.polygon([(5, 1), (10, 1), (14, 5), (14, 10), (10, 14), (5, 14), (1, 10), (1, 5)], fill=shade(p, .9))
    d.polygon([(6, 3), (9, 3), (12, 6), (12, 9), (9, 12), (6, 12), (3, 9), (3, 6)], fill=s)
    d.rectangle([5, 5, 10, 10], fill=k(WHITE)); d.rectangle([6, 6, 9, 9], fill=shade(g, .85)); d.rectangle([6, 6, 7, 7], fill=g); d.line([(5, 1), (1, 5)], fill=shade(p, 1.1))
def cloak(d, p, s, g, k):
    d.polygon([(4, 2), (11, 2), (13, 14), (2, 14)], fill=shade(p, .9)); d.rectangle([4, 1, 11, 3], fill=s); d.rectangle([7, 2, 8, 3], fill=g)
    d.line([(6, 5), (5, 12)], fill=shade(p, 1.1)); d.line([(9, 5), (10, 12)], fill=shade(p, .7)); d.line([(2, 14), (13, 14)], fill=g)
def mask(d, p, s, g, k):
    d.rectangle([1, 5, 14, 10], fill=shade(p, .85)); d.rectangle([1, 5, 14, 5], fill=shade(p, 1.1)); d.rectangle([6, 9, 9, 11], fill=shade(p, .75)); d.rectangle([1, 6, 1, 9], fill=s); d.rectangle([14, 6, 14, 9], fill=s)
    d.polygon([(3, 6), (6, 7), (6, 9), (3, 9)], fill=g); d.polygon([(12, 6), (9, 7), (9, 9), (12, 9)], fill=g)
def belt(d, p, s, g, k):
    d.rectangle([1, 6, 14, 10], fill=shade(p, .85)); d.rectangle([1, 6, 14, 6], fill=shade(p, 1.1)); d.rectangle([5, 4, 10, 12], fill=s); d.rectangle([5, 12, 10, 12], fill=shade(s, .7)); d.rectangle([6, 6, 9, 10], fill=g); d.rectangle([7, 7, 8, 9], fill=k((255, 255, 255, 255)))
    d.rectangle([2, 7, 3, 9], fill=g); d.rectangle([12, 7, 13, 9], fill=g)
def bracer(d, p, s, g, k):
    d.polygon([(3, 2), (12, 2), (11, 13), (4, 13)], fill=shade(s, .95)); d.rectangle([3, 2, 12, 4], fill=p); d.rectangle([4, 11, 11, 13], fill=p); d.line([(3, 2), (12, 2)], fill=shade(p, 1.1)); d.line([(4, 13), (11, 13)], fill=shade(p, .7))
    d.rectangle([5, 5, 10, 10], fill=shade(p, .85)); d.rectangle([6, 6, 9, 9], fill=g); d.point([(4, 3), (7, 3), (8, 3), (11, 3)], fill=g)
def glove(d, p, s, g, k):
    d.rectangle([4, 5, 11, 11], fill=shade(p, .95)); d.rectangle([4, 12, 11, 14], fill=s)
    for x, y in ((4, 2), (6, 1), (8, 1), (10, 2)): d.rectangle([x, y, x + 1, 5], fill=shade(p, 1.05 if x in (4, 8) else .85))
    d.rectangle([12, 6, 13, 9], fill=shade(p, .85)); d.ellipse([5, 6, 10, 11], fill=g); d.rectangle([7, 8, 8, 9], fill=k(DARK))
def tome(d, p, s, g, k):
    d.rectangle([3, 1, 12, 14], fill=shade(p, .95)); d.rectangle([12, 2, 13, 13], fill=k((236, 224, 196))); d.rectangle([3, 1, 4, 14], fill=shade(p, .7)); d.line([(5, 1), (12, 1)], fill=shade(p, 1.1))
    for x, y in ((11, 1), (11, 13)): d.rectangle([x, y, x + 1, y + 1], fill=s)
    d.polygon([(8, 4), (11, 7), (8, 10), (5, 7)], fill=g); d.point((8, 7), fill=k(DARK)); d.line([(6, 12), (9, 12)], fill=s)
for n, f in dict(web_shooter=web_shooter, repulsor_gauntlet=repulsor, ricochet_shield=shield, levitation_cloak=cloak, sense_mask=mask, size_belt=belt,
                 strength_bracer=bracer, gravity_glove=glove, spell_tome=tome).items(): icon(n, f)

# ---------------------------------------------------------------- the Hero's Bench
def bench():
    random.seed("bench")
    def base(col, spread=0.05):
        im = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16): im.putpixel((x, y), shade(col, 1 + random.uniform(-spread, spread)))
        return im
    top = base((58, 66, 78)); d = ImageDraw.Draw(top)
    d.rectangle([0, 0, 15, 15], outline=(92, 102, 116, 255)); d.rectangle([2, 2, 9, 9], outline=(43, 143, 176, 255)); d.rectangle([4, 4, 7, 7], fill=(127, 233, 255, 255))
    for i in range(3, 13, 2): d.line([(i, 12), (i, 13)], fill=(127, 233, 255, 160))
    d.rectangle([11, 2, 13, 9], fill=(38, 44, 53, 255)); [d.point((12, y), fill=c) for y, c in ((3, (230, 80, 80, 255)), (5, (240, 190, 60, 255)), (7, (110, 220, 120, 255)))]
    top.save(path(f"{A}/textures/block/heros_bench_top.png"))
    side = base((74, 83, 96)); d = ImageDraw.Draw(side)
    d.rectangle([0, 0, 15, 15], outline=(48, 55, 65, 255)); d.line([(1, 3), (14, 3)], fill=(127, 233, 255, 255)); d.rectangle([3, 6, 12, 9], outline=(48, 55, 65, 255)); d.rectangle([3, 11, 12, 13], outline=(48, 55, 65, 255)); d.line([(7, 8), (8, 8)], fill=(200, 208, 216, 255)); d.line([(7, 12), (8, 12)], fill=(200, 208, 216, 255))
    side.save(path(f"{A}/textures/block/heros_bench_side.png"))
    def cube(f, t, tex, top_tex=None):
        faces = {n: {"texture": "#" + (top_tex if n == "up" and top_tex else tex)} for n in ("north", "south", "east", "west", "up", "down")}
        return {"from": f, "to": t, "faces": faces}
    js(f"{A}/models/block/heros_bench.json", {"parent": "minecraft:block/block", "textures": {"top": "herovr:block/heros_bench_top", "side": "herovr:block/heros_bench_side", "particle": "herovr:block/heros_bench_side"},
        "elements": [cube([0, 11, 0], [16, 14, 16], "side", "top"), cube([1, 0, 1], [6, 11, 15], "side"), cube([13, 0, 1], [15, 11, 3], "side"), cube([13, 0, 13], [15, 11, 15], "side"), cube([6, 2, 13], [13, 11, 14], "side")]})
    js(f"{A}/models/item/heros_bench.json", {"parent": "herovr:block/heros_bench"})
    js(f"{A}/blockstates/heros_bench.json", {"variants": {f"facing={f}": ({"model": "herovr:block/heros_bench", "y": y} if y else {"model": "herovr:block/heros_bench"}) for f, y in dict(north=0, east=90, south=180, west=270).items()}})
    js(f"{D}/loot_table/blocks/heros_bench.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "herovr:heros_bench"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    js("src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json", {"values": ["herovr:heros_bench"]})
bench()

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
def g_punch(d):
    d.rounded_rectangle([44, 40, 98, 92], 12, fill=W)
    for y in (52, 65, 78): d.line([(44, y), (62, y)], fill=(90, 100, 112, 255), width=5)
    for y in (46, 66, 86): d.line([(6, y), (32, y)], fill=O, width=8)
def g_clap(d):
    d.rounded_rectangle([36, 40, 58, 108], 9, fill=W); d.rounded_rectangle([70, 40, 92, 108], 9, fill=W)
    for a, b in (((64, 28), (64, 6)), ((40, 28), (26, 10)), ((88, 28), (102, 10))): d.line([a, b], fill=O, width=8)
def g_tele(d):
    ring(d, 64, 40, 24, (160, 110, 255, 255), 9); dot(d, 64, 40, 10, W)
    for x in (34, 54, 74, 94): d.line([(x, 82 if x in (54, 74) else 92), (x, 112)], fill=W, width=12)
    d.rounded_rectangle([28, 102, 100, 124], 9, fill=W)
def g_cast(d):
    d.line([(20, 110), (72, 58)], fill=W, width=12); star(d, 88, 42, 34, 8, (190, 120, 255, 255), 7); dot(d, 88, 42, 11, W)
    dot(d, 30, 40, 6, C); dot(d, 100, 96, 7, C)
def g_read(d):
    d.polygon([(8, 30), (60, 40), (60, 108), (8, 98)], fill=W); d.polygon([(120, 30), (68, 40), (68, 108), (120, 98)], fill=W)
    ring(d, 94, 68, 15, (190, 120, 255, 255), 7)
    for y in (52, 66, 80): d.line([(18, y), (50, y + 6)], fill=(120, 130, 142, 255), width=5)
def g_powers(d):
    d.arc([22, 26, 106, 110], -55, 235, fill=W, width=13); d.line([(64, 12), (64, 62)], fill=C, width=13)
for n, f in dict(web_swing=g_swing, web_zip=g_zip, web_shot=g_shot, web_yank=g_yank, repulsor_blast=g_blast, repulsor_thrust=g_thrust, shield_throw=g_shield,
                 power_punch=g_punch, thunderclap=g_clap, telekinesis=g_tele, cast=g_cast, read_tome=g_read,
                 levitate=g_levitate, hero_vision=g_vision, shrink=g_shrink, grow=g_grow, powers=g_powers).items(): glyph(n, f)

# ---------------------------------------------------------------- recipes: the bench on a crafting table, everything else on the bench
js(f"{D}/recipe/heros_bench.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["IRI", "ICI", "I I"],
    "key": {k: {"item": "minecraft:" + v} for k, v in dict(I="iron_ingot", R="redstone", C="crafting_table").items()}, "result": {"id": "herovr:heros_bench", "count": 1}})
def make(name, **cost):
    js(f"{D}/recipe/bench/{name}.json", {"type": "herovr:hero_bench",
        "cost": [({"tag": "minecraft:wool"} if k == "wool" else {"item": "minecraft:" + k}) | {"count": n} for k, n in cost.items()], "result": {"id": "herovr:" + name, "count": 1}})
make("web_shooter", iron_ingot=4, string=8, leather=2, redstone=2)
make("repulsor_gauntlet", iron_ingot=4, copper_ingot=8, diamond=1, redstone=8)
make("ricochet_shield", iron_ingot=12, diamond=2, slime_ball=1)
make("levitation_cloak", wool=6, feather=8, ender_pearl=2, gold_ingot=2)
make("sense_mask", leather=3, ender_pearl=1, glowstone_dust=4)
make("size_belt", leather=3, redstone=6, diamond=1, brown_mushroom=1)
make("strength_bracer", iron_ingot=6, leather=2, blaze_powder=2)
make("gravity_glove", leather=2, ender_pearl=2, amethyst_shard=6, diamond=1)
make("spell_tome", book=1, lapis_lazuli=8, amethyst_shard=4, gold_ingot=2)

# ---------------------------------------------------------------- an empty 9x7x24 room for the automated tests
def nbt_str(s): b = s.encode(); return struct.pack(">H", len(b)) + b
def tag(t, name, payload): return bytes([t]) + nbt_str(name) + payload
ints = lambda v: bytes([3]) + struct.pack(">i", len(v)) + b"".join(struct.pack(">i", i) for i in v)
air = tag(8, "Name", nbt_str("minecraft:air")) + b"\0"
root = tag(3, "DataVersion", struct.pack(">i", 3955)) + tag(9, "size", ints([9, 7, 24])) + tag(9, "palette", bytes([10]) + struct.pack(">i", 1) + air) \
    + tag(9, "blocks", bytes([10]) + struct.pack(">i", 0)) + tag(9, "entities", bytes([10]) + struct.pack(">i", 0)) + b"\0"
with open(path(f"{D}/structure/empty.nbt"), "wb") as f: f.write(gzip.compress(bytes([10]) + nbt_str("") + root, mtime=0))
