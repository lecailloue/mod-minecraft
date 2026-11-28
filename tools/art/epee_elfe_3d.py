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
    ("acier_clair", (228, 238, 248)),
    ("acier", (194, 208, 224)),
    ("acier_gorge", (146, 166, 190)),
    ("acier_dos", (104, 122, 148)),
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
# Une chaine de maillons poses bout a bout. Chaque maillon prend un des
# angles permis, et on avance du maillon precedent : les bouts se
# rejoignent exactement, donc pas d'escalier sur le tranchant. Poser des
# boites sur une courbe continue, puis arrondir leur angle, laissait au
# contraire une encoche a chaque jonction.
def chaine(depart, liens, poser):
    x, y = depart
    total = sum(lg for lg, _ in liens)
    parcouru = 0.0
    for rang, (lg, direction) in enumerate(liens):
        a = math.radians(direction)
        dx, dy = math.cos(a) * lg, math.sin(a) * lg
        rot = direction if -90 <= direction <= 90 else direction - 180
        poser((x + dx / 2, y + dy / 2), lg, rot,
              (parcouru + lg / 2) / total, rang)
        x, y = x + dx, y + dy
        parcouru += lg
    return x, y


# Longueur et direction de chaque maillon. La lame reste droite sur les
# trois quarts de sa longueur : seule la pointe se releve.
# Le jeu n'accepte que 0, 22,5 ou 45 degres par boite. Pour obtenir une
# vraie courbe et non un baton casse, on multiplie les maillons courts en
# alternant plat et pli : la pente moyenne monte peu a peu, et le fort
# recouvrement avale les angles. Concentrer tous les degres sur une seule
# jonction donnait un coude, pas un arrondi.
LIENS_LAME = [(2.6, 0.0), (2.6, 0.0), (2.6, 22.5), (2.6, 0.0),
              (2.6, 22.5), (2.6, 0.0), (2.6, 22.5), (2.6, 22.5),
              (2.5, 22.5), (2.4, 22.5)]
# Le manche repart en arriere (180 = vers -X) en descendant : il
# prolonge l'arc de la lame au lieu de le contrarier. S'il remontait,
# l'arme formait un U au lieu d'une seule courbe.
LIENS_MANCHE = [(2.0, 180.0), (2.0, 180.0), (2.0, 202.5),
                (2.0, 202.5), (2.0, 202.5), (1.9, 202.5)]


def largeur_lame(t):
    if t < 0.10:
        return 2.5 + (t / 0.10) * 0.7
    if t < 0.60:
        return 3.2
    reste = max(0.0, 1.0 - (t - 0.60) / 0.40)
    return max(0.6, 3.2 * reste ** 0.42)


def epaisseur_lame(t):
    return max(0.40, 1.1 * (1.0 - 0.58 * t))


def lame(depart):
    def poser(centre, lg, rot, t, rang):
        w, e = largeur_lame(t), epaisseur_lame(t)
        cx, cy = centre
        L = lg * 1.38   # fort recouvrement : les pliures se voient moins
        # quatre bandes : l'arete du dos, la gorge creusee, le plat,
        # puis le biseau. La gorge est plus mince en epaisseur, donc elle
        # se creuse vraiment au lieu d'etre peinte.
        boite((cx, cy + w * 0.41, 0.0), (L, w * 0.18, e),
              faces("acier_clair", "acier_dos", "acier_gorge",
                    bouts="acier_clair"), angle=rot)
        boite((cx, cy + w * 0.15, 0.0), (L, w * 0.34, e * 0.70),
              faces("acier_gorge", "acier_dos", "acier",
                    bouts="acier_gorge"), angle=rot)
        boite((cx, cy - w * 0.11, 0.0), (L, w * 0.18, e),
              faces("acier_clair", "acier", "acier",
                    bouts="acier_clair"), angle=rot)
        boite((cx, cy - w * 0.35, 0.0), (L, w * 0.30, e * 0.45),
              faces("acier_fil", "acier_clair", "acier_fil",
                    bouts="acier_fil"), angle=rot)
    return chaine(depart, LIENS_LAME, poser)


def garde(x0):
    """la collerette d'or : elle epouse le talon et file sur la lame,
    a peine plus large qu'elle. Ce n'est pas une croisiere."""
    # Les etages se chevauchent, et la langue reste plus epaisse que la
    # lame : sinon elle disparait dedans et ne laisse que des taches d'or.
    for (xa, xb, dy, dz, c) in ((-3.0, -1.5, 2.6, 2.2, "or"),
                                (-1.7, 0.0, 3.4, 2.5, "or_clair"),
                                (-0.2, 1.8, 4.0, 2.5, "or"),
                                (1.6, 3.6, 3.5, 2.1, "or_clair"),
                                (3.4, 5.0, 2.9, 1.9, "or_sombre")):
        boite((x0 + (xa + xb) / 2, 0.0, 0.0), (xb - xa, dy, dz),
              faces(c, "or_clair", "or_sombre", bouts=c))


def manche(depart):
    def poser(centre, lg, rot, t, rang):
        cx, cy = centre
        boite((cx, cy, 0.0), (lg * 1.26, 2.2, 1.9),
              faces("ivoire_clair", "ivoire_clair", "ivoire_sombre",
                    bouts="ivoire_clair"), angle=rot)
        # une feuille d'or un maillon sur deux : l'ivoire doit rester visible
        if rang % 2 == 0:
            boite((cx, cy, 0.0), (0.45, 2.35, 2.05), toutes("or"), angle=rot)
    return chaine(depart, LIENS_MANCHE, poser)


def pommeau(bout):
    """une feuille evasee, pas un bloc : elle s'ouvre puis se referme"""
    x, y = bout
    for (dx, dy, lg, h, e, c) in ((-0.5, -0.2, 1.5, 2.6, 2.2, "or"),
                                  (-1.7, -0.6, 1.3, 3.5, 2.8, "or_clair"),
                                  (-2.8, -0.9, 1.0, 2.2, 1.8, "or_sombre")):
        boite((x + dx, y + dy, 0.0), (lg, h, e),
              faces(c, "or_clair", "or_sombre", bouts=c), angle=22.5)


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
    deborde = [e for e in ELEMENTS
               if any(v < -16 or v > 32 for v in e["from"] + e["to"])]
    if deborde:
        raise SystemExit(
            "%d boites sortent de -16..32 : le jeu refuserait le modele et "
            "afficherait la texture manquante. Raccourcis les maillons."
            % len(deborde))
    return bas, haut


# Le modele est couche vers +X. Le jeu applique les rotations dans
# l'ordre Z puis Y puis X applique au vecteur, autrement dit Rz(Ry(Rx(v))).
# Pour un vecteur deja sur +X, Rx ne fait rien et Ry decide seul de
# l'elevation : recopier les angles de item/handheld, prevus pour un
# sprite en diagonale, ne marche pas. On resout donc a l'envers, a partir
# de la direction que la lame doit prendre une fois en main.
#
#   Ry(b) puis Rz(g) sur (1,0,0) donne (cos b cos g, cos b sin g, -sin b)
#
# En main droite on vise la meme direction que l'epee vanilla.
AFFICHAGE = {
    "gui": {"rotation": [0, 0, 45], "translation": [0, 0, 0],
            "scale": [0.46, 0.46, 0.46]},
    "ground": {"rotation": [0, 0, 45], "translation": [0, 2, 0],
               "scale": [0.36, 0.36, 0.36]},
    "fixed": {"rotation": [0, 180, -135], "translation": [0, 0, 0],
              "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [0, -45, 145],
                              "translation": [0, 4.0, 0.5],
                              "scale": [0.60, 0.60, 0.60]},
    "thirdperson_lefthand": {"rotation": [0, 45, -145],
                             "translation": [0, 4.0, 0.5],
                             "scale": [0.60, 0.60, 0.60]},
    "firstperson_righthand": {"rotation": [0, -45, 115],
                              "translation": [1.1, 3.2, 1.1],
                              "scale": [0.44, 0.44, 0.44]},
    "firstperson_lefthand": {"rotation": [0, 45, -115],
                             "translation": [1.1, 3.2, 1.1],
                             "scale": [0.44, 0.44, 0.44]},
    "head": {"rotation": [0, 180, -135], "translation": [0, 13, 7],
             "scale": [0.6, 0.6, 0.6]},
}


def main():
    tex = os.path.join(RACINE, "textures", "item")
    mod = os.path.join(RACINE, "models", "item")
    nuancier(os.path.join(tex, "elven_sword_3d.png"))
    nuancier(os.path.join(tex, "elven_sword_3d_glow.png"), remplace=BLEU)

    lame((0.0, 0.0))
    garde(0.0)
    pommeau(manche((-3.4, 0.0)))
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
