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

# ---- Scroll item textures (16x16): shaded parchment, gold rollers, red ribbon with a gem ----
ti='src/main/resources/assets/arcane_additions/textures/item/'
os.makedirs(ti, exist_ok=True)

OUT=(46,28,18)
GOLD=[(255,240,150),(240,190,60),(196,138,36),(120,78,24)]
PARCH=[(255,248,222),(244,228,180),(222,196,140),(176,146,98)]
RED=[(224,70,80),(160,30,48),(98,16,30)]
RAINBOW=[(255,90,120),(255,200,70),(110,230,140),(90,200,255),(190,110,255)]

def lighten(c,f): return tuple(int(v+(255-v)*f) for v in c)
def darken(c,f): return tuple(int(v*(1-f)) for v in c)

def make_scroll(color, sparks, rainbow=False):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); px=im.load()
    def put(x,y,c):
        if 0<=x<16 and 0<=y<16: px[x,y]=tuple(c)+(255,)
    for y in range(3,13):
        for x in range(3,13):
            t=PARCH[1]
            if x==3: t=PARCH[0]
            elif x<=4: t=PARCH[0] if y%2==0 else PARCH[1]
            elif x==12: t=PARCH[3]
            elif x==11: t=PARCH[2]
            if y in (3,4) and 4<=x<=11: t=PARCH[2] if y==3 else (PARCH[2] if x>8 else PARCH[1])
            if y==12 and 4<=x<=11: t=PARCH[2]
            put(x,y,t)
    for y in range(3,13):
        put(2,y,OUT); put(13,y,OUT)
    for (y,xs) in ((5,(5,6,8,10)),(10,(5,7,9,10))):
        for x in xs: put(x,y,PARCH[3])
    put(6,5,PARCH[2]); put(9,10,PARCH[2])
    for x in range(3,13):
        put(x,7,RED[0] if x<8 else RED[1]); put(x,8,RED[1] if x<8 else RED[2])
    for x in (3,12):
        put(x,7,GOLD[1]); put(x,8,GOLD[2])
    cells=[(7,7),(8,7),(7,8),(8,8)]
    for i,(x,y) in enumerate(cells):
        if rainbow: c=RAINBOW[(i*2)%5]
        else: c=lighten(color,0.55) if i==0 else (color if i in (1,2) else darken(color,0.35))
        put(x,y,c)
    for (x,y) in ((6,7),(9,7),(6,8),(9,8)): put(x,y,GOLD[1])
    put(7,6,GOLD[0]); put(8,6,GOLD[1])
    put(7,9,GOLD[2]); put(8,9,GOLD[2])
    def roller(y0):
        for x in range(2,14):
            put(x,y0,GOLD[0] if 3<=x<=9 else GOLD[1])
            put(x,y0+1,GOLD[1] if x<10 else GOLD[2])
        for y in (y0,y0+1):
            put(1,y,GOLD[0] if y==y0 else GOLD[1]); put(14,y,GOLD[2] if y==y0 else GOLD[3])
            put(0,y,OUT); put(15,y,OUT)
        for x in range(1,15):
            put(x,y0-1,OUT); put(x,y0+2,OUT)
    roller(1); roller(13)
    for x in range(3,13): put(x,4,PARCH[2])
    pos=[(0,6),(15,9),(1,10),(14,5),(0,3)]
    for i in range(sparks):
        x,y=pos[i]
        put(x,y,RAINBOW[i%5] if rainbow else lighten(color,0.4))
    return im

make_scroll((255,255,255),5,True).save(ti+'random_scroll.png')
level_colors={1:(170,170,185),2:(80,200,110),3:(70,150,255),4:(190,90,255),5:(255,190,50)}
for lv,col in level_colors.items():
    make_scroll(col,lv).save(ti+'random_scroll_lv%d.png'%lv)

# Ancient Relic Block texture (16x16) - no longer used, harmless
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
im.save(tb+'ancient_relic_block.png')
