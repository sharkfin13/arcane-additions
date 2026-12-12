"""Item textures of the Minotaur Meat (raw and cooked): a 16x16 steak with a bone, in the style of the vanilla meats."""
from PIL import Image
import os

d = 'src/main/resources/assets/arcane_additions/textures/item/'
os.makedirs(d, exist_ok=True)

# a steak outline on a 16x16 grid: M = meat, F = fat rim, B = bone, S = shine, '.' = clear
SHAPE = [
    "................",
    "....FFFFFF......",
    "..FFMMMMMMFF....",
    ".FMMMMMMMMMMF...",
    ".FMMMSMMMMMMMF..",
    "FMMMMMMMMMMMMMF.",
    "FMMMMMMMMMMMMMF.",
    "FMMMMMMMMMMMMMMF",
    ".FMMMMMMMMMMMMMF",
    ".FMMMMMMMMMMMMF.",
    "..FMMMMMMMMMFF..",
    "...FFMMMMFFBB...",
    ".....FFFFBBBB...",
    "..........BB....",
    "................",
    "................",
]


def make(meat, meat2, fat, bone, shine, marble):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(SHAPE):
        for x, ch in enumerate(row):
            col = None
            if ch == 'M':
                col = meat if (x + y) % 5 else meat2
            elif ch == 'F':
                col = fat
            elif ch == 'B':
                col = bone
            elif ch == 'S':
                col = shine
            if col:
                im.putpixel((x, y), col + (255,))
    # marbling: a few lighter streaks inside the meat
    for (x, y) in ((5, 4), (6, 5), (7, 6), (9, 5), (10, 6), (6, 8), (7, 9), (9, 8)):
        if im.getpixel((x, y))[3]:
            im.putpixel((x, y), marble + (255,))
    return im


make((190, 60, 70), (160, 40, 55), (235, 205, 190), (240, 236, 220), (240, 130, 140), (235, 150, 150)).save(d + 'minotaur_meat.png')
make((140, 82, 50), (112, 62, 38), (200, 150, 100), (240, 236, 220), (180, 120, 80), (170, 110, 70)).save(d + 'cooked_minotaur_meat.png')
