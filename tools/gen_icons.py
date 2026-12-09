from PIL import Image, ImageDraw
import math, os, random
d='src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
spells={
'soul_chain':((120,230,255),(10,30,50)),'echo_mark':((190,120,255),(25,10,50)),
'borrowed_time':((255,250,170),(60,50,20)),'overcharge':((255,230,60),(40,40,90)),
'resonance_stake':((150,255,200),(10,50,40)),'life_swap':((230,90,160),(50,10,40)),
'mana_loan':((90,160,255),(10,20,60)),'bond_guard':((255,210,230),(70,30,50)),
'grudge':((255,90,70),(60,10,10)),'price_of_silence':((200,235,255),(30,40,60)),
'delayed_bomb':((255,170,60),(60,30,10))}
for n,(fg,bg) in spells.items():
    im=Image.new('RGBA',(64,64),bg+(255,)); g=ImageDraw.Draw(im)
    g.rectangle([0,0,63,63],outline=fg+(255,),width=3)
    if n=='soul_chain':
        for cx in (22,42): g.ellipse([cx-12,22,cx+12,46],outline=fg,width=4)
    elif n=='echo_mark':
        for r in (8,16,24): g.ellipse([32-r,32-r,32+r,32+r],outline=fg,width=3)
    elif n=='borrowed_time':
        g.ellipse([10,10,54,54],outline=fg,width=4); g.line([32,32,32,16],fill=fg,width=4); g.line([32,32,44,38],fill=fg,width=4)
    elif n=='overcharge':
        g.polygon([(38,6),(18,34),(30,34),(24,58),(46,26),(34,26)],fill=fg)
    elif n=='resonance_stake':
        g.polygon([(32,6),(40,40),(32,58),(24,40)],fill=fg); g.arc([8,30,56,62],200,340,fill=fg,width=3)
    elif n=='life_swap':
        g.polygon([(8,24),(40,24),(40,14),(58,30),(40,46),(40,36),(8,36)],fill=fg)
    elif n=='mana_loan':
        g.ellipse([14,14,50,50],outline=fg,width=4); g.line([32,22,32,42],fill=fg,width=4)
    elif n=='bond_guard':
        for cx in (22,42): g.ellipse([cx-9,16,cx+9,34],fill=fg)
        g.polygon([(13,28),(51,28),(32,54)],fill=fg)
    elif n=='grudge':
        g.line([14,14,50,50],fill=fg,width=6); g.line([50,14,14,50],fill=fg,width=6)
    elif n=='price_of_silence':
        g.rectangle([14,24,50,40],outline=fg,width=4); g.line([10,50,54,14],fill=fg,width=5)
    elif n=='delayed_bomb':
        g.ellipse([14,22,50,58],fill=fg); g.line([42,22,50,10],fill=fg,width=4)
    im.save(d+n+'.png')

# ---- Random Scroll item textures (16x16): a parchment scroll with a glowing rune diamond ----
ti='src/main/resources/assets/arcane_additions/textures/item/'
os.makedirs(ti, exist_ok=True)

ART = [
"................",
"..oooooooooooo..",
".oHHHHHHHHHHHHo.",
".oPPPPPPPPPPPPo.",
".oSSSSSSSSSSSSo.",
"..oDDDDDDDDDDo..",
"..oPPPPrrPPPPo..",
"..oPPPrPPrPPPo..",
"..oPPrPGgPrPPo..",
"..oPPrPggPrPPo..",
"..oPPPrPPrPPPo..",
"..oPPPPrrPPPPo..",
"..oSSSSSSSSSSo..",
".oHHHHHHHHHHHHo.",
".oPPPPPPPPPPPPo.",
"..oooooooooooo..",
]
SPARKS = [(0,6),(15,8),(1,10),(14,4),(0,13)]
BASE = {'o':(62,38,22),'H':(255,246,214),'P':(238,222,172),'S':(204,176,120),'D':(150,120,78)}
RAINBOW = [(255,90,120),(255,200,70),(110,230,140),(90,200,255),(190,110,255)]

def lighten(c, f=0.55):
    return tuple(int(v+(255-v)*f) for v in c)

def make_scroll(color, sparks, rainbow=False):
    im = Image.new('RGBA',(16,16),(0,0,0,0)); px = im.load()
    ri = 0
    for y,row in enumerate(ART):
        for x,ch in enumerate(row):
            if ch=='.': continue
            if ch in BASE: c = BASE[ch]
            elif ch=='r':
                if rainbow:
                    c = RAINBOW[ri % 5]; ri += 1
                else: c = color
            elif ch=='g': c = RAINBOW[3] if rainbow else color
            elif ch=='G': c = lighten(RAINBOW[3] if rainbow else color)
            px[x,y] = c+(255,)
    for i in range(sparks):
        x,y = SPARKS[i]
        c = RAINBOW[i%5] if rainbow else lighten(color,0.3)
        px[x,y] = c+(255,)
    return im

# all random: rainbow rune and sparkles
make_scroll((255,255,255),5,True).save(ti+'random_scroll.png')

# fixed level N: rune colour by level, N sparkles
level_colors={1:(170,170,180),2:(80,200,110),3:(70,150,255),4:(190,90,255),5:(255,190,50)}
for lv,col in level_colors.items():
    make_scroll(col,lv).save(ti+'random_scroll_lv%d.png'%lv)

# Ancient Relic Block texture (16x16)
tb='src/main/resources/assets/arcane_additions/textures/block/'
os.makedirs(tb, exist_ok=True)
rnd=random.Random(7)
im=Image.new('RGBA',(16,16),(0,0,0,255)); px=im.load()
for x in range(16):
    for y in range(16):
        base=rnd.randint(-12,12)
        px[x,y]=(88+base,58+base,52+base,255)
g=ImageDraw.Draw(im)
g.rectangle([0,0,15,15],outline=(52,34,32,255))
g.rectangle([1,1,14,14],outline=(120,84,70,255))
for (x,y) in [(4,4),(11,5),(7,9),(5,12),(12,11)]:
    g.rectangle([x,y,x+1,y+1],fill=(255,196,90,255))
g.line([3,8,12,8],fill=(60,40,38,255))
im.save(tb+'ancient_relic_block.png')
