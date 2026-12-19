"""Generate only the eight fuel upgrades. Run from the mod directory with Pillow."""
import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path("src/main/resources")
ASSETS = ROOT / "assets/ctcships"
METALS = [("steel", "#acb8bd"), ("desh", "#ed9744"), ("ostrum", "#b475b8"), ("calorite", "#e35354")]


def icon(tank, tier, metal):
    image = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(image)
    ink, steel, brass = "#191c26", "#475462", "#efb74c"
    if tank:
        d.rectangle((5, 0, 10, 2), brass, ink)
        d.rectangle((2, 3, 13, 14), steel, ink)
        d.rectangle((3, 2, 12, 14), steel, ink)
        d.rectangle((3, 4, 12, 12), metal)
        d.rectangle((3, 4, 4, 12), "#fff0cd")
        d.rectangle((11, 4, 12, 12), "#623929")
        d.rectangle((5, 4, 10, 12), "#174450", ink)
        d.rectangle((6, 12-tier*2, 9, 11), "#ff9c24")
        d.line((6, 12-tier*2, 9, 12-tier*2), "#ffe180")
        d.line((6, 5, 6, 10), "#aff4eb")
        for y in (3, 12):
            d.rectangle((1, y-1, 14, y+1), brass, ink)
            d.point((2, y), "#fff9c2")
            d.point((13, y), "#9a5e2d")
    else:
        d.rectangle((1, 2, 14, 13), steel, ink)
        d.rectangle((2, 3, 13, 12), "#25353a")
        for x in (2, 13):
            for y in (3, 12):
                d.point((x, y), brass)
        for a,b,c,e in [(6,0,9,14),(0,6,15,9),(2,2,5,5),(10,2,13,5),(2,10,5,13),(10,10,13,13)]:
            d.rectangle((a,b,c,e), metal, ink)
        d.ellipse((2,2,13,13), metal, ink)
        d.ellipse((4,4,11,11), "#155059", ink)
        d.line((5,8,7,10,10,5), "#79ffcb", width=2)
        d.point((5,4), "#fff2bc")
    for i in range(tier):
        d.rectangle((14-i*3, 13, 15-i*3, 15), ink)
        d.line((14-i*3, 14, 14-i*3, 15), "#ffe39c")
    return image


def generate():
    for tier, (metal, color) in enumerate(METALS, 1):
        for kind in ("fuel_tank", "fuel_efficiency"):
            tank = kind == "fuel_tank"
            name = f"{kind}_tier_{tier}"
            icon(tank, tier, color).save(ASSETS / f"textures/item/{name}.png")
            model = {"parent": "minecraft:item/generated", "textures": {"layer0": f"ctcships:item/{name}"}}
            core = "minecraft:bucket" if tank else "minecraft:comparator"
            if tier > 1:
                core = f"ctcships:{kind}_tier_{tier-1}"
            recipe = {
                "type": "minecraft:crafting_shaped", "category": "misc",
                "pattern": ["PBP", "ACA", "PBP"],
                "key": {
                    "P": {"tag": f"ad_astra:{metal}_plates"},
                    "B": {"item": "minecraft:glass" if tank else "minecraft:redstone"},
                    "A": {"item": f"ad_astra:{metal}_tank" if tank else "minecraft:gold_ingot"},
                    "C": {"item": core}
                },
                "result": {"id": f"ctcships:{name}", "count": 1}
            }
            for path, data in [(ASSETS / f"models/item/{name}.json", model),
                               (ROOT / f"data/ctcships/recipe/{name}.json", recipe)]:
                path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf8")


if __name__ == "__main__":
    generate()
