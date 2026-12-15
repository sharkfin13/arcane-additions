"""Spell icon of the Venom Chalice: a green goblet with a poison drop above it."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

fg = (120, 200, 90)
im = Image.new('RGBA', (64, 64), (16, 30, 18, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
# goblet: bowl, stem, foot
g.polygon([(14, 26), (50, 26), (44, 44), (20, 44)], fill=(214, 176, 70))
g.rectangle([29, 44, 35, 54], fill=(190, 150, 55))
g.rectangle([20, 54, 44, 58], fill=(190, 150, 55))
# poison inside the bowl
g.polygon([(16, 28), (48, 28), (45, 38), (19, 38)], fill=(90, 210, 70))
g.line([18, 29, 46, 29], fill=(170, 255, 140), width=1)
# drop above
g.polygon([(32, 6), (26, 16), (38, 16)], fill=(110, 230, 90))
g.ellipse([26, 12, 38, 24], fill=(110, 230, 90))
g.ellipse([29, 14, 32, 18], fill=(200, 255, 190))
im.save(d + 'venom_chalice.png')
