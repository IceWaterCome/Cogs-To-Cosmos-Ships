"""CTC ship fleet. Run from mod root with Python, Pillow and numpy."""
import numpy as np
from PIL import Image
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

def kestrel():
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

# Orthographic rasterizer for the inventory sprite and build illustration.
def render(size,scale,view,deck,material):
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
        def tiledata(name): return np.array(Image.open(tex/f'block/{name}.png').convert('RGB'))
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

def export(name,preview):
    atlas=Image.new('RGB',(512,512))
    glow=Image.new('RGBA',atlas.size)
    tiles={}
    left=top=row=0
    rng=np.random.default_rng(32)
    def material(p,c):
        nonlocal left,top,row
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
    (assets/f'models/entity/{name}.mesh').write_bytes(pack('>4si',b'CTCM',len(verts))+b''.join(verts)+pack('>i',len(tris))+b''.join(tris))
    atlas.save(tex/f'entity/{name}.png')
    glow.save(tex/f'entity/{name}_emissive.png')
    render(512,10,[.65,.8,1],False,material).resize((32,32),Image.Resampling.LANCZOS).save(tex/f'item/{name}.png')
    render(1600,18,[.78,.86,1],True,material).resize((800,800),Image.Resampling.LANCZOS).save(preview+'.png')

def gear(x,y,z,side):
    for i in range(8):
        a=i*np.pi/4
        box(x,y+2.5*np.cos(a),z+2.5*np.sin(a),.8,1.4,1.4,15)
    box(x,y,z,.75,4,4,15)
    box(x+side*.45,y,z,.4,2.6,2.6,13)
    box(x+side*.8,y,z,.5,1.4,1.4,2)

def kingfisher():
    # Narrow glass racer with two long forward skids and swept feather panels.
    box(0,5,-4,9,5,31,1)
    box(0,8,-7,8,3,22,16)
    box(0,6,10,6,4,9,16)
    box(0,6,15,4,3,2,15)
    box(0,6,16.2,3,1,.5,10)
    for z,w,h in [(-5,7,5),(0,7,4),(5,6,3),(10,4,1.5)]:
        box(0,8+h/2,z,w,h,5,8)
        box(0,8.2+h,z,.7,.5,5,7)
        box(0,8+h/2,z-2.45,w+.35,h+.45,.45,15)
    for z,w,c in [(-19,8,17),(-21,7,15),(-23,8,1),(-24.2,6,10),(-24.6,4,11)]:
        box(0,6,z,w,w,2 if z>-24 else .45,c)
    for i in range(4):
        box(0,10+i*1.6,-14-i,1.5,1.6,9-2*i,16 if i!=2 else 7)
    for sign in [-1,1]:
        def part(x,*args): box(x*sign,*args)
        part(4.65,6,-2,1.7,3.75,30,15)
        part(6,6,5,2.95,4,29,16)
        part(6,6,21,2.5,3,5,3)
        part(6,6,24,2,2,2,17)
        part(6,6,25.1,1.5,1,.3,10)
        part(6,8.3,7,1,.8,24,7)
        part(7.5,6,12,.6,1,9,10)
        for i in range(6):
            x=7+2*i
            z=-2-2.6*i
            part(x,6.7+i*.35,z,2,2,19-i,16)
            part(x,6.7+i*.35,z+(19-i)/2,2,2.15,1.4,7)
            part(x,6.7+i*.35,z-(19-i)/2,2,1.9,2,3)
            part(x,7.8+i*.35,z+2,2,.3,2,3)
        part(17,10,-17,1.5,4,8,16)
        part(17,12,-17,1.6,.7,8,15)
        part(17,10,-12.8,1,1,.5,10)
        for z,w,c in [(-7,5,1),(-10,5,16),(-13,5,16),(-16,5,1),(-19,4,2)]:
            part(8,8,z,w,w,3,c)
            part(8,8,z+1.35,w+.4,w+.4,.6,15)
        part(8,8,-20.7,3,3,.5,10)
        part(8,8,-5.2,4,4,.6,0)
        part(8,8,-4.8,2,2,.4,10)
        part(8,11,-11,1.2,1,10,5)
        gear(11*sign,8,-10,sign)
        for z in [-12,12]:
            part(5,2.5,z,1.6,4,2,17)
            part(5,.6,z,2.5,1.2,6,1)

def ironwhale():
    # High bridge, strapped oak freight crates and four vertical lift turbines.
    box(0,4,-1,17,5,38,18)
    box(0,6,-5,19,3,28,5)
    box(0,6,13,16,6,13,15)
    box(0,5,20,14,4,3,1)
    box(0,5,21.8,9,2,.7,17)
    for i in range(-3,4):
        box(i,5,22.2,.5,1.6,.4,2)
    box(0,10,13,15,5,12,8)
    box(0,13,13,17,1.5,14,5)
    box(0,14,12,13,1,10,12)
    box(0,14.8,12,6,.7,5,15)
    for x in [-7.4,-2.5,2.5,7.4]:
        box(x,10.5,19,.8,4,.8,17)
    for side in [-1,1]:
        def part(x,*args): box(x*side,*args)
        for z in [8,13,18]: part(7.6,10.5,z,.7,4,.8,17)
        part(6,6,21.6,2,2,.8,15)
        part(6,6,22.1,1.3,1.3,.4,11)
        for z in [-14,-5]:
            part(4.3,10,z,8,7,8,14)
            for dz in [-3,3]:
                part(4.3,10,z+dz,8.3,7.5,.9,18)
                part(4.3,13.9,z+dz,1.6,.5,1,7)
            for dx in [-3,3]: part(4.3+dx,13.55,z,.7,.3,6,13)
        part(5,10,3,5,6,5,5)
        for y,w,c in [(13,4,17),(14,3,2),(15,4,15),(16,3,0)]:
            part(5,y,3,w,1,w,c)
        part(9,7,-3,2,2,32,15)
        part(9,9,-6,1,1,25,5)
        gear(10*side,6,0,side)
        for z in [-10,10]:
            part(12,5,z,8,5,10,1)
            for y,w,c in [(2,6,10),(3,8,17),(6,9,5),(8,10,15),(9,9,18)]:
                part(13,y,z,w,1.5 if y!=6 else 3,w,c)
            for i in range(8):
                a=i*np.pi/4
                part(13+2.7*np.cos(a),10,z+2.7*np.sin(a),1.6,.65,1.6,2)
            part(13,10,z,3,1.3,3,15)
            part(13,10.8,z,1.6,.5,1.6,7)
            part(7,1.5,z,3,2,3,2)
            part(7,.5,z,4,1,7,0)
        for z,w,c in [(-19,7,5),(-21,6,15),(-23,7,1),(-24.3,5,10)]:
            part(5,6,z,w,w,2 if z>-24 else .7,c)

if __name__=='__main__':
    for name,build in [('ship',kestrel),('kingfisher',kingfisher),('ironwhale',ironwhale)]:
        faces.clear()
        build()
        # Each box has six consecutive faces. Check a level landing at pad centre.
        for i in range(0,len(faces),6):
            points=np.concatenate([p for p,_,_ in faces[i:i+6]])*.16
            lo,hi=points.min(axis=0),points.max(axis=0)
            assert lo[1]>=0 and max(abs(points[:,[0,2]]).flat)<=4.5
            for x in (-3,3):
                for z in (-3,3):
                    assert not (lo[1]<1 and lo[0]<x+.5 and hi[0]>x-.5
                                and lo[2]<z+.5 and hi[2]>z-.5), (name,lo,hi)
        export(name,build.__name__)
