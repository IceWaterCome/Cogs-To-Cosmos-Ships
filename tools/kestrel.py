"""Kestrel courier. Run from mod root with Python, Pillow and numpy."""
import numpy as np
from PIL import Image, ImageDraw
from pathlib import Path
from struct import pack
assets=Path('src/main/resources/assets/ctcships')
tex=assets/'textures'
colors=['121c2a','334457','617685','e8e2cc','acb4ac','bf5029','f49342','e9b75e','134057','19778a','67faff','dcffff','993a22']
rgb=np.array([list(bytes.fromhex(c)) for c in colors])
faces=[]
def face(points,c,axis):
    p=np.array(points,float)
    n=np.cross(p[1]-p[0],p[2]-p[0])
    if n@axis<0: p,n=p[::-1],-n
    faces.append((p,c,n/np.linalg.norm(n)))
# Centred boxes in model units. Faces share a pixel atlas by size and finish.
colors += ['64412e','976038','d9a24a','43877a','77502a','453b38','8d8c80']
rgb=np.array([list(bytes.fromhex(c)) for c in colors])
def box(x,y,z,w,h,d,c):
    for i in range(3):
        for sign in [-1,1]:
            n=np.eye(3)[i]*sign
            u,v=np.eye(3)[(i+1)%3],np.eye(3)[(i+2)%3]*sign
            face([[x,y,z]+(n+a*u+b*v)*[w,h,d]/2 for a,b in
                  [(-1,-1),(1,-1),(1,1),(-1,1)]],c,n)

# Keel, freight casing and stepped prow
box(0,4,-3,11,5,34,18)
box(0,7.5,-11,10,5,19,14)
box(0,10,-12,7,1,15,13)
for z in range(-18,-5,3):
    box(0,10.6,z,6,.6,1.4,2)
for z,w,h,d in [(9,10,5,8),(16,8,4,6),(21,6,3,4),(24,4,2,2)]:
    box(0,5,z,w,h,d,3)
    box(0,5+h/2+.26,z,2,.55,d,5)
    box(0,5-h/2-.35,z,w-.5,.75,d,1)
box(0,5,25,2.5,1.6,.4,15)
# Brass framed greenhouse with stepped windshield
box(0,8,1,10,4,12,5)
for z,w,h,d in [(-1,8,5,7),(4,8,3.5,3),(7,7,2,3)]:
    box(0,9+h/2,z,w,h,d,8)
    box(0,9+h+.28,z,w+.5,.6,d,15)
    for x in [-w/2,0,w/2]:
        box(x,9+h/2,z+d/2,.55,h+.6,.55,17)
box(0,14.7,-1,7,.5,6,16)
for side in (-1,1):
    def part(x,*args): box(side*x,*args)
    for z in [-4,0,2]:
        part(4,11.8,z,.65,5.5,.65,15)
    part(5.1,7,2,1,1,19,15)
    part(3,5,19.2,1.2,1.6,1,17)
    part(3,5,19.8,.8,1,.4,11)
    # Stepped wings, navigation lamps and tail fins
    part(8,6,-6,8,2,24,1)
    for i in range(3):
        part(13+2*i,7.7+i*.4,-7-3*i,2,1.5,18-4*i,3)
        part(13+2*i,7.7+i*.4,2-5*i,2,1.6,1,5)
    part(17,8.5,-15,2.2,2,9,16)
    part(17,8.5,-10.4,1.5,1,.4,10)
    for i in range(3):
        part(9,11+i*1.6,-16-i,1.6,1.6,9-2*i,5 if i!=1 else 3)
    part(9,15.2,-18,1.8,.55,5,15)
    # Engine casings, copper boiler hoops and nozzle
    part(9,6,-5,6,7,29,18)
    for z in [-16,-10,-4,2,8]:
        part(9,6,z,6.5,7.5,5.6,5 if z<0 else 3)
    for z in [-19,-13,-7,-1,5,11]:
        part(9,6,z,7,8,1,15 if z!=5 else 16)
    for z,w,c in [(-20,6,1),(-21.5,5,2),(-23,6,1),(-24,5,0),(-24.6,4,10),(-24.9,2,11)]:
        part(9,6,z,w,w,1.6 if z>-24 else .6,c)
    part(9,6,11.6,6,7,.6,18)
    part(9,6,12,5,5,.5,17)
    part(9,6,12.35,4,4,.3,0)
    for y in [5,6,7]: part(9,y,12.6,3,.5,.4,10 if y==6 else 2)
    # Pipe runs and dark couplings
    for x in [7.6,10.4]:
        part(x,10.6,-5,1.2,1.2,15,5)
        for z in [-12,-6,2]: part(x,10.6,z,1.6,1.6,1.3,17)
    part(12.7,6,-9,1,1,16,5)
    for z in [-17,-12,-6,-1]: part(12.7,6,z,1.4,1.5,1.3,2)
    # Exposed brass gear on each gearbox
    part(12.65,6,3,1,6,6,18)
    part(13.25,6,3,.6,4,4,15)
    for i in range(8):
        a=i*np.pi/4
        part(13.25,6+2.43*np.sin(a),3+2.43*np.cos(a),.62,1.35,1.35,15)
    part(13.6,6,3,.4,2.5,2.5,13)
    part(14,6,3,.6,1.4,1.4,2)
    for z in [-14,6]:
        part(9,1.6,z,2,2,2,15)
        part(9,.55,z,3.5,1.1,5,1)

atlas=Image.new('RGB',(512,512))
glow=Image.new('RGBA',atlas.size)
tiles={}
left=top=row=0
rng=np.random.default_rng(32)
def material(p,c):
    global left,top,row
    w,h=[max(1,round(np.linalg.norm(p[i]-p[0])*2)) for i in (1,3)]
    key=(w,h,c)
    if key in tiles: return tiles[key]
    if left+w+2>512: left,top,row=0,top+row,0
    assert top+h+2<=512
    x,y=left+1,top+1
    left+=w+2
    row=max(row,h+2)
    pixels=rgb[c]+rng.integers(-9,10,(h,w,1))
    if c==8:
        j,i=np.indices((h,w))
        pixels[(i+j)%11<2]=[61,142,152]
    if min(w,h)>=3 and c not in (10,11):
        pixels[0]+=25
        pixels[:,0]+=17
        pixels[-1]-=35
        pixels[:,-1]-=25
    if min(w,h)>=8 and c!=8:
        for i in [1,w-3]:
            for j in [1,h-3]:
                pixels[j:j+2,i:i+2]=rgb[18]
                pixels[j,i]=rgb[7] if c!=3 else rgb[19]
    pixels=pixels.clip(0,255).astype('uint8')
    tile=Image.fromarray(np.pad(pixels,((1,1),(1,1),(0,0)),mode='edge'))
    atlas.paste(tile,(x-1,y-1))
    if c in (10,11): glow.paste(tile,(x-1,y-1))
    uv=np.array([(x,y),(x+w,y),(x+w,y+h),(x,y+h)])/512
    tiles[key]=uv,pixels
    return tiles[key]
verts=[]
tris=[]
for p,c,n in faces:
    k=len(verts)
    uv,_=material(p,c)
    verts.extend(pack('>8f',*v,*coord,*n) for v,coord in zip(p,uv))
    tris.extend(pack('>iii?',k,k+i,k+i+1,c in (10,11)) for i in range(1,len(p)-1))
(assets/'models/entity/ship.mesh').write_bytes(pack('>4si',b'CTCM',len(verts))+b''.join(verts)+pack('>i',len(tris))+b''.join(tris))
atlas.save(tex/'entity/ship.png')
glow.save(tex/'entity/ship_emissive.png')
def tile(name):
    im=Image.new('RGB',(16,16),'#121c2a')
    d=ImageDraw.Draw(im)
    def box(a,b,x,y,c): d.rectangle((a,b,x,y),'#'+colors[c])
    box(1,1,14,14,2)
    box(1,2,14,14,1)
    for x in [2,13]:
        for y in [2,13]: box(x,y,x,y,7)
    if name=='dock_plating_edge':
        for x in range(16):
            for y in range(16):
                if min(x,y,15-x,15-y)<2: box(x,y,x,y,7 if (x+y)%8<4 else 0)
    elif name=='ship_dock_side':
        box(1,4,14,11,5)
        for x in range(3,14,3): box(x,5,x,10,0)
    elif name.startswith('ship'):
        box(2,3,13,10,0)
        c=10 if name.endswith('on') else 6
        for i in range(4): box(7-i,4+i,8+i,4+i,c)
        for i in [3,7,11]: box(i,12,i+1,12,c)
    else:
        box(4,4,11,11,0)
        box(5,5,10,10,1)
        box(6,7,9,8,2)
    im.save(tex/f'block/{name}.png')
for name in ['dock_plating_base','dock_plating_edge','ship_dock_side','ship_dock_top','ship_dock_top_on']: tile(name)

# Orthographic rasterizer for the inventory sprite and build illustration.
def render(size,scale,view,deck):
    v=np.array(view,float)
    v/=np.linalg.norm(v)
    right=np.cross([0,1,0],v)
    right/=np.linalg.norm(right)
    mat=np.array([right,np.cross(right,v),v]).T
    img=np.zeros((size,size,4),np.uint8)
    depth=np.full((size,size),-1e6)
    def draw(p,n,col,texture=None):
        if n@v<=0: return
        q=(p-[0,3 if deck else 7,0])@mat*scale+np.array([size/2,size/2,0])
        for i in range(1,len(q)-1):
            a,b,c=q[[0,i,i+1]]
            x,y=np.maximum(0,np.floor(np.minimum(np.minimum(a,b),c)[:2]).astype(int))
            X,Y=np.minimum(size,np.ceil(np.maximum(np.maximum(a,b),c)[:2]).astype(int)+1)
            if X<=x or Y<=y: continue
            r,t=b-a,c-a
            det=r[0]*t[1]-t[0]*r[1]
            if abs(det)<1e-7: continue
            dy,dx=np.ogrid[y:Y,x:X]
            dx,dy=dx-a[0],dy-a[1]
            u,w=(dx*t[1]-dy*t[0])/det,(dy*r[0]-dx*r[1])/det
            z=a[2]+r[2]*u+t[2]*w
            buf=depth[y:Y,x:X]
            mask=(u>=-1e-7)&(w>=-1e-7)&(u+w<=1.000001)&(z>buf)
            buf[mask]=z[mask]
            out=img[y:Y,x:X]
            if texture is not None:
                st=np.array([[0,0],[1,0],[1,1],[0,1]])
                dims=np.array(texture.shape[1::-1])
                s,t=np.clip(((u[mask,None]*st[i]+w[mask,None]*st[i+1])*dims).astype(int),0,dims-1).T
                col=texture[t,s]
            out[mask,:3]=np.clip(col*(.76+n@[-.25,.28,.12]),0,255)
            out[mask,3]=255
    if deck:
        img[:]=[22,32,47,255]
        def tiledata(name): return np.array(Image.open(tex/f'block/{name}.png'))
        base,edge,top,side=map(tiledata,['dock_plating_base','dock_plating_edge','ship_dock_top_on','ship_dock_side'])
        blocks={(x,0,z) for x in range(-4,5) for z in range(-4,5) if abs(x)+abs(z)<=6}
        blocks.update((x,1,z) for x in (-3,3) for z in (-3,3))
        assert len(blocks)==73
        for x,y,z in blocks|{(0,0,5)}:
            tile=base.copy()
            for j,(a,b) in enumerate([(0,-1),(1,0),(0,1),(-1,0)]):
                if (x+a,y,z+b) not in blocks: np.rot90(tile,j)[:2]=edge[:2]
            for n,ax,ay in [([0,1,0],[1,0,0],[0,0,1]),([1,0,0],[0,0,1],[0,-1,0]),([0,0,1],[1,0,0],[0,-1,0])]:
                p=np.array([x,y-.5,z])+np.array(n)*.5
                q=np.array([p+(np.array(ax)*a+np.array(ay)*b)*.5 for a,b in [(-1,-1),(1,-1),(1,1),(-1,1)]])
                draw(q*6.25,np.array(n),None,(top if n[1] else side) if z==5 else (tile if n[1] else base))
    for p,c,n in faces: draw(p,n,rgb[c],material(p,c)[1])
    return Image.fromarray(img)
render(512,10,[.65,.8,1],False).resize((32,32),Image.Resampling.LANCZOS).save(tex/'item/ship.png')
render(1600,18,[.78,.86,1],True).resize((800,800),Image.Resampling.LANCZOS).save('kestrel.png')
