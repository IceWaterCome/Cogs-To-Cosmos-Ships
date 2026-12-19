"""Writes the placeholder textures, models, blockstates, loot tables, tags and recipes of the dock and upgrades.

Usage (from the mod folder):
    python tools/make_placeholder_assets.py

Everything it writes is a plain generated placeholder: replace a texture or recipe by hand and remove it from this
script (or stop running the script) to keep the change.
"""
import json
import os
import random
from PIL import Image, ImageDraw

ASSETS = "src/main/resources/assets/ctcships/"
DATA = "src/main/resources/data/"

STEEL = (118, 124, 132)
DARK = (44, 48, 56)
CYAN = (45, 225, 250)
YELLOW = (236, 190, 60)
TIERS = {1: (150, 156, 166), 2: (226, 132, 58), 3: (150, 92, 176), 4: (214, 70, 78)}  # steel, desh, ostrum, calorite


def write_json(path, value):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(value, f, indent=2)
        f.write("\n")


def noisy(colour, seed, spread=10):
    """A 16x16 tile of one colour with a little noise and a darker rim."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = rnd.randint(-spread, spread)
            rim = 0.75 if x in (0, 15) or y in (0, 15) else 1.0
            img.putpixel((x, y), tuple(max(0, min(255, int((c + d) * rim))) for c in colour) + (255,))
    return img


def rivets(img):
    for p in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel(p, DARK + (255,))
    return img


def save(img, path):
    os.makedirs(os.path.dirname(ASSETS + path), exist_ok=True)
    img.save(ASSETS + path)


def textures():
    # Dock plating: steel plate with a hazard-striped border
    img = rivets(noisy(STEEL, 1))
    d = ImageDraw.Draw(img)
    for i in range(16):
        colour = YELLOW if (i // 2) % 2 == 0 else DARK
        for p in ((i, 0), (i, 15), (0, i), (15, i)):
            img.putpixel(p, colour + (255,))
    save(img, "textures/block/dock_plating.png")

    # Connected plating: a plate without a rim, so neighbours join seamlessly, with a groove every 8 pixels ...
    rnd = random.Random(11)
    base = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            shade = rnd.randint(-8, 8) - (14 if x % 8 == 0 or y % 8 == 0 else 0)
            base.putpixel((x, y), tuple(max(0, min(255, c + shade)) for c in STEEL) + (255,))
    save(base, "textures/block/dock_plating_base.png")
    # ... and the hazard-striped border, drawn only along the sides without a neighbouring plating block
    edge = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if min(x, y, 15 - x, 15 - y) < 2:
                edge.putpixel((x, y), (YELLOW if ((x + y) // 2) % 2 == 0 else DARK) + (255,))
    save(edge, "textures/block/dock_plating_edge.png")

    # Console: dark casing; side with a screen, top with a ring that lights up when the dock is complete
    side = rivets(noisy(DARK, 2, 6))
    d = ImageDraw.Draw(side)
    d.rectangle((3, 4, 12, 9), fill=(16, 40, 52, 255), outline=STEEL + (255,))
    d.line((5, 6, 10, 6), fill=CYAN + (255,))
    d.line((5, 8, 8, 8), fill=YELLOW + (255,))
    d.rectangle((3, 12, 12, 13), fill=STEEL + (255,))
    save(side, "textures/block/ship_dock_side.png")
    for name, ring in (("ship_dock_top", (70, 84, 96)), ("ship_dock_top_on", CYAN)):
        top = rivets(noisy(DARK, 3, 6))
        d = ImageDraw.Draw(top)
        d.rectangle((4, 4, 11, 11), outline=ring + (255,))
        d.rectangle((7, 7, 8, 8), fill=ring + (255,))
        save(top, f"textures/block/{name}.png")

    # Upgrades
    img = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(img)
    d.ellipse((2, 2, 13, 13), fill=DARK + (255,), outline=STEEL + (255,))
    d.ellipse((5, 5, 10, 10), fill=(140, 80, 220, 255), outline=(210, 170, 255, 255))
    for p in ((7, 0), (8, 15), (0, 8), (15, 7)):
        img.putpixel(p, (210, 170, 255, 255))
    save(img, "textures/item/anti_gravity_engine.png")

    for tier, colour in TIERS.items():
        img = Image.new("RGBA", (16, 16))
        d = ImageDraw.Draw(img)
        d.rectangle((5, 1, 10, 8), fill=colour + (255,), outline=DARK + (255,))
        d.polygon(((4, 9), (11, 9), (13, 13), (2, 13)), fill=DARK + (255,), outline=STEEL + (255,))
        d.line((6, 14, 9, 14), fill=CYAN + (255,))
        d.line((7, 15, 8, 15), fill=(200, 250, 255, 255))
        for i in range(tier):  # tier pips
            img.putpixel((6 + i if tier < 4 else 6 + i, 3 + (0 if i < 4 else 2)), (255, 255, 255, 255))
        save(img, f"textures/item/launch_thruster_tier_{tier}.png")

    img = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(img)
    d.rectangle((2, 3, 13, 13), fill=STEEL + (255,), outline=DARK + (255,))
    d.rectangle((4, 5, 11, 9), fill=(16, 40, 52, 255))
    d.line((4, 7, 6, 7, 7, 5, 8, 9, 9, 7, 11, 7), fill=(90, 230, 120, 255))
    d.rectangle((5, 11, 6, 12), fill=CYAN + (255,))
    d.rectangle((9, 11, 10, 12), fill=YELLOW + (255,))
    save(img, "textures/item/life_support.png")

    # Navigation system: a radar screen
    img = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(img)
    d.rectangle((1, 2, 14, 13), fill=STEEL + (255,), outline=DARK + (255,))
    d.ellipse((3, 3, 12, 12), fill=(12, 44, 30, 255), outline=(60, 200, 110, 255))
    d.line((7, 7, 11, 4), fill=(120, 255, 160, 255))
    img.putpixel((5, 9), YELLOW + (255,))
    img.putpixel((9, 10), CYAN + (255,))
    save(img, "textures/item/navigation_system.png")

    # Coordinate card
    img = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(img)
    d.rectangle((2, 4, 13, 12), fill=(28, 70, 120, 255), outline=(150, 200, 240, 255))
    d.line((4, 6, 8, 6), fill=CYAN + (255,))
    d.line((4, 8, 11, 8), fill=(150, 200, 240, 255))
    d.rectangle((10, 10, 11, 10), fill=YELLOW + (255,))
    save(img, "textures/item/coordinate_card.png")


def models():
    # Connected textures with plain models: the plate, plus one border piece per side that is not connected.
    # The border piece (made for north, turned for the other sides) is a strip on the four faces around that side,
    # a hair outside the cube so it does not fight with the plate.
    rotations = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270},
                 "down": {"x": 90}}
    write_json(ASSETS + "blockstates/dock_plating.json", {"multipart": [
        {"apply": {"model": "ctcships:block/dock_plating_base"}}] + [
        {"when": {side: "false"}, "apply": dict(model="ctcships:block/dock_plating_edge", **rotation)}
        for side, rotation in rotations.items()]})
    write_json(ASSETS + "models/block/dock_plating_base.json",
               {"parent": "minecraft:block/cube_all", "textures": {"all": "ctcships:block/dock_plating_base"}})
    write_json(ASSETS + "models/block/dock_plating_edge.json", {
        "textures": {"edge": "ctcships:block/dock_plating_edge", "particle": "ctcships:block/dock_plating_base"},
        "elements": [{"from": [-0.02, -0.02, 0], "to": [16.02, 16.02, 2], "faces": {
            "up": {"uv": [0, 0, 16, 2], "texture": "#edge", "cullface": "up"},
            "down": {"uv": [0, 14, 16, 16], "texture": "#edge", "cullface": "down"},
            "east": {"uv": [14, 0, 16, 16], "texture": "#edge", "cullface": "east"},
            "west": {"uv": [0, 0, 2, 16], "texture": "#edge", "cullface": "west"}}}]})
    write_json(ASSETS + "models/block/dock_plating.json",
               {"parent": "minecraft:block/cube_all", "textures": {"all": "ctcships:block/dock_plating"}})
    write_json(ASSETS + "blockstates/ship_dock.json", {"variants": {
        "formed=false": {"model": "ctcships:block/ship_dock"},
        "formed=true": {"model": "ctcships:block/ship_dock_on"}}})
    for name, top in (("ship_dock", "ship_dock_top"), ("ship_dock_on", "ship_dock_top_on")):
        write_json(ASSETS + f"models/block/{name}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
            "top": f"ctcships:block/{top}", "bottom": "ctcships:block/ship_dock_top",
            "side": "ctcships:block/ship_dock_side"}})
    for block in ("dock_plating", "ship_dock"):
        write_json(ASSETS + f"models/item/{block}.json", {"parent": f"ctcships:block/{block}"})
    items = ["anti_gravity_engine", "life_support", "navigation_system", "coordinate_card"] + [f"launch_thruster_tier_{t}" for t in TIERS]
    for item in items:
        write_json(ASSETS + f"models/item/{item}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"ctcships:item/{item}"}})


def data():
    for block in ("dock_plating", "ship_dock"):
        write_json(DATA + f"ctcships/loot_table/blocks/{block}.json", {
            "type": "minecraft:block",
            "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"ctcships:{block}"}],
                       "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json(DATA + "minecraft/tags/block/mineable/pickaxe.json",
               {"replace": False, "values": ["ctcships:dock_plating", "ctcships:ship_dock"]})

    def shaped(name, pattern, key, count=1):
        write_json(DATA + f"ctcships/recipe/{name}.json", {
            "type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
            "key": {k: ({"tag": v[1:]} if v.startswith("#") else {"item": v}) for k, v in key.items()},
            "result": {"id": f"ctcships:{name}", "count": count}})

    shaped("dock_plating", ["###", "#I#", "###"], {"#": "#ad_astra:steel_plates", "I": "minecraft:iron_ingot"}, 8)
    shaped("ship_dock", ["#R#", "#L#", "###"],
           {"#": "#ad_astra:steel_plates", "R": "minecraft:redstone", "L": "ad_astra:launch_pad"})
    shaped("ship", [" N ", "FGF", "ETE"], {"N": "ad_astra:rocket_nose_cone", "F": "ad_astra:rocket_fin",
                                          "G": "minecraft:glass", "E": "ad_astra:steel_engine", "T": "ad_astra:steel_tank"})
    shaped("anti_gravity_engine", ["DYD", "YEY", "DYD"],
           {"D": "#ad_astra:desh_plates", "Y": "minecraft:ender_eye", "E": "ad_astra:desh_engine"})
    shaped("life_support", ["#O#", "GDG", "#F#"], {"#": "#ad_astra:steel_plates", "O": "ad_astra:oxygen_gear",
                                                  "G": "ad_astra:gas_tank", "D": "ad_astra:oxygen_distributor",
                                                  "F": "ad_astra:fan"})
    shaped("navigation_system", ["#C#", "RER", "#G#"], {"#": "#ad_astra:steel_plates", "C": "minecraft:compass",
                                                       "R": "minecraft:redstone", "E": "minecraft:ender_pearl",
                                                       "G": "minecraft:glass_pane"})
    shaped("coordinate_card", ["PRP", " # "], {"P": "minecraft:paper", "R": "minecraft:redstone",
                                              "#": "#ad_astra:steel_plates"})
    for tier, metal in ((1, "steel"), (2, "desh"), (3, "ostrum"), (4, "calorite")):
        shaped(f"launch_thruster_tier_{tier}", ["#T#", "#E#", "F F"],
               {"#": f"#ad_astra:{metal}_plates", "T": f"ad_astra:{metal}_tank", "E": f"ad_astra:{metal}_engine",
                "F": "ad_astra:rocket_fin"})


def lang():
    en = {
        "block.ctcships.ship_dock": "Ship Dock Console",
        "block.ctcships.dock_plating": "Dock Plating",
        "item.ctcships.anti_gravity_engine": "Anti-Gravity Engine",
        "item.ctcships.life_support": "Life Support System",
        "tooltip.ctcships.upgrade.anti_gravity_engine": "Toggle in flight. Burns 10 mB/s before efficiency upgrades.",
        "tooltip.ctcships.upgrade.launch_thruster": "Ship upgrade: launch to tier %s planets",
        "tooltip.ctcships.upgrade.life_support": "Ship upgrade: air and shelter for the pilot",
        "tooltip.ctcships.upgrade.install": "Install at a Ship Dock",
        "message.ctcships.dock.incomplete": "Dock incomplete: needs 9x9 clipped deck beyond console (rows 5-7-9-9-9-9-9-7-5), plus posts at (+/-3, +/-3) (%s / %s)",
        "gui.ctcships.dock.no_ship": "No ship on the pad",
        "gui.ctcships.dock.ship": "%s (fuel %s mB)",
        "gui.ctcships.dock.engine": "Engine",
        "gui.ctcships.dock.thruster": "Thruster",
        "hud.ctcships.dock": "DOCK",
        "key.ctcships.find_dock": "Dock list / fly to a dock",
        "gui.ctcships.dock.life_support": "Life",
        "gui.ctcships.dock.navigation": "Nav",
        "gui.ctcships.dock.public": "Public",
        "gui.ctcships.dock.private": "Private",
        "item.ctcships.navigation_system": "Navigation System",
        "item.ctcships.coordinate_card": "Coordinate Card",
        "tooltip.ctcships.upgrade.navigation": "Ship upgrade: the ship takes Coordinate Cards",
        "tooltip.ctcships.card.empty": "No dock saved",
        "tooltip.ctcships.card.location": "%s  %s, %s, %s",
        "tooltip.ctcships.card.use": "Use near a ship dock to save it on the card",
        "message.ctcships.dock.none_nearby": "No ship dock you can use within %s blocks",
        "message.ctcships.dock.unavailable": "That dock is gone or private",
        "message.ctcships.dock.private": "This dock is private (owner: %s)",
        "message.ctcships.dock.flying": "Autopilot: flying to %s. W, S or the descend key take over.",
        "message.ctcships.dock.launching": "Autopilot: going to %s through space. Launch key cancels.",
        "message.ctcships.dock.tier": "The launch thruster cannot reach that planet (tier %s needed)",
        "message.ctcships.dock.arrived": "Docked",
        "message.ctcships.dock.blocked": "Autopilot off: something is in the way. You have the controls.",
        "message.ctcships.dock.cancelled": "Autopilot off",
        "message.ctcships.card.saved": "Saved on the card: %s",
        "message.ctcships.ship.not_owner": "This ship belongs to %s",
        "gui.ctcships.ship.pick_up": "Pick up",
        "tooltip.ctcships.ship.owner": "Owner: %s",
        "gui.ctcships.dock_select.fly": "Fly to a dock",
        "gui.ctcships.dock_select.save": "Save a dock on the card",
        "gui.ctcships.dock_select.unnamed": "Ship dock",
        "gui.ctcships.dock_select.owned": "%s's dock",
        "gui.ctcships.dock_select.distance": "%s m",
        "gui.ctcships.dock_select.unavailable": "unavailable",
        "gui.ctcships.dock_select.card": "[card]",
        "hud.ctcships.state.autopilot": "AUTOPILOT",
        "hud.ctcships.upgrade.navigation": "NAV",
    }
    zh = {
        "block.ctcships.ship_dock": "船坞控制台",
        "block.ctcships.dock_plating": "船坞甲板",
        "item.ctcships.anti_gravity_engine": "反重力引擎",
        "item.ctcships.life_support": "生命维持系统",
        "tooltip.ctcships.upgrade.anti_gravity_engine": "驾驶时可开关，基础燃耗 10 mB/秒",
        "tooltip.ctcships.upgrade.launch_thruster": "飞船升级：可发射前往 %s 级星球",
        "tooltip.ctcships.upgrade.life_support": "飞船升级：为驾驶员提供空气和庇护",
        "tooltip.ctcships.upgrade.install": "在船坞安装",
        "message.ctcships.dock.incomplete": "船坞未完成：控制台另一侧（放置时面朝的方向）需要切角甲板（每排 5-7-9-9-9-9-9-7-5 格），在中心相对坐标 (±3, ±3) 各加一块甲板（%s / %s）",
        "gui.ctcships.dock.no_ship": "停机坪上没有飞船",
        "gui.ctcships.dock.ship": "%s（燃料 %s mB）",
        "gui.ctcships.dock.engine": "引擎",
        "gui.ctcships.dock.thruster": "推进器",
        "hud.ctcships.dock": "船坞",
        "key.ctcships.find_dock": "船坞列表 / 飞往船坞",
        "gui.ctcships.dock.life_support": "生命",
        "gui.ctcships.dock.navigation": "定位",
        "gui.ctcships.dock.public": "公开",
        "gui.ctcships.dock.private": "私人",
        "item.ctcships.navigation_system": "定位系统",
        "item.ctcships.coordinate_card": "坐标信息卡",
        "tooltip.ctcships.upgrade.navigation": "飞船升级：飞船可以插入坐标信息卡",
        "tooltip.ctcships.card.empty": "未保存船坞",
        "tooltip.ctcships.card.location": "%s  %s, %s, %s",
        "tooltip.ctcships.card.use": "在船坞附近右键，把船坞保存到卡上",
        "message.ctcships.dock.none_nearby": "%s 格内没有你能使用的船坞",
        "message.ctcships.dock.unavailable": "这个船坞已不存在或是私人的",
        "message.ctcships.dock.private": "这是私人船坞（主人：%s）",
        "message.ctcships.dock.flying": "自动驾驶：飞往 %s。按 W、S 或下降键接管。",
        "message.ctcships.dock.launching": "自动驾驶：经太空前往 %s。按发射键取消。",
        "message.ctcships.dock.tier": "发射推进器到不了那个星球（需要 %s 级）",
        "message.ctcships.dock.arrived": "已停靠",
        "message.ctcships.dock.blocked": "自动驾驶已关闭：前方有遮挡，请手动驾驶。",
        "message.ctcships.dock.cancelled": "自动驾驶已关闭",
        "message.ctcships.card.saved": "已保存到卡上：%s",
        "message.ctcships.ship.not_owner": "这艘飞船属于 %s",
        "gui.ctcships.ship.pick_up": "收起",
        "tooltip.ctcships.ship.owner": "主人：%s",
        "gui.ctcships.dock_select.fly": "飞往船坞",
        "gui.ctcships.dock_select.save": "把船坞保存到卡上",
        "gui.ctcships.dock_select.unnamed": "船坞",
        "gui.ctcships.dock_select.owned": "%s 的船坞",
        "gui.ctcships.dock_select.distance": "%s 米",
        "gui.ctcships.dock_select.unavailable": "不可用",
        "gui.ctcships.dock_select.card": "[卡]",
        "hud.ctcships.state.autopilot": "自动驾驶",
        "hud.ctcships.upgrade.navigation": "定位",
    }
    for tier in TIERS:
        en[f"item.ctcships.launch_thruster_tier_{tier}"] = f"Tier {tier} Launch Thruster"
        zh[f"item.ctcships.launch_thruster_tier_{tier}"] = f"{tier} 级发射推进器"
    for name, values in (("en_us", en), ("zh_cn", zh)):
        path = ASSETS + f"lang/{name}.json"
        merged = json.load(open(path, encoding="utf-8"))
        merged.update(values)
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(merged, f, ensure_ascii=False, indent=2)
            f.write("\n")


if __name__ == "__main__":
    textures()
    models()
    data()
    lang()
