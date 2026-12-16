"""The apes on the disposable vapes: 18x26 pixel grids, one per variant.
. empty  F fur  f face  K black  W white  G gold  H hat (tinted)  S shirt (tinted)  C paper  E ember"""
TOPS = {
    "cap": [".....HHHHHHHH.....",
            "...HHHHHHHHHHHH...",
            "..HHHHHHHWWHHHHH..",
            "..HHHHHHHHHHHHHH..",
            "HHHHHHHHHHHHHHHHH."],
    "pilot": ["....KKKKKKKKKK....",
              "..KKKKKKKGGKKKKK..",
              ".KKKKKKKGGGGKKKKK.",
              ".WWWWWWWWWWWWWWWW.",
              "KKKKKKKKKKKKKKKKKK"],
    "beanie": ["........HH........",
               "....HHHHHHHHHH....",
               "...HHHHHHHHHHHH...",
               "..HHHHHHHHHHHHHH..",
               "..HWHWHWHWHWHWHW.."],
    "back": [".......FFFF.......",
             "....HHHHHHHHHH....",
             "...HHHHHHHHHHHH...",
             "..HHHHHHHHHHHHHH..",
             "..HHHHHWWWWHHHHH.."],
}
SHADES = ["FFKKKKKKKKKKKKKKFF",
          "fFKKKWKKKKKKWKKKFf",
          "fFFKKKKKFFKKKKKFFf"]
LIDS = ["FFFKKKKffffKKKKFFF",
        "fFfWKKffffffWKKfFf",
        "fFFffffFFFFffffFFf"]
CIG = ".FfffKKKKKKKffCCCE"
GRIN = ".FffKKKKKKKKKKffF."
FACE_TOP = [".FFFFFFffffFFFFFF.",
            "FFFFFffffffffFFFFF"]
NOSE = [".FFffffffffffffFF.",
        ".FFfffKKffKKfffFF.",
        ".FffffffffffffffF."]
LOW = [".FFffffffffffffFF.",
       "..FFffffffffffFF..",
       "...FFFFFFFFFFFF...",
       ".....FFFFFFFF.....",
       "...SSSSFFFFSSSS...",
       ".SSSSGSSFFSSGSSSS.",
       "SSSSSSGSSSSGSSSSSS",
       "SSSSSSSGGGGSSSSSSS",
       "SSSSSSSSSSSSSSSSSS",
       "SSSSSSSSSSSSSSSSSS",
       "SSSSSSSSSSSSSSSSSS",
       "SSSSSSSSSSSSSSSSSS"]
VARIANTS = [("cap", SHADES, CIG), ("pilot", SHADES, GRIN), ("beanie", LIDS, CIG), ("back", SHADES, CIG)]


def grid(v):
    top, eyes, mouth = VARIANTS[v]
    g = TOPS[top] + FACE_TOP + eyes + NOSE + [mouth] + LOW
    assert len(g) == 26 and all(len(r) == 18 for r in g), (v, [len(r) for r in g])
    return g


if __name__ == "__main__":
    import sys
    if sys.argv[1] == "java":
        print("    private static final String[][] APES = {")
        for v in range(len(VARIANTS)):
            print("            {" + ",\n             ".join('"%s"' % r for r in grid(v)) + "},")
        print("    };")
    else:
        from PIL import Image
        col = {"F": (107, 62, 30), "f": (242, 201, 160), "K": (20, 20, 22), "W": (240, 240, 240), "G": (230, 180, 40),
               "C": (238, 232, 220), "E": (255, 110, 30)}
        shells = [(57, 255, 20), (0, 229, 255), (255, 20, 147), (188, 19, 254)]
        hats = [(0, 229, 255), (255, 0, 255), (255, 240, 31), (57, 255, 20)]
        out = Image.new("RGB", (4 * 24 * 8, 34 * 8), (40, 40, 46))
        for v in range(4):
            sh = shells[v]
            im = Image.new("RGB", (22, 32), sh)
            shirt = tuple(int(c * 0.4) for c in sh)
            for r, row in enumerate(grid(v)):
                for c, ch in enumerate(row):
                    if ch == ".": continue
                    p = hats[v] if ch == "H" else shirt if ch == "S" else col[ch]
                    im.putpixel((c + 2, r + 3), p)
            out.paste(im.resize((22 * 8, 32 * 8), Image.NEAREST), (v * 24 * 8, 8))
        out.save(sys.argv[2])
