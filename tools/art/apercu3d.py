#!/usr/bin/env python3
"""Rend un modele d'objet Minecraft sans lancer le jeu.

On lit le JSON, on reconstruit les boites, on applique leur rotation, on
projette en orthographique et on peint les faces de la plus lointaine a
la plus proche. L'eclairage reprend celui du jeu : dessus 1.0, dessous
0.5, nord/sud 0.8, est/ouest 0.6.

Usage :  python3 tools/art/apercu3d.py elven_sword [autre_modele ...]
Sortie : /tmp/apercu_<nom>.png, quatre vues.
"""

import json
import math
import os
import sys

from PIL import Image, ImageDraw

RACINE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..",
                      "src", "main", "resources", "assets", "ringsofash")

# l'ombrage par face du jeu
OMBRE = {"up": 1.00, "down": 0.50, "north": 0.80, "south": 0.80,
         "east": 0.60, "west": 0.60}

FACES = {
    "north": (lambda a, b: [(b[0], a[1], a[2]), (a[0], a[1], a[2]),
                            (a[0], b[1], a[2]), (b[0], b[1], a[2])]),
    "south": (lambda a, b: [(a[0], a[1], b[2]), (b[0], a[1], b[2]),
                            (b[0], b[1], b[2]), (a[0], b[1], b[2])]),
    "west": (lambda a, b: [(a[0], a[1], a[2]), (a[0], a[1], b[2]),
                           (a[0], b[1], b[2]), (a[0], b[1], a[2])]),
    "east": (lambda a, b: [(b[0], a[1], b[2]), (b[0], a[1], a[2]),
                           (b[0], b[1], a[2]), (b[0], b[1], b[2])]),
    "up": (lambda a, b: [(a[0], b[1], b[2]), (b[0], b[1], b[2]),
                         (b[0], b[1], a[2]), (a[0], b[1], a[2])]),
    "down": (lambda a, b: [(a[0], a[1], a[2]), (b[0], a[1], a[2]),
                           (b[0], a[1], b[2]), (a[0], a[1], b[2])]),
}


def tourne(p, origine, axe, deg):
    if not deg:
        return p
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    x, y, z = p[0] - origine[0], p[1] - origine[1], p[2] - origine[2]
    if axe == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axe == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + origine[0], y + origine[1], z + origine[2])


def vue(p, lacet, tangage):
    """oriente la scene devant la camera : lacet autour de Y, puis tangage"""
    x, y, z = p
    a = math.radians(lacet)
    x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
    b = math.radians(tangage)
    y, z = y * math.cos(b) - z * math.sin(b), y * math.sin(b) + z * math.cos(b)
    return (x, y, z)


def couleur_face(tex, uvs):
    u = (uvs[0] + uvs[2]) / 2 / 16 * tex.width
    v = (uvs[1] + uvs[3]) / 2 / 16 * tex.height
    return tex.getpixel((min(tex.width - 1, int(u)), min(tex.height - 1, int(v))))


def moyenne(chemin, cache={}):
    """la couleur moyenne d'une texture : suffit pour un apercu a plat"""
    if chemin not in cache:
        im = Image.open(chemin).convert("RGB")
        n = im.width * im.height
        s = [0, 0, 0]
        for y in range(im.height):
            for x in range(im.width):
                c = im.getpixel((x, y))
                for i in range(3):
                    s[i] += c[i]
        cache[chemin] = tuple(v // n for v in s)
    return cache[chemin]


def rendu(modele, tex, lacet, tangage, cote=420, zoom=9.0):
    im = Image.new("RGBA", (cote, cote), (46, 48, 54, 255))
    dr = ImageDraw.Draw(im)
    quads = []
    for e in modele["elements"]:
        a, b = e["from"], e["to"]
        rot = e.get("rotation")
        for nom, coins in FACES.items():
            f = e["faces"].get(nom)
            if not f:
                continue
            pts = coins(a, b)
            if rot:
                pts = [tourne(p, rot["origin"], rot["axis"], rot["angle"])
                       for p in pts]
            pts = [vue((p[0] - 8, p[1] - 8, p[2] - 8), lacet, tangage)
                   for p in pts]
            prof = sum(p[2] for p in pts) / 4
            if isinstance(tex, dict):            # modele de bloc : une texture par face
                ref = f.get("texture", "#particle").lstrip("#")
                while ref in tex and tex[ref].startswith("#"):
                    ref = tex[ref].lstrip("#")
                chemin = tex.get(ref)
                if chemin is None:
                    continue
                rgb = moyenne(os.path.join(RACINE, "textures",
                                           chemin.split(":")[1] + ".png"))
            else:
                rgb = couleur_face(tex, f["uv"])
            k = OMBRE[nom]
            quads.append((prof, [(cote / 2 + p[0] * zoom,
                                  cote / 2 - p[1] * zoom) for p in pts],
                          tuple(min(255, int(c * k)) for c in rgb[:3])))
    # du plus loin au plus proche
    for _, pts, col in sorted(quads, key=lambda q: q[0]):
        dr.polygon(pts, fill=col)
    return im


def main():
    noms = sys.argv[1:] or ["elven_sword"]
    for nom in noms:
        bloc = os.path.join(RACINE, "models", "block", nom + ".json")
        objet = os.path.join(RACINE, "models", "item", nom + ".json")
        modele = json.load(open(bloc if os.path.exists(bloc) else objet))
        if "0" in modele.get("textures", {}):
            chemin = modele["textures"]["0"].split(":")[1]
            tex = Image.open(os.path.join(RACINE, "textures", chemin + ".png"))
        else:
            tex = modele["textures"]
        vues = [("de profil", 0, 0, 9.0), ("trois quarts", 32, 14, 9.0),
                ("de dessus", 0, 82, 9.0), ("monture de pres", 20, 12, 22.0)]
        planche = Image.new("RGBA", (420 * 2, 420 * 2))
        for i, (titre, la, ta, z) in enumerate(vues):
            v = rendu(modele, tex, la, ta, zoom=z)
            ImageDraw.Draw(v).text((8, 8), titre, fill=(210, 210, 210, 255))
            planche.paste(v, ((i % 2) * 420, (i // 2) * 420))
        sortie = "/tmp/apercu_%s.png" % nom
        planche.save(sortie)
        print("ecrit", sortie, "-", len(modele["elements"]), "boites")


if __name__ == "__main__":
    main()
