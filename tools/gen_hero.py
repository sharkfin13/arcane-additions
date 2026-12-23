"""Builds HeroTable.java and the language files of the hero style spells from tools/hero_table.txt."""
import json, re, os
B = 'src/main/java/com/arcane/additions/'
KNOWN = {'particle', 'target', 'bolt', 'beam', 'aoe', 'cone', 'near', 'dmg', 'fx', 'ignite', 'kb', 'pull', 'lift', 'stun', 'freeze', 'calm', 'drain',
         'copyfx', 'stealfx', 'strip', 'execute', 'swapally', 'self', 'heal', 'healall', 'allyfx', 'cleanse', 'dash', 'leap', 'up', 'blink', 'fly', 'invis',
         'double', 'wall', 'detect', 'hurtself', 'wait'}
EFF = {'slow', 'weak', 'blind', 'nausea', 'poison', 'wither', 'glow', 'levitate', 'hunger', 'fatigue', 'darkness', 'strength', 'speed', 'jump', 'resist',
       'absorb', 'regen', 'night', 'haste', 'slowfall', 'dolphin', 'water', 'health', 'saturation', 'invis'}
ELEMS = {'FIRE', 'ICE', 'ELEC', 'WIND', 'EARTH', 'WATER', 'DARK', 'LIGHT', 'BLOOD', 'POISON', 'SONIC', 'PLANT', 'MAGIC', 'BODY'}
RA = {'C': 'COMMON', 'U': 'UNCOMMON', 'R': 'RARE', 'E': 'EPIC', 'L': 'LEGENDARY'}
R2 = re.compile(r'rep\((\d+),(\d+)\)\{([^}]*)\}')


def expand(s):
    m = R2.search(s)
    while m:
        n, g, body = int(m.group(1)), int(m.group(2)), m.group(3)
        parts = []
        for i in range(n):
            parts.append(body)
            if i < n - 1:
                parts.append(f'wait:{g}')
        s = s[:m.start()] + ';'.join(parts) + s[m.end():]
        m = R2.search(s)
    return s


rows = []
for l in open('tools/hero_table.txt', encoding='utf-8'):
    if not l.strip() or l.startswith('#'):
        continue
    f = l.rstrip('\n').split('|')
    assert len(f) == 6, l
    i, n, r, cd, d, ops = f
    ops = expand(ops)
    for o in ops.split(';'):
        nm = o.split(':')[0]
        assert nm in KNOWN, (i, o)
        a = o.split(':', 1)[1].split(',') if ':' in o else []
        if nm in ('fx', 'self'):
            assert a[0] in EFF, (i, o)
        if nm == 'allyfx':
            assert a[1] in EFF, (i, o)
        if nm == 'particle':
            assert a[0] in ELEMS, (i, o)
    rows.append((i, n, r, int(cd), d, ops))
ids = [r[0] for r in rows]
assert len(set(ids)) == len(ids)
java = ''.join(f'            new HeroDef("{i}", SpellRarity.{RA[r]}, {cd}, "{ops}"),\n' for i, n, r, cd, d, ops in rows).rstrip(',\n') + '\n'
open(B + 'anime/HeroTable.java', 'w', encoding='utf-8').write('''package com.arcane.additions.anime;

import io.redspace.ironsspellbooks.api.spells.SpellRarity;

import java.util.List;

/** The hero style spells (generated from tools/hero_table.txt). */
public final class HeroTable {
    public static final List<HeroDef> ALL = List.of(
''' + java + '''    );

    private HeroTable() {}
}
''')
mine = {}
for i, n, r, cd, desc, ops in rows:
    mine[f'spell.arcane_additions.{i}'] = n
    mine[f'spell.arcane_additions.{i}.desc'] = desc
base = 'src/main/resources/assets/'
os.makedirs(base + 'arcane_extra/lang', exist_ok=True)
for lang in ('ja_jp', 'en_us'):
    p = f'{base}arcane_additions/lang/{lang}.json'
    d = json.load(open(p, encoding='utf-8'))
    for k in list(d):
        if k in mine:
            del d[k]
    open(p, 'w', encoding='utf-8').write(json.dumps(d, ensure_ascii=False, indent=2) + '\n')
    open(f'{base}arcane_extra/lang/{lang}.json', 'w', encoding='utf-8').write(json.dumps(mine, ensure_ascii=False, separators=(',', ':')) + '\n')
print(len(rows))
