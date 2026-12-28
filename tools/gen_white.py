"""The plain white texture the jutsu shapes are tinted from."""
import os
from PIL import Image
d = 'src/main/resources/assets/arcane_additions/textures/entity/'
os.makedirs(d, exist_ok=True)
Image.new('RGBA', (16, 16), (255, 255, 255, 255)).save(d + 'fx_white.png')


# the skins of the Hardening and Steel transformations, laid over the player's own
import random


def skin(name, base, edge, line, cracks):
    rnd = random.Random(name)
    im = Image.new('RGBA', (64, 64))
    for y in range(64):
        for x in range(64):
            k = rnd.randint(-14, 14)
            im.putpixel((x, y), tuple(max(0, min(255, c + k)) for c in base[:3]) + (base[3],))
    for _ in range(cracks):
        x, y = rnd.randrange(64), rnd.randrange(64)
        dx, dy = rnd.choice([(1, 1), (1, -1), (1, 0), (0, 1)])
        for i in range(rnd.randint(2, 6)):
            px, py = (x + dx * i + (i % 3 == 2)) % 64, (y + dy * i) % 64
            im.putpixel((px, py), line)
            im.putpixel((px, (py + 1) % 64), edge)
    im.save(d + name + '.png')


skin('morph_hardening', (150, 112, 92, 120), (222, 188, 164, 210), (52, 34, 28, 235), 230)
skin('morph_steel', (146, 154, 168, 225), (232, 238, 248, 255), (88, 96, 110, 240), 90)
