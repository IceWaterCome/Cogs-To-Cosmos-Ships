"""Writes the Ponder schematics and the Ponder lang entries (en_us, zh_cn).

Run from the mod's root: python tools/make_ponder.py

The scenes themselves are in client/ShipsPonder.java. The English texts are written there too, in the same
order; this script fails if one of them is missing from that file.
"""
import gzip
import json
import os
import struct

ID = 'ctcships'
ASSETS = f'src/main/resources/assets/{ID}'
JAVA = 'src/main/java/com/cogstocosmos/ships/client/ShipsPonder.java'


# ---- NBT (structure template format) ----
def nbt_str(text):
    data = text.encode()
    return struct.pack('>H', len(data)) + data


def tag(type_id, name, payload):
    return bytes([type_id]) + nbt_str(name) + payload


def t_int(name, value):
    return tag(3, name, struct.pack('>i', value))


def t_str(name, value):
    return tag(8, name, nbt_str(value))


def t_comp(name, body):
    return tag(10, name, body + b'\0')


def t_list(name, type_id, items):
    return tag(9, name, bytes([type_id]) + struct.pack('>i', len(items)) + b''.join(items))


def ints(values):
    return [struct.pack('>i', v) for v in values]


def write_schematic(name, size, blocks):
    """blocks: {(x, y, z): (block id, {property: value})}"""
    palette = []
    block_tags = []
    for pos, state in sorted(blocks.items()):
        key = (state[0], tuple(sorted(state[1].items())))
        if key not in palette:
            palette.append(key)
        block_tags.append(t_list('pos', 3, ints(pos)) + t_int('state', palette.index(key)) + b'\0')
    palette_tags = [
        t_str('Name', block) + (t_comp('Properties', b''.join(t_str(k, v) for k, v in props)) if props else b'')
        + b'\0' for block, props in palette]
    root = t_comp('', t_int('DataVersion', 3955) + t_list('size', 3, ints(size))
                  + t_list('palette', 10, palette_tags) + t_list('blocks', 10, block_tags)
                  + t_list('entities', 0, []))
    path = f'{ASSETS}/ponder/{name}.nbt'
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        f.write(gzip.compress(root, mtime=0))


def base_plate(size):
    return {(x, 0, z): ('minecraft:white_concrete' if (x + z) % 2 == 0 else 'minecraft:snow_block', {})
            for x in range(size) for z in range(size)}


SIDES = {'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0),
         'up': (0, 1, 0), 'down': (0, -1, 0)}


def schematics():
    # The dock (layout shared with ShipsPonder.java): an 11x11 plate, the console at (5, 1, 0) facing south,
    # the pad's centre at (5, 1, 5), the four posts on top of the pad at (5 +/- 3, 2, 5 +/- 3)
    plating = set()
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            if abs(dx) + abs(dz) <= 6:
                plating.add((5 + dx, 1, 5 + dz))
            if abs(dx) == 3 and abs(dz) == 3:
                plating.add((5 + dx, 2, 5 + dz))
    blocks = base_plate(11)
    for pos in plating:
        blocks[pos] = (f'{ID}:dock_plating', {
            side: str((pos[0] + d[0], pos[1] + d[1], pos[2] + d[2]) in plating).lower()
            for side, d in SIDES.items()})
    blocks[(5, 1, 0)] = (f'{ID}:ship_dock', {'facing': 'south', 'formed': 'false'})
    write_schematic('ship_dock', (11, 3, 11), blocks)

    blocks = base_plate(11)
    blocks[(5, 1, 0)] = (f'{ID}:shipyard', {'facing': 'south'})
    for x in range(1, 10):
        for z in range(1, 10):
            blocks[(x, 1, z)] = (f'{ID}:dock_plating', {
                side: str(1 <= x + dx <= 9 and 1 <= z + dz <= 9 and not dy).lower()
                for side, (dx, dy, dz) in SIDES.items()})
    for z in (2, 8):
        for x in (1, 9):
            blocks[(x, 2, z)] = ('minecraft:copper_block', {})
            for y in range(3, 6):
                blocks[(x, y, z)] = (f'{ID}:yard_frame', {})
        for x in range(1, 10):
            blocks[(x, 6, z)] = ('minecraft:glowstone' if x == 5 else f'{ID}:yard_frame', {})
    for x in (1, 9):
        for z in range(3, 8):
            blocks[(x, 6, z)] = (f'{ID}:yard_frame', {})
    write_schematic('shipyard', (11, 7, 11), blocks)

    # A bare plate for the ship itself
    write_schematic('ship', (9, 1, 9), base_plate(9))


# ---- texts: scene id -> (title, lines), each (English, Chinese) ----
SCENES = {
    'shipyard': (('Build a Shipyard', '搭建造船厂'), [
        ('Face into the yard when placing the console. Lay a full 9 by 9 deck of Dock Plating level with it.', '放置造船厂控制台时面朝厂内。同层铺满 9×9 船坞甲板，第一排中央紧贴控制台。'),
        ('At both ends of rows 2 and 8, place a copper block and stack three Gantry Frames on it.', '在第 2 排和第 8 排的两端各放 1 个铜块，每个铜块上叠 3 个龙门框架。'),
        ('At height 5, bridge both pairs with frames and a glowstone in the middle of each beam.', '甲板上方第 5 层，分别架起两道框架横梁，每道横梁正中用 1 块荧石。'),
        ('Join the beams with five frames per side. Keep the central seven lanes clear for assembly.', '两侧各用 5 个框架连接两道横梁。中间 7 列甲板上方保留 4 格净空。'),
        ('Insert a reusable blueprint, supply all six part types and press Build. Watch the gantry for 20 seconds.', '放入可重复使用的蓝图和六种部件，点击组装。龙门会在 20 秒内完成吊装。'),
        ('Collect the finished ship at the console. A damaged structure pauses construction until repaired.', '在控制台取走飞船。结构损坏时会暂停，修复后自动继续。'),
    ]),
    'ship': (('Flying the ship', '驾驶飞船'), [
        ('Place the ship on the ground. It belongs to the player who places it first',
         '把飞船放在地面上。第一个放下它的玩家就是它的主人'),
        ('Right-click it to board. Sneak and right-click to open its cargo and its fuel tank',
         '右键登上飞船。潜行右键打开货舱和燃料箱'),
        ('On high-gravity planets, install the Anti-Gravity Engine at a dock, refuel and press the toggle key (default G)',
         '在高重力星球上，先在船坞装上反重力引擎，加油后按反重力键（默认 G）开启。'),
        ('The mouse steers and the roll keys roll. Forward speeds up, back brakes. Let go and it hovers',
         '鼠标控制方向，翻滚键控制翻滚。前进键加速，后退键刹车。松开按键飞船会悬停'),
        ('Hold the descend key to sink straight down. The leave key gets you out',
         '按住下降键垂直下降。按离开键下船'),
        ('Anti-gravity consumes fuel while active. Launching to space also costs fuel and requires a Launch Thruster.',
         '开启反重力会持续耗油。发射进入太空也要消耗燃料，并需要发射推进器。'),
        ('Sneak and attack an empty ship to pick it up. It keeps its cargo, fuel, upgrades and owner',
         '潜行攻击空飞船可以收起它。货物、燃料、升级和主人都会保留'),
    ]),
    'ship_dock': (('Building a Ship Dock', '搭建船坞'), [
        ('A Ship Dock starts with a Ship Dock Console. The pad goes on the side you face when you place it',
         '船坞从船坞控制台开始。停机坪铺在放置控制台时你面朝的那一侧'),
        ('Lay Dock Plating on the console\'s level: a 9x9 pad with clipped corners. Its rows are 5, 7, 9, 9, 9, 9, 9, 7 and 5 plates long',
         '在控制台同一高度铺船坞甲板：一个切角的 9x9 停机坪，每排依次为 5、7、9、9、9、9、9、7、5 格'),
        ('The middle of the pad\'s first row touches the console',
         '停机坪第一排的正中间紧贴控制台'),
        ('Four spots take a second plate on top: three blocks out from the centre along both directions',
         '有四处要在上面再叠一块甲板：从中心沿两个方向各走三格的位置'),
        ('With all 73 plates in place the console lights up. Now ships can be flown here and upgraded here',
         '73 块甲板全部铺好后，控制台会亮起。之后飞船就能飞到这里并在这里升级'),
        ('The dock belongs to the player who placed the console. It is private until the owner makes it public in the console\'s screen',
         '船坞属于放下控制台的玩家。默认是私人的，主人可以在控制台界面里改成公开'),
    ]),
    'ship_upgrades': (('Installing ship upgrades', '安装飞船升级'), [
        ('Land the ship on the pad of a finished dock, or hover just above it',
         '把飞船停在已完成的船坞停机坪上，或悬停在它正上方'),
        ('Right-click the console. Drag an upgrade to the highlighted mount on the ship. Hold Space to inspect.',
         '右键控制台，把升级模块拖到船体上高亮的安装位。按住空格可旋转查看飞船。'),
        ('Toggle anti-gravity in flight (default G). It burns fuel and allows flight in strong gravity.',
         '驾驶时按反重力键（默认 G）开关引擎。开启后消耗燃料，可在高重力环境飞行。'),
        ('A Launch Thruster is needed to launch into space. Its tier decides which planets the ship can reach',
         '发射进入太空需要发射推进器。它的等级决定飞船能到达哪些星球'),
        ('With Life Support the people aboard need no space suit',
         '装上生命维持系统后，船上的人不需要穿宇航服'),
        ('The Navigation System gives the ship three slots for Coordinate Cards',
         '定位系统给飞船三个坐标信息卡槽位'),
        ('Taking an item back out removes the upgrade. Upgrades stay in the ship when it is picked up',
         '把物品取出就会拆下升级。收起飞船时升级会保留在飞船里'),
        ('Four tank tiers add 50% capacity per tier. Reduce fuel to base capacity before removal.',
         '四级燃料仓每级增加 50% 基础容量。先将燃料消耗至基础容量以内再拆卸。'),
        ('Efficiency tiers reduce launch and anti-gravity fuel use by 10% per tier.',
         '燃料效率升级每级降低 10% 的发射与反重力油耗。'),
    ]),
    'ship_navigation': (('Flying to docks on autopilot', '自动飞往船坞'), [
        ('Use a Coordinate Card near a dock to save that dock on the card',
         '在船坞附近使用坐标信息卡，把这个船坞保存到卡上'),
        ('A ship with a Navigation System takes up to three cards in its screen',
         '装有定位系统的飞船，可以在飞船界面里插入最多三张卡'),
        ('Aboard, the dock list key shows the docks close by and the docks on the cards. Choose one and the autopilot flies there',
         '在船上按船坞列表键，会列出附近的船坞和卡上的船坞。选中一个，自动驾驶就会飞过去'),
        ('To a dock close by it flies straight: up, across, and down onto the pad',
         '目标在附近时直接飞过去：升空、平飞、降落到停机坪上'),
        ('To a dock far away or on another planet it goes through space. That takes a Launch Thruster and launch fuel',
         '目标很远或在别的星球时会经过太空。这需要发射推进器和发射燃料'),
        ('Forward, back or the descend key hand the controls back to you. So does anything in the autopilot\'s way',
         '按前进、后退或下降键可以随时接管。路上有遮挡时自动驾驶也会交还控制'),
        ('Private docks are listed only for their owner',
         '私人船坞只有主人能在列表里看到'),
    ]),
}
TAG = ('ships', ('Spaceships', '飞船'),
       ('The ship, its dock and its upgrades', '飞船、船坞和飞船升级'))


def lang():
    java = open(JAVA, encoding='utf-8').read()
    en, zh = {}, {}
    for scene, (title, lines) in SCENES.items():
        prefix = f'{ID}.ponder.{scene}'
        en[f'{prefix}.header'], zh[f'{prefix}.header'] = title
        for number, line in enumerate((title, *lines)):
            literal = '"' + line[0].replace('\\', '\\\\').replace('"', '\\"') + '"'
            assert literal in java, f'{scene}: not in ShipsPonder.java: {line[0]}'
            if number > 0:
                en[f'{prefix}.text_{number}'], zh[f'{prefix}.text_{number}'] = line
    name, title, description = TAG
    en[f'{ID}.ponder.tag.{name}'], zh[f'{ID}.ponder.tag.{name}'] = title
    en[f'{ID}.ponder.tag.{name}.description'], zh[f'{ID}.ponder.tag.{name}.description'] = description
    for file, values in (('en_us', en), ('zh_cn', zh)):
        path = f'{ASSETS}/lang/{file}.json'
        merged = {k: v for k, v in json.load(open(path, encoding='utf-8')).items()
                  if not k.startswith(f'{ID}.ponder.')}
        merged.update(values)
        with open(path, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(merged, f, ensure_ascii=False, indent=2)
            f.write('\n')


if __name__ == '__main__':
    schematics()
    lang()
