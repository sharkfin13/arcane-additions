from PIL import Image, ImageDraw
import math, os
d='src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
spells={'thunder_smite':((255,230,60),(40,40,90)),'frost_nova':((170,230,255),(20,60,110)),'flame_ward':((255,150,40),(110,20,10)),
'vampiric_touch':((230,40,60),(60,0,20)),'gravity_well':((190,120,255),(25,10,50)),'healing_pulse':((255,250,170),(40,110,60)),'venom_bloom':((140,230,80),(20,60,20))}
for n,(fg,bg) in spells.items():
    im=Image.new('RGBA',(64,64),bg+(255,)); g=ImageDraw.Draw(im)
    g.rectangle([0,0,63,63],outline=fg+(255,),width=3)
    c=(32,32)
    if n=='thunder_smite': g.polygon([(38,6),(18,34),(30,34),(24,58),(46,26),(34,26)],fill=fg)
    elif n=='frost_nova':
        for k in range(6):
            a=k*math.pi/3; g.line([c,(32+24*math.cos(a),32+24*math.sin(a))],fill=fg,width=3)
    elif n=='flame_ward': g.polygon([(32,6),(48,30),(44,52),(32,58),(20,52),(16,30)],fill=fg); g.polygon([(32,26),(40,42),(32,54),(24,42)],fill=(255,230,120))
    elif n=='vampiric_touch': g.polygon([(32,56),(8,28),(14,14),(32,22),(50,14),(56,28)],fill=fg)
    elif n=='gravity_well':
        for r in (24,16,8): g.ellipse([32-r,32-r,32+r,32+r],outline=fg,width=3)
    elif n=='healing_pulse': g.rectangle([26,10,38,54],fill=fg); g.rectangle([10,26,54,38],fill=fg)
    elif n=='venom_bloom':
        for k in range(5):
            a=k*2*math.pi/5; x,y=32+14*math.cos(a),32+14*math.sin(a); g.ellipse([x-9,y-9,x+9,y+9],fill=fg)
        g.ellipse([26,26,38,38],fill=(255,220,60))
    im.save(d+n+'.png')
