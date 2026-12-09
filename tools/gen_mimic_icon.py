from PIL import Image, ImageDraw
import os
d = 'src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
fg = (220, 150, 255)
bg = (35, 15, 55)
im = Image.new('RGBA', (64, 64), bg + (255,))
g = ImageDraw.Draw(im)
g.rectangle([0, 0, 63, 63], outline=fg + (255,), width=3)
# a theatre mask: face outline, two eyes, a smile, and a second faded copy behind it
g.ellipse([20, 14, 56, 54], outline=(150, 100, 190), width=3)
g.ellipse([14, 10, 50, 50], outline=fg, width=4)
g.ellipse([22, 24, 28, 31], fill=fg)
g.ellipse([36, 24, 42, 31], fill=fg)
g.arc([22, 28, 42, 42], 20, 160, fill=fg, width=3)
im.save(d + 'mimic.png')
