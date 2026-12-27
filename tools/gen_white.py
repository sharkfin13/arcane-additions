"""The plain white texture the jutsu shapes are tinted from."""
import os
from PIL import Image
d = 'src/main/resources/assets/arcane_additions/textures/entity/'
os.makedirs(d, exist_ok=True)
Image.new('RGBA', (16, 16), (255, 255, 255, 255)).save(d + 'fx_white.png')
