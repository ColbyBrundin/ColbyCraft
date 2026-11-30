"""Draws the ruby textures by recoloring vanilla's diamond set (items, block,
worn armor) and iron ore's flecks.
Usage: python -I tools/ruby_textures.py <extracted>/assets/minecraft/textures src/main/resources/assets/colbycraft/textures [preview.png]"""
import colorsys, os, struct, sys, zlib

SRC, OUT = sys.argv[1], sys.argv[2]
PREVIEW = sys.argv[3] if len(sys.argv) > 3 else None

def read(path):
    data = open(path, "rb").read()
    pos, idat, plte, trns = 8, b"", None, None
    while pos < len(data):
        n, kind = struct.unpack(">I4s", data[pos:pos + 8]); body = data[pos + 8:pos + 8 + n]; pos += 12 + n
        if kind == b"IHDR": w, h, depth, ct, _, _, lace = struct.unpack(">IIBBBBB", body)
        elif kind == b"PLTE": plte = body
        elif kind == b"tRNS": trns = body
        elif kind == b"IDAT": idat += body
    assert lace == 0 and depth <= 8, path
    ch = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ct]
    raw, bpp, stride = zlib.decompress(idat), max(1, ch * depth // 8), (w * ch * depth + 7) // 8
    prev, px = bytearray(stride), []
    for y in range(h):
        f, line = raw[y * (stride + 1)], bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - bpp] if i >= bpp else 0; b = prev[i]; c = prev[i - bpp] if i >= bpp else 0
            if f == 1: p = a
            elif f == 2: p = b
            elif f == 3: p = (a + b) // 2
            elif f == 4:
                e = a + b - c; pa, pb, pc = abs(e - a), abs(e - b), abs(e - c)
                p = a if pa <= pb and pa <= pc else b if pb <= pc else c
            else: p = 0
            line[i] = (line[i] + p) & 255
        prev, vals = line, []
        for x in range(w * ch):
            vals.append(line[x] if depth == 8 else (line[x * depth // 8] >> (8 - depth - (x * depth) % 8)) & ((1 << depth) - 1))
        for x in range(w):
            v = vals[x * ch:x * ch + ch]
            if ct == 3:
                px.append((*plte[v[0] * 3:v[0] * 3 + 3], trns[v[0]] if trns and v[0] < len(trns) else 255))
            elif ct in (0, 4):
                g = v[0] * 255 // ((1 << depth) - 1)
                al = v[1] if ct == 4 else (0 if trns and struct.unpack(">H", trns)[0] == v[0] else 255)
                px.append((g, g, g, al))
            elif ct == 2:
                px.append((*v, 0 if trns and tuple(v) == struct.unpack(">HHH", trns) else 255))
            else: px.append(tuple(v))
    return w, h, px

def write(path, w, h, px):
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    raw = b"".join(b"\0" + b"".join(bytes(p) for p in px[y * w:(y + 1) * w]) for y in range(h))
    def chunk(k, b): return struct.pack(">I", len(b)) + k + b + struct.pack(">I", zlib.crc32(k + b))
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

# Brightness -> ruby. Dark outline, deep red body, bright red, pink-white glint.
STOPS = [(0.0, (24, 2, 8)), (0.18, (72, 6, 18)), (0.40, (140, 12, 30)), (0.62, (205, 24, 44)),
         (0.80, (240, 70, 80)), (0.92, (255, 150, 152)), (1.0, (255, 236, 234))]
def lum(p): return (0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]) / 255
def ruby(t):
    for (a, ca), (b, cb) in zip(STOPS, STOPS[1:]):
        if t <= b:
            k = (t - a) / (b - a)
            return tuple(round(x + (y - x) * k) for x, y in zip(ca, cb))
    return STOPS[-1][1]

def recolor(p):
    if p[3] == 0: return p
    h, s, _ = colorsys.rgb_to_hsv(*(c / 255 for c in p[:3]))
    if s > 0.12 and not 110 <= h * 360 <= 260: return p      # sticks and other warm parts
    return (*ruby(lum(p)), p[3])

made = []
def diamond(rel, new):
    w, h, px = read(os.path.join(SRC, rel)); out = [recolor(p) for p in px]
    write(os.path.join(OUT, new), w, h, out); made.append((new, w, h, out))

def ore(ore_rel, rock_rel, new):
    w, h, px = read(os.path.join(SRC, ore_rel)); _, _, rock = read(os.path.join(SRC, rock_rel))
    # Only the beige metal. The gray shading around it stays as it is.
    sat = lambda p: colorsys.rgb_to_hsv(*(c / 255 for c in p[:3]))[1]
    fleck = [i for i in range(w * h) if px[i][:3] != rock[i][:3] and sat(px[i]) > 0.12]
    lo, hi = min(lum(px[i]) for i in fleck), max(lum(px[i]) for i in fleck)
    out = list(px)
    for i in fleck:
        out[i] = (*ruby(0.14 + 0.74 * (lum(px[i]) - lo) / (hi - lo)), 255)
    write(os.path.join(OUT, new), w, h, out); made.append((new, w, h, out))

for n in ("", "_sword", "_spear", "_spear_in_hand", "_pickaxe", "_axe", "_shovel", "_hoe", "_helmet", "_chestplate", "_leggings", "_boots"):
    diamond(f"item/diamond{n}.png", f"item/ruby{n}.png")
diamond("block/diamond_block.png", "block/ruby_block.png")
for layer in ("humanoid", "humanoid_baby", "humanoid_leggings"):
    diamond(f"entity/equipment/{layer}/diamond.png", f"entity/equipment/{layer}/ruby.png")
ore("block/iron_ore.png", "block/stone.png", "block/ruby_ore.png")
ore("block/deepslate_iron_ore.png", "block/deepslate.png", "block/deepslate_ruby_ore.png")
print(len(made), "textures")

if PREVIEW:
    S, tile = 6, 16 * 6 + 8
    icons = [m for m in made if m[1] <= 32 and m[2] <= 32]
    cols = 6; W, H = cols * tile, -(-len(icons) // cols) * tile
    img = [(90, 90, 90, 255)] * (W * H)
    for k, (_, w, h, px) in enumerate(icons):
        s = S * 16 // w
        for y in range(h * s):
            for x in range(w * s):
                p = px[(y // s) * w + x // s]
                if p[3]: img[((k // cols) * tile + y) * W + (k % cols) * tile + x] = p
    write(PREVIEW, W, H, img)
