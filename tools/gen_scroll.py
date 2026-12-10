from PIL import Image
import os
# Parchment scroll pixel art (32x32). Letters are palette entries, "." is transparent.
PAL={'a':(151, 89, 57), 'b':(214, 173, 129), 'c':(240, 214, 172), 'd':(225, 189, 153), 'e':(215, 174, 130), 'f':(213, 174, 129), 'g':(216, 174, 130), 'h':(215, 174, 129), 'i':(193, 151, 113)}
ROWS=[
"...abcddaaaaaaaaaaaaaaaaaa......",
"...aebdddddddddddddccccccaaa....",
"..afebeefffffffgeffbgbbbaaaa....",
"..aeeeebeeeeeegegeeeeffaabha....",
"..afgeebeeeeegbefggebdaaabfa....",
"..afegebeeeegbehiddddaaabfaa....",
"..afeeeeeebeeeehiiiiidaaabaa....",
"...aibeebfdeebbbebbbiiaaaaa.....",
"...aieebbdeeeeeebeeebfa.........",
"...aiiiieebeeeeebeeefea.........",
"...addiffbeeeeeebeeehda.........",
"...aeebdeeeeebeeeeeegdda........",
"...aibiibiiiiiiieeeehfda........",
"...abiibheeeigeebgeeeeda........",
"....afbbeeeeeegbgeeeeeda........",
"...aeeeeeeeeeeeeeeeeeeda........",
"...aeheeeeeeeegfgeeeeeda........",
"...abeebeeeeegeebgeeeeda........",
"...abbbbbbeeeeeebegbbbda........",
"..adddddddegeeehbfedddda........",
"..aeeeeeeeeehhhbddddddda........",
"..abeeeffbgdddddddddddda........",
"..afeeeedddffffddddeddda........",
"..afeeeegdebbebebedddda.........",
"..afieefffeeeeeebeefdda.........",
"..afegeeeeeegeeeeeehdda.........",
"..afieggggggeegggggeddaaaaaa....",
"..afafbeeeeeebeeegbbddaaabfaa...",
"...aibaiiebiiiiibeiiidaaaafaa...",
"....aaiiaiiiiiibiiiiiiiaaaaa....",
".....aiiiiiiiiiiiiiiiiiiaaaa....",
"......aaaaaaaaaaaaaaaaaaaaa....."
]
LINES=[(9,13),(13,9),(17,14),(21,10)]  # (top row, length); each line is 2 px tall
def make(c):
    im=Image.new('RGBA',(32,32),(0,0,0,0))
    for y,row in enumerate(ROWS):
        for x,ch in enumerate(row):
            if ch!='.': im.putpixel((x,y),PAL[ch]+(255,))
    for top,ln in LINES:
        for x in range(7,7+ln):
            im.putpixel((x,top),c+(255,))
            im.putpixel((x,top+1),tuple(int(v*0.72) for v in c)+(255,))
    return im
if __name__=='__main__':
    ti='src/main/resources/assets/arcane_additions/textures/item/'
    os.makedirs(ti,exist_ok=True)
    make((151,89,57)).save(ti+'random_scroll.png')
    cols={1:(150,150,160),2:(60,170,70),3:(55,115,225),4:(160,65,215),5:(240,165,20)}
    for lv,c in cols.items(): make(c).save(ti+'random_scroll_lv%d.png'%lv)
