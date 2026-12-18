"""Spell icon of the Memory Bookmark: an open book with a ribbon marking one page."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
im = Image.new('RGBA', (64, 64), (28, 16, 44, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=(190, 140, 235, 255), width=3)
g.polygon([(10, 18), (31, 22), (31, 50), (10, 46)], fill=(236, 224, 196), outline=(120, 80, 60))
g.polygon([(54, 18), (33, 22), (33, 50), (54, 46)], fill=(226, 212, 180), outline=(120, 80, 60))
for i in range(4):
    g.line([14, 26 + i * 5, 28, 28 + i * 5], fill=(150, 120, 100), width=1)
    g.line([50, 26 + i * 5, 36, 28 + i * 5], fill=(150, 120, 100), width=1)
g.rectangle([29, 14, 34, 52], fill=(120, 60, 150))
g.polygon([(40, 20), (47, 20), (47, 38), (43, 33), (40, 38)], fill=(220, 70, 90))
im.save(d + 'memory_bookmark.png')
