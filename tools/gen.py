"""Draws every texture and writes every model, blockstate, recipe, loot table and translation."""
import json,os,math,random
from PIL import Image
ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','src/main/resources'); ID='wintertale'
A=f'{ROOT}/assets/{ID}'; DT=f'{ROOT}/data/{ID}'
def js(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'),ensure_ascii=False,indent=1)
def hx(h): return tuple(int(h[i:i+2],16) for i in(0,2,4))
def mul(c,k): return tuple(max(0,min(255,int(v*k))) for v in c)
def mix(a,b,t): return tuple(int(x+(y-x)*t) for x,y in zip(a,b))
def tex(name,fn,w=16,h=16,anim=None):
    random.seed(name); im=Image.new('RGBA',(w,h))
    for y in range(h):
        for x in range(w):
            c=fn(x,y); im.putpixel((x,y),(*c,255) if len(c)==3 else tuple(c))
    p=f'{A}/textures/block/{name}.png'; os.makedirs(os.path.dirname(p),exist_ok=True); im.save(p)
    if anim: json.dump({'animation':anim},open(p+'.mcmeta','w'))
def noisy(c,a=.08): return lambda x,y:mul(c,1+random.uniform(-a,a))
BALL=dict(red='d3202c',gold='f0b429',blue='2f6fd6',green='1f9b4d',silver='c9d3dc',purple='8a3fc0')
def ball(c):
    def f(x,y):
        d=math.hypot(x-5.6,y-5.2); k=1.35-.085*d
        if d<.8: return mix(c,(255,255,255),.8)
        if d<1.7: return mix(c,(255,255,255),.35)
        if y==8: return mix(c,(255,244,214),.5 if x%2 else .28)
        return mul(c,k)
    return f
for k,v in BALL.items(): tex('ornament_'+k,ball(hx(v)))
tex('gold',lambda x,y:mul(hx('f2c23c'),1.12-.03*((x+y)%7)+random.uniform(-.04,.04)))
tex('needles',lambda x,y:mul(hx(random.choice(['1f5a35','2a6e40','174a2c','347d49'])),1))
tex('ribbon_red',lambda x,y:mul(hx('d21f2f'),1.1-.05*(x%4)))
tex('bark',lambda x,y:mul(hx('5b3d24'),1+.12*((x*7+y//3)%3-1)))
tex('white_fluff',noisy(hx('f1f3f4'),.05)); tex('snow',noisy(hx('eef4fa'),.03))
tex('knit_red',lambda x,y:mul(hx('b81d2a'),1.12 if (x+(y%2))%2 else .92))
tex('star',lambda x,y:mix(hx('ffdb57'),(255,255,240),max(0,1-math.hypot(x-7.5,y-7.5)/9)))
tex('cane',lambda x,y:hx('d4202e') if (x+y)%6<3 else hx('fbf7f2'))
tex('bowl',lambda x,y:mul(hx('9b6a3c'),1.1-.1*(y%3)))
tex('mandarin',lambda x,y:mul(hx('f58a1f'),random.uniform(.92,1.1))); tex('leaf',noisy(hx('3c9a3f')))
tex('pot',lambda x,y:mul(hx('b4552f'),1.05-.02*(x%5)))
tex('glass',lambda x,y:(240,250,255,95) if x+y in(9,12) and 3<x<9 else (205,232,250,38))
tex('house',lambda x,y:hx('ffd76a') if (x in(6,7,9,10) and y in(9,10)) else mul(hx('a8683a'),1.1 if y%2 else .95))
tex('roof',lambda x,y:mul(hx('9e2b2b'),1.1 if y%2 else .9))
WRAP=dict(red=('c9202d','f4d27a'),green=('1d7a45','e63946'),blue=('2559b8','f1f3f7'),gold=('e3a72f','b3202c'))
for k,(a,b) in WRAP.items():
    a,b=hx(a),hx(b)
    pat=dict(red=lambda x,y:(x%5==2 and y%5==2) or ((x+3)%5==2 and (y+2)%5 in(2,)),green=lambda x,y:(x+y)%6==0,blue=lambda x,y:(x%8==3 and y%8 in(2,3,4)) or (y%8==3 and x%8 in(2,3,4)),gold=lambda x,y:x%4==0)[k]
    tex('wrap_'+k,lambda x,y,a=a,b=b,p=pat:mix(a,b,.75) if p(x,y) else mul(a,random.uniform(.95,1.05))); tex('band_'+k,lambda x,y,b=b:mul(b,1.05-.06*(x%3)))
# Eight bulbs in a row, two pixels each; animation frames are stacked vertically.
SETS=dict(color=['ff3b3b','ffc62e','35d06b','3b8dff','ff5fd0','ff8a2b','3fe0e0','a066ff'],warm=['ffdc8c']*8)
MODES=((1,None,lambda i,f:True),(2,{'frametime':14,'interpolate':True},lambda i,f:i%2==f),(4,{'frametime':5},lambda i,f:i%4==f))
def bulbs(cols,on):
    def f(x,y):
        i=x//2; k=1.0 if on(i,y//16) else .3
        return mix(mul(hx(cols[i]),k),(255,255,255),0 if k<1 else .75 if y%16<5 and x%2==0 else .28)
    return f
def halo(cols,on):
    """4 x 4 cells of 8 px, one soft spot per bulb in the first eight."""
    def f(x,y):
        i=y%32//8*4+x//8
        # Clear pixels keep their colour: smaller mipmaps would otherwise blend towards black.
        d=math.hypot(x%8-3.5,y%8-3.5)/4.2; a=0 if i>7 else max(0,1-d)**1.1*(225 if on(i,y//32) else 30)
        return (*mix(hx(cols[i%8]),(255,255,255),.3),int(a))
    return f
def emissive(name,level,w,h,anim=None):
    """LabPBR map for shader packs: alpha is the strength of the glow (255 means none)."""
    src=Image.open(f'{A}/textures/block/{name}.png').convert('RGB')
    tex(name+'_s',lambda x,y:(120,10,0,max(1,min(254,int(level*max(src.getpixel((x,y)))/255)))),w,h,anim)
for s,c in SETS.items():
    for m,(n,an,on) in enumerate(MODES):
        tex(f'garland_{s}_{m}',bulbs(c,on),16,16*n,an); emissive(f'garland_{s}_{m}',250,16,16*n,an); tex(f'glow_{s}_{m}',halo(c,on),32,32*n,an)
def rays(x,y):
    dx,dy=x-15.5,y-15.5; d=math.hypot(dx,dy)/16; a=math.atan2(dy,dx); r=max(0,1-d)**1.3*210+max(0,1-d)**.9*110*max(0,math.cos(5*(a+math.pi/2)))**6
    return (255,236,165,int(min(235,r)))
tex('glow_star',rays,32,32); emissive('star',245,16,16)
for k in BALL: tex(f'ornament_{k}_s',lambda x,y,k=k:(225,231 if k in('gold','silver') else 60,0,255))
tex('gold_s',lambda x,y:(200,231,0,255))
tex('wire',noisy(hx('1c3a24')))
# ---- models
FACES=('north','south','east','west','up','down')
def auto(f,t,face,o=(0,0,0)):
    x0,y0,z0=(a-b for a,b in zip(f,o)); x1,y1,z1=(a-b for a,b in zip(t,o))
    u={'north':(16-x1,16-y1,16-x0,16-y0),'south':(x0,16-y1,x1,16-y0),'west':(z0,16-y1,z1,16-y0),'east':(16-z1,16-y1,16-z0,16-y0),'up':(x0,z0,x1,z1),'down':(x0,16-z1,x1,16-z0)}[face]
    def fit(a,b):
        s=math.floor(min(a,b)/16)*16; a-=s;b-=s
        if b>16: a,b=max(0,16-(b-a)),16
        return a,b
    a,c=fit(u[0],u[2]); b,d=fit(u[1],u[3]); return [round(v,3) for v in(a,b,c,d)]
def el(f,t,tx,o=(0,0,0),uv=None,rot=None,glow=0):
    e={'from':list(f),'to':list(t),'faces':{k:{'uv':uv or auto(f,t,k,o),'texture':'#'+tx} for k in FACES}}
    if rot: e['rotation']={'origin':rot[0],'axis':rot[1],'angle':rot[2]}
    if glow: e['light_emission']=glow; e['shade']=False
    return e
M={}
def model(name,els,particle,**k):
    tx=sorted({f['texture'][1:] for e in els for f in e['faces'].values()})
    m={'parent':'minecraft:block/block','textures':{**{t:'minecraft:block/'+t[3:] if t[:3]=='mc_' else f'{ID}:block/{t}' for t in tx},'particle':f'{ID}:block/{particle}'},'elements':els,**k}
    M[name]=m; js(f'{A}/models/block/{name}.json',m)
def sphere(c,r,t):
    x,y,z=c; a=r; b=r*.72; o=(x-8,y-8,z-8); q=lambda i,j,k:el((x-i,y-j,z-k),(x+i,y+j,z+k),t,o); return [q(a,b,b),q(b,a,b),q(b,b,a)]
def cap(x,y,z,top): return [el((x-1.2,y,z-1.2),(x+1.2,y+1,z+1.2),'gold')]+([el((x-.25,y+1,z-.25),(x+.25,top,z+.25),'gold')] if top>y+1 else [])
for k in BALL:
    t='ornament_'+k; model(t+'_ceiling',sphere((8,8,8),3.4,t)+cap(8,11.3,8,16),t); model(t+'_wall',sphere((8,7.6,12),3.4,t)+cap(8,10.9,12,13.5)+[el((7.75,13,12),(8.25,13.5,16),'gold')],t); model(t+'_floor',sphere((8,3.4,8),3.4,t)+cap(8,6.7,8,7.7),t)
# A garland is one curve: the block at position i of a run of n shows its own slice of the whole.
SPAN=7
SAG=(0,2.5,4,5.2,6.2,7,7.6,8)
def glow(f,t,tx,uv,faces):
    e=el(f,t,tx,uv=uv,glow=15); e['faces']={k:v for k,v in e['faces'].items() if k in faces}; e['shade']=False; return e
def garland(s,m,n,i):
    t=f'garland_{s}_{m}'; y=lambda x:14.2-SAG[n]*(1-(2*(i*16+x)/(16*n)-1)**2); e=[]
    for a in range(0,16,2):
        p,q=y(a),y(a+2); e.append(el((a,min(p,q)-.3,15),(a+2,max(p,q)+.4,15.7),'wire'))
    for j in range(4):
        c=2+4*j; h=y(c); u=(i*4+j)%8
        e.append(el((c-.6,h-1.1,14.7),(c+.6,h+.1,15.9),'wire')); e.append(el((c-1,h-3.6,14.3),(c+1,h-1.1,16),t,uv=[u*2,0,u*2+2,8],glow=15))
        z=15.9+.02*(j%2); e.append(glow((c-3.6,h-6,z),(c+3.6,h+1.2,z),f'glow_{s}_{m}',[u%4*4,u//4*4,u%4*4+4,u//4*4+4],('north',)))
    for x in ([0] if i==0 else [])+([16] if i==n-1 else []): e.append(el((x-.6,13.4,14.8),(x+.6,15,16),'gold'))
    return e
SHAPES=[(n,i) for n in range(1,SPAN+1) for i in range(n)]
for s in SETS:
    for m in range(3):
        for k,(n,i) in enumerate(SHAPES): model(f'garland_{s}_{m}_{k}',garland(s,m,n,i),'wire',ambientocclusion=False)
e=[]
for i in range(12):
    a=i*math.pi/6; x,y=8+5*math.cos(a),8+5*math.sin(a); e.append(el((x-1.7,y-1.7,13.2-.3*(i%2)),(x+1.7,y+1.7,16),'needles'))
    if i%3==1: e.append(el((x-.7,y-.7,12.2),(x+.7,y+.7,13.2),'ornament_red'))
e+=[el((4.6,1.6,12),(7.6,4.6,13),'ribbon_red',rot=([8,3,12.5],'z',-22.5)),el((8.4,1.6,12),(11.4,4.6,13),'ribbon_red',rot=([8,3,12.5],'z',22.5)),el((7,2,11.7),(9,4,13.2),'gold')]
model('wreath',e,'needles')
model('stocking',[el((5,10.5,12.6),(11,13.5,16),'white_fluff'),el((5.6,4,13),(10.4,10.5,15.8),'knit_red'),el((2.6,1.6,13),(10.4,5,15.8),'knit_red'),el((2,1.6,12.9),(4.2,4.6,15.9),'white_fluff'),el((8.8,1.4,12.9),(10.8,3.6,15.9),'white_fluff'),el((9.6,13.5,14.3),(10.4,15.5,15),'gold')],'knit_red')
def star_rows(size):
    """A five-pointed star as horizontal strips, one per pixel row."""
    pts=[(size*(1 if k%2==0 else .45)*math.sin(k*math.pi/5),size*(1 if k%2==0 else .45)*math.cos(k*math.pi/5)) for k in range(10)]; out=[]
    y=-size
    while y<size:
        xs=[]; c=y+.5
        for (x0,y0),(x1,y1) in zip(pts,pts[1:]+pts[:1]):
            if (y0<=c)!=(y1<=c): xs.append(x0+(x1-x0)*(c-y0)/(y1-y0))
        xs.sort(); out+=[(l,r,y) for l,r in zip(xs[::2],xs[1::2]) if r-l>.4]; y+=1
    return out
CY=13; e=[]
def slab(size,d,turn,lo=2): # thin and wide at the back, thick and small at the front: a faceted star
    for l,r,y in star_rows(size):
        f,t=((8+l,CY+y,8-d),(8+r,CY+y+1,8+d)) if not turn else ((8-d,CY+y,8+l),(8+d,CY+y+1,8+r))
        e.append(el(f,t,'star',(0,CY-8,0),glow=15))
slab(10,.8,False); slab(7.4,1.6,False); slab(4.6,2.5,False); slab(7.4,.7,True); slab(5,1.3,True)
e+=[el((7,0,7),(9,6,9),'gold'),el((5.6,0,5.6),(10.4,1.4,10.4),'gold'),el((6.3,3.6,6.3),(9.7,4.8,9.7),'gold')]
for a,f in (('north','south'),('east','west')):
    g=((-5,CY-13,8),(21,CY+13,8)) if a=='north' else ((8,CY-13,-5),(8,CY+13,21)); e.append(glow(*g,'glow_star',[0,0,16,16],(a,f)))
model('tree_star',e,'gold',ambientocclusion=False,display={'gui':{'rotation':[0,20,0],'translation':[0,-3.4,0],'scale':[.68]*3}})
def gift(k):
    w,b='wrap_'+k,'band_'+k
    return [el((2,0,2),(14,9,14),w),el((1.4,9,1.4),(14.6,12,14.6),w),el((6.8,0,1.8),(9.2,9,14.2),b),el((1.8,0,6.8),(14.2,9,9.2),b),el((6.7,8.9,1.2),(9.3,12.2,14.8),b),el((1.2,8.9,6.7),(14.8,12.2,9.3),b),
    el((3.6,12.2,7),(7.6,15,9),b,rot=([8,12.2,8],'z',-22.5)),el((8.4,12.2,7),(12.4,15,9),b,rot=([8,12.2,8],'z',22.5)),el((7,12.2,6.8),(9,14.2,9.2),b)]
for k in WRAP: model('gift_'+k,gift(k),'wrap_'+k)
model('snow_globe',[el((3,0,3),(13,2,13),'bark'),el((3.8,2,3.8),(12.2,3,12.2),'gold'),el((4,3,4),(12,4,12),'snow'),el((5,4,6.2),(8.4,6.6,9.6),'house',(0,-4,0)),el((4.6,6.6,5.8),(8.8,7.6,10),'roof'),el((5.6,7.6,5.8),(7.8,8.5,10),'roof'),el((9.6,4,6),(10.2,5,6.6),'bark'),el((8.7,5,5.1),(11.1,6.4,7.5),'needles'),el((9.2,6.4,5.6),(10.6,7.8,7),'needles'),el((9.7,7.8,6.1),(10.1,8.8,6.5),'snow'),
 *[el((x,y,z),(x+.5,y+.5,z+.5),'snow') for x,y,z in((5,9.6,5),(9,10.4,9),(7,10.8,6),(10.6,9.2,10),(4.8,8,10.4),(8.6,8.6,4.8))],el((3.6,3,3.6),(12.4,11,12.4),'glass'),el((4.8,11,4.8),(11.2,12.4,11.2),'glass')],'glass')
model('candy_cane',[el((9,0,7),(11,12,9),'cane'),el((8.4,12,7),(10.4,14,9),'cane'),el((5.2,13.6,7),(9,15.6,9),'cane'),el((3.8,12,7),(5.8,14,9),'cane'),el((3.4,9.6,7),(5.4,12,9),'cane'),el((7,0,5),(13,1,11),'snow'),el((8.2,4.6,6.4),(11.8,6.4,9.6),'ribbon_red'),el((6.4,4.2,7.2),(8.4,6.8,8.8),'ribbon_red'),el((11.6,4.2,7.2),(13.6,6.8,8.8),'ribbon_red')],'cane')
e=[el((5,0,5),(11,4,11),'pot'),el((4.6,3.4,4.6),(11.4,4.6,11.4),'pot'),el((7.2,4.6,7.2),(8.8,8,8.8),'bark')]
cols=list(BALL); n=0
for i,(r,y) in enumerate(((6.4,7),(5.4,11),(4.3,15),(3.2,19),(2,23))):
    e.append(el((8-r,y,8-r),(8+r,y+2,8+r),'needles')); e.append(el((8-r+1,y+2,8-r+1),(8+r-1,y+4,8+r-1),'needles'))
    for sx,sz in((1,.35),(-.35,1),(-1,-.35),(.35,-1)):
        x,z=8+sx*r,8+sz*r; t='ornament_'+cols[n%6]; n+=1; e.append(el((x-.9,y-1.2,z-.9),(x+.9,y+.6,z+.9),t,(x-8,y-8.3,z-8)))
        x,z=8-sx*r*.98,8+sz*r*.6; e.append(el((x-.4,y+.9,z-.4),(x+.4,y+1.7,z+.4),'star',glow=15))
e+=[el((7.4,26.6,7.4),(8.6,30.6,8.6),'star',glow=15),el((6,27.9,7.4),(10,29.3,8.6),'star',glow=15),el((7.4,27.9,6),(8.6,29.3,10),'star',glow=15)]
model('mini_tree',e,'needles',display={'gui':{'rotation':[30,225,0],'translation':[0,-3.2,0],'scale':[.4]*3},'fixed':{'rotation':[0,0,0],'translation':[0,-3,0],'scale':[.4]*3}})
BOWL=[el((3,0,3),(13,1.4,13),'bowl'),el((2,1.4,2),(14,4,3.4),'bowl'),el((2,1.4,12.6),(14,4,14),'bowl'),el((2,1.4,3.4),(3.4,4,12.6),'bowl'),el((12.6,1.4,3.4),(14,4,12.6),'bowl')]
for n in range(6): model('mandarins' if n==5 else f'mandarins_{n}',BOWL+[v for x,y,z in((5.6,4,5.8),(10.3,4,5.6),(5.8,4,10.4),(10.4,4,10.2),(8,7,8))[:n] for v in sphere((x,y,z),2.2,'mandarin')+[el((x-.4,y+2.1,z-.3),(x+1.4,y+2.5,z+.6),'leaf')]],'bowl')
# ---- mistletoe, advent calendar, Ded Moroz and Snegurochka
tex('stem',noisy(hx('5d8a3a'),.08)); tex('berry',lambda x,y:mix(hx('f4f6ee'),(255,255,255),.5 if x<6 and y<6 else 0)); tex('mistletoe',lambda x,y:mul(hx('7fae4a'),random.uniform(.85,1.1)))
# three sprigs of paired leaves with white berries under a small bow
e=[el((7.7,13.6,7.7),(8.3,16,8.3),'gold'),el((4.6,12.4,7.5),(7.8,14.4,8.5),'ribbon_red',rot=([8,13.4,8],'z',-22.5)),el((8.2,12.4,7.5),(11.4,14.4,8.5),'ribbon_red',rot=([8,13.4,8],'z',22.5)),el((7.2,12.4,7.2),(8.8,13.8,8.8),'ribbon_red')]
for ax,ang in(('z',0),('z',45),('z',-45),('x',45),('x',-45)):
    rot=([8,13,8],ax,ang) if ang else None; L=9 if not ang else 7.4
    e.append(el((7.75,13-L+2.2,7.75),(8.25,13,8.25),'stem',rot=rot))
    for i,y in enumerate((13-L+2.4,13-L+4.8)):
        if ax=='z': w=((4.9,y,7.4),(7.8,y+1.5,8.6)),((8.2,y,7.4),(11.1,y+1.5,8.6))
        else: w=((7.4,y,4.9),(8.6,y+1.5,7.8)),((7.4,y,8.2),(8.6,y+1.5,11.1))
        e+=[el(f,t,'mistletoe',rot=rot) for f,t in w]
    y=13-L; e+=[el((7.4,y+1,7.4),(8.6,y+2.2,8.6),'berry',rot=rot),el((6.7,y+.2,7.5),(7.7,y+1.2,8.5),'berry',rot=rot),el((8.3,y+.2,7.5),(9.3,y+1.2,8.5),'berry',rot=rot)]
model('mistletoe',e,'mistletoe')
# ---- sled (drawn for the entity) and the snowball heap that starts a snow fight
tex('sled_wood',lambda x,y:mul(hx('b9834a'),(.78 if y%4==3 else 1.05)*random.uniform(.95,1.04))); tex('snowball',lambda x,y:mix(hx('dbe7f2'),(255,255,255),max(0,1-math.hypot(x-6,y-6)/8)))
e=[el((-1,5,-7),(3,6.2,22),'sled_wood'),el((3.6,5,-9),(7.6,6.2,23),'sled_wood'),el((8.4,5,-9),(12.4,6.2,23),'sled_wood'),el((13,5,-7),(17,6.2,22),'sled_wood')]
for x in(0,14.4):
    e+=[el((x,0,-8),(x+1.6,1.4,24),'ribbon_red'),el((x+.1,.6,-11),(x+1.5,2,-7),'ribbon_red',rot=([8,1,-8],'x',-22.5)),el((x+.1,2,-13),(x+1.5,6.6,-11.6),'ribbon_red')]
    e+=[el((x+.2,1.4,z),(x+1.4,5,z+1.4),'bark') for z in(-4,7,18)]
e+=[el((0,5.8,-13.2),(16,7.2,-11.8),'ribbon_red'),el((-.6,4,-4.2),(16.6,5,-2.4),'bark'),el((-.6,4,17.8),(16.6,5,19.6),'bark'),el((2,6.2,-3),(14,7,18),'knit_red'),el((-1,6.2,21),(17,11,22.4),'sled_wood'),el((3,8,22.4),(13,10,22.8),'gold')]
e+=[el((2.6,7,11.8),(13.4,12.2,20.6),'sled_wood'),el((2,12.2,11.2),(14,13.4,20.8),'knit_red'),el((1.6,11,21),(14.4,17,22.4),'sled_wood'),el((4.4,13,20.6),(11.6,16,21),'knit_red')] # the rear seat is higher: whoever sits there sees the road
model('sled',e,'sled_wood')
ball3=lambda x,y,z,r:sphere((x,y,z),r,'snowball')
model('snow_fight',[v for x,z in((4,4),(12,4),(4,12),(12,12)) for v in ball3(x,2.8,z,2.8)]+[v for x,z in((8,5),(5.6,9.6),(10.6,9.8)) for v in ball3(x,7,z,2.6)]+ball3(8,10.6,8,2.4)+[el((7.6,11,7.6),(8.4,24,8.4),'bark'),el((8.4,18.4,7.8),(15,23.4,8.2),'ribbon_red'),el((10.4,20,7.7),(12.4,22,8.3),'white_fluff')],'snowball')
# ---- snowmen: body, head and arm of four kinds, their ball, a snowdrift and the king's crown. The front looks north.
tex('snowman',lambda x,y:mul(hx('f3f7fb'),(.9 if (x*7+y*11)%13==0 else 1)*random.uniform(.96,1.01))); tex('snow_blue',lambda x,y:mul(hx('d3e4f5'),random.uniform(.95,1.03)))
tex('coal',lambda x,y:mul(hx('2b2d36'),random.uniform(.85,1.25))); tex('carrot',lambda x,y:mul(hx('f07f22'),.88 if y%4==3 else 1.05)); tex('twig',lambda x,y:mul(hx('6e4a2b'),.8 if (x+y*3)%5==0 else random.uniform(.95,1.1)))
tex('bucket',lambda x,y:mul(hx('aab2bd'),(.72 if y in(3,12) else 1.08-.05*(x%4)))); tex('scarf_blue',lambda x,y:mul(hx('2f74c9'),1.15 if (x//2+y//2)%2 else .92)); tex('scarf_green',lambda x,y:mul(hx('2c8f55'),1.15 if y%4<2 else .85))
tex('king_eye',lambda x,y:mix(hx('58d7ff'),(255,255,255),.6 if 4<x<11 and 4<y<11 else 0)); tex('cape',lambda x,y:mix(hx('24407f'),(255,255,255),.7) if (x%8 in(3,4) and y%8 in(3,4)) else mul(hx('24407f'),random.uniform(.92,1.08)))
tex('ice',lambda x,y:mix(hx('8fd4f7'),(255,255,255),max(0,.75-.16*abs((x+y)%9-4)) if (x+y)%9 in(3,4,5) else .05*(y%4))); emissive('ice',150,16,16)
def crown(x,y,z,r,k,glow_=9):
    e=[]; w=1.3*k
    for a in(0,1):
        for s_ in(-1,1):
            box=lambda u0,u1,y0,y1,d,t,g=glow_: el(*((x+u0,y+y0,z+s_*r-d),(x+u1,y+y1,z+s_*r+d)) if a==0 else ((x+s_*r-d,y+y0,z+u0),(x+s_*r+d,y+y1,z+u1)),t,glow=g)
            e+=[box(-r-w/2,r+w/2,0,2.6*k,w/2,'ice'),box(-r-w/2-.1,r+w/2+.1,-.5*k,.5*k,w/2+.15,'gold',0)]
            for u,h in((-r*.62,5.2),(0,7.6),(r*.62,5.2)): e+=[box(u-1.1*k,u+1.1*k,2.6*k,h*.66*k,w*.42,'ice'),box(u-.55*k,u+.55*k,h*.66*k,h*k,w*.3,'ice',13)]
            e.append(box(-.9*k,.9*k,.7*k,2.3*k,w/2+.35,'ornament_blue'))
    for sx in(-1,1):
        for sz in(-1,1): e+=[el((x+sx*r-.8*k,y+2*k,z+sz*r-.8*k),(x+sx*r+.8*k,y+6.2*k,z+sz*r+.8*k),'ice',glow=13)]
    return e
def blob(y,rx,ry,t='snowman',z=0):
    """A rounded lump: three crossed boxes, like everything snowy here."""
    a=.74; o=(0,y-8,0); q=lambda i,j,k:el((8-i,y-j,8+z-k),(8+i,y+j,8+z+k),t,o); return [q(rx,ry*a,rx*a),q(rx*a,ry,rx*a),q(rx*a,ry*a,rx)]
def dot(x,y,z,s_,t,d=.6,glow_=0): return el((x-s_,y-s_,z-d),(x+s_,y+s_,z+d),t,glow=glow_)
def scarf(y,r,t,tail=True):
    e=[el((8-r,y,8-r*.86),(8+r,y+2.2,8+r*.86),t),el((8-r*.86,y+.05,8-r),(8+r*.86,y+2.15,8+r),t)]
    return e+([el((8+r*.3,y-5,8-r-.7),(8+r*.3+2.4,y+1.4,8-r+.3),t,rot=([8,y,8],'z',-6)),el((8+r*.3,y-5.8,8-r-.6),(8+r*.3+2.4,y-5,8-r+.2),'white_fluff',rot=([8,y,8],'z',-6))] if tail else [])
def head(r,y,brow=0,smile=True,eye='coal',t='snowman',nose=4.2):
    f=8-r; e=blob(y,r,r*.92,t)+[dot(8-r*.42,y+r*.2,f,.75,eye,glow_=15 if eye=='king_eye' else 0),dot(8+r*.42,y+r*.2,f,.75,eye,glow_=15 if eye=='king_eye' else 0),el((7.2,y-.9,f-1.4),(8.8,y+.6,f+1),'carrot'),el((7.5,y-.6,f-nose),(8.5,y+.4,f-1.4),'carrot')]
    for i,u in enumerate((-.5,-.25,0,.25,.5)): e.append(dot(8+u*r,y-r*.42+(abs(u)*2.4 if smile else -abs(u)*2.4)-(0 if smile else -.6),f+.1,.38,'coal',.5))
    if brow:
        for s_ in(-1,1): e.append(el((8+s_*r*.42-1.5,y+r*.42,f-.7),(8+s_*r*.42+1.5,y+r*.42+.9,f+.3),'coal' if eye=='coal' else 'ice',rot=([8+s_*r*.42,y+r*.42,f],'z',s_*brow)))
    return e
def arm(t,hand,w=.7,length=12): 
    e=[el((8-w,16-length,8-w),(8+w,16,8+w),t)]
    if hand=='twigs': return e+[el((8-.4,3,7.6),(8+.4,6.4,8.4),t,rot=([8,6,8],'z',35)),el((8-.4,3,7.6),(8+.4,6.4,8.4),t,rot=([8,6,8],'z',-35)),el((7.6,3.4,7.6),(8.4,7,8.4),t,rot=([8,6.6,8],'x',35))]
    return e+[el((8-w-.6,16-length,8-w-.6),(8+w+.6,16-length+1.4,8+w+.6),'white_fluff'),el((8-w-.4,16-length-3.6,8-w-.6),(8+w+.4,16-length,8+w+.6),hand),el((8-w-1.4,16-length-1.8,8-.7),(8-w-.3,16-length-.4,8+.7),hand)]
def hat(y,r,t,pom):
    return [el((8-r,y,8-r),(8+r,y+1.8,8+r),'white_fluff'),el((8-r+.6,y+1.8,8-r+.6),(8+r-.6,y+4,8+r-.6),t),el((8-r+1.7,y+4,8-r+1.7),(8+r-1.7,y+5.6,8+r-1.7),t)]+sphere((8,y+6.6,8),1.5,pom)
MEN=[]
def man(body_,head_,arm_): MEN.extend((body_,head_,arm_))
man(blob(5.4,6.6,5.6)+blob(13.2,5,4.4)+[dot(8,y,z,.7,'coal') for y,z in((12,3.1),(14.6,3.2),(7.6,1.6))]+scarf(16,4.4,'ribbon_red'),
 head(4.6,4)+[el((4.4,7.2,4.4),(11.6,8.2,11.6),'bucket'),el((4.8,8.2,4.8),(11.2,13.4,11.2),'bucket'),el((4.6,9,4.6),(11.4,10.2,11.4),'ribbon_red')],arm('twig','twigs'))
man(blob(5,5.8,5.2)+blob(11,4.4,3.6)+[dot(8,y,z,.65,'coal') for y,z in((10.6,3.7),(6.4,2.3))]+scarf(13,4,'scarf_blue'),
 head(5,4.2,smile=True,nose=3.4)+hat(7.4,4.8,'scarf_blue','white_fluff'),arm('twig','twigs',.6))
man(blob(6,9,6.4)+blob(14,7.4,5)+[dot(8,y,z,.9,'coal') for y,z in((11.6,.7),(15,1),(7,-1))]+scarf(17.4,5.4,'scarf_green')+[el((-.6,8.4,.2),(16.6,10.4,15.8),'bark'),el((6.6,8,-.7),(9.4,10.8,.3),'gold')],
 head(5,4.4,brow=22.5,smile=False)+hat(8,5,'scarf_green','ribbon_red'),arm('snowman','scarf_green',1.7,11))
man(blob(6,8.6,6.4)+blob(14,6.8,5.2)+[el((-1.4,0,-1.2),(17.4,1.8,17.2),'white_fluff'),dot(8,14.6,1.3,1,'ornament_blue'),dot(8,11.2,1,1,'ornament_blue'),el((.4,10.2,1.2),(15.6,12,14.8),'gold')]
 +[el((-.4,1.8,12.6),(16.4,18.6,16),'cape'),el((-1.6,1.8,4),(.2,16.4,14),'cape'),el((15.8,1.8,4),(17.6,16.4,14),'cape'),el((-.4,16.6,.6),(16.4,20,15.6),'white_fluff'),el((-1,.6,12.4),(17,2.6,16.8),'white_fluff')],
 head(5.4,5,brow=22.5,smile=False,eye='king_eye',nose=4.8)+[el((4.4,-1.6,2.2),(11.6,2.6,4.4),'ice'),el((5.4,-4.4,2.4),(10.6,-1.6,4),'ice'),el((6.9,-6.6,2.6),(9.1,-4.4,3.8),'ice')]+crown(8,9.2,8,4.8,.95,11),arm('cape','snow_blue',1.8,11))
MEN+=[sphere((8,8,8),8,'snowball'),
 blob(2.4,12,3.2,'snowman')+blob(6,9.6,5.4,'snowman')+blob(10.6,7,4,'snowman')+[el((1,10,2),(5,13,6),'snow_blue'),el((11,8,-1),(15,12,3),'snow_blue'),el((10,11,10),(14.4,14,14),'snow_blue')]]
# the snowman of the players, piece by piece, with a scarf of every wool
FACE_=head(4.6,4); DYES='white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split()
MEN+=[blob(5.4,6.6,5.6),blob(13.2,5,4.4),FACE_[:3],FACE_[3:5]+FACE_[7:],[dot(8,y,z,.7,'coal') for y,z in((12,3.1),(14.6,3.2),(7.6,1.6))],FACE_[5:7],
 [el((4.4,7.2,4.4),(11.6,8.2,11.6),'bucket'),el((4.8,8.2,4.8),(11.2,13.4,11.2),'bucket'),el((4.6,9,4.6),(11.4,10.2,11.4),'ribbon_red')]]+[scarf(16,4.4,'mc_'+d+'_wool') for d in DYES]
for i,e in enumerate(MEN): model(f'snowman_{i}',e,'snowman',ambientocclusion=False)
model('ice_crown',[el((3,0,3),(13,1.6,13),'snow_blue'),el((4.2,1.6,4.2),(11.8,4.4,11.8),'ice',glow=5),el((3.4,4.4,3.4),(12.6,6.2,12.6),'cape'),el((3,4.2,3),(13,4.9,13),'gold')]+crown(8,6.9,8,3.9,.86),'ice',ambientocclusion=False)
model('ice_crown_worn',crown(8,11.6,8,7,1.25),'ice',ambientocclusion=False)
tex('advent',lambda x,y:hx('f2c23c') if x in(0,15) or y in(0,15) else mul(hx('1d5a4a'),random.uniform(.95,1.05)))
tex('window_shut',lambda x,y:hx('fff3d0') if (x-8)**2+(y-8)**2<9 else mul(hx('c9303c'),1.05 if x<2 or y<2 else .95)); tex('window_open',lambda x,y:mix(hx('ffd76a'),hx('ff9d3c'),y/15))
for n in range(13):
    e=[el((1,1,14.4),(15,14,16),'advent'),el((.4,14,13.8),(15.6,15.2,16),'roof'),el((2.6,15.2,14),(13.4,16,16),'snow')]
    for i in range(12):
        x,y=12.4-i%4*3.2,10.6-i//4*3.9
        if i<n: e+=[glow((x-1.1,y-1.3,14.3),(x+1.1,y+1.3,14.3),'window_open',[0,0,16,16],('north',)),el((x+1.1,y-1.3,12.4),(x+1.4,y+1.3,14.4),'window_shut')]
        else: e.append(el((x-1.1,y-1.3,14),(x+1.1,y+1.3,14.5),'window_shut'))
    model(f'advent_{n}',e,'advent')
for n,c in(('coat_red','b81f2c'),('coat_blue','3b86cf')): tex(n,lambda x,y,c=hx(c):mix(c,(255,255,255),.75) if (x%8 in(3,4) and y%8 in(2,5)) or (x%8 in(2,5) and y%8 in(3,4)) else mul(c,random.uniform(.94,1.05)))
tex('skin',noisy(hx('f0bf9b'),.03)); tex('hair',noisy(hx('e6c06a'),.06)); tex('sack',noisy(hx('a3702f'),.08)); tex('mitten',noisy(hx('2f8f4e'),.05)); tex('boot',noisy(hx('e8e4da'),.05))
def face(cheek):
    def f(x,y):
        c=hx('f0bf9b')
        if y in(6,7) and x in(4,5,10,11): return hx('2b3a55') if x in(5,10) else (255,255,255)
        if y in(8,9,10) and x in(2,3,12,13): return mix(c,hx('e5646a'),cheek)
        return hx('c0404a') if y==11 and 6<=x<=9 else c
    return f
tex('face',face(.6))
def figure(coat,old):
    e=[el((5,0,5.4),(7.8,3,10),'boot'),el((8.2,0,5.4),(11,3,10),'boot'),el((3,2,3.4),(13,3.6,12.6),'white_fluff'),el((3.4,3.6,3.8),(12.6,9,12.2),coat),el((4.2,9,4.6),(11.8,16.4,11.4),coat),el((7.2,3.6,3.5),(8.8,16.4,4.7),'white_fluff'),el((4,8.8,4.4),(12,10,11.6),'white_fluff' if not old else 'gold')]
    for x0,x1,s in((1.8,4.4,1),(11.6,14.2,-1)): e+=[el((x0,9.6,6),(x1,16,10),coat),el((x0-.2,8.6,5.8),(x1+.2,9.8,10.2),'white_fluff'),el((x0+.1,6.6,6.2),(x1-.1,8.6,9.8),'mitten')]
    h=el((4.6,16.4,4.8),(11.4,22.6,11.2),'skin'); h['faces']['north']={'uv':[0,0,16,16],'texture':'#face'}; e.append(h)
    e+=[el((4.2,22,4.4),(11.8,23.8,11.6),'white_fluff'),el((4.8,23.8,5),(11.2,26.4,11),coat),el((6,26.4,6.2),(10,27.6,9.8),'white_fluff')]
    if old: e+=[el((4.6,13.4,3.9),(11.4,18.2,5.2),'white_fluff'),el((5.6,10.4,3.7),(10.4,13.4,5),'white_fluff'),el((6,18,4.2),(10,18.9,5),'white_fluff'),el((7.4,18.6,4),(8.6,19.7,5),'mandarin'),el((2.2,0,4.4),(3.2,25,5.4),'gold'),el((1.4,25,4),(4,27.6,5.8),'star',glow=12),el((8,6,11.6),(14.6,15,16.8),'sack'),el((9.6,15,12.8),(13,16.6,15.6),'ribbon_red')]
    else: e+=[el((10.6,9,3.9),(12,18.5,5.3),'hair'),el((10.4,8,3.7),(12.2,9.2,5.5),'ribbon_red'),el((4.4,17,5),(5,22,11.6),'hair'),el((11,17,5),(11.6,22,11.6),'hair'),el((4.6,17,11),(11.4,22,11.7),'hair')]
    return e
BIG={'gui':{'rotation':[12,160,0],'translation':[0,-3.4,0],'scale':[.5]*3}}
model('ded_moroz',figure('coat_red',True),'coat_red',display=BIG); model('snegurochka',figure('coat_blue',False),'coat_blue',display=BIG)
# ---- the big tree: five blocks tall, three wide, drawn as 16-sided tiers and sliced into one model per block
def spikes(x,y):
    c=mul(hx(random.choice(['2a6e40','347d49','1f5a35','45935a'])),1); return c if y<5 or (x*5+3)%7+4>y-(x%3) else (0,0,0,0)
tex('needles_fringe',spikes)
PARTS=5; TIERS=[(11,21.4,15),(24,18.6,14),(36,16.2,13.5),(47.5,12.8,12.5),(58,9.4,11.5),(67.5,6.2,11.5)] # bottom, radius, height
def radius(y):
    return max([R*(1-.62*((y-b)/h)**.85) for b,R,h in TIERS if b<=y<b+h] or [0])
def surface(y):
    """The cone through the tips of the tiers: the spiral lies on it instead of sinking into the gaps."""
    p=[(0,21.4)]+[(b,R) for b,R,h in TIERS]+[(80,2.2)]
    for (a,r),(b,q) in zip(p,p[1:]):
        if a<=y<=b: return r+(q-r)*(y-a)/(b-a)
    return 2.2
def side(phi,r,f,t,tx,keep=None,uv=None,glow_=0,o=(0,0,0)):
    """A box given for the +x side (x = distance from the trunk), turned to face angle phi, a multiple of 22.5."""
    k=round(phi/90); rest=phi-90*k
    if rest<-22.6: k-=1; rest+=90
    k%=4; (x0,y0,z0),(x1,y1,z1)=f,t
    def turn(x,z):
        for _ in range(k): x,z=z,-x
        return x,z
    a,b=turn(x0,z0),turn(x1,z1); F=(8+min(a[0],b[0]),y0,8+min(a[1],b[1])); T_=(8+max(a[0],b[0]),y1,8+max(a[1],b[1]))
    e=el(F,T_,tx,o,uv=uv,rot=([8,8,8],'y',rest) if rest else None,glow=glow_)
    if keep:
        out=('east','north','west','south')[k]; back=('west','south','east','north')[k]; names={'out':(out,),'back':(back,),'up':('up',),'down':('down',),'edge':tuple(d for d in('north','south','east','west') if d not in(out,back))}
        ok=[n for q in keep for n in names[q]]; e['faces']={n:v for n,v in e['faces'].items() if n in ok}
    return e
TAN=math.tan(math.radians(11.25)); part=[[] for _ in range(PARTS)]
def put(lst,y,e):
    p=max(0,min(PARTS-1,int(y//16))); d=16*p; e['from'][1]-=d; e['to'][1]-=d; lst[p].append(e)
for f,t,x in (((3,0,3),(13,6,13),'bowl'),((2.4,4.6,2.4),(13.6,6.4,13.6),'bark'),((6,6,6),(10,14,10),'bark')): put(part[0:1]+[[]]*4,0,el(f,t,x))
for ti,(b,R,h) in enumerate(TIERS):
    n=round(h/2.6)
    for i in range(n):
        y0=b+i*h/n; y1=y0+h/n; r=R*(1-.62*(i/n)**.85)
        for k in range(16):
            lift=.015*(k%8); put(part,y0,side(k*22.5,r,(0,y0-lift,-r*TAN),(r,y1+lift,r*TAN),'needles',('out','up')+(('down',) if i==0 else ())))
    for k in range(16):
        r=R+.35; put(part,b,side(k*22.5,r,(r-.1,b-2.6,-r*TAN),(r,b+1.6,r*TAN),'needles_fringe',('out','back'),uv=[0,0,min(16,max(4,round(2*r*TAN))),11]))
        if k%2==ti%2: w=max(.8,R*.075); put(part,b,side(k*22.5,r,(R*.55,b-.9,-w),(R+1.7,b+.5,w),'needles',('out','up','edge')))
for p in range(PARTS): model(f'big_tree_{p}',part[p],'needles',ambientocclusion=False)
# the spiral: one step per side of the 16-gon, so every piece lies flat against the needles
def spiral(s,m):
    t=f'garland_{s}_{m}'; out=[[] for _ in range(PARTS)]; y=12.5; k=0; n=0
    while y<77:
        r=max(surface(y),radius(y-2.2),radius(y))+.9; L=r*TAN; put(out,y,side(k*22.5%360,r,(r-.5,y-.35,-L-.1),(r+.1,y+.65,L+.1),'wire',('out','up')))
        if r>9 or k%2==0:
            u=n%8; n+=1; put(out,y,side(k*22.5%360,r,(r-.8,y-2.2,-.95),(r+1,y+.2,.95),t,('out','edge','down'),uv=[u*2,0,u*2+2,8],glow_=15))
            e=side(k*22.5%360,r,(r+.25,y-4.6,-3.4),(r+.25,y+2.4,3.4),f'glow_{s}_{m}',('out',),uv=[u%4*4,u//4*4,u%4*4+4,u//4*4+4],glow_=15); e['shade']=False; put(out,y,e)
        k+=1; y+=.62
    return out
for s in SETS:
    for m in range(3):
        for p,es in enumerate(spiral(s,m)): model(f'big_tree_lights_{s}_{m}_{p}',es,'wire',ambientocclusion=False)
def balls(layer):
    out=[[] for _ in range(PARTS)]; cols=list(BALL)
    for ti,(b,R,h) in enumerate(TIERS):
        n=max(1,round(R/6.2)); size=2.7 if ti<4 else 2.1
        for i in range(n):
            a=(i+layer/3)*2*math.pi/n+ti*.9; r=R-.4; y=b-2.4; x,z=8+r*math.cos(a),8+r*math.sin(a)
            hidden={'west' if x>8 else 'east' if abs(x-8)>abs(z-8) else '','north' if z>8 else 'south' if abs(z-8)>abs(x-8) else ''}
            for e in sphere((x,y,z),size,'ornament_'+cols[(i*2+ti+layer*3)%6])+cap(x,y+size*.95,z,0):
                e['faces']={k:v for k,v in e['faces'].items() if k not in hidden}; put(out,b-1,e)
    return out
for l in range(3):
    for p,es in enumerate(balls(l)): model(f'big_tree_balls_{l}_{p}',es,'gold',ambientocclusion=False)
# ---- blockstates, items, names, recipes, loot
ROT=dict(north=0,east=90,south=180,west=270); NAMES={}; ITEMS={}
def variant(m,y=0): return {'model':f'{ID}:block/{m}',**({'y':y} if y else {})}
def reg(name,ru,en,states,item):
    js(f'{A}/blockstates/{name}.json',{'variants':states}); js(f'{A}/items/{name}.json',{'model':{'type':'minecraft:model','model':f'{ID}:block/{item}'}}); NAMES[name]=(ru,en); ITEMS[name]=item
    js(f'{DT}/loot_table/blocks/{name}.json',{'type':'minecraft:block','pools':[{'rolls':1.0,'entries':[{'type':'minecraft:item','name':f'{ID}:{name}'}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
wall=lambda m:{f'facing={d}':variant(m,r) for d,r in ROT.items()}
RU=dict(red='Красный',gold='Золотой',blue='Синий',green='Зелёный',silver='Серебряный',purple='Фиолетовый')
for k in BALL: reg('ornament_'+k,RU[k]+' ёлочный шар',k.title()+' Ornament',{**wall(f'ornament_{k}_wall'),'facing=down':variant(f'ornament_{k}_ceiling'),'facing=up':variant(f'ornament_{k}_floor')},f'ornament_{k}_ceiling')
for s,ru,en in(('color','Разноцветная гирлянда','Colorful Garland'),('warm','Тёплая гирлянда','Warm Garland')): reg('garland_'+s,ru,en,{f'facing={d},mode={m},shape={k}':variant(f'garland_{s}_{m}_{k}',r) for d,r in ROT.items() for m in range(3) for k in range(len(SHAPES))},f'garland_{s}_0_0')
reg('wreath','Новогодний венок','Wreath',wall('wreath'),'wreath'); reg('stocking','Носок для подарков','Stocking',wall('stocking'),'stocking')
for n,ru,en in(('tree_star','Звезда на ёлку','Tree Star'),('snow_globe','Снежный шар','Snow Globe'),('candy_cane','Леденец-трость','Candy Cane'),('mini_tree','Маленькая ёлка','Little Tree'),):reg(n,ru,en,{'':variant(n)},n)
reg('mandarins','Мандарины в миске','Bowl of Mandarins',{f'left={n}':variant('mandarins' if n==5 else f'mandarins_{n}') for n in range(6)},'mandarins')
reg('snow_fight','Снежная битва','Snow Fight',{'':variant('snow_fight')},'snow_fight')
js(f'{A}/blockstates/snowman_part.json',{'variants':{f'part={i}':variant(f'snowman_{i}') for i in range(len(MEN))}})
js(f'{A}/blockstates/fight_snow.json',{'variants':{'':{'model':'minecraft:block/snow_height2'}}})
js(f'{ROOT}/data/minecraft/tags/block/snow.json',{'values':[f'{ID}:fight_snow']})
import sys; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__))); import photo
pic=photo.drawn(); photo.texture(pic).save(f'{A}/textures/block/photo.png'); M['photo_painting']=photo.model(*pic.size); js(f'{A}/models/block/photo_painting.json',M['photo_painting'])
reg('photo_painting','Наша картина','Our Painting',{f'facing={d},filled={f}':variant('photo_painting' if f=='false' else 'photo_filled',r) for d,r in ROT.items() for f in('false','true')},'photo_painting')
js(f'{A}/models/block/photo_filled.json',{'textures':{'particle':'minecraft:block/dark_oak_planks'}})
js(f'{DT}/loot_table/blocks/photo_painting.json',{'type':'minecraft:block','pools':[{'rolls':1.0,'entries':[{'type':'minecraft:item','name':f'{ID}:photo_painting','functions':[{'function':'minecraft:copy_components','source':'block_entity','include':[f'{ID}:photo']}]}]}]})
reg('ice_crown','Корона Снежного короля','Crown of the Snow King',{'':variant('ice_crown')},'ice_crown')
js(f'{DT}/loot_table/blocks/ice_crown.json',{'type':'minecraft:block','pools':[{'rolls':1.0,'entries':[{'type':'minecraft:item','name':f'{ID}:ice_crown','functions':[{'function':'minecraft:copy_components','source':'block_entity','include':['minecraft:lore']}]}]}]})
js(f'{A}/blockstates/sled.json',{'variants':{'':variant('sled')}})
reg('mistletoe','Омела','Mistletoe',{'':variant('mistletoe')},'mistletoe')
reg('advent_calendar','Адвент-календарь','Advent Calendar',{f'facing={d},opened={n}':variant(f'advent_{n}',r) for d,r in ROT.items() for n in range(13)},'advent_4')
for n,ru,en in(('ded_moroz','Дед Мороз','Ded Moroz'),('snegurochka','Снегурочка','Snegurochka')): reg(n,ru,en,{f'facing={d}':variant(n,r) for d,r in ROT.items()},n)
reg('big_tree','Большая новогодняя ёлка','Big New Year Tree',{},'big_tree_0'); names3=[(s,m) for s in SETS for m in range(3)]
js(f'{A}/blockstates/big_tree.json',{'multipart':[{'when':{'part':str(p)},'apply':variant(f'big_tree_{p}')} for p in range(PARTS)]
 +[{'when':{'part':str(p),'lights':str(i+1)},'apply':variant(f'big_tree_lights_{s}_{m}_{p}')} for i,(s,m) in enumerate(names3) for p in range(PARTS)]
 +[{'when':{'part':str(p),'balls':'|'.join(map(str,range(l+1,4)))},'apply':variant(f'big_tree_balls_{l}_{p}')} for l in range(3) for p in range(PARTS) if M[f'big_tree_balls_{l}_{p}']['elements']]})
js(f'{DT}/loot_table/blocks/big_tree.json',{'type':'minecraft:block','pools':[{'rolls':1.0,'entries':[{'type':'minecraft:item','name':f'{ID}:big_tree'}],'conditions':[{'condition':'minecraft:block_state_property','block':f'{ID}:big_tree','properties':{'part':'0'}}]}]})
for k in WRAP: reg('gift_'+k,RU[k]+' подарок',k.title()+' Gift',{'':variant('gift_'+k)},'gift_'+k)
# ---- food
FOOD=dict(skates=('Коньки','Skates'),sled=('Санки','Sled'),mandarin=('Мандарин','Mandarin'),gingerbread=('Имбирный пряник','Gingerbread'),olivier=('Оливье','Olivier Salad'),cocoa=('Какао с маршмеллоу','Hot Cocoa'))
for i,l in((0,'ru_ru'),(1,'en_us')): js(f'{A}/lang/{l}.json',{**{f'item.{ID}.{k}':v[i] for k,v in FOOD.items()},**{f'block.{ID}.{k}':v[i] for k,v in NAMES.items()},f'itemGroup.{ID}':('Зимняя сказка','Winter Tale')[i],f'entity.{ID}.sled':('Санки','Sled')[i],f'block.{ID}.sled':('Санки','Sled')[i],f'block.{ID}.fight_snow':('Снег битвы','Battle Snow')[i],f'block.{ID}.snowman_part':('Снеговик','Snowman')[i],**{f'entity.{ID}.{k}':v[i] for k,v in dict(snowman_plain=('Снеговик','Snowman'),snowman_quick=('Быстрый снеговик','Quick Snowman'),snowman_big=('Крепыш','Burly Snowman'),snowman_king=('Снежный король','Snow King'),snowman_ball=('Снежок снеговика','Snowman Snowball'),giant_ball=('Огромный снежок','Giant Snowball'),snowdrift=('Сугроб','Snowdrift'),snow_lump=('Снежный ком','Snow Ball'),snow_friend=('Снеговик','Snowman')).items()}})
def rec(name,n,pat,**key): js(f'{DT}/recipe/{name}.json',{'type':'minecraft:crafting_shaped','category':'building','pattern':pat,'key':key,'result':{'id':f'{ID}:{name}','count':n}})
mc=lambda s:'minecraft:'+s
DYE=dict(red='red_dye',gold='yellow_dye',blue='blue_dye',green='green_dye',silver='light_gray_dye',purple='purple_dye')
for k,d in DYE.items(): rec('ornament_'+k,4,[' N ','GDG',' G '],N=mc('gold_nugget'),G=mc('glass'),D=mc(d))
rec('garland_color',4,['SSS','RGB'],S=mc('string'),R=mc('red_dye'),G=mc('glowstone_dust'),B=mc('blue_dye')); rec('garland_warm',4,['SSS','GGG'],S=mc('string'),G=mc('glowstone_dust'))
rec('wreath',1,['LLL','LRL','LLL'],L=mc('spruce_leaves'),R=mc('red_dye')); rec('stocking',1,['W ','R ','RR'],W=mc('white_wool'),R=mc('red_wool'))
rec('tree_star',1,[' N ','NGN',' N '],N=mc('gold_ingot'),G=mc('glowstone')); rec('snow_globe',1,[' G ','GSG','PPP'],G=mc('glass'),S=mc('snow_block'),P=mc('spruce_planks'))
rec('candy_cane',2,['SS','SR','S '],S=mc('sugar'),R=mc('red_dye')); rec('big_tree',1,[' L ','LLL','LSL'],L=mc('spruce_leaves'),S=mc('spruce_log')); rec('mini_tree',1,['T','P'],T=mc('spruce_sapling'),P=mc('flower_pot')); rec('mandarins',1,['MMM','MBM'],M=ID+':mandarin',B=mc('bowl')); rec('mandarin',2,['OA'],O=mc('orange_dye'),A=mc('apple'))
rec('gingerbread',4,['WCW',' S '],W=mc('wheat'),C=mc('cocoa_beans'),S=mc('sugar')); rec('olivier',1,['PCE',' B '],P=mc('baked_potato'),C=mc('carrot'),E=mc('egg'),B=mc('bowl')); rec('cocoa',1,['CSC',' M '],C=mc('cocoa_beans'),S=mc('sugar'),M=mc('milk_bucket'))
rec('skates',1,['WBW','I I'],W=mc('white_wool'),B=mc('leather_boots'),I=mc('iron_ingot')); rec('sled',1,['PPP','SRS'],P=mc('spruce_planks'),S=mc('stick'),R=mc('red_wool')); rec('snow_fight',1,[' R ','BBB','BBB'],R=mc('red_wool'),B=mc('snowball'))
rec('mistletoe',1,['R','L','B'],R=mc('red_dye'),L=mc('oak_leaves'),B=mc('bone_meal')); rec('advent_calendar',1,['PPP','GCG','PPP'],P=mc('spruce_planks'),G=mc('gold_nugget'),C=mc('chest'))
rec('ded_moroz',1,[' W ','RSR','RRR'],W=mc('white_wool'),R=mc('red_wool'),S=mc('snow_block')); rec('snegurochka',1,[' W ','BSB','BBB'],W=mc('white_wool'),B=mc('light_blue_wool'),S=mc('snow_block'))
js(f'{DT}/loot_table/blocks/mandarins.json',{'type':'minecraft:block','pools':[{'rolls':1.0,'entries':[{'type':'minecraft:alternatives','children':[{'type':'minecraft:item','name':f'{ID}:mandarins','conditions':[{'condition':'minecraft:block_state_property','block':f'{ID}:mandarins','properties':{'left':'5'}}]},{'type':'minecraft:item','name':'minecraft:bowl'}]}]}]})
for k,d in(('red','red_dye'),('green','green_dye'),('blue','blue_dye'),('gold','yellow_dye')): rec('gift_'+k,1,['PDP','PSP','PPP'],P=mc('paper'),D=mc(d),S=mc('string'))
# ---- skates on the legs: the lower part of the vanilla armour leg, both legs share it
def skate(x,y):
    c=lambda h,k=1.:(*mul(hx(h),k*random.uniform(.96,1.03)),255)
    if 4<=x<8 and 16<=y<20: return (0,0,0,0)
    if 8<=x<12 and 16<=y<20: return c('dfe8f2') if x in(9,10) else c('a81c26')
    if x<16 and y>=25:
        if y<27: return c('ffffff',.97 if (x+y)%2 else 1.)
        if y==30: return c('c22a33')
        if y==31: return c('dfe8f2') if x%4 in(1,2) or 4<=x<8 else c('9fb0c2')
        return c('d8343f') if x in(5,6) and (x+y)%2 else c('f4efe6',1-.05*(y-27))
    return (0,0,0,0)
random.seed('skates'); im=Image.new('RGBA',(64,32)); [im.putpixel((x,y),skate(x,y)) for x in range(64) for y in range(32)]
p=f'{A}/textures/entity/equipment/humanoid/skates.png'; os.makedirs(os.path.dirname(p),exist_ok=True); im.save(p); js(f'{A}/equipment/skates.json',{'layers':{'humanoid':[{'texture':f'{ID}:skates'}]}})
# ---- inventory icons: everything but the gift boxes is a flat vanilla-style sprite
import sys; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__))); from icons import icons
for n,im in icons().items():
    p=f'{A}/textures/item/{n}.png'; os.makedirs(os.path.dirname(p),exist_ok=True); im.save(p)
    js(f'{A}/models/item/{n}.json',{'parent':'minecraft:item/generated','textures':{'layer0':f'{ID}:item/{n}'}}); js(f'{A}/items/{n}.json',{'model':{'type':'minecraft:model','model':f'{ID}:item/{n}'}})
# worn and held it is the real crown, in slots it is a sprite
js(f'{A}/items/ice_crown.json',{'model':{'type':'minecraft:select','property':'minecraft:display_context','cases':[{'when':['gui','ground','fixed'],'model':{'type':'minecraft:model','model':f'{ID}:item/ice_crown'}}],'fallback':{'type':'minecraft:model','model':f'{ID}:block/ice_crown_worn'}}})
flat=set(icons()); assert flat>=set(NAMES)-{'gift_'+k for k in WRAP} and flat>=set(FOOD),'missing icons: '+str((set(NAMES)|set(FOOD))-flat)
json.dump({'names':{k:v[0] for k,v in NAMES.items()},'items':ITEMS},open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'catalog.json'),'w'),ensure_ascii=False)
bad=[(n,e['from'],e['to']) for n,m in M.items() for e in m['elements'] for a in(*e['from'],*e['to']) if not -16<=a<=32]; bad+=[(n,f['uv']) for n,m in M.items() for e in m['elements'] for f in e['faces'].values() if min(f['uv'])<0 or max(f['uv'])>16 or f['uv'][0]>=f['uv'][2] or f['uv'][1]>=f['uv'][3]]
print(len(NAMES),'blocks',len(M),'models; bad:',bad[:5])
assert not bad
