from PIL import Image
OUT=(46,28,18)
GOLD=[(255,240,150),(240,190,60),(196,138,36),(120,78,24)]
PARCH=[(255,248,222),(244,228,180),(222,196,140),(176,146,98)]
RED=[(224,70,80),(160,30,48),(98,16,30)]
RAINBOW=[(255,90,120),(255,200,70),(110,230,140),(90,200,255),(190,110,255)]
def lighten(c,f): return tuple(int(v+(255-v)*f) for v in c)
def darken(c,f): return tuple(int(v*(1-f)) for v in c)
def make_scroll(color,sparks,rainbow=False):
    N=16
    im=Image.new('RGBA',(N,N),(0,0,0,0)); px=im.load()
    def put(x,y,c):
        if 0<=x<N and 0<=y<N: px[x,y]=tuple(c)+(255,)
    # axis runs bottom-left -> top-right. s along axis, d across (d<0 = upper-left, lit side)
    body={}
    for y in range(N):
        for x in range(N):
            body[(x,y)]=(x-y, x+y-15)
    W=3
    for (x,y),(s,d) in body.items():
        if abs(s)<=11 and abs(d)<=W:
            t=PARCH[1]
            if d<=-2: t=PARCH[0]
            elif d>=2: t=PARCH[2]
            if d==3: t=PARCH[3]
            put(x,y,t)
    # gold caps at both ends
    for (x,y),(s,d) in body.items():
        if 10<=abs(s)<=13 and abs(d)<=W:
            c=GOLD[0] if d<=-2 else (GOLD[1] if d<=1 else GOLD[2])
            if abs(s)==13: c=GOLD[3] if d>0 else GOLD[2]
            put(x,y,c)
    # ribbon band across the middle
    for (x,y),(s,d) in body.items():
        if -1<=s<=1 and abs(d)<=W:
            put(x,y,RED[0] if d<=-1 else (RED[1] if d<=1 else RED[2]))
    # gem
    cells=[(7,7),(8,7),(7,8),(8,8)]
    for i,(x,y) in enumerate(cells):
        if rainbow: c=RAINBOW[(i*2)%5]
        else: c=lighten(color,0.55) if i==0 else (color if i in(1,2) else darken(color,0.35))
        put(x,y,c)
    # outline
    mask=[[px[x,y][3]>0 for x in range(N)] for y in range(N)]
    for y in range(N):
        for x in range(N):
            if not mask[y][x]:
                for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
                    xx,yy=x+dx,y+dy
                    if 0<=xx<N and 0<=yy<N and mask[yy][xx]:
                        put(x,y,OUT); break
    pos=[(2,3),(13,12),(3,13),(12,2),(1,8)]
    for i in range(sparks):
        x,y=pos[i]
        if px[x,y][3]==0: put(x,y,RAINBOW[i%5] if rainbow else lighten(color,0.4))
    return im

if __name__=='__main__':
    import os
    ti='src/main/resources/assets/arcane_additions/textures/item/'
    os.makedirs(ti,exist_ok=True)
    make_scroll((255,255,255),5,True).save(ti+'random_scroll.png')
    cols={1:(170,170,185),2:(80,200,110),3:(70,150,255),4:(190,90,255),5:(255,190,50)}
    for lv,c in cols.items(): make_scroll(c,lv).save(ti+'random_scroll_lv%d.png'%lv)
