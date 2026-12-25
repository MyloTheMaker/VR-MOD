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
                k = 1 if (x, y) == (3, 3) else 1 + random.uniform(-0.06, 0.06) + (0.1 if y == 0 else -0.12 if y == 7 else 0)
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

def disc(cx, cy, d, z0, z1, s):
    """A round plate (16 sides) facing z, from crossed bars, each a hair thinner so faces never fight."""
    w, out = d * math.tan(math.pi / 16), []
    for i, angle in enumerate((0, 22.5, -22.5, 45)):
        for j, (bw, bh) in enumerate(((d, w), (w, d))):
            e = 0.012 * (i * 2 + j)
            b = box([round(cx - bw / 2, 3), round(cy - bh / 2, 3), round(z0 + e, 3)], [round(cx + bw / 2, 3), round(cy + bh / 2, 3), round(z1 - e, 3)], s)
            for n in (("up", "down") if j == 0 else ("east", "west")): del b["faces"][n]  # those would be inside
            u, v = SWATCH[s]
            for f in b["faces"].values(): f["uv"] = [u + 3, v + 3, u + 4, v + 4]  # one plain color, so no seams
            if angle: b["rotation"] = {"origin": [cx, cy, (z0 + z1) / 2], "axis": "z", "angle": angle}
            out.append(b)
    return out

def worn(name, neutral, *els, texture=None):
    els = [e for x in els for e in (x if isinstance(x, list) else [x])]
    if not texture: material(name, neutral)
    texture = texture or name
    js(f"{A}/models/worn/{name}.json", {"textures": {"m": f"herovr:item/worn/{texture}", "particle": f"herovr:item/worn/{texture}"}, "elements": list(els)})

# lower y is towards the hand; -z is the back of the hand, +z the palm side
worn("web_shooter", DARK, box([5.6, 6.6, 5.6], [10.4, 7.8, 10.4], "d"), box([5.6, 8.8, 5.6], [10.4, 10, 10.4], "d"),
     box([5.4, 7, 6.6], [5.7, 9.6, 9.4], "a"), box([10.3, 7, 6.6], [10.6, 9.6, 9.4], "a"),
     box([6.6, 6.2, 5], [9.4, 10.2, 5.8], "a"), box([7.2, 7.2, 4.8], [8.8, 9.2, 5.1], "b"),
     box([6.4, 6.4, 10.2], [9.6, 10.2, 11], "a"), box([6.8, 7.4, 10.8], [7.7, 10, 11.5], "c"), box([8.3, 7.4, 10.8], [9.2, 10, 11.5], "c"),
     box([7.5, 5.2, 10.3], [8.5, 6.6, 11.1], "d"))
worn("repulsor_gauntlet", DARK, box([5.6, 5.3, 5.6], [10.4, 9, 10.4], "a"), box([5.3, 9, 5.3], [10.7, 12.4, 10.7], "b"),
     box([5.1, 11.6, 5.1], [10.9, 12.6, 10.9], "d"), box([6.6, 5, 6.6], [9.4, 5.4, 9.4], "d"), box([7.1, 4.8, 7.1], [8.9, 5.2, 8.9], "c"),
     disc(8, 10.6, 2, 5, 5.5, "c"), disc(8, 7, 3.2, 10.3, 10.6, "d"), disc(8, 7, 2.2, 10.3, 10.8, "c"))
# strapped to the forearm; its middle is (8, 10, 4.4)
PLATE = [disc(8, 10, 15, 4, 4.8, "a"), disc(8, 10, 11.8, 3.6, 4.4, "b"), disc(8, 10, 8.4, 3.2, 4.2, "a"), disc(8, 10, 5.4, 2.8, 4, "d"), disc(8, 10, 3.4, 2.4, 3.8, "c")]
worn("ricochet_shield_flying", WHITE, *PLATE, texture="ricochet_shield")
worn("ricochet_shield", WHITE, *PLATE,
     box([5.6, 7.4, 4.7], [6.4, 8.4, 10.4], "b"), box([9.6, 7.4, 4.7], [10.4, 8.4, 10.4], "b"), box([5.6, 7.4, 10], [10.4, 8.4, 10.6], "b"))
worn("levitation_cloak", DARK, box([3.6, -11, 8], [12.4, 8, 8.5], "a"), box([3.2, 6.8, 7.4], [12.8, 9.2, 9], "b"),
     box([3.4, -11.4, 7.9], [12.6, -10.4, 8.6], "c"), box([3.4, 6.6, 5], [5, 9, 8], "b"), box([11, 6.6, 5], [12.6, 9, 8], "b"),
     box([7.4, -10.4, 8.4], [8.6, 6.8, 8.6], "b"), box([7.2, 7.4, 7.2], [8.8, 8.8, 7.5], "c"))
worn("sense_mask", (30, 34, 42), box([3.6, 6.2, 3.6], [12.4, 9.8, 12.4], "a"), box([3.8, 5.8, 3.3], [12.2, 10, 3.7], "d"),
     box([4.6, 6.9, 3.1], [7.2, 8.9, 3.4], "c"), box([8.8, 6.9, 3.1], [11.4, 8.9, 3.4], "c"),
     box([3.3, 6.8, 7], [3.7, 9.2, 9.4], "b"), box([12.3, 6.8, 7], [12.7, 9.2, 9.4], "b"))
worn("size_belt", DARK, box([3.6, 7, 5.6], [12.4, 9, 10.4], "a"), box([6.4, 6.4, 5], [9.6, 9.6, 5.8], "b"), disc(8, 8, 2.4, 4.8, 5.4, "c"),
     box([4.4, 7.4, 5.3], [5.6, 8.6, 5.7], "c"), box([10.4, 7.4, 5.3], [11.6, 8.6, 5.7], "c"))
worn("strength_bracer", DARK, box([5.5, 6.4, 5.5], [10.5, 12, 10.5], "b"), box([5.2, 6.8, 5.2], [10.8, 8, 10.8], "a"), box([5.2, 10.4, 5.2], [10.8, 11.6, 10.8], "a"),
     box([6.4, 7.6, 4.9], [9.6, 10.8, 5.6], "a"), disc(8, 9.2, 2, 4.6, 5.2, "c"), box([5.4, 5.2, 5], [10.6, 6.4, 6.6], "a"),
     box([5.8, 5, 4.7], [6.8, 6.2, 5.1], "c"), box([7.5, 5, 4.7], [8.5, 6.2, 5.1], "c"), box([9.2, 5, 4.7], [10.2, 6.2, 5.1], "c"))
worn("gravity_glove", DARK, box([5.6, 5.3, 5.6], [10.4, 9.6, 10.4], "a"), box([5.3, 9.6, 5.3], [10.7, 10.8, 10.7], "b"),
     box([6.2, 6, 4.8], [9.8, 9, 5.6], "b"), disc(8, 7.5, 2.4, 4.4, 5, "c"), box([5.2, 6.6, 7.2], [5.6, 8.4, 8.8], "c"), box([10.4, 6.6, 7.2], [10.8, 8.4, 8.8], "c"),
     box([7, 5, 7], [9, 5.4, 9], "c"))
worn("spell_tome", (236, 224, 196), box([5, 4.5, 7.2], [11, 12, 7.7], "a"), box([5, 4.5, 9], [11, 12, 9.5], "a"), box([4.7, 4.5, 7.2], [5.3, 12, 9.5], "a"),
     box([5.3, 4.8, 7.6], [10.7, 11.7, 9.1], "d"), box([10, 11, 7], [11.2, 12.2, 9.7], "b"), box([10, 4.3, 7], [11.2, 5.5, 9.7], "b"),
     disc(8.1, 8.3, 2.8, 9.4, 9.8, "c"), box([10.8, 7.6, 7.4], [11.3, 8.9, 9.3], "b"))

worn("super_suit", DARK, box([4, -4, 6], [12, 8, 10], "a"), box([4.6, 1, 5.7], [11.4, 7, 6.1], "b"), disc(8, 4, 3.6, 5.2, 5.9, "c"),
     box([1, 2, 6.3], [4, 8, 9.7], "a"), box([12, 2, 6.3], [15, 8, 9.7], "a"), box([3.8, -4.4, 5.8], [12.2, -2.6, 10.2], "b"), box([5, 7.6, 6.6], [11, 8.8, 9.4], "b"))

# ---- gear sets. Voltage: goggles with bolt fins, a belt with a coil, a gauntlet with two prongs
def turned(b, axis, angle, origin=(8, 8, 8)): b["rotation"] = {"origin": list(origin), "axis": axis, "angle": angle}; return b
worn("volt_goggles", DARK, box([3.6, 7, 3.6], [12.4, 9, 12.4], "a"), box([3.9, 6.4, 3], [7.5, 9.6, 4], "b"), box([8.5, 6.4, 3], [12.1, 9.6, 4], "b"), box([7.3, 7.4, 3.2], [8.7, 8.4, 4], "a"),
     box([4.5, 7, 2.8], [6.9, 9, 3.2], "c"), box([9.1, 7, 2.8], [11.5, 9, 3.2], "c"),
     *[turned(box([x, 8.2, 7], [x + .5, 11.4, 9.4], "b"), "x", 22.5) for x in (3.1, 12.4)], *[turned(box([x, 10.4, 9], [x + .3, 13, 10.6], "c"), "x", 22.5) for x in (3.2, 12.5)])
worn("dynamo_belt", DARK, box([3.6, 7, 5.6], [12.4, 9, 10.4], "a"), disc(8, 8, 4.4, 4.7, 5.8, "b"), disc(8, 8, 3, 4.4, 5.2, "d"), box([7.9, 6.9, 4.1], [8.9, 8.4, 4.6], "c"), box([7.1, 7.6, 4.1], [8.1, 9.1, 4.6], "c"),
     box([3.3, 6.8, 7], [3.8, 9.2, 9], "c"), box([12.2, 6.8, 7], [12.7, 9.2, 9], "c"), box([4.4, 6.7, 10.2], [11.6, 9.3, 10.9], "b"))
worn("shock_gauntlet", DARK, box([5.6, 5.3, 5.6], [10.4, 8.6, 10.4], "b"), box([5.3, 8.6, 5.3], [10.7, 12.2, 10.7], "a"), box([5.1, 9.6, 5.1], [10.9, 10.2, 10.9], "c"),
     box([6, 5, 4.6], [7, 10.6, 5.5], "d"), box([9, 5, 4.6], [10, 10.6, 5.5], "d"), box([6.2, 4, 4.7], [6.8, 5.2, 5.3], "c"), box([9.2, 4, 4.7], [9.8, 5.2, 5.3], "c"), box([7.2, 7.4, 4.8], [8.8, 11.4, 5.5], "c"))
# Ember: a coal mask with a grille, two wings of blade feathers, a gauntlet with vents
worn("ember_mask", DARK, box([3.7, 4, 3.7], [12.3, 8, 9], "a"), box([4.6, 4.6, 3.2], [11.4, 7, 3.9], "b"), *[box([x, 4.9, 3], [x + .7, 6.7, 3.4], "c") for x in (5.2, 6.8, 8.5, 10.1)],
     box([3.6, 9.6, 3.6], [12.4, 10.6, 12.4], "a"), box([4.4, 8.4, 3.4], [7.2, 9.3, 3.9], "c"), box([8.8, 8.4, 3.4], [11.6, 9.3, 3.9], "c"), *[turned(box([x, 10.2, 5], [x + 1, 13.4, 6.4], "b"), "z", a) for x, a in ((3.8, 22.5), (11.2, -22.5))])
def wing(s):
    out = []
    for i, (l, a) in enumerate(((11, 45), (11.5, 22.5), (9.5, 0), (7, -22.5))):  # feathers fan out from the shoulder
        x = 8 + s * (1.6 + i * .3)
        for w, z, m, k in ((2.6, 8.3 + i * .12, "a", 1), (1.5, 8.2 + i * .12, "b", .82), (.6, 8.1 + i * .12, "c", .6)):
            b = box([round(min(x, x + s * l * k), 3), round(6.4 - i * 1.1 - w / 2, 3), z], [round(max(x, x + s * l * k), 3), round(6.4 - i * 1.1 + w / 2, 3), z + (.7 if m == "a" else .9 if m == "b" else 1.1)], m)
            out.append(turned(b, "z", s * a, (x, 6.4 - i * 1.1, 8.5)) if a else b)
    return out
worn("blaze_wings", DARK, box([5.6, 1.4, 8], [10.4, 8, 9.2], "a"), box([7, 2.4, 8.8], [9, 7, 9.6], "c"), *wing(1), *wing(-1))
worn("flame_gauntlet", DARK, box([5.5, 5.2, 5.5], [10.5, 9.4, 10.5], "a"), box([5.2, 9.4, 5.2], [10.8, 12.4, 10.8], "b"), box([5, 12, 5], [11, 12.8, 11], "a"), disc(8, 7, 3.4, 10.4, 10.9, "b"), disc(8, 7, 2.2, 10.6, 11.2, "c"),
     *[box([5, y, 6.4], [5.4, y + .6, 9.6], "c") for y in (9.9, 11)], *[box([10.6, y, 6.4], [11, y + .6, 9.6], "c") for y in (9.9, 11)], *[turned(box([x, 9.6, 4.4], [x + 1, 12.6, 5.4], "a"), "x", 22.5) for x in (6, 7.5, 9)])
# Riptide: a diver's visor with gill fins, a belt with two little jets, a gauntlet with a nozzle and tanks
worn("tide_mask", DARK, box([3.6, 6.2, 3.6], [12.4, 9.8, 12.4], "a"), box([4.2, 6.4, 3], [11.8, 9.6, 3.8], "b"), box([4.7, 6.9, 2.8], [11.3, 9.1, 3.2], "c"),
     *[turned(box([x, 6 + i * 1.1, 8 + i], [x + .4, 6.9 + i * 1.1, 12.4 + i * .6], "b"), "y", a) for i in range(3) for x, a in ((3.1, -22.5), (12.5, 22.5))], box([7.6, 9.6, 3.4], [8.4, 11.2, 11], "b"))
worn("current_belt", DARK, box([3.6, 7, 5.6], [12.4, 9, 10.4], "a"), box([6, 6.3, 5], [10, 9.7, 5.8], "b"), box([6.8, 7, 4.7], [9.2, 7.7, 5.2], "c"), box([7.4, 8.1, 4.7], [8.6, 8.9, 5.2], "c"),
     box([4, 5.6, 10.2], [6.4, 10, 12], "b"), box([9.6, 5.6, 10.2], [12, 10, 12], "b"), box([4.5, 5.2, 10.6], [5.9, 5.8, 11.6], "c"), box([10.1, 5.2, 10.6], [11.5, 5.8, 11.6], "c"))
worn("tide_gauntlet", DARK, box([5.6, 5.4, 5.6], [10.4, 9, 10.4], "a"), box([5.3, 9, 5.3], [10.7, 12.2, 10.7], "a"), box([5.1, 8.7, 5.1], [10.9, 9.4, 10.9], "b"), box([5.1, 11.8, 5.1], [10.9, 12.5, 10.9], "b"),
     box([7.1, 4.8, 10.2], [8.9, 9.6, 11.6], "b"), box([7.5, 4.2, 10.5], [8.5, 5, 11.3], "c"), box([5, 6.4, 7], [5.7, 11.6, 9], "c"), box([10.3, 6.4, 7], [11, 11.6, 9], "c"), turned(box([7.7, 8.4, 3.6], [8.3, 12, 5.6], "b"), "x", 22.5))
# Dusk: a deep hood, a ragged cape, a launcher with a crescent
worn("dusk_hood", DARK, box([3.4, 11.6, 3.2], [12.6, 12.8, 12.8], "a"), box([3.2, 3.8, 3.4], [4, 12.2, 12.8], "a"), box([12, 3.8, 3.4], [12.8, 12.2, 12.8], "a"), box([3.4, 3.6, 12], [12.6, 12.4, 13], "a"),
     box([3.3, 11, 2.7], [12.7, 12.5, 3.5], "b"), box([3, 4, 2.9], [3.9, 11.4, 3.6], "b"), box([12.1, 4, 2.9], [13, 11.4, 3.6], "b"), turned(box([6, 11.8, 11], [10, 13.2, 14.4], "a"), "x", -22.5), box([7.5, 11.5, 2.5], [8.5, 12.2, 2.9], "c"))
worn("shadow_cape", DARK, box([3.6, -8, 8], [12.4, 8, 8.5], "a"), box([3.2, 6.6, 7.4], [12.8, 9.4, 9], "b"), box([7.4, 7.2, 7.1], [8.6, 8.6, 7.5], "c"),
     *[box([x, y, 8], [x + 1.76, -7.8, 8.5], "a") for x, y in ((3.6, -11), (5.36, -9.4), (7.12, -12), (8.88, -10), (10.64, -11.4))], box([4.2, -7, 8.4], [11.8, 6.6, 8.6], "b"),
     *[box([x, y, 8.5], [x + 1, y + 1, 8.75], "c") for x, y in ((9, 2), (8, 2.8), (7.4, 1.8), (7.4, .8), (8, -.2), (9, .6 - .1))])
worn("moon_launcher", DARK, box([5.6, 6, 5.6], [10.4, 11.6, 10.4], "a"), box([5.4, 6.4, 5.4], [10.6, 7.2, 10.6], "b"), box([5.4, 10.4, 5.4], [10.6, 11.2, 10.6], "b"), box([6.4, 6.4, 4.6], [9.6, 11, 5.6], "b"),
     *[box([a, b, 4.2], [c, d, 4.8], "c") for a, b, c, d in ((8.6, 10, 10.2, 10.6), (7.6, 9.4, 9, 10.3), (7.1, 8, 8.2, 9.6), (7.6, 7.3, 9, 8.2), (8.6, 7, 10.2, 7.6))])
# Bulwark: a visored helm, a pack with two thrusters, a heavy gauntlet with a hexagon
worn("bulwark_helm", DARK, box([3.5, 9.6, 3.5], [12.5, 12.7, 12.5], "a"), box([3.4, 3.8, 5], [4.1, 9.8, 12.5], "a"), box([11.9, 3.8, 5], [12.6, 9.8, 12.5], "a"), box([3.5, 3.8, 11.9], [12.5, 9.8, 12.6], "a"),
     box([3.3, 9, 3.1], [12.7, 10.2, 4.2], "b"), box([3.9, 7, 3.2], [12.1, 9, 3.6], "c"), box([4, 3.7, 3.3], [6.6, 6.4, 4.2], "a"), box([9.4, 3.7, 3.3], [12, 6.4, 4.2], "a"), box([7, 12.5, 3.8], [9, 13.4, 12], "b"), box([2.9, 6, 7], [3.5, 9, 9.6], "b"), box([12.5, 6, 7], [13.1, 9, 9.6], "b"))
worn("jump_pack", DARK, box([4.4, -1, 8], [11.6, 7.6, 10], "a"), box([5.4, 1, 9.8], [10.6, 6, 10.8], "b"), disc(8, 3.6, 2.6, 10.6, 11.1, "c"), *[e for x in (3, 10.4) for e in (box([x, -2, 9], [x + 2.6, 5.4, 11.6], "a"), box([x + .3, 5.2, 9.3], [x + 2.3, 6.4, 11.3], "b"), box([x + .3, -3.2, 9.3], [x + 2.3, -1.8, 11.3], "d"), box([x + .7, -3.5, 9.7], [x + 1.9, -2.6, 10.9], "c"))],
     box([4, 6.4, 3.4], [5.6, 8.4, 8.2], "b"), box([10.4, 6.4, 3.4], [12, 8.4, 8.2], "b"))
worn("barrier_gauntlet", DARK, box([5.5, 5.2, 5.5], [10.5, 8.8, 10.5], "a"), box([5, 8.8, 5], [11, 12.6, 11], "a"), box([4.8, 9.6, 4.8], [11.2, 10.6, 11.2], "b"), disc(8, 10.6, 4.6, 4.2, 5.2, "b"), disc(8, 10.6, 3, 3.9, 4.8, "c"), box([5.3, 5, 4.8], [10.7, 6.6, 6], "b"))
# Stardust: a circlet with a star, a long mantle with stars, a glove with rings
worn("star_circlet", DARK, box([3.6, 9, 3.6], [12.4, 10, 12.4], "a"), box([7.5, 9, 3], [8.5, 13, 3.7], "a"), box([6, 10.4, 3], [10, 11.4, 3.7], "a"), turned(box([7.2, 10.1, 2.8], [8.8, 11.7, 3.4], "c"), "z", 45, (8, 10.9, 3)),
     *[box([x, 9.8, 3.3], [x + .7, 11.2, 4], "a") for x in (4.6, 10.7)], *[box([x, 9.2, 5.6], [x + .4, 10.8, 6.6], "b") for x in (3.3, 12.3)], *[box([x, 9.2, 8.8], [x + .4, 10.8, 9.8], "c") for x in (3.3, 12.3)])
worn("comet_mantle", DARK, box([3.6, -12, 8], [12.4, 8, 8.5], "a"), box([3, 6.6, 6.8], [13, 9.4, 9.2], "b"), box([3.4, -12.4, 7.9], [12.6, -11.4, 8.6], "b"), turned(box([7, 6.8, 6.4], [9, 8.8, 7], "c"), "z", 45, (8, 7.8, 6.7)),
     *[box([x, y, 8.4], [x + w, y + w, 8.65], "c") for x, y, w in ((5, 3, .8), (10, 4.6, .6), (8.4, .4, 1), (5.8, -2.6, .6), (10.4, -3.4, .9), (7.2, -6, .7), (4.8, -8.4, .9), (9.6, -9.2, .7))])
worn("nebula_glove", DARK, box([5.6, 5.3, 5.6], [10.4, 10, 10.4], "a"), box([5.3, 10, 5.3], [10.7, 11.2, 10.7], "b"), box([5, 7.9, 5], [11, 8.4, 11], "b"), turned(box([6.9, 6.6, 4.3], [9.1, 8.8, 5.6], "c"), "z", 45, (8, 7.7, 5)), box([7, 5, 7], [9, 5.4, 9], "c"),
     *[box([x, 10.3, 5.1], [x + .5, 10.9, 5.5], "c") for x in (6, 7.75, 9.5)])

worn("umbral_gauntlet", (12, 10, 16), box([5.6, 5.2, 5.6], [10.4, 9.4, 10.4], "a"), box([5.2, 9.4, 5.2], [10.8, 12.8, 10.8], "a"), box([5, 11.8, 5], [11, 12.4, 11], "b"), disc(8, 10.4, 3.4, 4.5, 5.3, "b"), disc(8, 10.4, 2, 4.2, 5, "d"),
     *[turned(box([x, 11.6, z], [x + .8, 14.6, z + .8], "b"), "x", a) for x in (5.6, 7.6, 9.6) for z, a in ((4.6, -22.5), (10.6, 22.5))], *[box([x, 4.6, 5.2], [x + .7, 6.4, 5.9], "c") for x in (5.8, 7, 8.3, 9.5)])

# ---- more arms: ice shards, a blade grip, a ring of rune plates, a clock
worn("frost_gauntlet", DARK, box([5.6, 5.3, 5.6], [10.4, 9, 10.4], "a"), box([5.3, 9, 5.3], [10.7, 12.4, 10.7], "a"), box([5.1, 8.6, 5.1], [10.9, 9.3, 10.9], "b"), box([5.1, 12, 5.1], [10.9, 12.8, 10.9], "b"), disc(8, 10.7, 2.8, 4.6, 5.4, "c"),
     *[turned(box([x, y, z], [x + w, y + h, z + w], "c"), "x", a) for x, y, z, w, h, a in ((5.6, 10.8, 4.2, .9, 4.6, 22.5), (9.3, 10.6, 4.3, .8, 4, 22.5), (7.4, 11.6, 3.9, 1.1, 5.2, 22.5), (7, 11.4, 10.6, .9, 3.6, -22.5))], *[box([x, 5, 5.1], [x + .8, 6.6, 5.7], "c") for x in (5.8, 7.6, 9.4)])
worn("photon_bracer", DARK, box([5.5, 6.4, 5.5], [10.5, 12, 10.5], "a"), box([5.3, 6.2, 5.3], [10.7, 6.9, 10.7], "b"), box([5.3, 11.5, 5.3], [10.7, 12.2, 10.7], "b"), box([6.6, 4.4, 4], [9.4, 11, 5.6], "b"), box([7.3, 3.8, 4.2], [8.7, 4.6, 5.2], "c"), box([7.5, 5, 3.8], [8.5, 10.4, 4.1], "c"),
     *[box([x, 7.6, 7], [x + .5, 10.8, 9], "c") for x in (5.2, 10.3)])
worn("rift_bracer", DARK, box([5.6, 6.6, 5.6], [10.4, 11.4, 10.4], "a"), box([5.3, 7.4, 5.3], [10.7, 8, 10.7], "b"), box([5.3, 10, 5.3], [10.7, 10.6, 10.7], "b"), disc(8, 9, 5.6, 4.3, 4.9, "b"), disc(8, 9, 4.4, 4.1, 4.7, "c"), disc(8, 9, 3, 3.9, 4.5, "d"),
     *[box([x, 8.5, 5.1], [x + .4, 9.5, 5.6], "c") for x in (5.4, 10.2)], *[box([5.1, 8.4, z], [5.5, 9.6, z + 1], "c") for z in (6.4, 8.6)], *[box([10.5, 8.4, z], [10.9, 9.6, z + 1], "c") for z in (6.4, 8.6)])
worn("chrono_gauntlet", DARK, box([5.6, 5.3, 5.6], [10.4, 9, 10.4], "b"), box([5.3, 9, 5.3], [10.7, 12.6, 10.7], "b"), box([5.1, 12.1, 5.1], [10.9, 12.8, 10.9], "a"), box([5.1, 8.7, 5.1], [10.9, 9.3, 10.9], "a"), disc(8, 10.6, 5, 4.2, 5.2, "a"), disc(8, 10.6, 4, 4, 5, "d"),
     box([7.8, 10.6, 3.8], [8.2, 12.2, 4.1], "c"), box([8, 10.4, 3.8], [9.2, 10.8, 4.1], "c"), *[box([a, b, 3.85], [a + .4, b + .4, 4.1], "a") for a, b in ((7.8, 12), (7.8, 8.8), (6.2, 10.4), (9.4, 10.4))], *[box([4.9, y, 7.4], [5.4, y + .7, 8.6], "a") for y in (9.8, 11)])
# ---- more backs. +z is away from you, and it hangs down from (8, 8, 8)
worn("jet_pack", DARK, box([6.4, -1.5, 8], [9.6, 7, 9.6], "b"), box([7.2, 1.6, 9.4], [8.8, 5.4, 10], "c"), *[e for x in (2.6, 9.6) for e in (box([x, -1.4, 8.4], [x + 3.8, 6.2, 12.2], "a"), box([x + .5, 6.1, 8.9], [x + 3.3, 7.4, 11.7], "a"), box([x + 1.2, 7.3, 9.6], [x + 2.6, 8.6, 11], "b"),
     box([x - .15, 3.6, 8.25], [x + 3.95, 4.4, 12.35], "b"), box([x + .5, -2.6, 8.9], [x + 3.3, -1.3, 11.7], "b"), box([x + .2, -3.6, 8.6], [x + 3.6, -2.5, 12], "d"), box([x + 1, -3.9, 9.4], [x + 2.8, -2.8, 11.2], "c"))],
     turned(box([.4, .2, 9.8], [3, .9, 11.4], "b"), "z", -22.5, (2.8, .5, 10)), turned(box([13, .2, 9.8], [15.6, .9, 11.4], "b"), "z", 22.5, (13.2, .5, 10)))
worn("missile_rack", DARK, box([4.6, -1, 8], [11.4, 7, 9.8], "a"), box([5.6, .4, 9.6], [10.4, 5.6, 10.4], "b"), box([7.4, 2, 10.2], [8.6, 4, 10.7], "c"),
     *[e for x in (1.4, 10) for e in (box([x, 6.4, 7.4], [x + 4.6, 11.4, 12], "a"), box([x - .15, 7, 7.2], [x + 4.75, 7.7, 12.2], "b"), *[box([x + .5 + i * 2, 11.3, 8 + j * 2], [x + 2.1 + i * 2, 11.7, 9.6 + j * 2], "d") for i in (0, 1) for j in (0, 1)], *[box([x + .9 + i * 2, 11.4, 8.4 + j * 2], [x + 1.7 + i * 2, 12.3, 9.2 + j * 2], "c") for i in (0, 1) for j in (0, 1)])],
     box([5.2, 6.8, 8.2], [10.8, 8, 9.6], "b"))
worn("helper_arms", DARK, box([4.8, -1, 8], [11.2, 7.4, 9.8], "a"), box([5.6, .2, 9.6], [10.4, 6.2, 10.6], "b"), disc(8, 3.2, 3, 10.5, 11.1, "c"), *[box([x, y, 9.4], [x + 2.2, y + 2.2, 11.4], "b") for x in (4.4, 9.4) for y in (-.6, 4.6)], *[box([x + .5, y + .5, 11.2], [x + 1.7, y + 1.7, 11.8], "a") for x in (4.4, 9.4) for y in (-.6, 4.6)],
     box([4, 6.4, 3.4], [5.4, 8.3, 8.2], "b"), box([10.6, 6.4, 3.4], [12, 8.3, 8.2], "b"))
worn("helper_arm_part", DARK, box([7, 6, 7], [9, 10, 9], "b"), box([6.8, 7, 6.8], [9.2, 9, 9.2], "a"), texture="helper_arms")
worn("helper_arm_claw", DARK, box([6.7, 7, 6.7], [9.3, 9.2, 9.3], "a"), box([7.3, 9, 7.3], [8.7, 9.7, 8.7], "c"), *[turned(box(a, b, "b"), ax, an, o) for a, b, ax, an, o in (([5.9, 9, 7.4], [6.9, 13, 8.6], "z", 22.5, (6.4, 9, 8)), ([9.1, 9, 7.4], [10.1, 13, 8.6], "z", -22.5, (9.6, 9, 8)), ([7.4, 9, 9.1], [8.6, 13, 10.1], "x", 22.5, (8, 9, 9.6)))],
     *[turned(box(a, b, "a"), "z", an, o) for a, b, an, o in (([4.4, 12.4, 7.5], [5.2, 15, 8.5], -22.5, (4.8, 12.4, 8)), ([10.8, 12.4, 7.5], [11.6, 15, 8.5], 22.5, (11.2, 12.4, 8)))], texture="helper_arms")
worn("storm_cape", DARK, box([3.6, -11, 8], [12.4, 8, 8.5], "a"), box([3, 6.4, 7], [13, 9.4, 9.2], "b"), box([3.4, -11.6, 7.9], [12.6, -10.6, 8.6], "b"), *[box([x, y, 8.4], [x + w, y + .7, 8.65], "b") for x, y, w in ((4.4, 4.4, 5), (6.4, 3.4, 5.4), (4, -4, 4.6), (7, -5, 5))],
     *[turned(box([x, y, 8.45], [x + .9, y + 4, 8.75], "c"), "z", a, (x, y + 2, 8.6)) for x, y, a in ((8, -.6, 22.5), (6.6, -2.6, 22.5))], box([6.6, .9, 8.45], [9, 1.7, 8.75], "c"), box([6.9, 7.2, 6.7], [9.1, 8.6, 7.1], "c"))

# ---- all kinds of heroes
worn("laser_visor", DARK, box([3.6, 7, 3.8], [12.4, 9, 12.4], "a"), box([3.5, 6.6, 3.1], [12.5, 9.4, 4.2], "b"), box([4.2, 7.3, 2.8], [11.8, 8.7, 3.3], "c"), box([3.2, 6.8, 5.4], [3.8, 9.2, 8.4], "b"), box([12.2, 6.8, 5.4], [12.8, 9.2, 8.4], "b"), box([3.1, 7.6, 6.2], [3.4, 8.4, 7.6], "c"), box([12.6, 7.6, 6.2], [12.9, 8.4, 7.6], "c"))
worn("spirit_gauntlet", DARK, box([5.6, 5.6, 5.6], [10.4, 12.4, 10.4], "b"), box([5.2, 11.6, 5.2], [10.8, 13, 10.8], "a"), box([5.2, 5.4, 5.2], [10.8, 6.6, 10.8], "a"), disc(8, 9.2, 3.4, 4.7, 5.5, "a"), disc(8, 9.2, 2.2, 4.4, 5, "c"), *[box([5.3, y, 5.3], [10.7, y + .4, 10.7], "a") for y in (7.6, 10.4)])
worn("elastic_gauntlet", DARK, box([5.5, 5.2, 5.5], [10.5, 9.2, 10.5], "a"), *[box([5.3 if i % 2 else 5.6, 9.2 + i * .75, 5.3 if i % 2 else 5.6], [10.7 if i % 2 else 10.4, 9.95 + i * .75, 10.7 if i % 2 else 10.4], "b" if i % 2 else "a") for i in range(5)], disc(8, 7.2, 2.6, 4.9, 5.6, "c"))
worn("elastic_arm_part", DARK, box([6.4, 6, 6.4], [9.6, 10, 9.6], "a"), box([6.2, 7.4, 6.2], [9.8, 8.6, 9.8], "b"), texture="elastic_gauntlet")
worn("elastic_fist", DARK, box([5.4, 6, 5.4], [10.6, 7.4, 10.6], "b"), box([5, 7.2, 5], [11, 12, 11], "a"), *[box([5.2 + i * 1.45, 11.8, 5.2], [6.45 + i * 1.45, 12.8, 9.4], "a") for i in range(4)], box([10.8, 7.8, 6], [12, 10.6, 8.6], "a"), texture="elastic_gauntlet")
worn("beast_claws", DARK, box([5.6, 6, 5.6], [10.4, 12, 10.4], "a"), box([5.3, 11.2, 5.3], [10.7, 12.4, 10.7], "b"), box([5.4, 5.4, 4.7], [10.6, 8.4, 5.7], "b"), *[turned(box([x, 0, 4.4], [x + .7, 5.8, 5.3], "c"), "x", -22.5, (x, 5.6, 5)) for x in (5.8, 7.65, 9.5)], *[box([x - .1, 5, 4.5], [x + .8, 6.6, 5.6], "a") for x in (5.8, 7.65, 9.5)])
worn("ninja_bracer", DARK, box([5.6, 5.8, 5.6], [10.4, 12.4, 10.4], "a"), *[box([5.35, y, 5.35], [10.65, y + .7, 10.65], "b") for y in (6.4, 9, 11.6)], box([6.4, 7.2, 4.8], [9.6, 11.4, 5.7], "a"), turned(box([7.6, 7.4, 4.5], [8.4, 11.2, 4.9], "c"), "z", 45, (8, 9.3, 4.7)), turned(box([6.1, 8.9, 4.5], [9.9, 9.7, 4.9], "c"), "z", 45, (8, 9.3, 4.7)))
worn("light_ring", DARK, box([5.7, 5.6, 5.7], [10.3, 8.4, 10.3], "a"), box([5.4, 6.4, 5.4], [10.6, 7.6, 10.6], "b"), disc(8, 7, 3.6, 4.5, 5.6, "b"), disc(8, 7, 2.4, 4.1, 5, "c"), *[box([a, b, 4.3], [a + .6, b + .6, 4.9], "c") for a, b in ((7.7, 9), (7.7, 4.4), (5.4, 6.7), (10, 6.7))])
worn("light_fist", DARK, box([6.3, 2, 6.3], [9.7, 5.6, 9.7], "c"), box([5.9, 3, 5.9], [10.1, 3.7, 10.1], "a"), box([5.3, 5.2, 5.6], [10.7, 7, 10.2], "c"), box([5, 6.6, 5.4], [11, 11, 10.6], "c"), *[box([5 + i * 1.52, 10.6, 5.2], [6.38 + i * 1.52, 12, 9.4], "b" if False else "c") for i in range(4)], *[box([5 + i * 1.52, 8.4, 4.5], [6.38 + i * 1.52, 11.6, 5.6], "c") for i in range(4)],
     turned(box([10.6, 6.4, 5.2], [12, 10, 7.2], "c"), "z", -22.5, (10.6, 6.4, 6)), *[box([6.42 + i * 1.52, 8.2, 4.4], [6.5 + i * 1.52, 12.05, 9.5], "a") for i in range(3)], texture="light_ring")
worn("grapple_launcher", DARK, box([5.6, 6, 5.6], [10.4, 12, 10.4], "a"), box([6.2, 4, 3.6], [9.8, 11.6, 5.7], "b"), box([7.2, 1.8, 4], [8.8, 5, 5.4], "d"), box([7.6, .2, 4.4], [8.4, 2, 5], "c"), turned(box([6, .4, 4.45], [8, 1, 4.95], "c"), "z", 45, (8, .7, 4.7)), turned(box([8, .4, 4.45], [10, 1, 4.95], "c"), "z", -45, (8, .7, 4.7)), disc(8, 9, 2.8, 3.2, 3.8, "a"), box([10.2, 7, 7], [11, 11, 9], "b"), box([10.8, 7.8, 7.6], [11.2, 10.2, 8.4], "c"))

# ---- tech: two heads and hands full of electronics
worn("tactical_visor", DARK, box([3.5, 6.4, 3.5], [12.5, 7.2, 12.5], "a"), box([3.5, 8.8, 3.5], [12.5, 9.6, 12.5], "a"), box([3.4, 6.8, 6], [3.9, 9.2, 12.4], "b"), box([12.1, 6.8, 6], [12.6, 9.2, 12.4], "b"), box([4, 7.1, 2.9], [12, 8.9, 3.3], "c"), box([7.5, 6.6, 2.7], [8.5, 7.4, 3.5], "a"),
     box([12.3, 6, 5.2], [13.3, 9.4, 8.4], "a"), box([12.5, 6.8, 4.6], [13.2, 8.4, 5.4], "c"), box([12.8, 9.2, 7.4], [13.1, 13, 7.7], "b"), box([12.7, 12.8, 7.3], [13.2, 13.3, 7.8], "c"), box([2.9, 6.6, 6.4], [3.6, 9, 8.8], "b"))
worn("holo_watch", DARK, box([5.6, 7.6, 5.6], [10.4, 10, 10.4], "a"), box([5.4, 8, 5.4], [10.6, 9.6, 10.6], "a"), disc(8, 8.8, 4.6, 4.3, 5.5, "b"), disc(8, 8.8, 3.7, 4.05, 4.8, "d"), disc(8, 8.8, 2.8, 3.95, 4.5, "c"), box([7.85, 8.8, 3.8], [8.15, 10, 4.1], "a"), box([8, 8.65, 3.8], [8.9, 8.95, 4.1], "a"), box([10.1, 8.4, 4.6], [10.8, 9.2, 5.2], "b"))
worn("drone_pack", DARK, box([4.4, -1, 8], [11.6, 7, 10], "a"), box([4.1, 5.4, 7.9], [11.9, 6.4, 10.2], "b"), disc(8, 2.6, 5, 9.9, 10.5, "b"), disc(8, 2.6, 3.6, 10.2, 10.8, "d"), disc(8, 2.6, 1.6, 10.5, 11.1, "c"), box([4.6, 6.8, 8.6], [5, 12, 9], "b"), box([4.5, 11.8, 8.5], [5.1, 12.4, 9.1], "c"), box([9.6, 6.9, 8.4], [11.2, 7.6, 9.8], "c"))
worn("drone_body", DARK, box([6, 7, 5.6], [10, 9, 10.4], "a"), box([6.6, 8.9, 6.4], [9.4, 9.6, 9.6], "b"), disc(8, 8, 1.9, 5, 5.8, "d"), disc(8, 8, 1.2, 4.7, 5.4, "c"), turned(box([1.6, 7.7, 7.5], [14.4, 8.4, 8.5], "b"), "y", 45), turned(box([1.6, 7.72, 7.5], [14.4, 8.38, 8.5], "b"), "y", -45),
     *[box([x, 7.4, z], [x + 1.4, 9.4, z + 1.4], "a") for x in (2.3, 12.3) for z in (2.3, 12.3)], box([7.4, 5.8, 6.4], [8.6, 7.1, 7.6], "b"), box([7.7, 5.9, 4.8], [8.3, 6.5, 6.6], "d"), box([7.2, 7.4, 10.3], [8.8, 8.4, 10.7], "c"), texture="drone_pack")
worn("drone_rotor", DARK, box([5, 7.9, 7.65], [11, 8.1, 8.35], "d"), box([7.65, 7.88, 5], [8.35, 8.08, 11], "d"), box([7.6, 7.6, 7.6], [8.4, 8.4, 8.4], "c"), texture="drone_pack")
CONE = lambda y0, up: [e for i, r in enumerate((2.5, 2, 1.5, 1, .45)) for e in (box([8 - r, (y0 + i * 1.6) if up > 0 else y0 - (i + 1) * 1.6, 8 - r], [8 + r, (y0 + (i + 1) * 1.6) if up > 0 else y0 - i * 1.6, 8 + r], "d" if i % 2 else "b"),)]
worn("drill_gauntlet", STEEL, box([5.5, 6.4, 5.5], [10.5, 12.4, 10.5], "a"), box([5.2, 7, 5.2], [10.8, 7.8, 10.8], "b"), box([5.2, 11, 5.2], [10.8, 11.8, 10.8], "b"), box([6.4, 8.2, 4.6], [9.6, 10.8, 5.7], "b"), *[box([6.7 + i * .95, 8.6, 4.4], [7.2 + i * .95, 10.4, 4.8], "c") for i in range(3)], box([5.3, 4.8, 5.3], [10.7, 6.5, 10.7], "b"), *CONE(4.9, -1))
worn("drill_bit", STEEL, *[turned(b, "y", 22.5 * (i % 3 - 1)) for i, b in enumerate(CONE(6, 1))], *[box([8 - r - .3, 6.3 + i * 1.6, 7.6], [8 + r + .3, 7 + i * 1.6, 8.4], "c") for i, r in enumerate((2.5, 2, 1.5, 1))], texture="drill_gauntlet")
worn("sonic_cannon", DARK, box([5.6, 6, 5.6], [10.4, 12.2, 10.4], "a"), box([5.3, 11.2, 5.3], [10.7, 12.4, 10.7], "b"), box([5.2, 5, 2.6], [10.8, 11.4, 5.7], "a"), box([4.9, 4.6, 2.3], [11.1, 5.2, 6], "b"), box([5, 11, 2.4], [11, 11.6, 5.9], "b"), disc(8, 9.4, 2.9, 2.1, 2.9, "b"), disc(8, 9.4, 2, 1.9, 2.6, "d"), disc(8, 9.4, .9, 1.7, 2.4, "c"), disc(8, 6.5, 2.2, 2.1, 2.9, "b"), disc(8, 6.5, 1.3, 1.9, 2.6, "c"), *[box([x, 6.4, 3.4], [x + .4, 10.4, 4.8], "c") for x in (4.95, 10.65)])
worn("gravity_belt", DARK, box([3.6, 7, 5.6], [12.4, 9, 10.4], "a"), disc(8, 8, 4.8, 4.8, 5.8, "b"), disc(8, 8, 3.6, 4.6, 5.4, "d"), disc(8, 8, 1.8, 4.2, 5.2, "c"), *[box([x, y, 4.5], [x + .7, y + .7, 5], "c") for x, y in ((5.8, 9.4), (9.6, 5.9))], *[turned(box([x, 7.2, 6.6], [x + .7, 8.8, 9.4], "c"), "x", 22.5, (x, 8, 8)) for x in (3.1, 12.2)])
worn("arrow_launcher", (150, 110, 70), box([5.6, 6, 5.6], [10.4, 12, 10.4], "a"), *[box([5.35, y, 5.35], [10.65, y + .7, 10.65], "b") for y in (6.6, 11)], box([7.2, 3, 4.3], [8.8, 12.4, 5.7], "b"), turned(box([8, 4.2, 4.5], [13, 5, 5.3], "d"), "z", 22.5, (8, 4.6, 5)), turned(box([3, 4.2, 4.5], [8, 5, 5.3], "d"), "z", -22.5, (8, 4.6, 5)), box([3.6, 6.2, 4.8], [12.4, 6.4, 5], "c"), box([7.75, 1.6, 3.9], [8.25, 9.4, 4.4], "d"), box([7.5, .6, 3.7], [8.5, 1.9, 4.6], "c"))
worn("hoverboard", DARK, box([5.4, -9, 8.8], [10.6, 9.4, 9.8], "a"), box([5.9, 9.3, 8.8], [10.1, 10.6, 9.8], "a"), box([5.9, -10.2, 8.8], [10.1, -8.9, 9.8], "a"), box([7.4, -9.6, 9.6], [8.6, 10, 10], "b"), box([5.1, -7, 9.1], [5.5, 7.4, 9.6], "c"), box([10.5, -7, 9.1], [10.9, 7.4, 9.6], "c"), *[disc(8, y, 3, 9.6, 10.6, "d") for y in (-6, 6)], *[disc(8, y, 1.8, 10.3, 10.9, "c") for y in (-6, 6)], box([4.8, 1.6, 7.8], [11.2, 2.6, 10], "b"))
worn("hoverboard_deck", DARK, box([3.7, 7.4, -.6], [12.3, 8.3, 16.6], "a"), turned(box([4.3, 7.4, -3], [11.7, 8.3, -.5], "a"), "x", -22.5, (8, 7.9, -.6)), turned(box([4.3, 7.4, 16.5], [11.7, 8.3, 18.6], "a"), "x", 22.5, (8, 7.9, 16.6)), box([7.4, 8.2, -.4], [8.6, 8.45, 16.4], "b"), box([3.4, 7.6, 1], [3.8, 8.1, 15], "c"), box([12.2, 7.6, 1], [12.6, 8.1, 15], "c"), *[box([6.2, 6.3, z], [9.8, 7.5, z + 3.6], "d") for z in (1, 11.4)], *[box([6.8, 6, z], [9.2, 6.4, z + 2.4], "c") for z in (1.6, 12)], texture="hoverboard")
worn("medic_belt", DARK, box([3.6, 7, 5.6], [12.4, 9, 10.4], "a"), box([5.8, 6, 4.8], [10.2, 10, 5.8], "a"), box([7.4, 6.5, 4.5], [8.6, 9.5, 5], "b"), box([6.5, 7.4, 4.52], [9.5, 8.6, 5], "b"), *[e for x in (3.5, 11) for e in (box([x, 6.4, 5], [x + 1.5, 9.4, 6.6], "b"), box([x + .3, 6.8, 4.8], [x + 1.2, 8.8, 5.2], "c"))], *[box([x, 6.6, 7.4], [x + .7, 9.6, 9.4], "b") for x in (3, 12.3)])
worn("holo_projector", DARK, box([3.6, 7, 5.6], [12.4, 9, 10.4], "a"), box([5.6, 6.2, 4.6], [10.4, 9.8, 5.8], "b"), disc(8, 8, 3, 4.1, 5, "d"), disc(8, 8, 2.1, 3.7, 4.6, "c"), box([6, 9.6, 4.8], [10, 10.3, 5.6], "a"), *[e for x in (3.8, 10.8) for e in (disc(x + .7, 8, 1.8, 4.9, 6, "b"), disc(x + .7, 8, 1, 4.6, 5.2, "c"))])
worn("energy_whip", (120, 90, 60), box([5.6, 5.8, 5.6], [10.4, 12.2, 10.4], "a"), *[box([5.35, y, 5.35], [10.65, y + .6, 10.65], "b") for y in (6.2, 11.2)], disc(8, 8.8, 5, 4.2, 5.6, "b"), disc(8, 8.8, 4.2, 4, 4.8, "d"), *[disc(8, 8.8, r, 3.9 - i * .15, 4.4, c) for i, (r, c) in enumerate(((3.6, "c"), (2.6, "d"), (1.8, "c")))], box([7.5, 4.6, 4.4], [8.5, 6.6, 5.4], "b"), box([7.7, 3.6, 4.6], [8.3, 4.8, 5.2], "c"))
worn("venom_gauntlet", (60, 74, 54), box([5.6, 5.4, 5.6], [10.4, 9, 10.4], "b"), box([5.4, 9, 5.4], [10.6, 12.4, 10.6], "a"), *[box([x, 8.6, 4], [x + 1.7, 12, 5.6], "c") for x in (5.8, 8.5)], *[box([x - .15, y, 3.85], [x + 1.85, y + .6, 5.7], "a") for x in (5.8, 8.5) for y in (8.3, 11.7)], *[turned(box([x, 3, 4.6], [x + .8, 6.6, 5.5], "d"), "x", -22.5, (x, 6.4, 5)) for x in (6, 9.2)], *[box([x + .1, 6.4, 4.9], [x + .7, 8.4, 5.4], "c") for x in (6, 9.2)], box([5, 10, 7], [5.5, 11.4, 9], "c"), box([10.5, 10, 7], [11, 11.4, 9], "c"))

# ---- mechanical suits: what sticks out of the plating, for the right side, around the middle of each piece (the chest's around its light)
worn("mech_part_helmet", STEEL, disc(8, 8, .1, 7.9, 8.1, "d"), box([2.3, 6.4, 6.6], [3.1, 9.6, 9.8], "b"), box([12.9, 6.4, 6.6], [13.7, 9.6, 9.8], "b"), box([2, 7.2, 7.4], [2.5, 8.8, 9], "c"), box([13.5, 7.2, 7.4], [14, 8.8, 9], "c"), box([7.3, 12.6, 3.4], [8.7, 13.6, 11.6], "b"), box([7.6, 13.2, 5], [8.4, 14, 10.4], "a"))
PM = dict(texture="mech_part_helmet")
worn("mech_part_chest", STEEL, disc(8, 8, 4.2, 4.5, 5.5, "b"), disc(8, 8, 3.2, 4.3, 5.2, "d"), *[turned(box([x, 9.2, 4.6], [x + 2.6, 11.4, 5.4], "a"), "z", a, (x + 1.3, 10.3, 5)) for x, a in ((3.9, -22.5), (9.5, 22.5))], *[box([x, 3.4, 4.7], [x + 1.8, 4.4, 5.3], "b") for x in (4.6, 9.6)], *[box([x, 1.6, 4.7], [x + 1.8, 2.6, 5.3], "b") for x in (4.9, 9.3)], **PM)
worn("mech_part_light", STEEL, disc(8, 8, 2.4, 4.1, 5, "c"), **PM)
worn("mech_part_back", STEEL, box([7.3, 1.4, 10.5], [8.7, 11.4, 11.5], "b"), *[turned(e, "z", a, (8, 8, 11)) for x, a in ((4.1, 22.5), (9.7, -22.5)) for e in (box([x, 5, 10.5], [x + 2.2, 10.8, 11.9], "a"), box([x + .5, 4.6, 10.8], [x + 1.7, 5.2, 11.6], "c"))], box([7.6, 7.4, 11.3], [8.4, 9.4, 11.8], "c"), **PM)
worn("mech_part_shoulder", STEEL, box([6.6, 9.6, 4.7], [11.9, 12.6, 11.3], "a"), box([11.5, 8.4, 5.4], [12.6, 11.8, 10.6], "a"), box([6.4, 12.3, 5.4], [12.3, 13, 10.6], "b"), box([12.4, 9.4, 7], [12.9, 10.6, 9], "c"), **PM)
worn("mech_part_gauntlet", STEEL, box([4.8, 9.9, 4.8], [11.2, 10.9, 11.2], "b"), box([10.4, 5.8, 6.2], [11.9, 9.6, 9.8], "a"), box([11.6, 6.6, 7.4], [12.2, 9, 8.6], "c"), box([6.6, 4.1, 6.6], [9.4, 4.8, 9.4], "d"), box([7.1, 3.8, 7.1], [8.9, 4.4, 8.9], "c"), **PM)
worn("mech_part_boot", STEEL, box([4.8, 3.9, 4.6], [11.2, 5, 11.4], "b"), box([5.4, 4.8, 3.9], [10.6, 6.8, 5.4], "a"), box([4.8, 9.6, 4.8], [11.2, 10.6, 11.2], "b"), box([6.8, 3.5, 6.8], [9.2, 4.1, 9.2], "c"), box([7.2, 5.4, 11], [8.8, 9.2, 12.2], "a"), box([7.5, 4.9, 11.2], [8.5, 5.5, 12], "c"), **PM)
CASE = [box([2.4, 4, 6.7], [13.6, 11.6, 9.3], "a"), box([2.1, 7.4, 6.5], [13.9, 8.2, 9.5], "b"), *[box([x, y, 6.4], [x + 1.6, y + 1.6, 9.6], "b") for x in (2.1, 12.3) for y in (3.7, 10.3)], disc(8, 7.8, 3.2, 6, 6.8, "b"), disc(8, 7.8, 2.2, 5.8, 6.7, "c"), box([6, 11.5, 7.5], [6.7, 13.2, 8.5], "d"), box([9.3, 11.5, 7.5], [10, 13.2, 8.5], "d"), box([6, 12.8, 7.4], [10, 13.5, 8.6], "d")]
worn("mech_part_case", STEEL, *CASE, **PM)
BUST = [box([4, -2.6, 6], [12, 6, 10], "a"), disc(8, 2, 3.8, 5.3, 6.1, "b"), disc(8, 2, 2.4, 5, 6, "c"), box([1.8, 2.4, 5.6], [4.4, 6.6, 10.4], "b"), box([11.6, 2.4, 5.6], [14.2, 6.6, 10.4], "b")]
HEADP = [box([5, 6.6, 5], [11, 12.6, 11], "a"), box([5.6, 9.2, 4.7], [7.5, 10, 5.1], "c"), box([8.5, 9.2, 4.7], [10.4, 10, 5.1], "c"), box([5.8, 6.8, 4.6], [10.2, 8.6, 5.2], "b")]
worn("mech_sentry", STEEL, *BUST, *HEADP, box([4.6, -7, 6.4], [7.6, -2.8, 9.6], "a"), box([8.4, -7, 6.4], [11.4, -2.8, 9.6], "a"), **PM)
worn("mech_case", STEEL, *CASE, **PM)
def shift(els, x, y, z): return [e | {"from": [a + b for a, b in zip(e["from"], (x, y, z))], "to": [a + b for a, b in zip(e["to"], (x, y, z))]} for e in flat(els)]
def flat(els): return [e for x in els for e in (x if isinstance(x, list) else [x])]
worn("mech_parts", STEEL, *shift(HEADP, 0, 2.4, 0), box([4, -2, 6], [12, 4.6, 10], "a"), box([6.6, .6, 5.4], [9.4, 3.4, 6.2], "c"), box([-.4, 1.6, 6], [2.4, 6, 10], "b"), box([13.6, 1.6, 6], [16.4, 6, 10], "b"), box([4.2, -8, 6.4], [7.2, -3.8, 9.6], "a"), box([8.8, -8, 6.4], [11.8, -3.8, 9.6], "a"), **PM)
worn("mech_nano", STEEL, disc(8, 4, 8, 6.6, 8.4, "a"), disc(8, 4, 6, 6.1, 7.4, "b"), disc(8, 4, 4, 5.7, 7, "c"), *[box([x, y, 6.8], [x + 1.4, y + 1.4, 8.2], "a") for x, y in ((2, 9), (12.4, 8.2), (13, -.6), (2.6, -1.8), (.6, 3), (14.6, 4), (7.6, -3), (6.6, 10.4))], **PM)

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
    d.ellipse([1, 1, 14, 14], fill=shade(p, .9)); d.ellipse([2, 2, 13, 13], fill=s); d.ellipse([4, 4, 11, 11], fill=shade(p, 1.05)); d.ellipse([5, 5, 10, 10], fill=k(WHITE)); d.ellipse([6, 6, 9, 9], fill=g)
    d.arc([1, 1, 14, 14], 180, 270, fill=shade(p, 1.1))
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
def suit(d, p, s, g, k):
    d.polygon([(4, 2), (11, 2), (14, 5), (12, 8), (11, 7), (11, 14), (4, 14), (4, 7), (3, 8), (1, 5)], fill=shade(p, .95)); d.line([(4, 2), (1, 5)], fill=shade(p, 1.1))
    d.polygon([(5, 2), (10, 2), (8, 5), (7, 5)], fill=s); d.rectangle([4, 11, 11, 12], fill=s); d.rectangle([6, 6, 9, 9], fill=g); d.point([(6, 6), (9, 6), (6, 9), (9, 9)], fill=s); d.rectangle([7, 7, 8, 8], fill=k((255, 255, 255, 255)))
def goggles(d, p, s, g, k):
    d.rectangle([1, 7, 14, 9], fill=p); d.ellipse([2, 5, 7, 10], fill=s); d.ellipse([8, 5, 13, 10], fill=s); d.rectangle([4, 7, 5, 8], fill=g); d.rectangle([10, 7, 11, 8], fill=g); d.point([(3, 7), (4, 6), (9, 7), (10, 6)], fill=g)
    d.line([(1, 6), (0, 3)], fill=s); d.line([(14, 6), (15, 3)], fill=s)
def dynamo(d, p, s, g, k):
    d.rectangle([1, 6, 14, 10], fill=shade(p, .9)); d.ellipse([4, 4, 11, 12], fill=s); d.ellipse([5, 5, 10, 11], fill=k(DARK)); d.line([(8, 5), (6, 8)], fill=g); d.line([(6, 8), (9, 8)], fill=g); d.line([(9, 8), (7, 11)], fill=g); d.rectangle([2, 7, 2, 9], fill=g); d.rectangle([13, 7, 13, 9], fill=g)
def gauntlet(style):
    def f(d, p, s, g, k):
        d.rectangle([4, 5, 11, 9], fill=shade(p if style != "shock" else s, .95)); d.rectangle([3, 9, 12, 14], fill=p); d.rectangle([3, 9, 12, 9], fill=shade(p, 1.1)); d.rectangle([3, 14, 12, 14], fill=s)
        if style == "shock":
            d.rectangle([4, 1, 5, 10], fill=k(DARK)); d.rectangle([10, 1, 11, 10], fill=k(DARK)); d.rectangle([4, 1, 5, 2], fill=g); d.rectangle([10, 1, 11, 2], fill=g); d.line([(6, 2), (7, 3)], fill=g); d.line([(8, 1), (9, 2)], fill=g); d.rectangle([7, 8, 8, 12], fill=g)
        if style == "flame":
            d.polygon([(7, 0), (10, 4), (9, 7), (6, 7), (5, 4)], fill=g); d.rectangle([7, 4, 8, 6], fill=k((255, 246, 200))); d.line([(5, 11), (10, 11)], fill=g); d.line([(5, 13), (10, 13)], fill=g)
        if style == "tide":
            d.rectangle([6, 2, 9, 6], fill=s); d.rectangle([7, 1, 8, 2], fill=g); d.rectangle([4, 7, 4, 12], fill=g); d.rectangle([11, 7, 11, 12], fill=g); d.line([(6, 11), (7, 10)], fill=s); d.line([(8, 10), (9, 11)], fill=s)
        if style == "moon":
            d.rectangle([4, 5, 11, 13], fill=s); d.ellipse([4, 3, 11, 11], fill=g); d.ellipse([7, 3, 12, 9], fill=s)
        if style == "barrier":
            d.polygon([(5, 2), (10, 2), (13, 6), (10, 10), (5, 10), (2, 6)], fill=s); d.polygon([(6, 3), (9, 3), (11, 6), (9, 9), (6, 9), (4, 6)], fill=g); d.rectangle([7, 5, 8, 7], fill=k((255, 255, 255)))
        if style == "nebula":
            d.line([(2, 7), (13, 4)], fill=s); d.ellipse([5, 2, 10, 8], fill=g); d.rectangle([7, 4, 8, 5], fill=k((255, 255, 255))); d.point([(5, 12), (8, 11), (10, 12)], fill=g)
    return f
def emask(d, p, s, g, k):
    d.polygon([(2, 3), (13, 3), (13, 10), (10, 14), (5, 14), (2, 10)], fill=shade(p, 1)); d.rectangle([3, 5, 6, 6], fill=g); d.rectangle([9, 5, 12, 6], fill=g); d.rectangle([4, 9, 11, 12], fill=s)
    for x in (5, 7, 9): d.line([(x, 9), (x, 12)], fill=g)
    d.line([(2, 3), (1, 0)], fill=s); d.line([(13, 3), (14, 0)], fill=s)
def wings(d, p, s, g, k):
    for m in (lambda x: x, lambda x: 15 - x):
        d.polygon([(m(7), 5), (m(1), 1), (m(0), 5), (m(2), 8), (m(1), 11), (m(4), 11), (m(4), 14), (m(7), 11)], fill=p); d.line([(m(6), 6), (m(1), 3)], fill=s); d.line([(m(6), 8), (m(2), 9)], fill=s); d.line([(m(6), 6), (m(2), 5)], fill=g); d.line([(m(6), 10), (m(5), 12)], fill=g)
def tmask(d, p, s, g, k):
    d.rectangle([2, 4, 13, 11], fill=p); d.rectangle([3, 5, 12, 10], fill=s); d.rectangle([4, 6, 11, 9], fill=g); d.point([(5, 7), (6, 6)], fill=k((255, 255, 255)))
    for y in (5, 7, 9): d.line([(0, y + 1), (1, y)], fill=s); d.line([(14, y), (15, y + 1)], fill=s)
    d.rectangle([7, 2, 8, 4], fill=s)
def cbelt(d, p, s, g, k):
    d.rectangle([1, 6, 14, 9], fill=p); d.rectangle([5, 5, 10, 10], fill=s); d.line([(6, 7), (7, 6)], fill=g); d.line([(7, 6), (9, 7)], fill=g); d.line([(6, 9), (9, 9)], fill=g)
    for x in (1, 12): d.rectangle([x, 5, x + 2, 11], fill=s); d.rectangle([x, 12, x + 2, 13], fill=g)
def hood(d, p, s, g, k):
    d.polygon([(7, 0), (12, 3), (14, 9), (13, 14), (2, 14), (1, 9), (3, 3)], fill=p); d.ellipse([4, 4, 11, 14], fill=k((16, 14, 22))); d.arc([3, 3, 12, 15], 180, 360, fill=s); d.rectangle([5, 9, 6, 9], fill=g); d.rectangle([9, 9, 10, 9], fill=g); d.point((7, 2), fill=g); d.point((8, 2), fill=g)
def cape(star):
    def f(d, p, s, g, k):
        d.polygon([(4, 2), (11, 2), (14, 14), (1, 14)], fill=p); d.rectangle([3, 1, 12, 3], fill=s)
        if star: d.line([(1, 14), (14, 14)], fill=s); d.point([(5, 6), (10, 7), (7, 9), (4, 11), (11, 12), (8, 12)], fill=g); d.rectangle([7, 1, 8, 2], fill=g)
        else:
            d.point([(3, 14), (6, 14), (7, 14), (10, 14), (13, 14), (6, 13), (10, 13)], fill=(0, 0, 0, 0)); d.ellipse([5, 5, 10, 11], fill=g); d.ellipse([7, 5, 11, 10], fill=p)
    return f
def helm(d, p, s, g, k):
    d.polygon([(4, 1), (11, 1), (14, 4), (14, 14), (10, 14), (9, 11), (6, 11), (5, 14), (1, 14), (1, 4)], fill=p); d.rectangle([7, 0, 8, 4], fill=s); d.rectangle([1, 5, 14, 5], fill=s); d.rectangle([3, 7, 12, 8], fill=g); d.rectangle([1, 7, 2, 10], fill=s); d.rectangle([13, 7, 14, 10], fill=s)
def pack(d, p, s, g, k):
    d.rectangle([5, 2, 10, 11], fill=p); d.rectangle([6, 4, 9, 8], fill=s); d.rectangle([7, 5, 8, 7], fill=g)
    for x in (1, 11): d.rectangle([x, 3, x + 3, 11], fill=shade(p, .9)); d.rectangle([x, 2, x + 3, 3], fill=s); d.rectangle([x + 1, 12, x + 2, 12], fill=k(DARK)); d.rectangle([x + 1, 13, x + 2, 14], fill=g)
def circlet(d, p, s, g, k):
    d.arc([0, 4, 15, 14], 0, 360, fill=p); d.arc([0, 5, 15, 15], 20, 160, fill=p); d.polygon([(7, 1), (8, 1), (9, 5), (13, 6), (9, 8), (8, 12), (7, 12), (6, 8), (2, 6), (6, 5)], fill=p); d.rectangle([6, 5, 9, 8], fill=g); d.point([(1, 10), (14, 10)], fill=s)
def umbral(d, p, s, g, k):
    d.rectangle([4, 5, 11, 9], fill=p); d.polygon([(3, 9), (12, 9), (13, 14), (2, 14)], fill=p)
    for x, y in ((4, 2), (6, 1), (8, 1), (10, 2)): d.rectangle([x, y, x + 1, 5], fill=shade(p, 1.1)); d.point((x, y), fill=g)
    d.line([(3, 10), (12, 10)], fill=s); d.ellipse([5, 9, 10, 14], fill=s); d.ellipse([6, 10, 9, 13], fill=k((6, 4, 10))); d.line([(2, 14), (3, 12)], fill=s); d.line([(13, 14), (12, 12)], fill=s)
def more(style):
    def f(d, p, s, g, k):
        d.rectangle([4, 5, 11, 9], fill=shade(p, .95)); d.rectangle([3, 9, 12, 14], fill=p); d.rectangle([3, 9, 12, 9], fill=s); d.rectangle([3, 14, 12, 14], fill=s)
        if style == "frost":
            for x, y in ((4, 2), (7, 0), (10, 3)): d.polygon([(x, 8), (x + 1, y), (x + 2, 8)], fill=g)
            d.line([(7, 10), (8, 13)], fill=g); d.line([(5, 12), (10, 11)], fill=g)
        if style == "photon": d.rectangle([6, 5, 9, 12], fill=s); d.rectangle([7, 0, 8, 6], fill=g); d.rectangle([7, 1, 7, 6], fill=k((255, 255, 255))); d.rectangle([7, 8, 8, 11], fill=g)
        if style == "rift": d.ellipse([2, 1, 13, 12], fill=g); d.ellipse([4, 3, 11, 10], fill=k((26, 14, 10))); d.arc([5, 4, 10, 9], 20, 250, fill=g); d.ellipse([2, 1, 13, 12], outline=s)
        if style == "chrono": d.ellipse([3, 2, 12, 11], fill=p); d.ellipse([4, 3, 11, 10], fill=k((22, 30, 28))); d.line([(7, 6), (7, 4)], fill=g); d.line([(7, 7), (9, 7)], fill=g); d.point([(7, 3), (7, 10), (4, 6), (11, 6)], fill=p)
    return f
def jets(d, p, s, g, k):
    d.rectangle([6, 4, 9, 10], fill=s); d.rectangle([7, 5, 8, 8], fill=g)
    for x in (1, 10): d.rectangle([x, 3, x + 4, 11], fill=p); d.rectangle([x + 1, 1, x + 3, 3], fill=p); d.rectangle([x, 7, x + 4, 7], fill=s); d.rectangle([x + 1, 12, x + 3, 12], fill=k(DARK)); d.polygon([(x + 1, 13), (x + 3, 13), (x + 2, 15)], fill=g)
def rack(d, p, s, g, k):
    d.rectangle([5, 6, 10, 14], fill=p); d.rectangle([6, 8, 9, 12], fill=s); d.rectangle([7, 9, 8, 10], fill=g)
    for x in (0, 10): d.rectangle([x, 3, x + 5, 9], fill=p); d.rectangle([x, 8, x + 5, 8], fill=s); [d.rectangle([x + 1 + i * 2, 1, x + 1 + i * 2, 4], fill=g) for i in (0, 1)]; d.rectangle([x + 1, 3, x + 4, 3], fill=k(DARK))
def marms(d, p, s, g, k):
    d.rectangle([5, 5, 10, 12], fill=p); d.ellipse([6, 7, 9, 10], fill=g)
    for a in ([(5, 6), (2, 7), (1, 3)], [(10, 6), (13, 7), (14, 3)], [(5, 11), (2, 10), (1, 13)], [(10, 11), (13, 10), (14, 13)]): d.line(a, fill=s, width=2)
    d.point([(0, 1), (2, 1), (13, 1), (15, 1), (0, 15), (2, 15), (13, 15), (15, 15), (0, 2), (2, 2), (13, 2), (15, 2), (0, 14), (2, 14), (13, 14), (15, 14)], fill=p)
def scape(d, p, s, g, k):
    d.polygon([(4, 2), (11, 2), (14, 14), (1, 14)], fill=p); d.rectangle([3, 1, 12, 3], fill=s); d.line([(4, 5), (8, 5)], fill=s); d.line([(3, 12), (6, 12)], fill=s); d.line([(1, 14), (14, 14)], fill=s); d.line([(9, 5), (6, 9)], fill=g); d.line([(6, 9), (9, 9)], fill=g); d.line([(9, 9), (6, 13)], fill=g)
def visor(d, p, s, g, k):
    d.rectangle([1, 5, 14, 10], fill=s); d.rectangle([2, 6, 13, 9], fill=g); d.rectangle([3, 7, 7, 7], fill=k((255, 255, 255))); d.rectangle([0, 6, 1, 9], fill=p); d.rectangle([14, 6, 15, 9], fill=p); d.rectangle([2, 4, 13, 4], fill=p)
def heroes(style):
    def f(d, p, s, g, k):
        if style == "spirit":
            d.rectangle([4, 7, 11, 13], fill=s); d.rectangle([3, 6, 12, 7], fill=p); d.rectangle([3, 13, 12, 14], fill=p); d.ellipse([4, 0, 11, 7], fill=g); d.ellipse([6, 2, 9, 5], fill=k((255, 255, 255))); d.rectangle([6, 9, 9, 11], fill=g)
        if style == "elastic":
            for i in range(5): d.rectangle([4, 14 - i, 11, 14 - i], fill=p if i % 2 else s)
            d.rectangle([3, 2, 12, 9], fill=p); d.rectangle([3, 1, 11, 2], fill=p); d.point([(5, 1), (8, 1)], fill=k((0, 0, 0, 0)) if False else s); d.rectangle([12, 4, 13, 7], fill=p); d.rectangle([6, 4, 9, 7], fill=g)
        if style == "claws":
            d.rectangle([3, 9, 12, 14], fill=p); d.rectangle([3, 9, 12, 10], fill=s); d.rectangle([3, 14, 12, 14], fill=s)
            for x in (3, 7, 11): d.line([(x, 8), (x, 3)], fill=g); d.line([(x + 1, 8), (x + 1, 4)], fill=shade(g, .8)); d.point((x - 1, 1), fill=g); d.point((x - 1, 2), fill=g)
        if style == "ninja":
            d.rectangle([4, 4, 11, 14], fill=p); [d.rectangle([4, y, 11, y], fill=s) for y in (4, 9, 14)]; d.polygon([(8, 1), (9, 5), (13, 6), (9, 7), (8, 11), (7, 7), (3, 6), (7, 5)], fill=g); d.point((8, 6), fill=k(DARK))
        if style == "ring":
            d.ellipse([3, 6, 12, 15], fill=p); d.ellipse([5, 8, 10, 13], fill=k((0, 0, 0, 255))); d.arc([3, 6, 12, 15], 0, 360, fill=s); d.ellipse([4, 1, 11, 8], fill=s); d.ellipse([5, 2, 10, 7], fill=g); d.rectangle([7, 3, 8, 4], fill=k((255, 255, 255)))
        if style == "grapple":
            d.rectangle([3, 8, 12, 14], fill=p); d.rectangle([5, 5, 10, 12], fill=s); d.line([(7, 5), (7, 1)], fill=g); d.line([(8, 5), (8, 1)], fill=g); d.line([(4, 3), (6, 1)], fill=g); d.line([(9, 1), (11, 3)], fill=g); d.ellipse([6, 7, 9, 10], fill=g)
    return f
def tech(style):
    def f(d, p, s, g, k):
        w = k((255, 255, 255))
        if style in ("drill", "sonic", "arrow", "whip", "venom"): d.rectangle([4, 8, 11, 14], fill=p); d.rectangle([4, 14, 11, 14], fill=s)
        if style == "tactical": d.rectangle([1, 4, 14, 10], fill=p); d.rectangle([2, 6, 13, 9], fill=g); d.rectangle([4, 7, 5, 8], fill=w); d.line([(8, 7), (11, 7)], fill=w); d.rectangle([13, 1, 13, 5], fill=s); d.point((13, 0), fill=g); d.rectangle([12, 5, 15, 9], fill=s)
        if style == "watch": d.rectangle([5, 0, 10, 15], fill=p); d.ellipse([2, 2, 13, 13], fill=s); d.ellipse([3, 3, 12, 12], fill=k((16, 28, 38))); d.arc([4, 4, 11, 11], 0, 360, fill=g); d.line([(7, 8), (10, 5)], fill=g); d.point([(6, 6), (9, 9)], fill=w)
        if style == "drone":
            d.line([(3, 4), (12, 11)], fill=s, width=2); d.line([(12, 4), (3, 11)], fill=s, width=2); d.rectangle([5, 5, 10, 10], fill=p); d.rectangle([7, 7, 8, 8], fill=g)
            for x in (0, 10): [d.rectangle([x, y, x + 5, y], fill=k((150, 160, 172))) for y in (3, 12)]
        if style == "drill": d.polygon([(3, 8), (12, 8), (8, 0), (7, 0)], fill=s); d.line([(4, 6), (10, 4)], fill=g); d.line([(6, 3), (9, 2)], fill=g); d.rectangle([3, 8, 12, 9], fill=shade(p, .8)); d.rectangle([6, 11, 9, 12], fill=g)
        if style == "sonic": d.rectangle([3, 1, 12, 11], fill=p); d.rectangle([3, 1, 12, 1], fill=s); d.ellipse([4, 2, 11, 9], fill=s); d.ellipse([5, 3, 10, 8], fill=k((18, 16, 26))); d.rectangle([7, 5, 8, 6], fill=g); d.rectangle([4, 10, 11, 10], fill=g)
        if style == "gravity": d.rectangle([1, 7, 14, 10], fill=p); d.ellipse([3, 3, 12, 12], fill=s); d.ellipse([4, 4, 11, 11], fill=k((14, 10, 24))); d.ellipse([6, 6, 9, 9], fill=g); d.point([(5, 9), (10, 5)], fill=g)
        if style == "arrow": d.arc([1, 1, 14, 12], 180, 360, fill=s, width=2); d.line([(2, 7), (13, 7)], fill=g); d.line([(7, 2), (7, 11)], fill=k((170, 130, 84))); d.line([(8, 2), (8, 11)], fill=k((140, 104, 64))); d.polygon([(7, 0), (8, 0), (10, 3), (5, 3)], fill=g)
        if style == "board": d.line([(3, 12), (12, 3)], fill=p, width=5); d.line([(3, 12), (12, 3)], fill=s); d.line([(1, 10), (9, 2)], fill=g); d.line([(6, 14), (14, 6)], fill=g)
        if style == "medic": d.rectangle([1, 6, 14, 10], fill=s); d.rectangle([4, 3, 11, 13], fill=p); d.rectangle([7, 5, 8, 11], fill=s); d.rectangle([5, 7, 10, 9], fill=s); d.rectangle([1, 7, 2, 9], fill=g); d.rectangle([13, 7, 14, 9], fill=g)
        if style == "projector": d.polygon([(2, 0), (13, 0), (9, 8), (6, 8)], fill=g); d.rectangle([7, 1, 8, 2], fill=w); d.rectangle([6, 3, 9, 5], fill=w); d.rectangle([1, 9, 14, 13], fill=p); d.rectangle([5, 8, 10, 14], fill=s); d.rectangle([6, 9, 9, 11], fill=g); d.rectangle([2, 10, 3, 11], fill=g); d.rectangle([12, 10, 13, 11], fill=g)
        if style == "whip": d.ellipse([4, 8, 11, 15], fill=s); d.ellipse([6, 10, 9, 13], fill=g); d.line([(8, 9), (12, 6), (9, 4), (4, 5), (3, 2), (8, 1), (13, 2)], fill=g, width=1); d.line([(8, 8), (11, 6), (9, 5)], fill=g)
        if style == "venom": d.rectangle([4, 7, 11, 14], fill=p); [(d.rectangle([x, 8, x + 2, 12], fill=g), d.point((x, 9), fill=w), d.line([(x, 1), (x, 6)], fill=k((230, 236, 220))), d.line([(x + 1, 3), (x + 1, 6)], fill=k((190, 200, 180)))) for x in (5, 9)]; d.rectangle([4, 6, 12, 7], fill=s)
    return f
SETS = dict(tactical_visor=tech("tactical"), holo_watch=tech("watch"), drone_pack=tech("drone"), drill_gauntlet=tech("drill"), sonic_cannon=tech("sonic"), gravity_belt=tech("gravity"), arrow_launcher=tech("arrow"), hoverboard=tech("board"), medic_belt=tech("medic"), holo_projector=tech("projector"), energy_whip=tech("whip"), venom_gauntlet=tech("venom"),
            laser_visor=visor, spirit_gauntlet=heroes("spirit"), elastic_gauntlet=heroes("elastic"), beast_claws=heroes("claws"), ninja_bracer=heroes("ninja"), light_ring=heroes("ring"), grapple_launcher=heroes("grapple"), frost_gauntlet=more("frost"), photon_bracer=more("photon"), rift_bracer=more("rift"), chrono_gauntlet=more("chrono"), jet_pack=jets, missile_rack=rack, helper_arms=marms, storm_cape=scape, umbral_gauntlet=umbral, volt_goggles=goggles, dynamo_belt=dynamo, shock_gauntlet=gauntlet("shock"), ember_mask=emask, blaze_wings=wings, flame_gauntlet=gauntlet("flame"), tide_mask=tmask, current_belt=cbelt, tide_gauntlet=gauntlet("tide"),
            dusk_hood=hood, shadow_cape=cape(False), moon_launcher=gauntlet("moon"), bulwark_helm=helm, jump_pack=pack, barrier_gauntlet=gauntlet("barrier"), star_circlet=circlet, comet_mantle=cape(True), nebula_glove=gauntlet("nebula"))
for n, f in SETS.items(): icon(n, f)
moon = Image.new("RGBA", (16, 16)); d = ImageDraw.Draw(moon)
d.ellipse([1, 1, 14, 14], fill=(226, 214, 160, 255)); d.ellipse([5, 0, 16, 11], fill=(0, 0, 0, 0)); d.arc([1, 1, 14, 14], 60, 210, fill=(255, 248, 214, 255)); moon.save(path(f"{A}/textures/item/moon_disc.png"))
mi = Image.new("RGBA", (16, 16)); d = ImageDraw.Draw(mi)
d.line([(4, 11), (11, 4)], fill=(200, 206, 214, 255), width=4); d.polygon([(10, 2), (14, 1), (13, 5)], fill=(230, 80, 60, 255)); d.polygon([(2, 9), (5, 9), (6, 12), (6, 14), (3, 12)], fill=(90, 96, 108, 255)); mi.save(path(f"{A}/textures/item/missile.png"))
def small(name, fn):
    im = Image.new("RGBA", (16, 16)); fn(ImageDraw.Draw(im)); im.save(path(f"{A}/textures/item/{name}.png")); js(f"{A}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"herovr:item/{name}"}})
small("spirit_orb", lambda d: (d.ellipse([3, 3, 12, 12], fill=(120, 200, 255, 255)), d.ellipse([5, 5, 10, 10], fill=(255, 255, 255, 255))))
small("throwing_star", lambda d: (d.polygon([(8, 0), (9, 6), (15, 7), (9, 9), (8, 15), (6, 9), (0, 8), (6, 6)], fill=(200, 210, 220, 255)), d.line([(8, 1), (7, 7)], fill=(250, 252, 255, 255)), d.rectangle([7, 7, 8, 8], fill=(40, 44, 54, 255))))
small("sticky_bomb", lambda d: (d.ellipse([3, 4, 12, 13], fill=(58, 62, 72, 255)), d.ellipse([4, 5, 8, 9], fill=(96, 102, 116, 255)), d.rectangle([6, 1, 9, 4], fill=(230, 160, 60, 255)), d.ellipse([6, 7, 9, 10], fill=(255, 70, 50, 255))))
js(f"{A}/models/item/missile.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "herovr:item/missile"}})
js(f"{A}/blockstates/frost.json", {"variants": {"": {"model": "herovr:block/frost"}}})
js(f"{A}/models/block/frost.json", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent", "textures": {"all": "minecraft:block/ice"}})
js(f"{A}/models/item/moon_disc.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "herovr:item/moon_disc"}})
def mech(style):
    def f(d, p, s, g, k):
        w, dk = k((255, 255, 255)), k(DARK)
        if style == "sentry":
            d.rectangle([5, 0, 10, 5], fill=p); d.rectangle([5, 2, 6, 3], fill=g); d.rectangle([9, 2, 10, 3], fill=g); d.rectangle([7, 0, 8, 1], fill=s); d.rectangle([4, 6, 11, 11], fill=p); d.rectangle([1, 6, 3, 8], fill=s); d.rectangle([12, 6, 14, 8], fill=s); d.rectangle([1, 9, 2, 12], fill=p); d.rectangle([13, 9, 14, 12], fill=p); d.rectangle([7, 7, 8, 8], fill=g); d.rectangle([4, 11, 11, 11], fill=s); d.rectangle([4, 12, 6, 15], fill=p); d.rectangle([9, 12, 11, 15], fill=p); d.rectangle([4, 15, 6, 15], fill=g); d.rectangle([9, 15, 11, 15], fill=g)
        if style == "case":
            d.rectangle([5, 1, 10, 4], fill=dk); d.rectangle([6, 2, 9, 4], fill=(0, 0, 0, 0)); d.rectangle([1, 4, 14, 14], fill=p); d.rectangle([1, 8, 14, 9], fill=s); [d.rectangle([x, y, x + 1, y + 1], fill=s) for x in (1, 13) for y in (4, 13)]; d.ellipse([5, 6, 10, 11], fill=s); d.rectangle([7, 7, 8, 10], fill=g); d.rectangle([6, 8, 9, 9], fill=g)
        if style == "parts":
            d.rectangle([5, 0, 10, 4], fill=p); d.rectangle([6, 2, 6, 2], fill=g); d.rectangle([9, 2, 9, 2], fill=g); d.rectangle([5, 6, 10, 10], fill=p); d.rectangle([7, 7, 8, 8], fill=g); d.rectangle([0, 5, 2, 9], fill=s); d.rectangle([13, 5, 15, 9], fill=s); d.rectangle([2, 12, 5, 15], fill=p); d.rectangle([10, 12, 13, 15], fill=p); d.line([(2, 12), (5, 12)], fill=s); d.line([(10, 12), (13, 12)], fill=s); d.line([(1, 1), (3, 3)], fill=g); d.line([(14, 1), (12, 3)], fill=g); d.line([(7, 13), (7, 15)], fill=g); d.line([(1, 11), (1, 12)], fill=g)
        if style == "nano":
            d.ellipse([3, 3, 12, 12], fill=p); d.ellipse([4, 4, 11, 11], fill=s); d.ellipse([5, 5, 10, 10], fill=dk); d.ellipse([6, 6, 9, 9], fill=g); d.rectangle([7, 7, 8, 8], fill=w)
            for x, y, c in ((1, 2, p), (2, 0, g), (13, 1, p), (15, 3, s), (14, 12, p), (12, 14, g), (1, 13, s), (3, 15, p), (0, 7, p), (15, 8, g), (8, 0, p), (7, 15, s), (13, 4, g), (2, 11, g)): d.point((x, y), fill=c)
    return f
for q in ("sentry", "case", "parts", "nano"): icon("mech_" + q, mech(q))
for n, f in dict(super_suit=suit, web_shooter=web_shooter, repulsor_gauntlet=repulsor, ricochet_shield=shield, levitation_cloak=cloak, sense_mask=mask, size_belt=belt,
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
def g_suit(d):
    d.polygon([(40, 14), (88, 14), (118, 40), (102, 62), (92, 54), (92, 118), (36, 118), (36, 54), (26, 62), (10, 40)], fill=W); d.polygon([(48, 14), (80, 14), (64, 36)], fill=(90, 100, 112, 255))
    dot(d, 64, 66, 17, C); dot(d, 64, 66, 8, W); d.rectangle([36, 98, 92, 107], fill=(90, 100, 112, 255))
def g_beamc(d): d.polygon([(10, 26), (50, 14), (50, 114), (10, 102)], fill=W); d.polygon([(46, 48), (124, 30), (124, 98), (46, 80)], fill=(127, 233, 255, 150)); d.polygon([(46, 56), (124, 46), (124, 82), (46, 72)], fill=W); dot(d, 46, 64, 17, C); dot(d, 46, 64, 8, W)
def g_plate(d): d.rounded_rectangle([30, 50, 98, 118], 18, fill=(90, 100, 112, 255)); d.polygon([(26, 44), (38, 12), (90, 12), (102, 44), (86, 54), (42, 54)], fill=W); d.line([(46, 32), (58, 36)], fill=C, width=9); d.line([(82, 32), (70, 36)], fill=C, width=9); dot(d, 50, 78, 6, W); dot(d, 78, 78, 6, W); d.arc([48, 80, 80, 104], 20, 160, fill=W, width=6)
Y, F, B, V, S = (255, 226, 70, 255), (255, 120, 40, 255), (90, 190, 255, 255), (180, 130, 255, 255), (90, 100, 112, 255)
def bolt(d, x, y, k, col): d.polygon([(x + a * k, y + b * k) for a, b in ((10, -50), (-26, 8), (-4, 8), (-12, 50), (28, -12), (4, -12), (24, -50))], fill=col)
def flame(d, x, y, k, a=F, b=O):
    for c, m in ((a, 1), (b, .62)): d.polygon([(x + p * k * m, y + (q - 20) * k * m + 20 * k) for p, q in ((0, -58), (16, -26), (24, -34), (34, 4), (24, 34), (0, 44), (-24, 34), (-34, 4), (-22, -18), (-12, -8))], fill=c)
def waves(d, y, col, w=10): d.line([(8 + i * 4, y + 9 * math.sin(i / 28 * math.pi * 4)) for i in range(29)], fill=col, width=w, joint="curve")
def moon_shape(d, x, y, r, col):
    pts = [(x + r * math.cos(t), y + r * math.sin(t)) for t in [math.radians(a) for a in range(50, 311, 8)]]
    d.polygon(pts + [(x + r * .35 + r * .75 * math.cos(t), y + r * .78 * math.sin(t)) for t in [math.radians(a) for a in range(285, 74, -8)]], fill=col)
def spark(d, x, y, r, col): d.polygon([(x + (r if i % 2 == 0 else r * .32) * math.cos(i * math.pi / 4 - math.pi / 2), y + (r if i % 2 == 0 else r * .32) * math.sin(i * math.pi / 4 - math.pi / 2)) for i in range(8)], fill=col)
def hexa(d, x, y, r, col, w=8): d.line([(x + r * math.cos(i * math.pi / 3), y + r * math.sin(i * math.pi / 3)) for i in range(8)], fill=col, width=w, joint="curve")
def g_chain(d):
    bolt(d, 34, 58, .95, Y); d.line([(56, 50), (74, 66), (82, 46), (100, 58)], fill=W, width=7); dot(d, 106, 58, 11, W); d.line([(74, 66), (86, 92)], fill=W, width=7); dot(d, 90, 100, 11, W)
def g_vdash(d):
    for i, y in enumerate((36, 64, 92)): d.line([(6 + 12 * (i % 2), y), (52, y)], fill=W, width=8)
    bolt(d, 84, 64, 1.05, Y)
def g_speed(d):
    dot(d, 82, 24, 13, W); d.line([(74, 42), (56, 76)], fill=W, width=17); d.line([(56, 76), (84, 88), (78, 116)], fill=W, width=12, joint="curve"); d.line([(56, 76), (40, 98), (16, 98)], fill=W, width=12, joint="curve"); d.line([(72, 48), (100, 62)], fill=W, width=10); d.line([(70, 48), (44, 48)], fill=W, width=10)
    for y in (30, 64, 80): d.line([(4, y), (30, y)], fill=Y, width=7)
def g_overclock(d):
    ring(d, 64, 68, 44, W, 10); d.line([(64, 68), (64, 40)], fill=Y, width=9); d.line([(64, 68), (84, 78)], fill=Y, width=9); d.rectangle([54, 8, 74, 20], fill=W); dot(d, 64, 68, 7, W)
def g_stream(d):
    d.polygon([(30, 56), (96, 24), (122, 44), (110, 64), (122, 84), (96, 104), (30, 72)], fill=F); d.polygon([(30, 60), (84, 46), (98, 64), (84, 82), (30, 68)], fill=O); d.rounded_rectangle([6, 48, 34, 80], 7, fill=W)
def g_nova(d):
    for i in range(8):
        t = i * math.pi / 4; d.polygon([(64 + 58 * math.cos(t), 64 + 58 * math.sin(t))] + [(64 + 30 * math.cos(t + s), 64 + 30 * math.sin(t + s)) for s in (.38, -.38)], fill=F)
    dot(d, 64, 64, 30, O); dot(d, 64, 64, 15, W)
def g_glide(d):
    for s in (1, -1):
        for x, y in ((58, 22), (56, 52), (42, 78)): d.polygon([(64 + s * 6, 56), (64 + s * x, y), (64 + s * (x - 10), y + 22), (64 + s * 8, 84)], fill=F if y != 52 else O)
    d.rounded_rectangle([55, 46, 73, 104], 8, fill=W)
def g_aura(d):
    flame(d, 64, 62, 1.25); dot(d, 64, 58, 11, W); d.rounded_rectangle([50, 72, 78, 106], 9, fill=W)
def g_jet(d):
    d.rounded_rectangle([6, 50, 40, 78], 6, fill=W)
    for y, e in ((48, 22), (64, 64), (80, 106)): d.line([(44, 64 + (y - 64) * .5), (90, y), (118, e)], fill=B, width=10, joint="curve")
    d.line([(46, 64), (106, 64)], fill=W, width=6)
def g_wave(d):
    d.polygon([(6, 108), (20, 66), (48, 32), (86, 22), (114, 42), (116, 62), (98, 52), (80, 56), (78, 76), (96, 96), (122, 108)], fill=B); d.arc([26, 28, 116, 118], 180, 300, fill=W, width=9); waves(d, 114, W, 8)
def g_torrent(d):
    waves(d, 98, B); waves(d, 116, B, 8); d.polygon([(26, 70), (74, 34), (104, 26), (96, 54), (58, 84)], fill=W); d.polygon([(26, 70), (4, 62), (16, 84), (12, 100)], fill=W); arrow(d, (88, 16), (108, 8), C, 6, 14)
def g_sonar(d):
    dot(d, 64, 64, 12, W)
    for i, r2 in enumerate((28, 44, 60)): d.arc([64 - r2, 64 - r2, 64 + r2, 64 + r2], -50, 50, fill=C, width=9); d.arc([64 - r2, 64 - r2, 64 + r2, 64 + r2], 130, 230, fill=C, width=9)
def g_disc(d):
    moon_shape(d, 76, 64, 44, (240, 228, 176, 255))
    for y in (40, 64, 88): d.line([(4, y), (24, y)], fill=V, width=8)
def g_smoke(d):
    for x, y, q in ((38, 74, 26), (66, 52, 30), (94, 76, 26), (64, 88, 24)): dot(d, x, y, q, (150, 150, 168, 255))
    for x, y, q in ((38, 74, 15), (66, 52, 18), (94, 76, 15)): dot(d, x, y, q, (190, 190, 206, 255))
    dot(d, 102, 26, 11, S); d.line([(108, 18), (118, 8)], fill=O, width=7)
def person(d, x, col): dot(d, x, 36, 14, col); d.rounded_rectangle([x - 15, 54, x + 15, 110], 10, fill=col)
def g_step(d):
    person(d, 30, (120, 90, 180, 130)); person(d, 98, W); arrow(d, (50, 72), (68, 72), V, 9, 18)
def g_vanish(d):
    dot(d, 64, 36, 20, W); d.rounded_rectangle([42, 62, 86, 116], 14, fill=W)
    for y in range(8, 124, 18): d.line([(20, y + 24), (108, y - 6)], fill=(0, 0, 0, 0), width=7)
    ring(d, 64, 64, 58, V, 7)
def g_barrier(d):
    for x, y in ((64, 64), (64, 24), (64, 104), (30, 44), (98, 44), (30, 84), (98, 84)): hexa(d, x, y, 21, G if (x, y) != (64, 64) else W, 7)
def g_fissure(d):
    d.line([(4, 84), (40, 84)], fill=W, width=9); d.line([(88, 84), (124, 84)], fill=W, width=9); d.polygon([(40, 80), (54, 104), (60, 92), (72, 120), (76, 98), (90, 80), (74, 88), (64, 78), (54, 90)], fill=O)
    for x, y, q in ((38, 48, 9), (64, 24, 12), (92, 46, 9)): d.polygon([(x - q, y), (x, y - q), (x + q, y), (x, y + q)], fill=W)
def g_leap(d):
    d.arc([14, 26, 114, 150], 190, 330, fill=W, width=9); arrow(d, (103, 54), (111, 74), W, 9, 24); d.rounded_rectangle([8, 82, 32, 108], 5, fill=W); flame(d, 20, 118, .24); d.line([(88, 112), (122, 112)], fill=G, width=9)
def g_fortify(d):
    d.polygon([(64, 8), (112, 24), (106, 78), (64, 120), (22, 78), (16, 24)], fill=W); d.polygon([(64, 24), (96, 36), (92, 72), (64, 100), (36, 72), (32, 36)], fill=G); d.rectangle([57, 40, 71, 82], fill=W); d.rectangle([44, 52, 84, 66], fill=W)
def g_sshot(d):
    spark(d, 84, 46, 40, W); dot(d, 84, 46, 8, (190, 210, 255, 255)); d.line([(56, 74), (16, 114)], fill=V, width=9); d.line([(46, 62), (18, 88)], fill=B, width=6); d.line([(68, 86), (44, 112)], fill=B, width=6)
def g_well(d):
    for i in range(3): d.arc([64 - 52 + i * 12, 64 - 52 + i * 12, 64 + 52 - i * 12, 64 + 52 - i * 12], i * 120, i * 120 + 230, fill=(V, W, B)[i], width=9)
    dot(d, 64, 64, 15, (24, 18, 48, 255)); ring(d, 64, 64, 17, W, 5)
def g_comet(d):
    d.polygon([(10, 118), (66, 34), (96, 62)], fill=V); d.polygon([(22, 106), (72, 42), (88, 56)], fill=B); spark(d, 88, 40, 38, W); dot(d, 88, 40, 14, W)
def g_starfall(d):
    for x, y, q in ((40, 34, 24), (88, 50, 28), (46, 88, 22)): spark(d, x, y, q, W); d.line([(x + q * .5, y - q * .6), (x + q * 1.2, y - q * 1.5)], fill=V, width=6)
    d.line([(14, 118), (114, 118)], fill=B, width=8)
def g_engulf(d):
    k = (34, 26, 48, 255); d.ellipse([10, 82, 118, 122], fill=(20, 14, 30, 255), outline=V, width=5); dot(d, 64, 26, 15, W); d.polygon([(46, 44), (82, 44), (88, 84), (76, 102), (52, 102), (40, 84)], fill=W); d.polygon([(41, 78), (87, 78), (84, 104), (44, 104)], fill=k)
def g_release(d):
    d.ellipse([10, 96, 118, 124], fill=(20, 14, 30, 255), outline=V, width=5); dot(d, 64, 46, 13, W); d.rounded_rectangle([51, 60, 77, 106], 8, fill=W)
    for x in (24, 104): arrow(d, (x, 86), (x, 48), V, 9, 20)
def g_shade(d):
    dot(d, 64, 38, 25, W); d.rounded_rectangle([26, 66, 102, 122], 18, fill=W); dot(d, 64, 38, 19, (18, 14, 26, 255)); d.rounded_rectangle([33, 73, 95, 122], 13, fill=(18, 14, 26, 255))
I = (170, 232, 255, 255)
def flake(d, x, y, q, col, w=7):
    for i in range(6):
        t = i * math.pi / 3; e = (x + q * math.cos(t), y + q * math.sin(t)); d.line([(x, y), e], fill=col, width=w)
        for m in (.6, -.6): b = (x + q * .6 * math.cos(t), y + q * .6 * math.sin(t)); d.line([b, (b[0] + q * .32 * math.cos(t + m), b[1] + q * .32 * math.sin(t + m))], fill=col, width=w - 2)
def g_ibeam(d): d.rounded_rectangle([4, 48, 32, 80], 7, fill=W); d.polygon([(34, 56), (84, 60), (84, 68), (34, 72)], fill=I); flake(d, 96, 64, 28, W)
def g_fburst(d):
    for a in (-34, 0, 34): t = math.radians(a); e = (24 + 92 * math.cos(t), 64 + 92 * math.sin(t)); n = (-math.sin(t) * 13, math.cos(t) * 13); d.polygon([(24, 64), ((24 + e[0]) / 2 + n[0], (64 + e[1]) / 2 + n[1]), e, ((24 + e[0]) / 2 - n[0], (64 + e[1]) / 2 - n[1])], fill=I if a else W)
def g_fpath(d):
    dot(d, 60, 22, 12, W); d.line([(58, 38), (50, 66)], fill=W, width=15); d.line([(50, 66), (66, 84)], fill=W, width=10); d.line([(50, 66), (34, 84)], fill=W, width=10)
    for i, x in enumerate((6, 48, 90)): d.polygon([(x + 6, 92), (x + 38, 92), (x + 32, 112), (x, 112)], fill=I if i != 1 else (110, 190, 230, 255))
def g_blade(d): d.line([(30, 98), (106, 22)], fill=C, width=24); d.line([(32, 96), (104, 24)], fill=W, width=10); d.line([(18, 84), (44, 110)], fill=S, width=11); d.line([(8, 120), (28, 100)], fill=W, width=14)
def g_lance(d):
    d.line([(4, 64), (118, 64)], fill=C, width=22); d.line([(4, 64), (122, 64)], fill=W, width=9)
    for x in (44, 84): ring(d, x, 64, 24, W, 6)
def g_rift(d):
    for x, c in ((34, O), (94, B)): d.ellipse([x - 24, 16, x + 24, 112], fill=c); d.ellipse([x - 15, 28, x + 15, 100], fill=(22, 18, 30, 255))
    arrow(d, (30, 64), (90, 64), W, 9, 20)
def g_crift(d): d.ellipse([28, 12, 100, 116], outline=O, width=12); d.line([(34, 34), (94, 94)], fill=W, width=13); d.line([(94, 34), (34, 94)], fill=W, width=13)
def clock(d, x, y, q, col): ring(d, x, y, q, col, 9); d.line([(x, y), (x, y - q * .6)], fill=W, width=8); d.line([(x, y), (x + q * .42, y + q * .2)], fill=W, width=8)
def g_tlock(d): clock(d, 64, 50, 42, G); d.rounded_rectangle([38, 82, 90, 122], 7, fill=W); d.arc([48, 62, 80, 104], 180, 360, fill=W, width=9); dot(d, 64, 101, 7, S)
def g_rewind(d): clock(d, 68, 66, 32, W); d.arc([14, 12, 122, 120], 200, 500, fill=G, width=10); d.polygon([(2, 62), (34, 58), (16, 30)], fill=G)
def rocket(d, x): d.rounded_rectangle([x - 13, 34, x + 13, 88], 12, fill=W); d.polygon([(x - 11, 88), (x + 11, 88), (x, 120)], fill=O)
def g_jetf(d): rocket(d, 34); rocket(d, 94); d.rectangle([44, 48, 84, 62], fill=S); arrow(d, (64, 40), (64, 16), C, 9, 20)
def g_after(d): d.polygon([(4, 64), (52, 34), (44, 64), (52, 94)], fill=O); d.polygon([(22, 64), (54, 48), (50, 64), (54, 80)], fill=W); arrow(d, (58, 64), (104, 64), W, 16, 28)
def g_swarm(d):
    for x, y in ((40, 84), (74, 90), (50, 42), (92, 50)): d.line([(x - 22, y + 24), (x - 6, y + 6)], fill=O, width=8); d.line([(x - 6, y + 6), (x + 14, y - 14)], fill=W, width=15); d.polygon([(x + 10, y - 22), (x + 24, y - 24), (x + 22, y - 10)], fill=(230, 90, 70, 255))
def g_turret(d): d.rounded_rectangle([14, 42, 72, 76], 9, fill=W); d.rectangle([70, 52, 100, 64], fill=W); d.polygon([(34, 76), (54, 76), (64, 114), (24, 114)], fill=S); spark(d, 112, 58, 16, O); dot(d, 34, 58, 8, (230, 90, 70, 255))
def g_arms(d):
    dot(d, 64, 42, 14, W); d.rounded_rectangle([48, 58, 80, 108], 9, fill=W)
    for a in ([(50, 64), (26, 74), (14, 40)], [(78, 64), (102, 74), (114, 40)], [(50, 92), (30, 90), (14, 112)], [(78, 92), (98, 90), (114, 112)]): d.line(a, fill=O, width=8, joint="curve"); ring(d, a[2][0], a[2][1] + (-8 if a[2][1] < 64 else 6), 10, O, 6)
def g_updraft(d):
    arrow(d, (64, 116), (64, 34), W, 12, 28)
    for y, q in ((102, 22), (76, 32), (50, 42)): d.arc([64 - q, y - 11, 64 + q, y + 11], 10, 170, fill=C, width=7)
def g_tempest(d):
    for x, y, q in ((38, 42, 24), (66, 32, 28), (94, 44, 22)): dot(d, x, y, q, (190, 200, 216, 255))
    d.rectangle([30, 44, 100, 64], fill=(190, 200, 216, 255)); bolt(d, 62, 90, .62, Y); d.line([(30, 74), (24, 96)], fill=B, width=6); d.line([(98, 74), (92, 96)], fill=B, width=6)
def push(d, x, col=W):
    for i, q in enumerate((18, 30, 42)): d.arc([x + i * 20 - q, 64 - q, x + i * 20 + q, 64 + q], -55, 55, fill=col, width=9)
def rays(d, x, y, a, b, n, col, w=8):
    for i in range(n): t = i * 2 * math.pi / n; d.line([(x + a * math.cos(t), y + a * math.sin(t)), (x + b * math.cos(t), y + b * math.sin(t))], fill=col, width=w)
def face(d, y=34): d.rounded_rectangle([30, y, 98, y + 62], 26, fill=W)
def g_scharge(d): ring(d, 84, 64, 34, B, 12); dot(d, 84, 64, 13, W); [d.line([(6 + abs(y - 64) * .3, y), (40, y)], fill=W, width=9) for y in (42, 64, 86)]
def g_fpush(d): d.rounded_rectangle([6, 44, 34, 84], 9, fill=W); push(d, 42, V)
def g_csweep(d): dot(d, 64, 64, 15, W); d.arc([14, 14, 114, 114], 20, 170, fill=(230, 80, 90, 255), width=15); d.arc([14, 14, 114, 114], 200, 350, fill=(230, 80, 90, 255), width=15); d.polygon([(100, 88), (122, 70), (120, 98)], fill=W); d.polygon([(28, 40), (6, 58), (8, 30)], fill=W)
def g_gtoss(d): dot(d, 46, 84, 22, W); d.line([(8, 118), (24, 98)], fill=O, width=11); d.arc([18, 56, 74, 112], 100, 330, fill=O, width=9); arrow(d, (66, 62), (110, 18), W, 11, 26)
def g_feather(d):
    for a in (-50, -25, 0, 25, 50): t = math.radians(a - 90); e = (64 + 92 * math.cos(t), 118 + 92 * math.sin(t)); m = (64 + 50 * math.cos(t), 118 + 50 * math.sin(t)); n = (-math.sin(t) * 9, math.cos(t) * 9); d.polygon([(64, 118), (m[0] + n[0], m[1] + n[1]), e, (m[0] - n[0], m[1] - n[1])], fill=F if a % 50 else O)
def g_sbind(d): person(d, 64, W); [d.arc([24, y, 104, y + 26], 0, 180, fill=V, width=9) for y in (48, 68, 88)]
def g_pound(d): arrow(d, (64, 8), (64, 74), W, 16, 34); d.line([(10, 94), (118, 94)], fill=G, width=11); [d.line([(64 + s * 22, 104), (64 + s * 46, 122)], fill=G, width=9) for s in (-1, 1)]
def g_nova2(d): rays(d, 64, 64, 34, 58, 12, B); spark(d, 64, 64, 34, W)
def g_dodge(d): person(d, 88, W); person(d, 52, (180, 200, 215, 130)); arrow(d, (44, 118), (6, 118), Y, 7, 14)
def g_gaze(d): d.ellipse([4, 40, 56, 88], outline=W, width=9); dot(d, 30, 64, 11, Y); bolt(d, 92, 64, .95, Y)
def g_breath(d): d.pieslice([2, 34, 62, 94], 30, 330, fill=W); flame(d, 92, 70, .95)
def g_btrap(d): ring(d, 64, 60, 52, B, 9); dot(d, 64, 44, 11, W); d.rounded_rectangle([53, 58, 75, 94], 8, fill=W); d.arc([28, 24, 100, 96], 190, 250, fill=W, width=7)
def g_dread(d): face(d, 26); dot(d, 50, 58, 9, S); dot(d, 78, 58, 9, S); d.ellipse([54, 72, 74, 98], fill=S); d.arc([4, 4, 124, 124], 110, 160, fill=V, width=9); d.arc([4, 4, 124, 124], 20, 70, fill=V, width=9)
def g_cry(d): d.polygon([(10, 50), (34, 50), (68, 20), (68, 108), (34, 78), (10, 78)], fill=W); [d.arc([68 - q, 64 - q, 68 + q, 64 + q], -40, 40, fill=G, width=9) for q in (28, 46)]
def g_heal(d): rays(d, 64, 64, 48, 60, 12, Y, 6); d.rectangle([54, 32, 74, 96], fill=W); d.rectangle([32, 54, 96, 74], fill=W)
def g_disch(d): dot(d, 64, 64, 14, W); [bolt(d, x, y, .42, Y) for x, y in ((64, 22), (106, 64), (64, 106), (22, 64))]; ring(d, 64, 64, 58, Y, 4)
def g_geyser(d): d.polygon([(48, 116), (80, 116), (74, 40), (54, 40)], fill=B); [d.arc([64 + min(0, s * 44), 14, 64 + max(0, s * 44), 70], 180, 360, fill=W, width=10) for s in (-1, 1)]; d.line([(14, 116), (114, 116)], fill=W, width=9)
R = (240, 74, 60, 255)
def g_leyes(d): [d.ellipse([x, 26, x + 40, 54], fill=W) for x in (14, 74)]; [dot(d, x, 40, 9, R) for x in (34, 94)]; d.polygon([(28, 48), (40, 48), (70, 122), (58, 122)], fill=R); d.polygon([(88, 48), (100, 48), (70, 122), (58, 122)], fill=R)
def g_oblast(d): d.rounded_rectangle([4, 40, 34, 88], 9, fill=W); d.polygon([(34, 50), (112, 30), (112, 98), (34, 78)], fill=R); d.polygon([(34, 60), (124, 54), (124, 74), (34, 68)], fill=W)
def g_swave(d): d.polygon([(50, 40), (124, 40), (124, 88), (50, 88)], fill=B); d.polygon([(50, 54), (124, 54), (124, 74), (50, 74)], fill=W); dot(d, 40, 64, 34, B); dot(d, 40, 64, 20, W)
def g_flurry(d): [(d.line([(x - 26, y + 0), (x, y)], fill=B, width=9), dot(d, x, y, 14, W)) for x, y in ((50, 28), (104, 46), (66, 74), (110, 98), (40, 108))]
def g_lpunch(d): d.line([(4, 92), (40, 78), (62, 86), (84, 62)], fill=O, width=20, joint="curve"); d.rounded_rectangle([72, 18, 122, 70], 13, fill=W); [d.line([(84 + i * 12, 20), (84 + i * 12, 40)], fill=S, width=4) for i in range(3)]
def g_sling(d): d.line([(26, 14), (34, 60), (64, 82), (94, 60), (102, 14)], fill=W, width=13, joint="curve"); d.line([(64, 82), (64, 122)], fill=W, width=15); d.line([(26, 16), (64, 50), (102, 16)], fill=O, width=8, joint="curve"); dot(d, 64, 50, 13, O)
def g_claw(d): [d.polygon([(x + 34, 8), (x + 44, 14), (x + 18, 118), (x, 104)], fill=W) for x in (8, 42, 76)]
def g_pounce(d): d.arc([10, 34, 118, 150], 200, 335, fill=O, width=10); d.polygon([(100, 62), (124, 76), (116, 104), (96, 84)], fill=O); dot(d, 58, 74, 19, W); [dot(d, x, y, 9, W) for x, y in ((32, 56), (48, 40), (70, 40), (86, 56))]
def nstar(d, x, y, q): d.polygon([(x + (q if i % 2 == 0 else q * .3) * math.cos(i * math.pi / 4 - .4), y + (q if i % 2 == 0 else q * .3) * math.sin(i * math.pi / 4 - .4)) for i in range(8)], fill=W); dot(d, x, y, q * .14, S)
def g_stars(d): nstar(d, 86, 40, 36); nstar(d, 38, 60, 26); nstar(d, 76, 100, 24)
def g_clones(d): person(d, 28, (120, 130, 160, 255)); person(d, 100, (120, 130, 160, 255)); person(d, 64, W)
def g_lfist(d): d.rounded_rectangle([44, 34, 108, 98], 16, fill=G); d.rounded_rectangle([54, 44, 98, 88], 10, fill=W); [d.line([(8, y), (34, y)], fill=G, width=9) for y in (46, 66, 86)]; [d.line([(98, y), (116, y)], fill=G, width=13) for y in (44, 59, 74, 89)]
def g_dome(d): d.pieslice([8, 18, 120, 130], 180, 360, fill=(92, 230, 150, 110)); d.arc([8, 18, 120, 130], 180, 360, fill=G, width=10); d.line([(4, 76), (124, 76)], fill=G, width=9); d.arc([40, 18, 88, 130], 180, 360, fill=G, width=6); dot(d, 64, 92, 0, W); person(d, 64, W)
def g_grap(d): d.line([(10, 118), (78, 50)], fill=S, width=9); d.line([(66, 62), (92, 36)], fill=W, width=15); d.arc([60, 4, 124, 68], 150, 300, fill=O, width=12); d.arc([60, 4, 124, 68], 330, 480, fill=O, width=12)
def g_bomb(d): dot(d, 60, 74, 40, W); dot(d, 60, 74, 14, R); d.rectangle([50, 20, 70, 38], fill=O); d.line([(66, 20), (92, 8)], fill=O, width=8); spark(d, 104, 14, 18, Y); [d.line([(20 + i * 22, 112), (14 + i * 22, 126)], fill=G, width=9) for i in range(4)]
def g_surge(d): rays(d, 64, 64, 40, 62, 10, Y, 9); bolt(d, 64, 64, .95, W)
def drone_shape(d, x, y, q): d.line([(x - 34 * q, y - 18 * q), (x + 34 * q, y + 18 * q)], fill=S, width=int(9 * q)); d.line([(x + 34 * q, y - 18 * q), (x - 34 * q, y + 18 * q)], fill=S, width=int(9 * q)); [d.ellipse([x + a * 36 * q - 20 * q, y + b * 22 * q - 6 * q, x + a * 36 * q + 20 * q, y + b * 22 * q + 6 * q], fill=W) for a in (-1, 1) for b in (-1, 1)]; dot(d, x, y, 17 * q, O); dot(d, x, y, 7 * q, W)
def g_radar(d): dot(d, 64, 64, 56, (30, 80, 100, 160)); d.pieslice([8, 8, 120, 120], -80, -20, fill=(127, 233, 255, 170)); ring(d, 64, 64, 56, C, 9); ring(d, 64, 64, 28, C, 5); dot(d, 92, 38, 9, R); dot(d, 36, 82, 8, G); dot(d, 64, 64, 7, W)
def g_map(d): [d.polygon([(x, y), (x + 20, y - 10), (x + 40, y), (x + 20, y + 10)], fill=c) or d.polygon([(x, y), (x + 20, y + 10), (x + 20, 108), (x, 98)], fill=shade(c, .7)) or d.polygon([(x + 40, y), (x + 20, y + 10), (x + 20, 108), (x + 40, 98)], fill=shade(c, .5)) for x, y, c in ((44, 46, W), (24, 68, G), (64, 60, G), (44, 80, C))]; d.polygon([(64, 40), (52, 14), (76, 14)], fill=R)
def g_scan(d): [d.line([(64 + a * 52, 64 + b * 28), (64 + a * 52, 64 + b * 52), (64 + a * 28, 64 + b * 52)], fill=C, width=11, joint="curve") for a in (-1, 1) for b in (-1, 1)]; dot(d, 64, 50, 14, W); d.rounded_rectangle([44, 66, 84, 96], 10, fill=W)
def g_visor(d): d.rounded_rectangle([6, 34, 122, 94], 20, fill=(40, 110, 140, 200), outline=W, width=9); d.line([(26, 56), (56, 56)], fill=C, width=8); d.line([(26, 72), (46, 72)], fill=C, width=8); ring(d, 88, 64, 15, C, 6)
def g_waypt(d): d.polygon([(64, 122), (34, 62), (94, 62)], fill=C); dot(d, 64, 46, 35, C); dot(d, 64, 46, 15, W)
def g_drone(d): drone_shape(d, 64, 64, 1.05)
def g_dstrike(d): drone_shape(d, 84, 32, .7); arrow(d, (66, 58), (40, 90), O, 10, 22); spark(d, 28, 104, 24, Y)
def g_drill(d): d.rectangle([8, 40, 44, 88], fill=O); d.polygon([(44, 32), (44, 96), (122, 64)], fill=W); [d.line([(x, 36 + (x - 50) * .42), (x + 12, 90 - (x - 50) * .42)], fill=S, width=8) for x in (54, 74, 92)]
def g_ores(d): [d.polygon([(x, y - q), (x + q, y - q * .3), (x + q * .7, y + q), (x - q * .7, y + q), (x - q, y - q * .3)], fill=c) for x, y, q, c in ((40, 46, 24, C), (92, 60, 20, Y), (52, 98, 18, R))]; d.arc([2, 2, 126, 126], -70, 60, fill=W, width=7)
def g_sonic(d): d.rounded_rectangle([4, 34, 42, 94], 8, fill=W); dot(d, 23, 52, 9, V); dot(d, 23, 76, 12, V); [d.arc([42 - q, 64 - q, 42 + q, 64 + q], -48, 48, fill=(255, 100, 205, 255), width=10) for q in (30, 52, 76)]
def g_bass(d): d.line([(48, 22), (48, 78)], fill=W, width=11); d.line([(48, 24), (92, 14)], fill=W, width=15); d.line([(92, 14), (92, 68)], fill=W, width=11); dot(d, 38, 80, 16, W); dot(d, 82, 70, 16, W); d.line([(6, 108), (34, 108), (44, 118), (64, 98), (84, 118), (94, 108), (122, 108)], fill=(255, 100, 205, 255), width=9, joint="curve")
def g_lowg(d): person(d, 64, W); arrow(d, (22, 104), (22, 40), V, 10, 20); arrow(d, (106, 104), (106, 40), V, 10, 20)
def g_gcrush(d): [arrow(d, (x, 6), (x, 48), V, 11, 22) for x in (28, 64, 100)]; d.ellipse([22, 80, 106, 104], fill=W); d.line([(6, 114), (122, 114)], fill=V, width=9)
def harrow(d, x, y, q, col=W): d.line([(x, y - q), (x, y + q * .6)], fill=col, width=8); d.polygon([(x - 11, y + q * .5), (x + 11, y + q * .5), (x, y + q)], fill=O); d.line([(x - 9, y - q - 6), (x, y - q + 6), (x + 9, y - q - 6)], fill=col, width=6)
def g_arain(d): [harrow(d, x, y, 28) for x, y in ((28, 40), (64, 60), (100, 38))]; d.ellipse([10, 100, 118, 122], outline=O, width=7)
def g_barrow(d): d.line([(6, 100), (70, 52)], fill=W, width=11); d.polygon([(58, 38), (86, 40), (76, 66)], fill=O); spark(d, 94, 34, 32, O); spark(d, 94, 34, 16, W)
def g_board(d): d.rounded_rectangle([8, 60, 120, 78], 9, fill=W); d.line([(10, 66), (2, 54)], fill=W, width=12); d.line([(118, 66), (126, 54)], fill=W, width=12); [d.polygon([(x, 82), (x + 28, 82), (x + 14, 108)], fill=C) for x in (24, 76)]; dot(d, 64, 18, 11, W); d.line([(64, 28), (62, 46), (44, 60)], fill=W, width=10); d.line([(62, 46), (82, 60)], fill=W, width=10)
def g_flip(d): d.line([(34, 94), (94, 34)], fill=W, width=22); d.line([(34, 94), (94, 34)], fill=R, width=7); d.arc([10, 10, 118, 118], 100, 200, fill=C, width=9); d.arc([10, 10, 118, 118], 280, 20, fill=C, width=9); d.polygon([(2, 40), (34, 46), (22, 16)], fill=C); d.polygon([(126, 88), (94, 82), (106, 112)], fill=C)
def g_hfield(d): d.ellipse([6, 72, 122, 120], outline=G, width=10); d.rectangle([55, 12, 73, 78], fill=W); d.rectangle([31, 36, 97, 54], fill=W)
def g_adren(d): d.line([(26, 104), (78, 52)], fill=W, width=26); d.line([(34, 96), (60, 70)], fill=R, width=14); d.line([(70, 34), (96, 60)], fill=W, width=10); d.line([(84, 46), (104, 26)], fill=W, width=9); d.line([(94, 14), (116, 36)], fill=W, width=10); d.line([(26, 104), (10, 120)], fill=S, width=6)
def g_decoy(d): person(d, 38, W); person(d, 92, (127, 233, 255, 130)); [d.line([(72, y), (112, y)], fill=C, width=5) for y in range(26, 112, 14)]
def g_flash(d): rays(d, 64, 64, 34, 62, 14, Y, 7); dot(d, 64, 64, 28, W)
def g_whip(d): d.line([(6, 120), (26, 100)], fill=S, width=17); d.line([(26, 100), (50, 92), (56, 68), (36, 52), (44, 28), (76, 26), (102, 42)], fill=O, width=9, joint="curve"); spark(d, 106, 44, 20, W)
def g_wgrab(d): d.line([(4, 110), (34, 96), (52, 76)], fill=O, width=10, joint="curve"); person(d, 82, W); [d.arc([54, y, 110, y + 22], 0, 180, fill=O, width=9) for y in (52, 72)]; arrow(d, (62, 118), (24, 118), Y, 7, 14)
def drop(d, x, y, q, col): d.polygon([(x, y - q * 1.7), (x + q * .86, y - q * .5), (x - q * .86, y - q * .5)], fill=col); dot(d, x, y, q, col)
def g_venom(d): drop(d, 64, 78, 34, G); dot(d, 54, 88, 9, W); [drop(d, x, y, 11, G) for x, y in ((18, 56), (110, 56))]
def g_toxic(d): [dot(d, x, y, q, (120, 200, 80, 255)) for x, y, q in ((34, 74, 26), (64, 54, 32), (96, 74, 26), (64, 84, 28))]; dot(d, 64, 64, 22, W); [dot(d, x, 62, 6, (30, 50, 24, 255)) for x in (56, 72)]; d.rectangle([54, 80, 74, 94], fill=W)
def g_gear(d):
    for i in range(8):
        t = i * math.pi / 4; d.line([(64 + 34 * math.cos(t), 64 + 34 * math.sin(t)), (64 + 54 * math.cos(t), 64 + 54 * math.sin(t))], fill=W, width=18)
    dot(d, 64, 64, 40, W); dot(d, 64, 64, 19, (30, 38, 48, 255)); dot(d, 64, 64, 9, C)
def g_powers(d):
    d.arc([22, 26, 106, 110], -55, 235, fill=W, width=13); d.line([(64, 12), (64, 62)], fill=C, width=13)
for n, f in dict(web_swing=g_swing, web_zip=g_zip, web_shot=g_shot, web_yank=g_yank, repulsor_blast=g_blast, repulsor_thrust=g_thrust, shield_throw=g_shield,
                 power_punch=g_punch, thunderclap=g_clap, telekinesis=g_tele, cast=g_cast, read_tome=g_read,
                 suit_up=g_suit, chest_beam=g_beamc, faceplate=g_plate, engulf=g_engulf, radar=g_radar, holo_map=g_map, target_scan=g_scan, visor_hud=g_visor, waypoint=g_waypt, drone=g_drone, drone_strike=g_dstrike, drill=g_drill, ore_scan=g_ores, sonic_wave=g_sonic, bass_drop=g_bass, low_gravity=g_lowg, gravity_crush=g_gcrush, arrow_rain=g_arain, blast_arrow=g_barrow, hoverboard=g_board, kickflip=g_flip, heal_field=g_hfield, adrenaline=g_adren, decoy=g_decoy, flashbang=g_flash, whip_crack=g_whip, whip_grab=g_wgrab, venom_spit=g_venom, toxic_cloud=g_toxic,
                 laser_eyes=g_leyes, optic_blast=g_oblast, spirit_wave=g_swave, spirit_flurry=g_flurry, long_punch=g_lpunch, slingshot=g_sling, claw_slash=g_claw, pounce=g_pounce, throwing_stars=g_stars, shadow_clones=g_clones,
                 light_fist=g_lfist, light_dome=g_dome, grapple=g_grap, sticky_bomb=g_bomb, surge=g_surge, shield_charge=g_scharge, force_push=g_fpush, cloak_sweep=g_csweep, grab_toss=g_gtoss, ember_feathers=g_feather, shadow_bind=g_sbind, ground_pound=g_pound, supernova=g_nova2, quick_dodge=g_dodge, static_gaze=g_gaze,
                 fire_breath=g_breath, bubble_trap=g_btrap, dread=g_dread, battle_cry=g_cry, healing_light=g_heal, discharge=g_disch, geyser=g_geyser, ice_beam=g_ibeam, frost_burst=g_fburst, frost_path=g_fpath, photon_blade=g_blade, photon_lance=g_lance, rift=g_rift, close_rifts=g_crift, time_lock=g_tlock, rewind=g_rewind,
                 jet_flight=g_jetf, afterburner=g_after, missile_swarm=g_swarm, auto_turret=g_turret, helper_arms=g_arms, updraft=g_updraft, tempest=g_tempest, release_shadows=g_release, shade_form=g_shade,
                 chain_lightning=g_chain, volt_dash=g_vdash, super_speed=g_speed, overclock=g_overclock, flame_stream=g_stream, flame_nova=g_nova, blaze_glide=g_glide, flame_aura=g_aura,
                 water_jet=g_jet, tidal_wave=g_wave, torrent=g_torrent, sonar=g_sonar, moon_disc=g_disc, smoke_bomb=g_smoke, shadow_step=g_step, vanish=g_vanish,
                 barrier=g_barrier, fissure=g_fissure, rocket_leap=g_leap, fortify=g_fortify, star_shot=g_sshot, gravity_well=g_well, comet_flight=g_comet, starfall=g_starfall,
                 levitate=g_levitate, hero_vision=g_vision, shrink=g_shrink, grow=g_grow, powers=g_powers, gear=g_gear).items(): glyph(n, f)

# ---------------------------------------------------------------- suit skins: 64x64, wide arms, all our own designs
PARTS = dict(head=(0, 0, 8, 8, 8), hat=(32, 0, 8, 8, 8), body=(16, 16, 8, 12, 4), jacket=(16, 32, 8, 12, 4), rarm=(40, 16, 4, 12, 4), rsleeve=(40, 32, 4, 12, 4),
             larm=(32, 48, 4, 12, 4), lsleeve=(48, 48, 4, 12, 4), rleg=(0, 16, 4, 12, 4), rpants=(0, 32, 4, 12, 4), lleg=(16, 48, 4, 12, 4), lpants=(0, 48, 4, 12, 4))
class Skin:
    def __init__(self, name): self.name, self.im = name, Image.new("RGBA", (64, 64)); random.seed(name)
    def face(self, part, f):
        u, v, w, h, d = PARTS[part]
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}[f]
    def px(self, part, f, x, y, col):
        fx, fy, w, h = self.face(part, f)
        if 0 <= x < w and 0 <= y < h and col: self.im.putpixel((fx + x, fy + y), col if len(col) == 4 else col + (255,))
    def fill(self, part, col, rows=None):
        """The whole part, or only those rows of its sides, lightly shaded: lit from above, darker at the edges."""
        for f in ("top", "bottom", "right", "front", "left", "back"):
            _, _, w, h = self.face(part, f)
            if rows and f in ("top", "bottom"): continue
            for x in range(w):
                for y in range(h):
                    if rows and y not in rows: continue
                    k = {"top": 1.1, "bottom": .7, "front": 1, "back": .92}.get(f, .88) * (1.06 - .16 * y / max(1, h - 1)) * (.93 if x in (0, w - 1) and f in ("front", "back") else 1) + random.uniform(-.025, .025)
                    self.px(part, f, x, y, shade(col, k))
    def rows(self, part, col, *rows): self.fill(part, col, rows)
    def art(self, part, f, x, y, lines, **cols):
        """Little drawings: one letter per pixel, a dot leaves what's there."""
        for j, l in enumerate(lines):
            for i, c in enumerate(l):
                if c != ".": self.px(part, f, x + i, y + j, cols[c])
    def limbs(self, parts, col, *rows):
        for p in parts: self.rows(p, col, *rows) if rows else self.fill(p, col)
    def lit(self, part, f, x, y, lines, **cols):
        """Like art, and it glows in the dark."""
        if not hasattr(self, "glow"): self.glow = Image.new("RGBA", (64, 64))
        self.art(part, f, x, y, lines, **cols)
        im, self.im = self.im, self.glow
        self.art(part, f, x, y, lines, **cols)
        self.im = im
    def save(self):
        self.im.save(path(f"{A}/textures/suit/{self.name}.png"))
        if hasattr(self, "glow"): self.glow.save(path(f"{A}/textures/suit/{self.name}_glow.png"))
ARMS, LEGS, SKINTONE = ("rarm", "larm"), ("rleg", "lleg"), (198, 146, 112)

def dusk():  # plum and charcoal, hooded, a crescent
    s = Skin("dusk"); P, K, M = (74, 48, 104), (38, 36, 50), (226, 214, 160)
    s.fill("head", K); s.fill("body", P); s.limbs(ARMS, P); s.limbs(LEGS, K)
    s.art("head", "front", 0, 3, ["........", ".MM..MM.", ".MMM.MM.".replace("MMM.", "MM..")], M=(240, 236, 210))
    s.fill("hat", P); [s.px("hat", "front", x, y, (0, 0, 0, 0)) for x in range(1, 7) for y in range(2, 8)]
    s.limbs(ARMS, K, 8, 9, 10, 11); s.limbs(ARMS, M, 7); s.limbs(LEGS, P, 8, 9, 10, 11); s.limbs(LEGS, M, 7)
    s.art("body", "front", 1, 2, ["..MMM.", ".MM...", ".M....", ".MM...", "..MMM."], M=M); s.rows("body", K, 9, 10); s.art("body", "front", 3, 9, ["MM", "MM"], M=M)
    for x in range(8): [s.px("body", "back", x, y, shade(K, 1.1)) for y in range(12) if abs(x - 3.5) < 1 + y / 4]
    s.save()
def voltage():  # black and bright yellow with bolts
    s = Skin("voltage"); Y, K, W2 = (246, 206, 48), (40, 42, 50), (250, 250, 236)
    s.fill("head", K); s.fill("body", K); s.limbs(ARMS, K); s.limbs(LEGS, K)
    s.rows("head", Y, 0, 1); s.art("head", "front", 0, 2, ["YY....YY", "Y......Y", ".WW..WW.", ".WW..WW."], Y=Y, W=W2); s.art("head", "top", 0, 0, ["YYYYYYYY"] * 8, Y=Y)
    s.art("body", "front", 1, 1, ["...YYY", "..YYY.", ".YYY..", "YYYYYY", "..YYY.", ".YYY..", ".YY...", "YY...."], Y=Y); s.rows("body", Y, 10)
    for a in ARMS:
        s.rows(a, Y, 8, 9, 10, 11)
        for f in ("front", "right", "left", "back"): s.art(a, f, 0, 1, ["..Y.", ".Y..", "YYYY", "..Y.", ".Y.."], Y=Y)
    for l in LEGS:
        s.rows(l, Y, 9, 10, 11)
        for f in ("right", "left"): s.art(l, f, 0, 2, ["..Y.", ".Y..", "YYYY", "..Y.", ".Y.."], Y=Y)
    s.save()
def riptide():  # deep teal with foam waves
    s = Skin("riptide"); T, D, F = (24, 128, 140), (16, 58, 84), (214, 244, 240)
    s.fill("head", SKINTONE); s.fill("body", T); s.limbs(ARMS, T); s.limbs(LEGS, D)
    s.rows("head", D, 0, 1); s.art("head", "top", 0, 0, ["DDDDDDDD"] * 8, D=D); s.art("head", "back", 0, 0, ["DDDDDDDD"] * 6, D=D)
    for f in ("right", "left"): s.art("head", f, 0, 2, ["DDDDDDDD", "TTTTTTTT", "TTTTTTTT"], D=D, T=T)
    s.art("head", "front", 0, 2, ["DDDDDDDD", "TTTTTTTT", "TFFTTFFT", "TTTTTTTT"], D=D, T=T, F=F); s.art("head", "front", 2, 6, ["MMMM"], M=(150, 92, 74))
    wave = ["..FF....", ".F..F...", "F....FFF"]
    for f in ("front", "back"): s.art("body", f, 0, 3, wave, F=F); s.art("body", f, 0, 6, ["DDDDDDDD"] * 6, D=D); s.art("body", f, 0, 5, ["F....FFF"], F=F)
    for f in ("right", "left"): s.art("body", f, 0, 6, ["DDDD"] * 6, D=D)
    s.limbs(ARMS, F, 6); s.limbs(ARMS, D, 7, 8, 9); s.limbs(LEGS, F, 7); s.limbs(LEGS, T, 8, 9, 10, 11)
    s.save()
def ember():  # coal cracking open, orange inside
    s = Skin("ember"); C2, O2, R = (46, 38, 40), (255, 140, 36), (255, 214, 96)
    for p in ("head", "body") + ARMS + LEGS: s.fill(p, C2)
    s.art("head", "front", 0, 3, ["........", ".RR..RR.", "..O..O..", "........", "...OO..."], R=R, O=O2); s.art("head", "top", 1, 1, ["O..O.O", ".OO.O.", "..RR..", ".ORRO.", "O.OO.O", ".O..O."], O=O2, R=R)
    s.art("body", "front", 0, 1, ["O......O", ".O.OO.O.", "..ORRO..", ".ORRRRO.", "..ORRO..", ".O.OO.O.", "O..O...O", "...O....", "..O.O..."], O=O2, R=R); s.art("body", "back", 1, 1, ["O....O", ".O..O.", "..OO..", "..RR..", ".O..O.", "O....O"], O=O2, R=R)
    for p in ARMS + LEGS:
        for f in ("front", "back", "right", "left"): s.art(p, f, 0, 2 + (f == "back"), [".O..", ".O..", "..O.", ".O.O", "O..."], O=O2)
        s.rows(p, O2, 10); s.rows(p, R, 11)
    s.save()
def bulwark():  # white and moss green plates
    s = Skin("bulwark"); W2, G2, S2 = (222, 224, 218), (92, 122, 70), (112, 118, 122)
    s.fill("head", W2); s.fill("body", W2); s.limbs(ARMS, G2); s.limbs(LEGS, G2)
    s.art("head", "front", 0, 0, ["WWGGGGWW", "WWGGGGWW", "SSSSSSSS", "KKKKKKKK", "SCCSSCCS", "WWSSSSWW", "WWWSSWWW", "WWWWWWWW"], W=W2, G=G2, S=S2, K=(60, 64, 68), C=(150, 232, 170)); s.art("head", "top", 2, 0, ["GGGG"] * 8, G=G2); s.art("head", "back", 2, 0, ["GGGG"] * 8, G=G2)
    s.art("body", "front", 0, 0, ["SWWWWWWS", "WWWWWWWW", "WWGGGGWW", "WGGWWGGW", "WGWGGWGW", "WGGWWGGW", "WWGGGGWW", "SWWWWWWS", "SSSSSSSS"], W=W2, G=G2, S=S2); s.rows("body", S2, 9, 10); s.rows("body", G2, 11)
    s.limbs(ARMS, W2, 0, 1, 2, 3); s.limbs(ARMS, S2, 4); s.limbs(ARMS, W2, 8, 9, 10, 11); s.limbs(LEGS, W2, 4, 5); s.limbs(LEGS, S2, 6); s.limbs(LEGS, W2, 8, 9, 10, 11)
    for a, b in (("rsleeve", W2), ("lsleeve", W2)): s.rows(a, b, 0, 1, 2); s.art(a, "top", 0, 0, ["WWWW"] * 4, W=b)
    s.save()
def stardust():  # night blue, scattered stars, silver trim
    s = Skin("stardust"); N2, V2, S2 = (28, 32, 84), (112, 66, 164), (214, 222, 240)
    for p in ("head", "body") + ARMS + LEGS: s.fill(p, N2)
    for p in ("head", "body") + ARMS + LEGS:
        for f in ("front", "back", "left", "right", "top"):
            _, _, w, h = s.face(p, f)
            for _ in range(w * h // 10): s.px(p, f, random.randrange(w), random.randrange(h), random.choice([S2, (150, 170, 240), (240, 220, 170), V2, V2]))
    s.art("head", "front", 0, 3, ["SSSSSSSS", "SWWSSWWS", "SSSSSSSS"], S=V2, W=(255, 255, 255))
    s.art("body", "front", 0, 1, ["VVVVVVVV", ".VVSSVV.", "..SSSS..", "SSSWWSSS", ".SSWWSS.", "..SSSS..", ".SS..SS."], V=V2, S=S2, W=(255, 255, 255)); s.rows("body", S2, 10)
    s.limbs(ARMS, S2, 7); s.limbs(ARMS, V2, 8, 9, 10, 11); s.limbs(LEGS, S2, 8); s.limbs(LEGS, V2, 9, 10, 11)
    s.save()
def plated(name, main, second, dark, light, eyes, mouth, chest, seams=True):
    """A suit of armor: plates with dark seams, a mask with eyes, a light in the chest."""
    s = Skin(name)
    for p in ("head", "body") + ARMS + LEGS: s.fill(p, main)
    M2, D2, L2, S3 = second, dark, light, shade(main, .72)[:3]
    kw = dict(M=main, S=M2, D=D2, s=S3)
    s.art("head", "front", 0, 0, mouth, **kw); s.lit("head", "front", 0, 3, eyes, L=L2)
    for f in ("left", "right"): s.art("head", f, 0, 0, ["MMMMMMMM", "MMMMMMMM", "SSSSSSSS", "MMMDDMMM", "MMDSSDMM", "MMDSSDMM", "MMMDDMMM", "SSSSSSSS"], **kw)
    s.art("head", "back", 0, 0, ["MMMSSMMM", "MMMSSMMM", "MMMSSMMM", "DDDDDDDD", "MMMSSMMM", "MMMSSMMM", "DDDDDDDD", "SSSSSSSS"], **kw); s.art("head", "top", 0, 0, ["MMMSSMMM"] * 8, **kw)
    s.art("body", "front", 0, 0, chest, **kw); s.lit("body", "front", 3, 3, ["LL", "LL"], L=L2)
    s.art("body", "back", 0, 0, ["SSMDDMSS", "SMMDDMMS", "MMMSSMMM", "MMMSSMMM", "DMMSSMMD", "DDDSSDDD", "MMDSSDMM", "MMDSSDMM", "DDDSSDDD", "SSSSSSSS", "MMMDDMMM", "MMMDDMMM"], **kw)
    s.lit("body", "back", 1, 3, ["L....L"], L=L2)
    for f in ("left", "right"): s.art("body", f, 0, 0, ["SSSS", "MMMM", "MDDM", "MDDM", "DDDD", "MMMM", "DDDD", "MMMM", "DDDD", "SSSS", "MMMM", "MMMM"], **kw)
    for a in ARMS:
        for f in ("front", "back", "left", "right"):
            s.art(a, f, 0, 0, ["SSSS", "MMMM", "MMMM", "SSSS", "DDDD", "DssD", "DDDD", "SSSS", "MMMM", "MMMM", "MMMM", "DDDD"], **kw)
        s.lit(a, "bottom", 1, 1, ["LL", "LL"], L=L2)
        s.lit(a, "right" if a == "rarm" else "left", 1, 9, ["LL"], L=L2)
    for l in LEGS:
        for f in ("front", "back", "left", "right"):
            s.art(l, f, 0, 0, ["DDDD", "MMMM", "MMMM", "MMMM", "SSSS", "DSSD", "SSSS", "DMMD", "MMMM", "MMMM", "SSSS", "SSSS"], **kw)
        s.lit(l, "bottom", 1, 1, ["LL", "LL"], L=L2); s.lit(l, "back", 1, 9, ["LL"], L=L2)
    return s
def vanguard():  # ivory and orange: heavy brow, straight slits
    plated("vanguard", (228, 224, 212), (214, 116, 40), (58, 62, 72), (150, 244, 255), ["LLL..LLL"],
        ["MMMSSMMM", "MMMSSMMM", "SSSSSSSS", "DDDSSDDD", "MMMSSMMM", "MMDDDDMM", "MDMDDMDM", "MMDDDDMM"],
        ["SSMMMMSS", "SMMMMMMS", "MMMDDMMM", "MMDDDDMM", "MMDDDDMM", "DMMDDMMD", "DDMMMMDD", "MDDMMDDM", "DDMMMMDD", "SSSSSSSS", "MMMDDMMM", "MMMDDMMM"]).save()
def courier():  # deep green and brass: round lenses
    plated("courier", (42, 112, 82), (196, 164, 96), (28, 42, 40), (222, 255, 150), [".LL..LL.", ".LL..LL."],
        ["MMSSSSMM", "MSMMMMSM", "SSSSSSSS", "SDDSSDDS", "SDDSSDDS", "MSSMMSSM", "MMMSSMMM", "MMSDDSMM"],
        ["SMMMMMMS", "MSMMMMSM", "MMSSSSMM", "MMSDDSMM", "MMSDDSMM", "MMSSSSMM", "SMMMMMMS", "DSMMMMSD", "DDSMMSDD", "SSSSSSSS", "MMMSSMMM", "MMMSSMMM"]).save()
def scatter():  # navy, silver and amber: every plate has an edge
    plated("scatter", (40, 72, 138), (190, 200, 212), (24, 30, 48), (255, 214, 110), ["L......L", ".LL..LL."],
        ["SMMMMMMS", "SSMMMMSS", "MSSMMSSM", "DMSSSSMD", "MDDSSDDM", "MMMSSMMM", "SMDSSDMS", "SSDDDDSS"],
        ["SSSMMSSS", "SMMSSMMS", "SMMSSMMS", "SMSDDSMS", "SMSDDSMS", "SSMSSMSS", "DDDSSDDD", "SMMDDMMS", "DDDSSDDD", "SSSDDSSS", "MMSDDSMM", "MMSDDSMM"]).save()
def swarm():  # near black and violet: one wide visor, everything in little cells
    s = plated("swarm", (38, 40, 50), (92, 66, 158), (20, 20, 28), (206, 164, 255), ["LLLLLLLL", ".LL..LL."],
        ["MMSMMSMM", "MSMMMMSM", "SMMMMMMS", "DDDDDDDD", "SDDSSDDS", "MSMMMMSM", "MMSMMSMM", "MMMSSMMM"],
        ["MSMMMMSM", "SMMSSMMS", "MMSMMSMM", "MSMDDMSM", "MSMDDMSM", "MMSMMSMM", "SMMSSMMS", "MSMMMMSM", "MMSMMSMM", "DSDSSDSD", "MMSMMSMM", "MMMSSMMM"])
    for p in ("body",) + ARMS + LEGS:
        for f in ("left", "right", "back"):
            _, _, w, h = s.face(p, f)
            [s.px(p, f, x, y, shade((62, 58, 84), random.uniform(.85, 1.2))) for x in range(w) for y in range(h) if (x + 2 * y) % 5 == 0]
    s.save()
for f in (dusk, voltage, riptide, ember, bulwark, stardust, vanguard, courier, scatter, swarm): f()
# shade form: only a shape
sh = Skin("shade"); [sh.fill(q, (3, 2, 5)) for q in ("head", "body") + ARMS + LEGS]; sh.save()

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
make("volt_goggles", glass_pane=2, gold_ingot=3, redstone=4, lightning_rod=1)
make("dynamo_belt", leather=3, copper_ingot=8, redstone=8, sugar=8)
make("shock_gauntlet", copper_ingot=8, iron_ingot=3, lightning_rod=2, diamond=1)
make("ember_mask", iron_ingot=3, coal=8, magma_cream=1)
make("blaze_wings", feather=8, blaze_powder=6, leather=4, gold_ingot=2)
make("flame_gauntlet", iron_ingot=4, fire_charge=3, blaze_rod=2, diamond=1)
make("tide_mask", glass_pane=2, dried_kelp=6, prismarine_crystals=2)
make("current_belt", leather=3, prismarine_shard=6, nautilus_shell=1)
make("tide_gauntlet", iron_ingot=4, prismarine_shard=6, water_bucket=1, diamond=1)
make("dusk_hood", wool=4, phantom_membrane=2, ink_sac=4)
make("shadow_cape", wool=6, phantom_membrane=2, ender_pearl=3)
make("moon_launcher", iron_ingot=5, gunpowder=4, ender_pearl=1, amethyst_shard=4)
make("bulwark_helm", iron_ingot=8, emerald=2, glass_pane=1)
make("jump_pack", iron_ingot=8, firework_rocket=6, blaze_powder=2, piston=2)
make("barrier_gauntlet", iron_ingot=8, emerald=2, amethyst_shard=4, diamond=1)
make("star_circlet", gold_ingot=4, amethyst_shard=6, diamond=2, ghast_tear=1)
make("comet_mantle", wool=6, amethyst_shard=6, phantom_membrane=4, ender_eye=2)
make("nebula_glove", leather=2, amethyst_shard=8, ender_eye=2, diamond=2)
make("frost_gauntlet", iron_ingot=4, blue_ice=2, snowball=8, diamond=1)
make("photon_bracer", iron_ingot=5, glowstone_dust=8, amethyst_shard=2, diamond=2)
make("rift_bracer", gold_ingot=4, ender_pearl=4, ender_eye=2, diamond=2)
make("chrono_gauntlet", clock=2, gold_ingot=4, echo_shard=1, diamond=1)
make("jet_pack", iron_ingot=10, firework_rocket=8, blaze_powder=4, redstone=4)
make("missile_rack", iron_ingot=10, gunpowder=8, dispenser=1, redstone=6)
make("helper_arms", iron_ingot=16, piston=4, copper_ingot=8, redstone=8)
make("storm_cape", wool=8, phantom_membrane=2, lightning_rod=1, breeze_rod=2)
make("umbral_gauntlet", obsidian=6, ink_sac=8, echo_shard=1, diamond=2)
make("laser_visor", gold_ingot=3, glass_pane=2, redstone=6, blaze_powder=2)
make("spirit_gauntlet", iron_ingot=4, amethyst_shard=6, glowstone_dust=8, diamond=2)
make("elastic_gauntlet", slime_ball=8, leather=4, string=4)
make("beast_claws", iron_ingot=8, leather=4, bone=4)
make("ninja_bracer", iron_ingot=6, leather=3, ink_sac=4, gunpowder=2)
make("light_ring", gold_ingot=2, emerald=3, glowstone_dust=8, diamond=1)
make("grapple_launcher", iron_ingot=6, tripwire_hook=2, string=8, gunpowder=4)
make("tactical_visor", iron_ingot=4, glass_pane=2, redstone=6, amethyst_shard=2)
make("holo_watch", clock=1, compass=1, gold_ingot=2, amethyst_shard=3)
make("drone_pack", iron_ingot=8, copper_ingot=6, redstone=8, ender_eye=1)
make("drill_gauntlet", iron_ingot=8, diamond=3, redstone=4, piston=1)
make("sonic_cannon", iron_ingot=5, note_block=2, amethyst_shard=6, redstone=6)
make("gravity_belt", leather=3, ender_pearl=3, amethyst_shard=6, diamond=1)
make("arrow_launcher", iron_ingot=3, bow=1, arrow=16, tripwire_hook=1)
make("hoverboard", iron_ingot=6, amethyst_shard=6, phantom_membrane=2, slime_ball=2)
make("medic_belt", leather=3, golden_carrot=2, glistering_melon_slice=2, ghast_tear=1)
make("holo_projector", leather=2, glass=4, glowstone_dust=6, amethyst_shard=4)
make("energy_whip", leather=4, string=6, blaze_powder=4, copper_ingot=4)
make("venom_gauntlet", iron_ingot=4, spider_eye=6, slime_ball=4, glass_bottle=2)
make("mech_sentry", iron_block=4, gold_ingot=6, redstone=16, diamond=4, firework_rocket=8)
make("mech_case", iron_block=3, chest=1, piston=4, redstone=16, diamond=4)
make("mech_parts", iron_block=3, ender_pearl=4, firework_rocket=12, redstone=12, diamond=4)
make("mech_nano", iron_block=2, netherite_ingot=1, amethyst_shard=16, echo_shard=1, diamond=6)
make("super_suit", wool=8, iron_ingot=6, diamond=2, amethyst_shard=4)
make("spell_tome", book=1, lapis_lazuli=8, amethyst_shard=4, gold_ingot=2)

# ---------------------------------------------------------------- advancements: most are given by the code (gear/Awards), so their trigger is "impossible"
def adv(name, icon, parent=None, frame="task", criteria=None, **extra):
    o = {"display": {"icon": {"id": icon if ":" in icon else "herovr:" + icon}, "title": {"translate": f"advancement.herovr.{name}"}, "description": {"translate": f"advancement.herovr.{name}.desc"}, "frame": frame} | extra,
        "criteria": criteria or {"done": {"trigger": "minecraft:impossible"}}}
    if parent: o["parent"] = "herovr:" + parent
    js(f"{D}/advancement/{name}.json", o)
adv("root", "heros_bench", criteria={"done": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": "herovr:heros_bench"}]}}}, background="herovr:textures/block/heros_bench_side.png")
adv("suit_up", "sense_mask", "root")
adv("paint", "minecraft:magenta_dye", "root")
adv("super_suit", "super_suit", "suit_up", "goal")
adv("mech", "mech_sentry", "suit_up", "goal")
adv("rift", "rift_bracer", "suit_up")
adv("surge", "laser_visor", "suit_up", "goal")
adv("shadows", "umbral_gauntlet", "suit_up", "goal")
adv("full_set", "star_circlet", "suit_up", "goal")
adv("swing", "web_shooter", "suit_up")
adv("landing", "minecraft:mace", "swing", "goal")
adv("catch", "ricochet_shield", "suit_up")
adv("block", "minecraft:shield", "catch")
adv("punch", "strength_bracer", "suit_up")
adv("throw", "gravity_glove", "suit_up")
adv("cast", "spell_tome", "suit_up")
adv("archmage", "minecraft:enchanted_book", "cast", "challenge", {n: {"trigger": "minecraft:impossible"} for n in ("fire_bolt", "lightning", "ward", "gust", "lift", "quake", "mend", "blink", "slow", "ice_lance", "meteor", "arcane_missiles", "chain_spark", "fangs", "black_hole", "tornado", "tide", "ice_wall", "sunburst", "drain", "transmute", "growth", "swap", "skybound", "haste", "stone_skin", "gather", "phoenix", "echo")})
adv("sigil", "minecraft:feather", "cast", "goal")

# ---------------------------------------------------------------- an empty 9x7x24 room for the automated tests
def nbt_str(s): b = s.encode(); return struct.pack(">H", len(b)) + b
def tag(t, name, payload): return bytes([t]) + nbt_str(name) + payload
ints = lambda v: bytes([3]) + struct.pack(">i", len(v)) + b"".join(struct.pack(">i", i) for i in v)
air = tag(8, "Name", nbt_str("minecraft:air")) + b"\0"
root = tag(3, "DataVersion", struct.pack(">i", 3955)) + tag(9, "size", ints([9, 7, 24])) + tag(9, "palette", bytes([10]) + struct.pack(">i", 1) + air) \
    + tag(9, "blocks", bytes([10]) + struct.pack(">i", 0)) + tag(9, "entities", bytes([10]) + struct.pack(">i", 0)) + b"\0"
with open(path(f"{D}/structure/empty.nbt"), "wb") as f: f.write(gzip.compress(bytes([10]) + nbt_str("") + root, mtime=0))
