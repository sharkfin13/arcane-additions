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

# Random Scroll item textures (16x16)
ti='src/main/resources/assets/arcane_additions/textures/item/'
os.makedirs(ti, exist_ok=True)

def scroll_base(band):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); g=ImageDraw.Draw(im)
    g.rectangle([3,2,12,13],fill=(236,222,170,255),outline=(120,90,40,255))
    g.rectangle([2,1,13,3],fill=band+(255,)); g.rectangle([2,12,13,14],fill=band+(255,))
    return im,g

# all random: rainbow dots
im,g=scroll_base((180,140,70))
for (x,y,c) in [(5,5,(190,90,255,255)),(8,6,(90,200,255,255)),(10,8,(255,210,70,255)),(6,9,(255,100,120,255)),(9,10,(120,255,160,255))]:
    g.rectangle([x,y,x+1,y+1],fill=c)
im.save(ti+'random_scroll.png')

# fixed level N: coloured bands and N dots
level_colors={1:(150,150,150),2:(90,200,110),3:(80,150,255),4:(190,90,255),5:(255,190,50)}
for lv,col in level_colors.items():
    im,g=scroll_base(col)
    for i in range(lv):
        x=4+(i%3)*3; y=5+(i//3)*3
        g.rectangle([x,y,x+1,y+1],fill=col+(255,))
    im.save(ti+'random_scroll_lv%d.png'%lv)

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
