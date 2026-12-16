"""Draws the bar icons for joint and bong in the style of the others (white glyph, 128x128)."""
import math, sys
from PIL import Image, ImageDraw

S = 4  # supersampling
W = 128 * S
WHITE = (255, 255, 255, 255)
DIM = (255, 255, 255, 150)


def squiggle(d, x, y, h, width=3):
    pts = []
    for i in range(41):
        t = i / 40
        pts.append(((x + 5 * math.sin(t * math.pi * 2.2)) * S, (y - t * h) * S))
    d.line(pts, fill=DIM, width=width * S, joint="curve")


def poly_along(p0, p1, r0, r1):
    """A quad (trapezoid) from p0 to p1, half-width r0 at p0 and r1 at p1."""
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    l = math.hypot(dx, dy)
    nx, ny = -dy / l, dx / l
    return [((p0[0] + nx * r0) * S, (p0[1] + ny * r0) * S), ((p1[0] + nx * r1) * S, (p1[1] + ny * r1) * S),
            ((p1[0] - nx * r1) * S, (p1[1] - ny * r1) * S), ((p0[0] - nx * r0) * S, (p0[1] - ny * r0) * S)]


def lerp(a, b, t):
    return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)


def joint(path):
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    a, b = (10, 102), (108, 44)  # mouth end -> far end
    # crutch (separate, like the cigarette's filter), then a gap, then the cone getting wider
    d.polygon(poly_along(a, lerp(a, b, 0.17), 7, 7), fill=WHITE)
    d.polygon(poly_along(lerp(a, b, 0.21), lerp(a, b, 0.88), 7, 15), fill=WHITE)
    # the burning end: a short twisted knot
    d.polygon(poly_along(lerp(a, b, 0.89), lerp(a, b, 0.95), 14, 6), fill=DIM)
    d.polygon(poly_along(lerp(a, b, 0.94), lerp(a, b, 1.0), 4, 2), fill=DIM)
    squiggle(d, 110, 34, 26)
    im.resize((128, 128), Image.LANCZOS).save(path)


def bong(path):
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    s = lambda pts: [(x * S, y * S) for x, y in pts]
    # neck with mouth ring
    d.rectangle(s([(57, 18), (71, 70)]), fill=WHITE)
    d.rectangle(s([(53, 14), (75, 20)]), fill=WHITE)
    # ice notches (cut out)
    d.rectangle(s([(57, 40), (60, 43)]), fill=(0, 0, 0, 0))
    d.rectangle(s([(68, 40), (71, 43)]), fill=(0, 0, 0, 0))
    # beaker
    d.polygon(s([(57, 66), (71, 66), (94, 110), (34, 110)]), fill=WHITE)
    d.rounded_rectangle(s([(30, 106), (98, 116)]), radius=3 * S, fill=WHITE)
    # water line inside
    d.polygon(s([(44, 92), (84, 92), (89, 102), (39, 102)]), fill=DIM)
    # down-stem with bowl, out to the left
    d.polygon(poly_along((52, 86), (28, 64), 3.2, 3.2), fill=WHITE)
    d.polygon(s([(17, 58), (37, 58), (33, 67), (21, 67)]), fill=WHITE)
    d.rectangle(s([(19, 55), (35, 59)]), fill=DIM)
    squiggle(d, 27, 50, 28)
    im.resize((128, 128), Image.LANCZOS).save(path)


if __name__ == "__main__":
    out = sys.argv[1]
    joint(out + "/joint.png")
    bong(out + "/bong.png")
