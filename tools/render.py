"""Previews the mod's real models with a small software renderer. Vanilla blocks in the scene are stand-ins."""
import json,math,os,random,sys
import numpy as np, cv2
from PIL import Image,ImageDraw,ImageFont
H=os.path.dirname(os.path.abspath(__file__)); A=f'{H}/../src/main/resources/assets/wintertale'
T={};MD={}
def tex(n):
    if n not in T:
        im=np.asarray(Image.open(f'{A}/textures/block/{n}.png').convert('RGBA')); im=im[:im.shape[1]]; T[n]=im.astype(np.float32)/255
    return T[n]
def vt(name,fn):
    random.seed(name); a=np.ones((16,16,4),np.float32)
    for y in range(16):
        for x in range(16):
            c=fn(x,y); a[y,x,:len(c)]=np.array(c)/255
    T[name]=a
r=lambda c,a=.06:[max(0,min(255,v*(1+random.uniform(-a,a)))) for v in c]
vt('v_planks',lambda x,y:r((96,68,40) if y%4==3 or (x==(3+y//4*5)%16) else (146,106,64)))
vt('v_dark',lambda x,y:r((52,34,20) if y%4==3 or (x==(7+y//4*5)%16) else (84,56,32)))
vt('v_brick',lambda x,y:r((150,140,130)) if y%4==3 or (x+(y//4%2)*4)%8==7 else r((146,72,56),.1))
vt('v_log',lambda x,y:r((74,52,30) if (x*5+y//5)%4 else (54,37,21)))
vt('v_leaf',lambda x,y:(0,0,0,0) if random.random()<.2 else r(random.choice([(38,82,52),(48,100,62),(30,66,42),(60,116,72)])))
vt('v_stone',lambda x,y:r((92,92,96),.08)); vt('v_fire',lambda x,y:(255,235,120) if y>9 and abs(x-8)<4 else (255,150,40) if random.random()<(y+3)/17 else (0,0,0,0))
vt('v_night',lambda x,y:(235,240,255) if random.random()<.05 else (16+y,26+y*2,58+y*3)); vt('v_carpet',lambda x,y:r((150,30,42),.05) if (x+y)%8 and (x-y)%8 else r((222,176,92),.05)); vt('v_snowb',lambda x,y:r((226,236,246),.03)); vt('v_white',lambda x,y:r((222,212,196),.03))
AX=dict(north=(0,0,-1),south=(0,0,1),west=(-1,0,0),east=(1,0,0),up=(0,1,0),down=(0,-1,0))
def corners(f,t,k): # top-left, U, V as seen from outside
    x0,y0,z0=f;x1,y1,z1=t
    o,u,v={'north':((x1,y1,z0),(x0,y1,z0),(x1,y0,z0)),'south':((x0,y1,z1),(x1,y1,z1),(x0,y0,z1)),'west':((x0,y1,z0),(x0,y1,z1),(x0,y0,z0)),'east':((x1,y1,z1),(x1,y1,z0),(x1,y0,z1)),'up':((x0,y1,z0),(x1,y1,z0),(x0,y1,z1)),'down':((x0,y0,z1),(x1,y0,z1),(x0,y0,z0))}[k]
    return [np.array(q,float) for q in(o,u,v)]
def rotm(ax,a):
    c,s=math.cos(a),math.sin(a); return np.array({'x':[[1,0,0],[0,c,-s],[0,s,c]],'y':[[c,0,s],[0,1,0],[-s,0,c]],'z':[[c,-s,0],[s,c,0],[0,0,1]]}[ax])
class Scene:
    def __init__(s): s.q=[];s.lights=[]
    def quad(s,o,u,v,t,uv,glow=0): s.q.append((o,u-o,v-o,t,uv,glow))
    def model(s,name,pos,yaw=0,scale=1):
        if name not in MD: MD[name]=json.load(open(f'{A}/models/block/{name}.json'))
        m=MD[name]; R=rotm('y',-math.radians(yaw)); p=np.array(pos,float)
        for e in m['elements']:
            er=e.get('rotation')
            for k,f in e['faces'].items():
                c=corners(e['from'],e['to'],k)
                if er: Q=rotm(er['axis'],math.radians(er['angle'])); og=np.array(er['origin'],float); c=[Q@(q-og)+og for q in c]
                c=[(R@(q/16-.5)+.5)*scale+p for q in c]; s.quad(*c,m['textures'][f['texture'][1:]].split('/')[-1],f['uv'],e.get('light_emission',0))
    def garland(s,kind,n,start,step,yaw):
        k0=0
        while n>0:
            left=-(-n//7); m=-(-n//left)
            for i in range(m): s.model(f'garland_{kind}_0_{m*(m-1)//2+i}',[a+b*(k0+i) for a,b in zip(start,step)],yaw)
            k0+=m; n-=m
    def box(s,f,t,tx,glow=0,skip=()):
        f=np.array(f,float);t=np.array(t,float)
        for k in AX:
            if k in skip: continue
            o,u,v=corners(f,t,k); nu=max(1,round(np.linalg.norm(u-o))); nv=max(1,round(np.linalg.norm(v-o))); du=(u-o)/nu;dv=(v-o)/nv; lu,lv=np.linalg.norm(du),np.linalg.norm(dv)
            for i in range(nu):
                for j in range(nv): c=o+du*i+dv*j; s.quad(c,c+du,c+dv,tx,[0,0,16*min(1,lu),16*min(1,lv)],glow)
    def render(s,W,Hh,eye,at,fov,amb,ortho=None,bg=(0,0,0),bloom=1.0):
        eye=np.array(eye,float);at=np.array(at,float); fw=at-eye; fw/=np.linalg.norm(fw); rt=np.cross(fw,[0,1,0]); rt/=np.linalg.norm(rt); up=np.cross(rt,fw); C=np.stack([rt,-up,fw]); F=Hh/2/math.tan(math.radians(fov)/2)
        col=np.zeros((Hh,W,3),np.float32)+np.array(bg if bg is not None else [-math.log(1-(v/255)**(1/.92))/1.55 for v in(24,64,50)],np.float32); dep=np.full((Hh,W),1e9,np.float32); em=np.zeros((Hh,W,3),np.float32); K=np.array([[F,0,W/2],[0,F,Hh/2],[0,0,1]])
        Li=[(np.array(p,np.float32),np.array(c,np.float32)) for p,c in s.lights]
        order=sorted(s.q,key=lambda q:(q[3][:2]=='gl',-np.linalg.norm(q[0]+q[1]/2+q[2]/2-eye) if q[3][:2]=='gl' else 0))
        for o,u,v,t,uv,g in order:
            n=np.cross(v,u); n=n/(np.linalg.norm(n)+1e-12)
            if n@(o-eye)>=0 and t!='v_leaf': continue
            P=[C@(p-eye) for p in(o,o+u,o+u+v,o+v)]
            if min(p[2] for p in P)<.05: continue
            S=np.array([(K@p)[:2]/p[2] for p in P]); x0,y0=np.maximum(np.floor(S.min(0)),0).astype(int); x1,y1=np.minimum(np.ceil(S.max(0))+1,(W,Hh)).astype(int)
            if x0>=x1 or y0>=y1: continue
            M=np.stack([C@u,C@v,C@(o-eye)],1)
            try: I=np.linalg.inv(M)
            except np.linalg.LinAlgError: continue
            I=(I@np.linalg.inv(K)).astype(np.float32); X=np.arange(x0,x1,dtype=np.float32)+.5; Y=(np.arange(y0,y1,dtype=np.float32)+.5)[:,None]
            c=I[2,0]*X+I[2,1]*Y+I[2,2]; c=np.where(np.abs(c)<1e-9,1e-9,c); a=(I[0,0]*X+I[0,1]*Y+I[0,2])/c; b=(I[1,0]*X+I[1,1]*Y+I[1,2])/c; z=1/c
            D=dep[y0:y1,x0:x1]; m=(a>=0)&(a<=1)&(b>=0)&(b<=1)&(z>0)&(z<D-1e-4)
            if not m.any(): continue
            yy,xx=np.nonzero(m); a=a[m];b=b[m]; tx=T.get(t); tx=tex(t) if tx is None else tx
            px=tx[(np.clip(uv[1]+b*(uv[3]-uv[1]),0,15.99)*tx.shape[0]/16).astype(int),(np.clip(uv[0]+a*(uv[2]-uv[0]),0,15.99)*tx.shape[1]/16).astype(int)]
            k=px[:,3]>(.004 if t[:2]=='gl' else .05)
            if not k.any(): continue
            yy=yy[k]+y0;xx=xx[k]+x0;px=px[k];a=a[k];b=b[k]; w=(o+a[:,None]*u+b[:,None]*v).astype(np.float32); al=px[:,3:]
            sh=.62+.38*abs(n[1])*(n[1]>0)+.2*abs(n[2]) if True else 1; L=np.zeros((len(a),3),np.float32)+np.array(amb,np.float32)*sh
            if g: L=np.full_like(L,.62 if t=='star' else 1.0)
            else:
                for lp,lc in Li:
                    d=lp-w; r2=(d*d).sum(1); nd=np.maximum(0,(d@n.astype(np.float32))/np.sqrt(r2+1e-6)); L+=(lc*((.35+.65*nd)/(.35+r2*.8))[:,None])
            cc=px[:,:3]*L; col[yy,xx]=col[yy,xx]*(1-al)+cc*al
            if t[:2]!='gl': dep[yy,xx]=z[m][k]
            em[yy,xx]=px[:,:3]*((.4 if t=='star' else .85) if g else 0) if t[:2]!='gl' else em[yy,xx]
        if bloom:
            for sg,wt in((W/260,.55),(W/70,.55),(W/22,.4)):
                q=cv2.resize(em,(W//4,Hh//4),interpolation=cv2.INTER_AREA); col+=cv2.resize(cv2.GaussianBlur(q,(0,0),sg/4),(W,Hh))*wt*bloom
        col=1-np.exp(-1.55*col) if bloom else np.clip(col,0,1); return Image.fromarray((np.clip(col,0,1)**.92*255).astype(np.uint8)).resize((W//2,Hh//2),Image.BOX)
C=json.load(open(f'{H}/catalog.json')); BALLS=['red','gold','blue','green','silver','purple']
def room():
    random.seed(7); s=Scene(); X,Z=11,8
    s.box((0,-1,0),(X+2,0,Z),'v_dark',skip=('down','west','north')); s.box((0,0,-1),(X+2,9,0),'v_planks',skip=('west','north','east','down','up')); s.box((-1,0,0),(0,9,Z),'v_white',skip=('west','north','south','up','down'))
    s.box((3,0,1),(9,.06,6.4),'v_carpet',skip=('down',))
    for x in(0,X-1): s.box((x,0,0),(x+1,9,.12),'v_log',skip=('north',))
    # fireplace
    s.box((6,0,0),(7,3,1),'v_brick');s.box((9,0,0),(10,3,1),'v_brick');s.box((6,3,0),(10,4,1),'v_brick');s.box((7.3,4,0),(8.7,9,.7),'v_brick');s.box((7,0,.02),(9,3,.05),'v_stone');s.box((5.8,3.94,0),(10.2,4.1,1.15),'v_dark')
    s.box((7.2,0,.3),(8.8,.25,.6),'v_log'); s.box((7.25,.2,.42),(8.75,1.3,.44),'v_fire',15); s.lights+=[((8,1,1.3),(2.6,1.35,.5)),((8,.9,2.4),(1.2,.6,.2))]
    for i,x in enumerate((6.1,8.9)): s.model('stocking',(x,2.75,1),180)
    s.model('stocking',(7.5,3.0,1),180); s.model('wreath',(7.5,4.55,.7),180)
    # window
    s.box((1.1,1.6,.0),(1.2+0,4,.12),'v_log'); s.box((4,1.6,0),(4.1,4,.12),'v_log'); s.box((1.1,1.5,0),(4.1,1.65,.2),'v_log'); s.box((1.1,4,0),(4.1,4.12,.12),'v_log'); s.box((1.2,1.65,.01),(4,4,.03),'v_night',6)
    s.garland('color',5,(5,4.35,0),(-1,0,0),180)
    s.garland('warm',7,(6.2,5.6,0),(-1,0,0),180); s.garland('warm',4,(11.7,5.6,0),(-1,0,0),180); s.garland('warm',7,(0,5.2,0),(0,0,1),90)
    s.box((0,7.6,0),(X+2,8,.5),'v_dark')
    # tree
    tx,tz=3,3; L=set()
    for y,rad in((1,2),(2,2),(3,1),(4,1),(5,0)):
        for a in range(-2,3):
            for b in range(-2,3):
                if abs(a)+abs(b)<=rad+(rad>1 and y==1) and max(abs(a),abs(b))<=rad: L.add((tx+a,y,tz+b))
    s.box((tx+.0,0,tz),(tx+1,1,tz+1),'v_log')
    for p in L:
        sk=[k for k,d in AX.items() if (p[0]+d[0],p[1]+d[1],p[2]+d[2]) in L]; s.box(p,[v+1 for v in p],'v_leaf',skip=sk); s.box([v+.12 for v in p],[v+.88 for v in p],'needles',skip=sk)
    yaw=dict(north=0,east=90,south=180,west=270); i=0; run=lambda f:dict(north=(1,0,0),east=(0,0,1),south=(-1,0,0),west=(0,0,-1))[f]; lit=set()
    for f in yaw:
        d=AX[f]; cells={(p[0]+d[0],p[1],p[2]+d[2]) for p in L if p[1] in(2,4)}-L; st=run(f)
        for c in sorted(cells):
            if tuple(a-b for a,b in zip(c,st)) in cells: continue
            n=0
            while tuple(a+b*n for a,b in zip(c,st)) in cells: lit.add((tuple(a+b*n for a,b in zip(c,st)),f)); n+=1
            s.garland('color' if c[1]==2 else 'warm',n,c,st,yaw[f])
    for p in sorted(L):
        for k in('south','east','west'):
            q=(p[0]+AX[k][0],p[1],p[2]+AX[k][2])
            if q in L or (q,k) in lit: continue
            i+=1
            if random.random()<.85: s.model('ornament_'+BALLS[i%6]+'_wall',(q[0]+random.uniform(-.15,.15)*(k=='south'),q[1]+random.uniform(-.1,.15),q[2]),yaw[k])
        if (p[0],p[1]-1,p[2]) not in L and p[1]==1 and p[2]>tz: s.model('ornament_'+BALLS[(i+2)%6]+'_ceiling',(p[0],0,p[2]))
    s.model('tree_star',(tx,6,tz),32)
    for g,x,z,y in(('red',4.2,5.1,15),('gold',2.1,5.3,-20),('blue',5.4,4.1,40),('green',3.2,6.1,8),('red',5.3,5.5,-12),('green',1.0,4.9,30)): s.model('gift_'+g,(x,.06,z),y,.95 if x<5 else .8)
    s.box((8.1,.75,4),(10.1,.9,5.6),'v_dark'); 
    for x in(8.2,9.8):
        for z in(4.1,5.3): s.box((x,0,z),(x+.18,.75,z+.18),'v_log')
    s.model('mandarins',(8.15,.9,4.6),10); s.model('snow_globe',(9.05,.9,4.2),200)
    s.model('candy_cane',(5.2,0,.6),180); s.model('candy_cane',(10,0,.7),180); s.model('mini_tree',(9.3,4.1,.1),0,.62); s.model('gift_gold',(6,4.1,.15),12,.6)
    s.lights+=[((3.5,6.4,4),(1.3,1.1,.55)),((5.4,3,5.6),(1.1,.85,.5)),((1.6,3,5.6),(.8,.55,.5)),((3.5,2,6.6),(.9,.65,.5)),((9.2,2.4,5.6),(.9,.65,.35)),((3,5.2,1.2),(.9,.7,.35)),((9,5.4,1.4),(.8,.6,.3)),((1,4.8,5),(.8,.6,.3))]
    return s
if __name__=='__main__':
    out=sys.argv[1]
    room().render(2160,2200,(8.9,4.9,14.6),(5.35,3.05,1.6),43,(.2,.21,.3)).save(f'{out}/winter_room.png')
    font=ImageFont.truetype([f for f in('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',) if os.path.exists(f)][0],21); n=list(C['items']); cw,ch=270,270; cols=4; rows=-(-len(n)//cols); im=Image.new('RGB',(cols*cw,rows*ch+70),(24,64,50)); d=ImageDraw.Draw(im); d.text((24,20),'Зимняя сказка: модели из мода',font=ImageFont.truetype(font.path,30),fill=(250,240,215))
    for i,k in enumerate(n):
        m=C['items'][k]; s=Scene(); w='wall' in m or k in('wreath','stocking') or 'garland' in k; (s.garland(m.split('_')[1],3,(-1.5,-.35,-.5),(1,0,0),0) if 'garland' in m else s.model(m,(-.5,-.5,-.5),0)); s.lights=[((-1.2,1.6,-2.2),(1.5,1.4,1.25))]
        tall=k in('mini_tree','tree_star'); e=(-.8,.85,-1.75) if not w else(-.36,.22,-1.7); f=2.2 if tall else 1; at=(0,.42 if tall else -.06 if not w else 0,.1); p=s.render(480,440,[v*(1.95 if tall else 2.3 if 'garland' in m else 1.12)+(.4 if tall and j==1 else 0) for j,v in enumerate(e)],at,33,(.62,.63,.68),bg=None,bloom=.35)
        x,y=i%cols*cw,70+i//cols*ch; im.paste(p,(x+15,y)); t=C['names'][k]; ws=t.split(); ls=[t] if d.textlength(t,font=font)<cw-14 else [' '.join(ws[:-1]),ws[-1]]
        for j,q in enumerate(ls): d.text((x+cw/2,y+212+j*24),q,font=font,fill=(250,240,215),anchor='ma')
    im.save(f'{out}/winter_models.png')
