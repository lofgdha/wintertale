"""Makes the painting of the advent calendar from a photo.
As a script it puts a photo into a finished jar, so that the photo itself never has to be in the repository:
python3 tools/photo.py photo.jpg in.jar out.jar ["Caption"]"""
import json,math,random,sys,zipfile,io
from PIL import Image,ImageCms,ImageDraw,ImageFilter,ImageOps
ID='wintertale'; SIDE=512; LONG=43; FRAME=2; MODEL=f'assets/{ID}/models/block/photo_painting.json'; TEXTURE=f'assets/{ID}/textures/block/photo.png'
def model(width,height):
    """A framed picture on one block of wall, up to three blocks long, keeping the proportions of the photo."""
    k=LONG/max(width,height); w,h=width*k/2,height*k/2; r=lambda v:round(v,3)
    def el(x0,y0,z0,x1,y1,z1,t,uv=(0,0,16,16)): return {'from':[r(8+x0),r(8+y0),z0],'to':[r(8+x1),r(8+y1),z1],'faces':{f:{'uv':list(uv),'texture':t} for f in('north','south','east','west','up','down')}}
    F=FRAME; e=[el(-w-F,h,14,w+F,h+F,16,'#wood',(0,0,16,2)),el(-w-F,-h-F,14,w+F,-h,16,'#wood',(0,0,16,2)),el(-w-F,-h,14,-w,h,16,'#wood',(0,0,2,16)),el(w,-h,14,w+F,h,16,'#wood',(0,0,2,16)),
     el(-w,-h,15,w,h,16,'#wood')]
    e[4]['faces']={'north':{'uv':[0,0,16,16],'texture':'#photo'}}
    for sx in(-1,1):
        for sy in(-1,1): x,y=sx*(w+F/2),sy*(h+F/2); e.append(el(x-1.2,y-1.2,13.7,x+1.2,y+1.2,15,'#gold'))
    return {'parent':'minecraft:block/block','ambientocclusion':False,'textures':{'photo':f'{ID}:block/photo','wood':'minecraft:block/dark_oak_planks','gold':f'{ID}:block/gold','particle':'minecraft:block/dark_oak_planks'},'elements':e}
def texture(im):
    """Sides are powers of two, as the game likes it; the model gives the picture its true proportions back."""
    w,h=im.size; size=(SIDE,2*SIDE) if h>w*1.2 else (2*SIDE,SIDE) if w>h*1.2 else (SIDE,SIDE)
    return srgb(im).resize(size,Image.LANCZOS)
def srgb(im):
    """Phones save wide colours; the game knows only sRGB."""
    profile=im.info.get('icc_profile')
    if profile: im=ImageCms.profileToProfile(im,ImageCms.ImageCmsProfile(io.BytesIO(profile)),ImageCms.createProfile('sRGB'),outputMode='RGB')
    return im.convert('RGB')
def drawn():
    """What the painting shows until a photo is put in: a winter night with a tree and a lit house."""
    random.seed(7); W,H=768,512; im=Image.new('RGB',(W,H)); d=ImageDraw.Draw(im)
    for y in range(H): t=y/H; d.line((0,y,W,y),fill=tuple(int(a+(b-a)*t) for a,b in zip((22,30,74),(118,120,176))))
    for _ in range(90): x,y=random.randrange(W),random.randrange(300); d.ellipse((x,y,x+2,y+2),fill=(235,240,255))
    d.ellipse((590,50,660,120),fill=(250,244,214)); d.ellipse((-200,330,520,800),fill=(206,220,240)); d.ellipse((260,370,1000,900),fill=(232,240,250))
    d.rectangle((520,300,650,400),fill=(104,66,44)); d.polygon([(500,304),(585,232),(670,304)],fill=(240,246,252)); d.rectangle((548,328,586,362),fill=(255,206,96)); d.rectangle((608,332,634,400),fill=(66,40,28))
    d.rectangle((222,372,240,410),fill=(84,54,36))
    for i,(y,w) in enumerate(((372,96),(312,76),(252,54))): d.polygon([(231-w,y),(231,y-104),(231+w,y)],fill=(28,92-6*i,62))
    for i in range(22): y=170+i*9; w=(y-160)*.38; x=231+math.sin(i*1.15)*w; d.ellipse((x-5,y-5,x+5,y+5),fill=random.choice(((255,90,80),(255,214,90),(120,200,255))))
    d.ellipse((220,136,242,158),fill=(255,222,96))
    for _ in range(140): x,y,s=random.randrange(W),random.randrange(H),random.randrange(2,5); d.ellipse((x,y,x+s,y+s),fill=(255,255,255))
    return im.filter(ImageFilter.GaussianBlur(.7))
def main(photo,source,target,caption=None):
    im=ImageOps.exif_transpose(Image.open(photo)); out=io.BytesIO(); texture(im).save(out,'PNG'); put={TEXTURE:out.getvalue(),MODEL:json.dumps(model(*im.size)).encode()}
    with zipfile.ZipFile(source) as a,zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED) as b:
        assert set(put)<=set(a.namelist()),'this jar has no painting'
        for i in a.infolist():
            data=put.get(i.filename,a.read(i))
            if caption and i.filename.startswith(f'assets/{ID}/lang/') and i.filename.endswith('.json'): t=json.loads(data); t[f'block.{ID}.photo_painting']=caption; data=json.dumps(t,ensure_ascii=False).encode()
            b.writestr(i.filename,data)
if __name__=='__main__': main(*sys.argv[1:])
