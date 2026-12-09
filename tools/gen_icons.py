from PIL import Image, ImageDraw
import math, os
d='src/main/resources/assets/arcane_additions/textures/gui/spell_icons/'
os.makedirs(d, exist_ok=True)
spells={'soul_chain':((120,230,255),(10,30,50)),'echo_mark':((190,120,255),(25,10,50)),
'borrowed_time':((255,250,170),(60,50,20)),'overcharge':((255,230,60),(40,40,90))}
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
    im.save(d+n+'.png')
