"""Item texture of the Mana Vessel: a small glass bottle with a glowing blue core and a gold cap."""
from PIL import Image
import os
d = 'src/main/resources/assets/arcane_additions/textures/item/'
os.makedirs(d, exist_ok=True)
SHAPE = [
    "......GGGG......",
    "......GGGG......",
    ".....CCCCCC.....",
    "......WWWW......",
    ".....WBBBBW.....",
    "....WBBLLBBW....",
    "...WBBLLLBBBW...",
    "...WBLLLLLBBW...",
    "..WBBLLLLLLBBW..",
    "..WBBLLLLLLBBW..",
    "..WBBBLLLLBBBW..",
    "...WBBBLLBBBW...",
    "...WBBBBBBBBW...",
    "....WBBBBBBW....",
    ".....WWWWWW.....",
    "................",
]
COL = {'G': (232, 190, 70, 255), 'C': (180, 140, 50, 255), 'W': (205, 235, 245, 255),
       'B': (60, 130, 220, 255), 'L': (150, 215, 255, 255)}
im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
for y, row in enumerate(SHAPE):
    for x, ch in enumerate(row):
        if ch in COL:
            im.putpixel((x, y), COL[ch])
im.save(d + 'mana_vessel.png')

import gen_kami  # noqa: E402,F401  (the texture of the Paper God's Hair)
