"""KitsuneT's gifts: nine small pictures in the fox's colours, on a transparent ground.

    python icons/gifts/make_gifts.py    -> icons/gifts/<id>.png (256 px) and sheet.png

Nothing here is MargyT's: every shape is drawn in this file. The fox head is the one of
icons/fox_icons.py (the same outline as the app's icon).
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))
import fox_icons  # noqa: E402

S = 256
K = 4
N = S * K
ORANGE, DEEP, CREAM, INK, RED, GOLD, TEAL = "#FF8A3D", "#E0561B", "#FFF1E2", "#2A1F1A", "#D93B2B", "#FFC83D", "#5EE0D0"


def canvas():
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def done(img, name):
    img = img.resize((S, S), Image.LANCZOS)
    img.save(os.path.join(HERE, name + ".png"))
    return img


def p(*xy):
    return [(x * K, y * K) for x, y in xy]


def box(x0, y0, x1, y1):
    return (x0 * K, y0 * K, x1 * K, y1 * K)


def shadow(img, strength=60):
    """A soft shadow under whatever is drawn, so it sits on any background."""
    alpha = img.split()[3].filter(ImageFilter.GaussianBlur(10 * K))
    dark = Image.new("RGBA", img.size, (30, 15, 5, 0))
    dark.putalpha(alpha.point(lambda a: int(a * strength / 255)))
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.alpha_composite(dark, (0, 6 * K))
    out.alpha_composite(img)
    return out


def plume(d, a, b, c, width, body, tip, tip_part=0.30, rim=None):
    """A fluffy tail along a quadratic curve a-b-c: it swells, then rounds off at the tip."""
    steps = 90
    marks = []
    for i in range(steps + 1):
        t = i / steps
        x = (1 - t) ** 2 * a[0] + 2 * (1 - t) * t * b[0] + t * t * c[0]
        y = (1 - t) ** 2 * a[1] + 2 * (1 - t) * t * b[1] + t * t * c[1]
        r = width * (0.35 + 0.65 * math.sin(math.pi * min(1.0, 0.12 + 0.92 * t)) ** 0.75)
        marks.append((x, y, r, tip if t > 1 - tip_part else body))
    if rim:  # the outline first, all of it, so it does not show between the dabs
        for x, y, r, _ in marks:
            d.ellipse(box(x - r - 2.5, y - r - 2.5, x + r + 2.5, y + r + 2.5), fill=rim)
    for x, y, r, colour in marks:
        d.ellipse(box(x - r, y - r, x + r, y + r), fill=colour)


def onigiri():
    img, d = canvas()
    # a rice ball: a rounded triangle with a band of seaweed, and a fox's ears for a topping
    # the triangle's corners rounded: the inner triangle, widened by a circle at each corner
    corners = ((128, 58), (204, 188), (52, 188))
    d.polygon(p(*corners), fill=CREAM)
    for x, y in corners:
        d.ellipse(box(x - 24, y - 24, x + 24, y + 24), fill=CREAM)
    for (x0, y0), (x1, y1) in ((corners[0], corners[1]), (corners[1], corners[2]), (corners[2], corners[0])):
        dx, dy = y1 - y0, x0 - x1
        n = math.hypot(dx, dy)
        dx, dy = dx / n * 24, dy / n * 24
        d.polygon(p((x0, y0), (x1, y1), (x1 + dx, y1 + dy), (x0 + dx, y0 + dy)), fill=CREAM)
    d.rounded_rectangle(box(76, 156, 180, 214), 10 * K, fill=INK)
    d.rounded_rectangle(box(76, 156, 180, 168), 8 * K, fill="#3E2F27")
    d.polygon(p((100, 98), (108, 66), (126, 90)), fill=ORANGE)
    d.polygon(p((156, 98), (148, 66), (130, 90)), fill=ORANGE)
    d.ellipse(box(96, 90, 160, 138), fill=ORANGE)
    d.ellipse(box(110, 108, 118, 118), fill=INK)
    d.ellipse(box(138, 108, 146, 118), fill=INK)
    d.ellipse(box(124, 120, 132, 128), fill=INK)
    return done(shadow(img), "fox_onigiri")


def lantern():
    img, d = canvas()
    d.line(p((128, 14), (128, 52)), fill=INK, width=5 * K)
    d.rounded_rectangle(box(98, 46, 158, 66), 6 * K, fill=INK)
    d.ellipse(box(48, 56, 208, 214), fill=RED)
    d.ellipse(box(70, 56, 186, 214), fill="#EE5A3A")
    d.ellipse(box(92, 56, 164, 214), fill="#FF7A4A")
    for x0 in (48, 70, 92):
        d.arc(box(x0, 56, 256 - x0, 214), 90, 270, fill="#A82418", width=3 * K)
        d.arc(box(x0, 56, 256 - x0, 214), 270, 90, fill="#A82418", width=3 * K)
    d.rounded_rectangle(box(98, 200, 158, 220), 6 * K, fill=INK)
    d.line(p((128, 220), (128, 246)), fill=GOLD, width=4 * K)
    for dx in (-10, 0, 10):
        d.line(p((128, 236), (128 + dx, 252)), fill=GOLD, width=3 * K)
    # the fox's mark glows on the paper
    head = fox_icons.fox(size=N, scale=0.30, dy=0.0, crown=False)
    glow = Image.new("RGBA", (N, N), (255, 236, 170, 0))
    glow.putalpha(head.point(lambda v: int(v * 0.85)))
    img.alpha_composite(glow, (0, 6 * K))
    return done(shadow(img), "fox_lantern")


def tail():
    img, d = canvas()
    # a fluffy tail curling up, with a cream tip
    plume(d, (60, 232), (24, 120), (176, 36), 40, ORANGE, CREAM, 0.26, rim=DEEP)
    plume(d, (78, 226), (50, 126), (168, 54), 22, "#FF9F5C", "#FFFFFF", 0.0)
    return done(shadow(img), "fox_tail")


def mask():
    img, d = canvas()
    # ears, then the white face with the red marks of a kitsune mask
    d.polygon(p((44, 118), (58, 22), (112, 80)), fill=CREAM, outline=INK)
    d.polygon(p((212, 118), (198, 22), (144, 80)), fill=CREAM, outline=INK)
    d.polygon(p((62, 104), (66, 52), (98, 84)), fill=RED)
    d.polygon(p((194, 104), (190, 52), (158, 84)), fill=RED)
    face = [(40, 112), (88, 86), (168, 86), (216, 112), (206, 176)] + [(206 - 78 * (1 - math.cos(a)) / 1.0 * 0, 0) for a in ()]
    d.polygon(p(*face, (128, 236), (50, 176)), fill=CREAM, outline=INK)
    d.line(p((40, 112), (88, 86), (168, 86), (216, 112), (206, 176), (128, 236), (50, 176), (40, 112)), fill=INK, width=4 * K)
    for sx in (-1, 1):
        cx = 128 + sx * 44
        d.polygon(p((cx - sx * 24, 136), (cx + sx * 26, 120), (cx + sx * 18, 144)), fill=INK)
        d.line(p((cx + sx * 4, 158), (cx + sx * 32, 176), (cx + sx * 46, 200)), fill=RED, width=6 * K)
        d.line(p((cx + sx * 8, 168), (cx + sx * 38, 190)), fill=RED, width=5 * K)
    d.ellipse(box(114, 184, 142, 204), fill=INK)
    d.line(p((128, 100), (128, 140)), fill=RED, width=7 * K)
    return done(shadow(img), "fox_mask")


def torii():
    img, d = canvas()
    d.polygon(p((16, 70), (240, 70), (226, 92), (30, 92)), fill=RED)
    d.polygon(p((4, 52), (252, 52), (240, 74), (16, 74)), fill=INK)
    d.rectangle(box(40, 104, 216, 124), fill=RED)
    for x in (62, 178):
        d.rectangle(box(x, 92, x + 20, 238), fill=RED)
        d.rectangle(box(x - 6, 226, x + 26, 240), fill=INK)
    d.rectangle(box(112, 92, 144, 124), fill=INK)
    d.ellipse(box(120, 100, 136, 116), fill=GOLD)
    return done(shadow(img), "fox_torii")


def orb():
    img, d = canvas()
    # fox fire: a ball of pale blue flame with a tongue on top
    glow = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse(box(26, 36, 230, 240), fill=(94, 224, 208, 110))
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(14 * K)))
    d.polygon(p((128, 10), (162, 74), (212, 120), (200, 186), (128, 236), (56, 186), (44, 120), (94, 74)), fill=TEAL)
    d.polygon(p((128, 40), (152, 92), (186, 128), (176, 184), (128, 220), (80, 184), (70, 128), (104, 92)), fill="#9AF4EA")
    d.polygon(p((128, 84), (142, 124), (164, 152), (128, 204), (92, 152), (114, 124)), fill="#E8FFFB")
    return done(img, "fox_orb")


def crown():
    img, d = canvas()
    d.polygon(p((26, 206), (26, 96), (80, 150), (128, 60), (176, 150), (230, 96), (230, 206)), fill=GOLD)
    d.polygon(p((26, 206), (26, 96), (60, 128), (60, 206)), fill="#E6A91F")
    d.rounded_rectangle(box(26, 196, 230, 226), 8 * K, fill="#E6A91F")
    for x, y, r in ((26, 96, 14), (128, 60, 16), (230, 96, 14)):
        d.ellipse(box(x - r, y - r, x + r, y + r), fill=ORANGE, outline="#B3780F", width=3 * K)
    for x in (64, 128, 192):
        d.polygon(p((x, 168), (x + 16, 186), (x, 206), (x - 16, 186)), fill=RED, outline="#8A1F14")
    return done(shadow(img), "fox_crown")


def nine():
    img, d = canvas()
    # nine tails fanned out behind the white fox's head
    cx, cy = 128, 176
    for i in range(9):
        a = math.radians(196 + i * (148 / 8))
        tip = (cx + 118 * math.cos(a), cy + 118 * math.sin(a))
        mid = (cx + 78 * math.cos(a - 0.30), cy + 78 * math.sin(a - 0.30))
        plume(d, (cx, cy), mid, tip, 17, ORANGE if i % 2 == 0 else "#FF9F5C", CREAM, 0.28, rim=DEEP)
    head = fox_icons.fox(size=N, scale=0.50, dy=0.20)
    ring = head.filter(ImageFilter.MaxFilter(2 * K + 1))
    outline = Image.new("RGBA", (N, N), INK)
    outline.putalpha(ring)
    img.alpha_composite(outline)
    face = Image.new("RGBA", (N, N), CREAM)
    face.putalpha(head)
    img.alpha_composite(face)
    return done(shadow(img), "fox_nine")


def card():
    img, d = canvas()
    # a small heart with fox ears: the cheap card
    d.polygon(p((48, 92), (58, 28), (104, 66)), fill=ORANGE)
    d.polygon(p((208, 92), (198, 28), (152, 66)), fill=ORANGE)
    d.polygon(p((62, 80), (64, 48), (88, 68)), fill=CREAM)
    d.polygon(p((194, 80), (192, 48), (168, 68)), fill=CREAM)
    d.ellipse(box(28, 58, 132, 162), fill=RED)
    d.ellipse(box(124, 58, 228, 162), fill=RED)
    d.polygon(p((34, 128), (222, 128), (128, 236)), fill=RED)
    d.ellipse(box(60, 74, 84, 98), fill="#FF8A78")
    return done(shadow(img), "fox_card")


ALL = [onigiri, lantern, tail, mask, torii, orb, crown, nine, card]

if __name__ == "__main__":
    pics = [fn() for fn in ALL]
    sheet = Image.new("RGBA", (S * 5, S * 2), (236, 233, 228, 255))
    for i, pic in enumerate(pics):
        sheet.alpha_composite(pic, ((i % 5) * S, (i // 5) * S))
    sheet.convert("RGB").save(os.path.join(HERE, "sheet.png"))
    print("made", len(pics))
