#!/usr/bin/env python3
"""L'epee elfique en volume : un modele Minecraft fait de boites.

Minecraft ne permet qu'une seule rotation par boite, et seulement a
0, 22.5 ou 45 degres. On contourne en posant une suite de boites le long
de la vraie courbe, chacune tournee a l'angle permis le plus proche : la
position reste exacte, seule l'inclinaison est arrondie.

L'arme est modelee couchee vers +X. C'est le bloc "display" qui la
redresse en diagonale dans l'inventaire et dans la main : les rotations
y sont libres, contrairement a celles des boites.

Sortie :
  textures/item/elven_sword_3d.png        nuancier (aplats)
  textures/item/elven_sword_3d_glow.png   le meme, lame bleue
  models/item/elven_sword.json
  models/item/elven_sword_glow.json
"""

import json
import math
import os

from PIL import Image

RACINE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..",
                      "src", "main", "resources", "assets", "ringsofash")

# ------------------------------------------------------------- nuancier
# l'ordre fixe la place dans la texture : 4 cases par ligne, 4x4 pixels
COULEURS = [
    ("acier_fil", (247, 251, 255)),
    ("acier_clair", (214, 226, 238)),
    ("acier", (176, 192, 210)),
    ("acier_gorge", (126, 146, 170)),
    ("acier_dos", (88, 106, 130)),
    ("or_clair", (246, 224, 152)),
    ("or", (214, 176, 86)),
    ("or_sombre", (150, 114, 44)),
    ("ivoire_clair", (244, 232, 200)),   # la couleur des manches de la photo
    ("ivoire", (219, 202, 158)),
    ("ivoire_sombre", (176, 158, 116)),
]

# la lame vire au bleu glacier quand des orques rodent
BLEU = {
    "acier_fil": (236, 253, 255), "acier_clair": (178, 238, 255),
    "acier": (120, 210, 248), "acier_gorge": (70, 162, 216),
    "acier_dos": (38, 104, 164),
}

CASE = 4          # cote d'une case du nuancier, en pixels
COLS = 4
TEX = 16          # la texture fait 16x16


def place(nom):
    i = [n for n, _ in COULEURS].index(nom)
    return i % COLS, i // COLS


def uv(nom):
    """les UV d'une case, rentrees d'un demi-pixel pour eviter les bavures"""
    cx, cy = place(nom)
    return [cx * CASE + 0.6, cy * CASE + 0.6,
            cx * CASE + CASE - 0.6, cy * CASE + CASE - 0.6]


def nuancier(chemin, remplace=None):
    im = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    px = im.load()
    for nom, rgb in COULEURS:
        if remplace and nom in remplace:
            rgb = remplace[nom]
        cx, cy = place(nom)
        for y in range(CASE):
            for x in range(CASE):
                px[cx * CASE + x, cy * CASE + y] = rgb + (255,)
    im.save(chemin)


# ------------------------------------------------------------- boites
ELEMENTS = []
PERMIS = (0.0, 22.5, 45.0)


def arrondi(deg):
    """l'angle permis le plus proche, signe compris"""
    s = 1.0 if deg >= 0 else -1.0
    return s * min(PERMIS, key=lambda a: abs(a - abs(deg)))


def boite(centre, dims, couleurs, angle=0.0, axe="z"):
    """une boite centree, tournee d'un angle permis autour de son centre"""
    cx, cy, cz = centre
    dx, dy, dz = dims
    e = {
        "from": [cx - dx / 2, cy - dy / 2, cz - dz / 2],
        "to": [cx + dx / 2, cy + dy / 2, cz + dz / 2],
        "faces": {f: {"uv": uv(c), "texture": "#0"}
                  for f, c in couleurs.items()},
    }
    if angle:
        e["rotation"] = {"origin": [cx, cy, cz], "axis": axe, "angle": angle}
    ELEMENTS.append(e)
    return e


def toutes(c):
    return {f: c for f in ("north", "south", "east", "west", "up", "down")}


def faces(flanc, haut, bas, bouts=None):
    return {"north": flanc, "south": flanc, "up": haut, "down": bas,
            "east": bouts or flanc, "west": bouts or flanc}


# ------------------------------------------------------------- l'arme
def courbe_lame(t):
    """la ligne moyenne de la lame : droite au talon, relevee en pointe"""
    return 25.0 * t, 10.0 * t ** 2.5


def largeur_lame(t):
    if t < 0.08:
        return 3.3 + (t / 0.08) * 1.1
    if t < 0.62:
        return 4.4
    reste = max(0.0, 1.0 - (t - 0.62) / 0.38)
    return max(0.6, 4.4 * reste ** 0.45)


def epaisseur_lame(t):
    return max(0.45, 1.3 * (1.0 - 0.62 * t))


def lame():
    n = 14
    for i in range(n):
        t0, t1 = i / n, (i + 1) / n
        tm = (t0 + t1) / 2
        x0, y0 = courbe_lame(t0)
        x1, y1 = courbe_lame(t1)
        xm, ym = courbe_lame(tm)
        lg = math.hypot(x1 - x0, y1 - y0) * 1.22      # un peu de recouvrement
        ang = math.degrees(math.atan2(y1 - y0, x1 - x0))
        q = arrondi(ang)
        w = largeur_lame(tm)
        e = epaisseur_lame(tm)
        # le corps de la lame, avec le dos sombre en haut
        # trois etages : le dos sombre, le corps clair, le biseau vif.
        # C'est ce contraste qui fait lire la lame de profil dans l'inventaire.
        boite((xm, ym + w * 0.40, 0.0), (lg, w * 0.20, e),
              faces("acier_dos", "acier_dos", "acier_gorge",
                    bouts="acier_gorge"), angle=q)
        boite((xm, ym + w * 0.05, 0.0), (lg, w * 0.50, e),
              faces("acier_clair", "acier_gorge", "acier",
                    bouts="acier_clair"), angle=q)
        boite((xm, ym - w * 0.35, 0.0), (lg, w * 0.30, e * 0.45),
              faces("acier_fil", "acier_clair", "acier_fil",
                    bouts="acier_fil"), angle=q)


def garde():
    """la collerette d'or qui embrasse le talon, effilee vers la lame"""
    for (xa, xb, dy, dz, c) in ((-3.2, -1.4, 7.4, 2.4, "or"),
                                (-1.4, 0.4, 5.6, 2.0, "or_clair"),
                                (0.4, 2.0, 3.8, 1.5, "or"),
                                (2.0, 3.2, 2.4, 1.1, "or_sombre")):
        boite(((xa + xb) / 2, 0.0, 0.0), (xb - xa, dy, dz),
              faces(c, "or_clair", "or_sombre", bouts=c))


def courbe_manche(s):
    """le manche part du talon vers l'arriere en se relevant doucement"""
    return -3.4 - 13.5 * s, 2.2 * s ** 1.7


def manche():
    n = 9
    for i in range(n):
        s0, s1 = i / n, (i + 1) / n
        sm = (s0 + s1) / 2
        x0, y0 = courbe_manche(s0)
        x1, y1 = courbe_manche(s1)
        xm, ym = courbe_manche(sm)
        lg = math.hypot(x1 - x0, y1 - y0) * 1.25
        ang = math.degrees(math.atan2(y1 - y0, x1 - x0)) + 180.0
        if ang > 180:
            ang -= 360
        q = arrondi(ang)
        boite((xm, ym, 0.0), (lg, 2.5, 2.1),
              faces("ivoire_clair", "ivoire_clair", "ivoire_sombre",
                    bouts="ivoire"), angle=q)
        # une feuille d'or une marche sur deux
        if i % 2 == 0:
            boite((xm, ym, 0.0), (lg * 0.22, 2.8, 2.4),
                  toutes("or"), angle=q)


def pommeau():
    x, y = courbe_manche(1.0)
    boite((x - 0.9, y + 0.2, 0.0), (2.2, 3.4, 2.8),
          faces("or", "or_clair", "or_sombre", bouts="or_clair"))
    boite((x - 2.4, y + 0.4, 0.0), (1.2, 2.2, 1.8),
          toutes("or_sombre"))


def centrer():
    """on recadre l'arme au milieu du cube de 16, c'est ce qu'attend le jeu"""
    bas = [min(e["from"][k] for e in ELEMENTS) for k in range(3)]
    haut = [max(e["to"][k] for e in ELEMENTS) for k in range(3)]
    dec = [8.0 - (bas[k] + haut[k]) / 2 for k in range(3)]
    for e in ELEMENTS:
        for bout in ("from", "to"):
            e[bout] = [round(e[bout][k] + dec[k], 3) for k in range(3)]
        if "rotation" in e:
            e["rotation"]["origin"] = [
                round(e["rotation"]["origin"][k] + dec[k], 3) for k in range(3)]
    return bas, haut


# Le modele est couche vers +X ; on reprend les valeurs de item/handheld
# en ajoutant 45 degres sur Z, puisque la lame d'un sprite part en
# diagonale alors que la notre part a l'horizontale.
AFFICHAGE = {
    "gui": {"rotation": [0, 0, 45], "translation": [0, 0, 0],
            "scale": [0.40, 0.40, 0.40]},
    "ground": {"rotation": [0, 0, 45], "translation": [0, 2, 0],
               "scale": [0.36, 0.36, 0.36]},
    "fixed": {"rotation": [0, 180, 45], "translation": [0, 0, 0],
              "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [0, -90, -80],
                              "translation": [0, 4.5, 0.5],
                              "scale": [0.70, 0.70, 0.70]},
    "thirdperson_lefthand": {"rotation": [0, 90, 80],
                             "translation": [0, 4.5, 0.5],
                             "scale": [0.70, 0.70, 0.70]},
    "firstperson_righthand": {"rotation": [0, -90, 70],
                              "translation": [1.1, 3.2, 1.1],
                              "scale": [0.36, 0.36, 0.36]},
    "firstperson_lefthand": {"rotation": [0, 90, -70],
                             "translation": [1.1, 3.2, 1.1],
                             "scale": [0.36, 0.36, 0.36]},
    "head": {"rotation": [0, 180, 45], "translation": [0, 13, 7],
             "scale": [0.6, 0.6, 0.6]},
}


def main():
    tex = os.path.join(RACINE, "textures", "item")
    mod = os.path.join(RACINE, "models", "item")
    nuancier(os.path.join(tex, "elven_sword_3d.png"))
    nuancier(os.path.join(tex, "elven_sword_3d_glow.png"), remplace=BLEU)

    lame()
    garde()
    manche()
    pommeau()
    bas, haut = centrer()
    print("encombrement avant recadrage : %s -> %s, %d boites"
          % ([round(v, 1) for v in bas], [round(v, 1) for v in haut],
             len(ELEMENTS)))

    base = {
        "credit": "genere par tools/art/epee_elfe_3d.py",
        "gui_light": "side",
        "textures": {"0": "ringsofash:item/elven_sword_3d",
                     "particle": "ringsofash:item/elven_sword_3d"},
        "display": AFFICHAGE,
        "elements": ELEMENTS,
    }
    clair = dict(base)
    clair["overrides"] = [{"predicate": {"ringsofash:glow": 1},
                           "model": "ringsofash:item/elven_sword_glow"}]
    with open(os.path.join(mod, "elven_sword.json"), "w") as f:
        json.dump(clair, f, separators=(",", ":"))

    bleu = dict(base)
    bleu["textures"] = {"0": "ringsofash:item/elven_sword_3d_glow",
                        "particle": "ringsofash:item/elven_sword_3d_glow"}
    with open(os.path.join(mod, "elven_sword_glow.json"), "w") as f:
        json.dump(bleu, f, separators=(",", ":"))
    print("modeles ecrits")


if __name__ == "__main__":
    main()
