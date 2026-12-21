"""Generate the ship part items (textures, models, recipes, lang entries). Run from the mod root with Pillow installed.

The parts are crafted at a crafting table and assembled in the shipyard (BlueprintItem). The recipes use vanilla
items only, so a pack can retune them without touching another mod.
"""
from pathlib import Path
import json
from PIL import Image, ImageDraw

root = Path('src/main/resources')
assets = root / 'assets/ctcships'
data = root / 'data/ctcships'

DARK, STEEL, LIGHT, EDGE = '#1b262c', '#5f7078', '#9fb0b4', '#2c3a41'
COPPER, COPPER_LIGHT, CYAN, GLASS = '#c06a35', '#efac57', '#7dfff6', '#6fc7e8'


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + '\n', 'utf8')


def recipe(name, pattern, key, count=1):
    write(data / f'recipe/{name}.json', dict(
        type='minecraft:crafting_shaped', category='misc', pattern=pattern,
        key={k: {'item': v} for k, v in key.items()}, result={'id': 'ctcships:' + name, 'count': count}))


def hull_panel(d):
    d.rectangle((1, 3, 14, 12), STEEL, EDGE)
    d.line((2, 4, 13, 4), LIGHT)
    d.line((7, 4, 7, 11), EDGE)
    d.line((2, 8, 13, 8), EDGE)
    for p in ((3, 6), (11, 6), (3, 10), (11, 10)):
        d.point(p, COPPER_LIGHT)


def wing(d):
    d.polygon([(1, 13), (13, 2), (14, 3), (14, 6), (6, 13)], STEEL, EDGE)
    d.line((3, 12, 13, 3), LIGHT)
    d.line((6, 12, 13, 6), COPPER)
    d.point((13, 4), CYAN)


def cockpit(d):
    d.polygon([(2, 12), (2, 8), (6, 3), (10, 3), (13, 8), (13, 12)], STEEL, EDGE)
    d.polygon([(4, 8), (7, 4), (9, 4), (11, 8)], GLASS, DARK)
    d.line((5, 7, 7, 5), '#d8f6ff')
    d.rectangle((2, 10, 13, 12), DARK, EDGE)
    d.line((4, 11, 11, 11), COPPER_LIGHT)


def engine(d):
    d.rectangle((4, 1, 11, 9), STEEL, EDGE)
    d.line((5, 2, 5, 8), LIGHT)
    d.rectangle((3, 4, 12, 5), COPPER, '#6b3a20')
    d.polygon([(4, 10), (11, 10), (13, 14), (2, 14)], DARK, EDGE)
    d.rectangle((5, 12, 10, 13), CYAN)


def landing_gear(d):
    d.rectangle((6, 1, 9, 3), STEEL, EDGE)
    d.line((7, 4, 4, 11), LIGHT, 2)
    d.line((8, 4, 11, 11), LIGHT, 2)
    d.rectangle((1, 12, 6, 14), DARK, EDGE)
    d.rectangle((9, 12, 14, 14), DARK, EDGE)
    d.point((7, 7), COPPER_LIGHT)
    d.point((8, 7), COPPER_LIGHT)


def avionics(d):
    d.rectangle((2, 3, 13, 12), DARK, EDGE)
    d.rectangle((3, 4, 9, 9), '#134566', '#1d6480')
    d.line((4, 8, 6, 6), CYAN)
    d.line((6, 6, 8, 7), CYAN)
    for y, colour in ((4, '#7dff8a'), (6, COPPER_LIGHT), (8, '#ff6b5a')):
        d.rectangle((11, y, 12, y), colour)
    d.line((3, 11, 12, 11), COPPER)
    d.line((7, 1, 7, 2), LIGHT)


# name -> (English, Chinese, painter)
PARTS = {
    'ship_cockpit': ('Ship Cockpit', '飞船驾驶舱', cockpit),
    'ship_wing': ('Ship Wing', '飞船机翼', wing),
    'ship_landing_gear': ('Ship Landing Gear', '飞船起落架', landing_gear),
    'ship_engine': ('Ship Engine', '飞船引擎', engine),
    'ship_avionics': ('Ship Avionics', '飞船航电系统', avionics),
    'ship_hull_panel': ('Ship Hull Panel', '飞船船体板', hull_panel),
}

for name, (_, _, paint) in PARTS.items():
    image = Image.new('RGBA', (16, 16))
    paint(ImageDraw.Draw(image))
    image.save(assets / f'textures/item/{name}.png')
    write(assets / f'models/item/{name}.json',
          {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'ctcships:item/' + name}})

P = 'ctcships:ship_hull_panel'
recipe('ship_hull_panel', ['III', 'CCC', 'III'], {'I': 'minecraft:iron_ingot', 'C': 'minecraft:copper_ingot'}, 4)
recipe('ship_wing', ['PP ', 'IPP'], {'P': P, 'I': 'minecraft:iron_ingot'})
recipe('ship_cockpit', ['GGG', 'GRG', 'PPP'], {'G': 'minecraft:glass', 'R': 'minecraft:redstone', 'P': P})
recipe('ship_engine', ['PIP', 'RFR', 'P P'],
       {'P': P, 'I': 'minecraft:iron_ingot', 'R': 'minecraft:redstone', 'F': 'minecraft:blast_furnace'})
recipe('ship_landing_gear', ['PPP', 'I I', 'I I'], {'P': P, 'I': 'minecraft:iron_ingot'})
recipe('ship_avionics', ['GRG', 'RCR', 'PPP'],
       {'G': 'minecraft:gold_ingot', 'R': 'minecraft:redstone', 'C': 'minecraft:compass', 'P': P})

for code, index in (('en_us', 0), ('zh_cn', 1)):
    path = assets / f'lang/{code}.json'
    lang = json.loads(path.read_text('utf8'))
    for name, names in PARTS.items():
        lang['item.ctcships.' + name] = names[index]
    path.write_text(json.dumps(lang, ensure_ascii=False, indent=2) + '\n', 'utf8')
