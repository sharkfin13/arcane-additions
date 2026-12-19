"""Spell icon of Replicate: a solid gem and its ghost copy, joined by a spark."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
im = Image.new('RGBA', (64, 64), (24, 12, 40, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=(170, 110, 230, 255), width=3)
def gem(ox, oy, fill, edge, shine):
    g.polygon([(ox + 10, oy), (ox + 22, oy), (ox + 32, oy + 10), (ox + 16, oy + 30), (ox, oy + 10)], fill=fill, outline=edge)
    g.polygon([(ox + 10, oy), (ox + 22, oy), (ox + 16, oy + 10)], fill=shine)
    g.line([ox, oy + 10, ox + 32, oy + 10], fill=edge, width=1)
gem(6, 10, (90, 210, 230), (230, 250, 255), (190, 245, 255))
gem(28, 24, (60, 40, 110), (180, 130, 240), (110, 80, 170))
for x, y in ((36, 18), (40, 14), (44, 20)):
    g.rectangle([x, y, x + 1, y + 1], fill=(255, 230, 120))
g.line([22, 26, 36, 36], fill=(200, 150, 255), width=1)
im.save(d + 'replicate.png')
