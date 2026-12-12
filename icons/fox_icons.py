"""KitsuneT's launcher icons: the fox in each of the styles the old note icons had.

    python icons/fox_icons.py   -> icons/launcher/<key>.png, 432 px, full bleed
                                   (the launcher cuts them to its own shape)

The fox is the one of icons/kitsunet/foreground.svg: the head, the crown, the
eyes and the nose. Everything else is drawn here, so nothing of MargyT's is left.
"""
import math
import os
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

S = 432          # what ships
K = 4            # drawn this many times larger, then shrunk: smooth edges
N = S * K
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "launcher")


def quad(p0, p1, p2, steps=24):
    return [((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0],
             (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1])
            for t in (i / steps for i in range(1, steps + 1))]


# the fox in the svg's own units (512), centred on (256, 272)
HEAD = [(148, 138), (206, 202), (306, 202), (364, 138), (376, 272)] \
    + quad((376, 272), (376, 332), (256, 404)) + quad((256, 404), (136, 332), (136, 272))
CROWN = [(224, 206), (224, 156), (240, 176), (256, 142), (272, 176), (288, 156), (288, 206)]
EYES = [[(200, 282), (228, 292), (214, 304)], [(312, 282), (284, 292), (298, 304)]]
NOSE = (256, 366, 11)


def fox(size=N, scale=0.62, dx=0.0, dy=0.0, sx=1.0, holes=True, crown=True):
    """The fox as a mask: white where it is. [scale] is its height against the icon's."""
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    k = size * scale / (404 - 142)
    cx, cy = size / 2 + dx * size, size / 2 + dy * size

    def at(p):
        return (cx + (p[0] - 256) * k * sx, cy + (p[1] - 273) * k)

    d.polygon([at(p) for p in HEAD], fill=255)
    if crown:
        d.polygon([at(p) for p in CROWN], fill=255)
    if holes:
        for eye in EYES:
            d.polygon([at(p) for p in eye], fill=0)
        x, y = at(NOSE[:2])
        r = NOSE[2] * k
        d.ellipse((x - r, y - r, x + r, y + r), fill=0)
    return m


def solid(colour, size=N):
    return Image.new("RGBA", (size, size), colour)


def put(base, mask, colour):
    base.paste(solid(colour, base.size[0]), (0, 0), mask)
    return base


def shift(mask, x, y):
    return ImageChops.offset(mask, int(x), int(y))


def grow(mask, px):
    return mask.filter(ImageFilter.MaxFilter(int(px) // 2 * 2 + 1))


def outline(mask, px):
    return ImageChops.subtract(grow(mask, px), mask)


def gradient(top, bottom, size=N, angle=90):
    g = Image.new("RGBA", (size, size))
    px = g.load()
    for y in range(size):
        t = y / (size - 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,)
        for x in range(size):
            px[x, y] = c
    return g


def vgrad(top, bottom, size=N):
    """Quicker: one column stretched."""
    col = Image.new("RGBA", (1, size))
    for y in range(size):
        t = y / (size - 1)
        col.putpixel((0, y), tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,))
    return col.resize((size, size))


def save(img, key):
    img.convert("RGB").resize((S, S), Image.LANCZOS).save(os.path.join(OUT, key + ".png"), optimize=True)


MINT, DEEP = (143, 208, 178, 255), (21, 80, 60, 255)

# ------------------------------------------------------------------ the styles


def classic():
    save(put(solid(MINT), fox(), (255, 255, 255, 255)), "classic")


def deled():
    """Drawn by hand: a thick, wobbly black line round a white fox, on mint."""
    img = solid(MINT)
    f = fox(holes=False)
    rnd = random.Random(3)
    wob = Image.new("L", (N, N), 0)
    for _ in range(9):
        wob = ImageChops.lighter(wob, shift(outline(f, 30), rnd.uniform(-9, 9), rnd.uniform(-9, 9)))
    put(img, wob, (0, 0, 0, 255))
    put(img, f, (255, 255, 255, 255))
    eyes = ImageChops.subtract(f, fox())
    put(img, grow(eyes, 10), (0, 0, 0, 255))
    save(img, "deled")


def deltakitsunet():
    """Black, the fox built of blue blocks."""
    img = solid((0, 0, 0, 255))
    f = fox()
    blocks = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(blocks)
    step = N // 14
    rnd = random.Random(5)
    for y in range(0, N, step):
        for x in range(0, N, step):
            b = rnd.choice([(20, 60, 200), (30, 90, 240), (60, 140, 255), (10, 40, 150), (90, 180, 255)])
            d.rectangle((x, y, x + step - 4 * K, y + step - 4 * K), fill=b + (255,))
    img.paste(blocks, (0, 0), f)
    save(img, "deltakitsunet")


def doodle():
    """Black, the fox scribbled in white chalk."""
    img = solid((0, 0, 0, 255))
    f = fox(holes=False)
    rnd = random.Random(7)
    line = Image.new("L", (N, N), 0)
    for _ in range(6):
        line = ImageChops.lighter(line, shift(outline(f, 10), rnd.uniform(-10, 10), rnd.uniform(-10, 10)))
    # hatching inside
    hatch = Image.new("L", (N, N), 0)
    d = ImageDraw.Draw(hatch)
    for i in range(-N, N, 34 * K // 2):
        d.line((i, 0, i + N, N), fill=170, width=3 * K)
    line = ImageChops.lighter(line, ImageChops.multiply(hatch, f.point(lambda v: 255 if v else 0)))
    put(img, line, (255, 255, 255, 255))
    save(img, "doodle")


def dot_mask(mask, pitch, r):
    dots = Image.new("L", (N, N), 0)
    d = ImageDraw.Draw(dots)
    for y in range(pitch // 2, N, pitch):
        for x in range(pitch // 2, N, pitch):
            if mask.getpixel((x, y)) > 128:
                d.ellipse((x - r, y - r, x + r, y + r), fill=255)
    return dots


def dotted():
    """White, the fox in grey dots, like a dot-matrix display."""
    img = solid((255, 255, 255, 255))
    put(img, dot_mask(fox(), 13 * K, 5 * K), (90, 90, 90, 255))
    save(img, "dotted")


def holo(size=N):
    """A holographic foil: bands of colour across the diagonal."""
    g = Image.new("RGBA", (size, size))
    px = g.load()
    stops = [(120, 160, 255), (255, 170, 230), (255, 255, 255), (150, 240, 255), (190, 140, 255), (255, 255, 255)]
    small = 128
    t_img = Image.new("RGBA", (small, small))
    tp = t_img.load()
    for y in range(small):
        for x in range(small):
            t = ((x + y) / (2 * small) * (len(stops) - 1)) % (len(stops) - 1)
            i = int(t)
            f = t - i
            a, b = stops[i], stops[i + 1]
            tp[x, y] = tuple(int(a[j] + (b[j] - a[j]) * f) for j in range(3)) + (255,)
    return t_img.resize((size, size), Image.BICUBIC)


def glamour():
    img = vgrad((40, 40, 46), (10, 10, 12))
    f = fox()
    img.paste(holo(), (0, 0), f)
    save(img, "glamour")


def glitch():
    img = solid((0, 170, 255, 255))
    f = fox()
    put(img, shift(f, -22 * K // 2, 10 * K // 2), (40, 255, 120, 255))
    put(img, shift(f, 22 * K // 2, -10 * K // 2), (120, 40, 220, 255))
    put(img, f, (255, 255, 255, 255))
    save(img, "glitch")


def google():
    img = solid((255, 255, 255, 255))
    f = fox()
    left = Image.new("L", (N, N), 0)
    ImageDraw.Draw(left).rectangle((0, 0, N // 2, N), fill=255)
    put(img, ImageChops.multiply(f, left), (26, 115, 232, 255))
    put(img, ImageChops.subtract(f, left), (138, 180, 248, 255))
    save(img, "google")


def govno():
    """Pink, the fox white with a soft shadow, a few hearts about."""
    img = vgrad((250, 214, 228), (238, 190, 210))
    f = fox()
    put(img, shift(f, 0, 18 * K // 2).filter(ImageFilter.GaussianBlur(14 * K)), (200, 120, 150, 255))
    put(img, f, (255, 255, 255, 255))
    d = ImageDraw.Draw(img)
    for x, y, r in ((0.18, 0.2, 26), (0.82, 0.78, 20), (0.8, 0.22, 14)):
        x, y, r = x * N, y * N, r * K
        d.ellipse((x - r, y - r, x, y), fill=(255, 120, 170, 255))
        d.ellipse((x, y - r, x + r, y), fill=(255, 120, 170, 255))
        d.polygon([(x - r, y - r / 2), (x + r, y - r / 2), (x, y + r)], fill=(255, 120, 170, 255))
    save(img, "govno")


def bricks():
    img = solid((236, 233, 226, 255))
    d = ImageDraw.Draw(img)
    h, w = 34 * K, 78 * K
    for row, y in enumerate(range(0, N, h)):
        off = (row % 2) * w // 2
        for x in range(-w, N + w, w):
            d.rectangle((x + off + 3 * K, y + 3 * K, x + off + w - 3 * K, y + h - 3 * K), fill=(248, 246, 241, 255))
    return img


def grafiti():
    img = bricks()
    spray = Image.new("L", (N, N), 0)
    d = ImageDraw.Draw(spray)
    for i, x in enumerate(range(-40 * K, N + 80 * K, 70 * K)):
        d.ellipse((x, -120 * K + (i % 2) * 30 * K, x + 150 * K, 120 * K + (i % 2) * 40 * K), fill=255)
    put(img, spray.filter(ImageFilter.GaussianBlur(6 * K)), (40, 230, 150, 255))
    f = fox()
    put(img, shift(f, 0, 10 * K).filter(ImageFilter.GaussianBlur(10 * K)), (0, 0, 0, 90))
    put(img, f, (255, 255, 255, 255))
    save(img, "grafiti")


def pixels(img, cell):
    small = img.resize((N // cell, N // cell), Image.NEAREST)
    return small.resize((N, N), Image.NEAREST)


def kitsunetcraft():
    """Dirt and grass, the fox in dark-green pixels."""
    rnd = random.Random(11)
    g = 16
    tile = Image.new("RGBA", (g, g))
    for y in range(g):
        for x in range(g):
            if y < 4 + (x * 7 % 3):
                c = rnd.choice([(96, 168, 60), (110, 186, 70), (80, 150, 50)])
            else:
                c = rnd.choice([(134, 96, 67), (121, 85, 58), (150, 108, 74), (110, 110, 110)])
            tile.putpixel((x, y), c + (255,))
    img = tile.resize((N, N), Image.NEAREST)
    f = fox(scale=0.6).resize((g, g), Image.BILINEAR).point(lambda v: 255 if v > 110 else 0).resize((N, N), Image.NEAREST)
    shade = Image.new("RGBA", (g, g))
    for y in range(g):
        for x in range(g):
            shade.putpixel((x, y), rnd.choice([(20, 90, 30), (30, 110, 40), (15, 70, 25)]) + (255,))
    img.paste(shade.resize((N, N), Image.NEAREST), (0, 0), f)
    save(img, "kitsunetcraft")


def cookie_mask(r, points=12, depth=0.1, size=N):
    m = Image.new("L", (size, size), 0)
    c = size / 2
    pts = []
    for i in range(720):
        a = i / 720 * 2 * math.pi
        k = 1 - depth * (0.5 - 0.5 * math.cos(a * points))
        pts.append((c + math.cos(a) * r * k, c + math.sin(a) * r * k))
    ImageDraw.Draw(m).polygon(pts, fill=255)
    return m


def margyrial3():
    """Kitsurial 3: dark green, a mint cookie, the fox dark on it."""
    img = solid((31, 105, 76, 255))
    put(img, cookie_mask(N * 0.42, 12, 0.12), (190, 238, 214, 255))
    put(img, fox(scale=0.5), (16, 60, 44, 255))
    save(img, "margyrial3")


def scallop(mask, r):
    """The fox's edge in soft scallops, as Material You draws its shapes."""
    return mask.filter(ImageFilter.GaussianBlur(r)).point(lambda v: 255 if v > 100 else 0)


def margyrialyou():
    img = solid((206, 240, 225, 255))
    put(img, scallop(fox(holes=False), 18 * K), (24, 84, 62, 255))
    holes = ImageChops.subtract(fox(holes=False), fox())
    put(img, holes, (206, 240, 225, 255))
    save(img, "margyrialyou")


def material3():
    img = solid(MINT)
    put(img, fox(), (226, 246, 234, 255))
    save(img, "material3")


def materialyou():
    img = solid((140, 170, 140, 255))
    put(img, scallop(grow(fox(holes=False), 40 * K), 30 * K), (114, 146, 116, 255))
    put(img, fox(), (200, 224, 200, 255))
    save(img, "materialyou")


def mteam():
    img = vgrad((10, 40, 110), (20, 150, 230))
    f = fox(scale=0.56, dy=0.03)
    put(img, f, (255, 255, 255, 255))
    d = ImageDraw.Draw(img)
    x, y, r = N * 0.7, N * 0.23, 46 * K
    d.ellipse((x - r, y - r, x + r, y + r), fill=(255, 255, 255, 255))
    r2 = r - 14 * K
    d.ellipse((x - r2, y - r2, x + r2, y + r2), fill=(25, 70, 160, 255))
    save(img, "mteam")


def shine():
    img = vgrad((236, 240, 247), (176, 184, 198))
    f = fox()
    put(img, shift(f, 0, 16 * K).filter(ImageFilter.GaussianBlur(14 * K)), (90, 100, 120, 140))
    body = vgrad((255, 255, 255), (214, 222, 236))
    img.paste(body, (0, 0), f)
    save(img, "shine")


def terminal():
    from PIL import ImageFont
    img = solid((26, 25, 21, 255))
    d = ImageDraw.Draw(img)
    try:
        font = ImageFont.truetype("consola.ttf", 26 * K)
    except Exception:
        font = ImageFont.load_default()
    lines = ["KITSUNET_TIKTOK", "HOST localhost   [OK]", "section .text    [OK]", "global main      [OK]",
             "main: call fox   [OK]", "mov eax, 0x4B54  [OK]", "jmp fyp          [OK]", "sections .local  [OK]",
             "add rax, likes   [OK]", "remote update    [OK]", "patch apply      [OK]", "> kitsunet --run_"]
    for i, t in enumerate(lines):
        d.text((24 * K, (20 + i * 34) * K), t, fill=(150, 140, 110, 255), font=font)
    put(img, fox(scale=0.58), (196, 150, 70, 255))
    save(img, "terminal")


def leopard(size=N, seed=13, base=(222, 160, 90)):
    img = solid(base + (255,), size)
    d = ImageDraw.Draw(img)
    rnd = random.Random(seed)
    for _ in range(int(120 * (size / N) ** 0) ):
        x, y = rnd.uniform(0, size), rnd.uniform(0, size)
        r = rnd.uniform(26, 44) * size / N * K
        for a in range(0, 360, 60):
            if rnd.random() < 0.8:
                ax, ay = x + math.cos(math.radians(a)) * r, y + math.sin(math.radians(a)) * r
                d.ellipse((ax - r * 0.42, ay - r * 0.3, ax + r * 0.42, ay + r * 0.3), fill=(60, 34, 20, 255))
        d.ellipse((x - r * 0.55, y - r * 0.55, x + r * 0.55, y + r * 0.55), fill=(176, 104, 50, 255))
    return img


def tigr():
    img = leopard(seed=13)
    f = fox(scale=0.6)
    put(img, grow(f, 26 * K), (40, 24, 14, 255))
    put(img, grow(f, 10 * K), (255, 236, 190, 255))
    img.paste(leopard(seed=29, base=(255, 214, 120)), (0, 0), f)
    save(img, "tigr")


def tiktok():
    img = solid((0, 0, 0, 255))
    f = fox()
    put(img, shift(f, -9 * K, -6 * K), (37, 244, 238, 255))
    put(img, shift(f, 9 * K, 6 * K), (254, 44, 85, 255))
    put(img, f, (255, 255, 255, 255))
    save(img, "tiktok")


def tilcayo():
    """Толстый лис: the fox, wider than it should be, on warm sand."""
    img = vgrad((246, 200, 140), (214, 150, 90))
    f = fox(scale=0.56, sx=1.38, dy=0.02)
    put(img, shift(f, 0, 14 * K).filter(ImageFilter.GaussianBlur(12 * K)), (120, 70, 30, 120))
    put(img, f, (232, 108, 40, 255))
    holes = ImageChops.subtract(fox(scale=0.56, sx=1.38, dy=0.02, holes=False), f)
    put(img, holes, (255, 255, 255, 255))
    save(img, "tilcayo")


def yaai():
    """A sky, a green hill, and the fox in blue under a heap of error windows."""
    img = vgrad((60, 130, 230), (170, 210, 250))
    d = ImageDraw.Draw(img)
    d.ellipse((-N * 0.4, N * 0.62, N * 1.4, N * 1.6), fill=(70, 160, 60, 255))
    d.ellipse((N * 0.1, N * 0.1, N * 0.45, N * 0.22), fill=(255, 255, 255, 200))
    put(img, fox(scale=0.5, dx=0.1, dy=0.05), (40, 90, 200, 255))
    for i in range(4):
        x, y = N * (0.08 + i * 0.07), N * (0.3 + i * 0.07)
        w, h = N * 0.38, N * 0.18
        d.rectangle((x, y, x + w, y + h), fill=(236, 233, 216, 255), outline=(0, 50, 160, 255), width=3 * K)
        d.rectangle((x, y, x + w, y + h * 0.22), fill=(10, 80, 210, 255))
        d.ellipse((x + w * 0.08, y + h * 0.38, x + w * 0.08 + h * 0.42, y + h * 0.8), fill=(220, 30, 30, 255))
        d.rectangle((x + w * 0.3, y + h * 0.48, x + w * 0.85, y + h * 0.56), fill=(90, 90, 90, 255))
    save(img, "yaai")


ALL = [classic, deled, deltakitsunet, doodle, dotted, glamour, glitch, google, govno, grafiti,
       kitsunetcraft, margyrial3, margyrialyou, material3, materialyou, mteam, shine, terminal,
       tigr, tiktok, tilcayo, yaai]

if __name__ == "__main__":
    for make in ALL:
        make()
        print("made", make.__name__)
