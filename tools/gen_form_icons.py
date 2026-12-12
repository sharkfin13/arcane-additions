"""Spell icons of the two transformation spells (Golem Form, Witch Form)."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

# golem: a mossy stone head with glowing cyan eyes
fg = (150, 230, 160)
im = Image.new('RGBA', (64, 64), (24, 36, 30, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
g.rectangle([14, 12, 50, 52], fill=(110, 120, 110)); g.rectangle([14, 12, 50, 20], fill=(76, 120, 56))
g.rectangle([20, 26, 28, 33], fill=(96, 232, 255)); g.rectangle([36, 26, 44, 33], fill=(96, 232, 255))
g.rectangle([26, 40, 38, 46], fill=(60, 66, 64)); g.rectangle([14, 12, 50, 52], outline=fg + (255,), width=2)
im.save(d + 'golem_form.png')

# witch: a pointed hat with a gold buckle and glowing eyes in the dark
fg = (226, 150, 255)
im = Image.new('RGBA', (64, 64), (34, 16, 50, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
g.polygon([(32, 6), (44, 40), (20, 40)], fill=(86, 52, 120)); g.polygon([(32, 6), (38, 12), (34, 13)], fill=fg)
g.ellipse([8, 36, 56, 50], fill=(60, 36, 86), outline=fg + (255,), width=2); g.rectangle([22, 34, 42, 38], fill=(214, 170, 70))
g.ellipse([22, 46, 28, 52], fill=(255, 120, 220)); g.ellipse([36, 46, 42, 52], fill=(255, 120, 220))
im.save(d + 'witch_form.png')
