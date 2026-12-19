"""Generate shipyard resources only. Run from the mod root with Pillow installed."""
from pathlib import Path
import json
from PIL import Image, ImageDraw

root = Path('src/main/resources')
a = root / 'assets/ctcships'
data = root / 'data/ctcships'


def write(p, value):
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(value, ensure_ascii=False, indent=2)+'\n', 'utf8')


def recipe(id, pattern, key, count=1):
    write(data/f'recipe/{id}.json', dict(type='minecraft:crafting_shaped', category='misc', pattern=pattern,
          key={k: {'tag' if v.startswith('#') else 'item': v.lstrip('#')} for k,v in key.items()},
          result={'id':'ctcships:'+id, 'count':count}))


def tile(name):
    img = Image.new('RGB',(16,16),'#162126')
    d = ImageDraw.Draw(img)
    d.rectangle((1,1,14,14),'#4c5d65','#77878a')
    d.rectangle((2,2,13,13),'#24343c','#15242b')
    if name == 'yard_frame':
        for x, end in ((2,13),(13,2)):
            d.line((x,2,end,13),'#151c22',4)
            d.line((x,2,end,13),'#ad592e',3)
            d.line((x,2,end,13),'#efac57')
        d.rectangle((6,6,9,9),'#bc7e46','#433634')
    elif name == 'shipyard_top':
        d.rectangle((3,3,12,12),'#134566','#d49249')
        for y in range(4,12,3):
            d.line((4,y,11,y),'#1d6480')
        d.polygon([(7,3),(11,8),(9,8),(9,11),(6,11),(6,8),(4,8)],'#b0ffff')
    else:
        d.rectangle((2,4,13,9),'#16262c','#d38042')
        for i in range(4):
            d.rectangle((4+i*2,6,4+i*2,7),'#7dfff6' if i<3 else '#50808a')
        d.line((4,11,11,11),'#e7b163')
    for x in (1,14):
        for y in (1,14):
            d.point((x,y),'#ffe198')
    img.save(a/f'textures/block/{name}.png')


for n in ('shipyard_top','shipyard_side','yard_frame'):
    tile(n)
for n in ('shipyard','yard_frame'):
    block='ctcships:block/'+n
    states={'':{'model':block}} if n=='yard_frame' else {
        'facing='+side:{'model':block,'y':i*90} for i,side in enumerate(('north','east','south','west'))}
    write(a/f'blockstates/{n}.json',{'variants':states})
    write(a/f'models/item/{n}.json',{'parent':block})
    write(data/f'loot_table/blocks/{n}.json',{'type':'minecraft:block','pools':[{'rolls':1,
        'entries':[{'type':'minecraft:item','name':'ctcships:'+n}],
        'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
write(a/'models/block/yard_frame.json',{'parent':'minecraft:block/cube_all','textures':{'all':'ctcships:block/yard_frame'}})
write(a/'models/block/shipyard.json',{'parent':'minecraft:block/cube_bottom_top','textures':
      {'side':'ctcships:block/shipyard_side','top':'ctcships:block/shipyard_top','bottom':'ctcships:block/yard_frame'}})
pick=root/'data/minecraft/tags/block/mineable/pickaxe.json'
tag=json.loads(pick.read_text('utf8'))
for n in ['ctcships:shipyard','ctcships:yard_frame']:
    if n not in tag['values']: tag['values'].append(n)
write(pick,tag)
recipe('yard_frame',['S S',' C ','S S'],{'S':'#ad_astra:steel_plates','C':'minecraft:copper_ingot'},8)
recipe('shipyard',['FCF','RBR','PPP'],{'F':'ctcships:yard_frame','C':'minecraft:comparator',
       'R':'minecraft:redstone','B':'minecraft:crafting_table','P':'ctcships:dock_plating'})
for model,material,accent in [('ship','copper_ingot','#ef9b51'),('kingfisher','oxidized_copper','#60edc7'),('ironwhale','barrel','#e4bd82')]:
    name=model+'_blueprint'
    page=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(page)
    d.rectangle((2,2,28,29),'#18538a','#0a233d')
    for i in range(5,28,4):
        d.line((i,3,i,27),'#2669a3')
        d.line((3,i,27,i),'#2669a3')
    for y in (1,27):
        d.rectangle((1,y,30,y+3),'#e1b77d','#704629')
        d.line((3,y+1,28,y+1),'#fff3c4')
    sizes={'ship':[1,2,3,8,8,6,10,11,5],'kingfisher':[3,4,4,4,5,6,8,10,12],'ironwhale':[5,7,11,10,7,7,10,11,7]}
    for i,w in enumerate(sizes[model]):
        d.rectangle((15-w,7+i*2,15+w,8+i*2),'#defcff' if i%3 else accent)
    d.rectangle((14,12,16,20),'#216392')
    page.save(a/f'textures/item/{name}.png')
    write(a/f'models/item/{name}.json',{'parent':'minecraft:item/generated','textures':{'layer0':'ctcships:item/'+name}})
    recipe(name,[' P ','BMB',' P '],{'P':'minecraft:paper','B':'minecraft:blue_dye','M':'minecraft:'+material})
