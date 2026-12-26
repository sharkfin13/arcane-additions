"""Spell icon of the Time Wager: an hourglass with a gold coin."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
im = Image.new('RGBA', (64, 64), (24, 12, 40, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=(170, 110, 230, 255), width=3)
g.rectangle([14, 8, 42, 12], fill=(200, 160, 90, 255))
g.rectangle([14, 52, 42, 56], fill=(200, 160, 90, 255))
g.polygon([(16, 12), (40, 12), (31, 30), (25, 30)], fill=(150, 200, 255, 255), outline=(230, 245, 255, 255))
g.polygon([(25, 30), (31, 30), (40, 52), (16, 52)], fill=(90, 130, 200, 255), outline=(230, 245, 255, 255))
g.polygon([(20, 52), (36, 52), (31, 42), (25, 42)], fill=(245, 215, 110, 255))
g.ellipse([36, 30, 58, 52], fill=(245, 200, 60, 255), outline=(255, 240, 160, 255), width=2)
g.rectangle([46, 36, 48, 46], fill=(190, 140, 20, 255))
im.save(d + 'time_wager.png')
