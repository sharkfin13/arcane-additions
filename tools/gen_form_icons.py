"""Spell icon of the Shapeshift spell: a stone golem face on the left, a witch hat on the right."""
from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)

fg = (200, 190, 255)
im = Image.new('RGBA', (64, 64), (28, 24, 44, 255)); g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
# golem half
g.rectangle([8, 18, 30, 54], fill=(110, 120, 110)); g.rectangle([8, 18, 30, 24], fill=(76, 120, 56))
g.rectangle([11, 30, 17, 36], fill=(96, 232, 255)); g.rectangle([22, 30, 28, 36], fill=(96, 232, 255))
g.rectangle([14, 44, 24, 48], fill=(60, 66, 64))
# witch half
g.polygon([(46, 6), (58, 34), (34, 34)], fill=(86, 52, 120)); g.polygon([(46, 6), (51, 12), (48, 13)], fill=(226, 150, 255))
g.ellipse([32, 30, 60, 42], fill=(60, 36, 86), outline=(226, 150, 255, 255), width=2)
g.rectangle([38, 28, 54, 32], fill=(214, 170, 70))
g.ellipse([38, 46, 43, 51], fill=(255, 120, 220)); g.ellipse([49, 46, 54, 51], fill=(255, 120, 220))
# arrows between the halves
g.polygon([(28, 8), (36, 12), (28, 16)], fill=fg)
im.save(d + 'shapeshift.png')
