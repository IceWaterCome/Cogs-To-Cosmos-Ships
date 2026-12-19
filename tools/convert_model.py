"""Converts the ship's Blockbench model (.bbmodel, free format) into the mod's assets.

Usage (from the mod folder):
    python tools/convert_model.py <model.bbmodel> <texture.png>

Writes:
    src/main/resources/assets/ctcships/models/entity/ship.mesh   indexed triangle mesh (see ShipMesh.java)
    src/main/resources/assets/ctcships/textures/entity/ship.png  the texture, copied as is
    src/main/resources/assets/ctcships/textures/entity/ship_emissive.png  glowing texels only (see glows()), rest black
    src/main/resources/assets/ctcships/textures/item/ship.png    32 px top-view icon

Supported: cubes (per-face UV, face UV rotation, inflate, element rotation about the origin) and mesh elements.
Group (outliner) rotations are not supported: the script stops if a group is rotated.
The model's nose points north (-Z) in Blockbench; it is turned 180 degrees so the nose is +Z, as ShipMesh expects.

Mesh format (big-endian, as read by java.io.DataInputStream):
    int magic 'CTCM', int vertexCount, then per vertex 8 floats (x y z u v nx ny nz; units are Blockbench pixels,
    u/v in 0..1), int triangleCount, then per triangle 3 int indices + 1 byte (1 = has glowing texels: full-bright pass).
"""
import json
import math
import struct
import sys
from PIL import Image, ImageDraw

OUT = "src/main/resources/assets/ctcships/"


def glows(rgba):
    """Texels that glow in the dark: the bright cyan of the engine nozzles."""
    r, g, b, a = rgba
    return a > 0 and b > 200 and g > 190 and r < 90


def rotation_matrix(rx, ry, rz):
    """Blockbench element rotation: Euler order ZYX (three.js), i.e. M = Rz * Ry * Rx."""
    ax, ay, az = (math.radians(a) for a in (rx, ry, rz))
    cx, sx, cy, sy, cz, sz = math.cos(ax), math.sin(ax), math.cos(ay), math.sin(ay), math.cos(az), math.sin(az)
    rx_m = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry_m = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz_m = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]

    def mul(a, b):
        return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]

    return mul(rz_m, mul(ry_m, rx_m))


def apply(m, v):
    return tuple(sum(m[i][k] * v[k] for k in range(3)) for i in range(3))


def cube_faces(e):
    inf = e.get("inflate", 0)
    x1, y1, z1 = (c - inf for c in e["from"])
    x2, y2, z2 = (c + inf for c in e["to"])
    # Corners in the order top-left, top-right, bottom-right, bottom-left as seen from outside (Minecraft block model)
    corners = {
        "north": [(x2, y2, z1), (x1, y2, z1), (x1, y1, z1), (x2, y1, z1)],
        "south": [(x1, y2, z2), (x2, y2, z2), (x2, y1, z2), (x1, y1, z2)],
        "east": [(x2, y2, z2), (x2, y2, z1), (x2, y1, z1), (x2, y1, z2)],
        "west": [(x1, y2, z1), (x1, y2, z2), (x1, y1, z2), (x1, y1, z1)],
        "up": [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)],
        "down": [(x1, y1, z2), (x2, y1, z2), (x2, y1, z1), (x1, y1, z1)],
    }
    for name, face in e["faces"].items():
        if face.get("texture") is None:
            continue
        u1, v1, u2, v2 = face["uv"]
        uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
        steps = (face.get("rotation", 0) // 90) % 4
        uvs = uvs[-steps:] + uvs[:-steps] if steps else uvs
        yield corners[name], uvs


def mesh_faces(e):
    verts = e["vertices"]
    for face in e["faces"].values():
        if face.get("texture") is None:
            continue
        keys = face["vertices"]
        if len(keys) == 4:
            # Blockbench stores quad corners unordered; sort them around the face centre
            pts = [verts[k] for k in keys]
            c = [sum(p[i] for p in pts) / 4 for i in range(3)]
            n = cross(sub(pts[1], pts[0]), sub(pts[2], pts[0]))
            if dot(n, n) < 1e-12:
                n = cross(sub(pts[2], pts[0]), sub(pts[3], pts[0]))
            ref = sub(pts[0], c)
            ref2 = cross(n, ref)
            keys = sorted(keys, key=lambda k: math.atan2(dot(sub(verts[k], c), ref2), dot(sub(verts[k], c), ref)))
        yield [tuple(verts[k]) for k in keys], [tuple(face["uv"][k]) for k in keys]


def sub(a, b):
    return tuple(a[i] - b[i] for i in range(3))


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def dot(a, b):
    return sum(a[i] * b[i] for i in range(3))


def check_groups(nodes):
    for n in nodes:
        if isinstance(n, dict):
            if any(abs(r) > 1e-6 for r in n.get("rotation", [0, 0, 0]) or [0, 0, 0]):
                sys.exit(f"group '{n['name']}' is rotated: not supported")
            check_groups(n.get("children", []))


def main(model_path, texture_path):
    model = json.load(open(model_path, encoding="utf-8"))
    check_groups(model.get("outliner", []))
    tex_w = model["resolution"]["width"]
    tex_h = model["resolution"]["height"]

    verts, tris = [], []
    for e in model["elements"]:
        if e.get("visibility") is False:
            continue
        m = rotation_matrix(*e.get("rotation", [0, 0, 0]))
        o = e.get("origin", [0, 0, 0])
        is_mesh = e.get("type") == "mesh"
        faces = mesh_faces(e) if is_mesh else cube_faces(e)

        def to_world(p):
            local = p if is_mesh else sub(p, o)  # mesh vertices are relative to the origin already
            r = apply(m, local)
            # Turn 180 degrees about Y: nose from -Z to +Z
            return (-(r[0] + o[0]), r[1] + o[1], -(r[2] + o[2]))

        if is_mesh:
            mesh_pts = [to_world(tuple(v)) for v in e["vertices"].values()]
            centre = tuple(sum(p[i] for p in mesh_pts) / len(mesh_pts) for i in range(3))
        else:
            centre = to_world(tuple((e["from"][i] + e["to"][i]) / 2 for i in range(3)))
        for pts, uvs in faces:
            world = [to_world(p) for p in pts]
            n = cross(sub(world[1], world[0]), sub(world[2], world[0]))
            if len(world) == 4 and dot(n, n) < 1e-12:
                n = cross(sub(world[2], world[0]), sub(world[3], world[0]))
            # Wind every face counter-clockwise seen from outside (OpenGL front face): normal away from the element
            face_centre = tuple(sum(p[i] for p in world) / len(world) for i in range(3))
            if dot(n, sub(face_centre, centre)) < 0:
                world.reverse()
                uvs = list(reversed(uvs))
                n = tuple(-c for c in n)
            length = math.sqrt(dot(n, n)) or 1.0
            n = tuple(c / length for c in n)
            base = len(verts)
            for p, (u, v) in zip(world, uvs):
                verts.append(p + (u / tex_w, v / tex_h) + n)
            for i in range(1, len(world) - 1):
                tris.append((base, base + i, base + i + 1))

    texture = Image.open(texture_path).convert("RGBA")
    tw, th = texture.size
    emissive = Image.new("RGBA", texture.size, (0, 0, 0, 255))
    for y in range(th):
        for x in range(tw):
            if glows(texture.getpixel((x, y))):
                emissive.putpixel((x, y), texture.getpixel((x, y)))

    def triangle_glows(t):
        a, b, c = (verts[i] for i in t)
        for wa, wb in ((1, 0), (0, 1), (0, 0), (1 / 3, 1 / 3), (0.5, 0.5), (0.5, 0), (0, 0.5)):
            wc = 1 - wa - wb
            u = a[3] * wa + b[3] * wb + c[3] * wc
            v = a[4] * wa + b[4] * wb + c[4] * wc
            if glows(texture.getpixel((min(tw - 1, int(u * tw)), min(th - 1, int(v * th))))):
                return 1
        return 0

    glowing = 0
    with open(OUT + "models/entity/ship.mesh", "wb") as f:
        f.write(b"CTCM")
        f.write(struct.pack(">i", len(verts)))
        for v in verts:
            f.write(struct.pack(">8f", *v))
        f.write(struct.pack(">i", len(tris)))
        for t in tris:
            g = triangle_glows(t)
            glowing += g
            f.write(struct.pack(">3iB", *t, g))
    print(f"{len(verts)} vertices, {len(tris)} triangles, {glowing} glowing")

    texture.save(OUT + "textures/entity/ship.png")
    emissive.save(OUT + "textures/entity/ship_emissive.png")

    # Item icon: top view, painter's algorithm, nose up
    size, pad = 256, 8
    xs = [v[0] for v in verts]
    zs = [v[2] for v in verts]
    span = max(max(xs) - min(xs), max(zs) - min(zs))
    scale = (size - 2 * pad) / span
    cx, cz = (max(xs) + min(xs)) / 2, (max(zs) + min(zs)) / 2
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    for t in sorted(tris, key=lambda t: sum(verts[i][1] for i in t)):
        pts = [(size / 2 - (verts[i][0] - cx) * scale, size / 2 - (verts[i][2] - cz) * scale) for i in t]
        u = sum(verts[i][3] for i in t) / 3
        v = sum(verts[i][4] for i in t) / 3
        colour = texture.getpixel((min(tw - 1, int(u * tw)), min(th - 1, int(v * th))))
        if colour[3] > 0:
            draw.polygon(pts, fill=colour[:3] + (255,))
    img.resize((32, 32), Image.LANCZOS).save(OUT + "textures/item/ship.png")


if __name__ == "__main__":
    main(*sys.argv[1:3])
