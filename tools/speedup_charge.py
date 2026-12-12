"""Plays the Epic Fight charge gallop of the Labyrinth Minotaur faster.

The boss runs at about 10 blocks per second in a charge. One gallop cycle of 0.6 s covers far more ground than the
legs can reach (the feet seemed to slide), so the loop is compressed to 0.35 s. Run after tools/gen_mobs.py, which
(re)writes the animation file. Run from the repo root."""
import json

PATH = 'src/main/resources/assets/arcane_additions/animmodels/animations/labyrinth_minotaur/charge.json'
OLD, NEW = 0.6, 0.35

with open(PATH) as f:
    data = json.load(f)
k = NEW / OLD
for joint in data['animation']:
    joint['time'] = [round(t * k, 4) for t in joint['time']]
with open(PATH, 'w') as f:
    json.dump(data, f, separators=(',', ':'))
print('charge animation sped up to %.2f s per cycle' % NEW)
