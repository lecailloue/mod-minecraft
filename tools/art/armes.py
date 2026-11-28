#!/usr/bin/env python3
"""Dessine les armes du mod en 64x64. Chaque peuple a sa silhouette :

  elfes   lames courbes et effilees, or et cuir cramoisi
  nains   fers courts et massifs, acier bleui, laiton, bois sombre
  hommes  formes historiques franches, fer gris, cuir fauve
  uruks   fer noirci et ebreche, ligatures de cuir cru, rouille

Usage :  python3 tools/art/armes.py [nom_d_arme ...]
Sans argument, toutes les armes sont refaites et une planche de controle
est ecrite dans /tmp/armes.png.
"""

import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import (ELFE, NAIN, HOMME, ORQUE, ROUILLE, S, U, N,          # noqa
                   neuf, reduire, bez, tangente, droite, trait, bloc, poly,
                   lame_double, lame_simple, cuir, bois, metal, pw,
                   rampe_fer, rampe_metal,
                   poignee, hampe, garde_croix, pommeau, piquer)

SORTIE = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                      "..", "..", "src", "main", "resources", "assets",
                      "ringsofash", "textures", "item")


# ----------------------------------------------------------- utilitaires
def axe(a, b):
    """direction unitaire de a vers b, et sa normale (vers le bas-droite)"""
    dx, dy = b[0] - a[0], b[1] - a[1]
    n = (dx * dx + dy * dy) ** 0.5 or 1.0
    d = (dx / n, dy / n)
    return d, (-d[1], d[0])


def loc(c, d, nrm, pts):
    """convertit des coordonnees locales (le long de l'axe, en travers)"""
    return [(c[0] + d[0] * a + nrm[0] * b,
             c[1] + d[1] * a + nrm[1] * b) for a, b in pts]


def ebrecher(px, trous):
    """mord des encoches dans un tranchant : les armes orques sont ebrechees"""
    for (x, y, r) in trous:
        for j in range(int((y - r) * U), int((y + r) * U) + 1):
            for i in range(int((x - r) * U), int((x + r) * U) + 1):
                if 0 <= i < N and 0 <= j < N:
                    dx, dy = i / U - x, j / U - y
                    if dx * dx + dy * dy <= r * r:
                        px[i, j] = (0, 0, 0, 0)


# =========================================================== elfes
def elven_dagger():
    img, px = neuf()
    p = ELFE
    poignee(px, p, (20, 48), (29, 39), demi=1.7, chevrons=4)
    g, nr = axe((20, 48), (29, 39))
    pommeau(px, p, 20, 48, -g[0], -g[1], r=2.0)
    lame = [(30.0, 38.0), (40.0, 32.0), (50.0, 26.0), (53.0, 13.0)]

    def large(t):
        if t < 0.14:
            return 1.4 + (t / 0.14) * 1.1
        if t < 0.58:
            return 2.5
        reste = max(0.0, 1.0 - (t - 0.58) / 0.42)
        return max(0.8, 2.5 * pw(reste, 0.5))

    # collerette doree
    d, _ = axe((29, 39), (30, 38))
    bloc(px, 30.2, 37.8, d[0], d[1], 2.6, 1.9, metal(p), pointe=0.6)
    trait(px, lame, large, lame_simple(p))
    return img


def elven_spear():
    img, px = neuf()
    p = ELFE
    hampe(px, p, (5, 59), (40, 24), demi=1.6, anneaux=(0.22, 0.52, 0.82))
    d, nr = axe((5, 59), (40, 24))
    # douille doree
    bloc(px, 41.2, 22.8, d[0], d[1], 3.0, 2.1, metal(p), pointe=0.45)
    fer = droite((43.5, 20.5), (58.5, 5.5))

    def large(t):
        if t < 0.30:
            return 0.9 + (t / 0.30) * 2.3        # elargissement en feuille
        reste = max(0.0, 1.0 - (t - 0.30) / 0.70)
        return max(0.5, 3.2 * pw(reste, 0.72))

    trait(px, fer, large, lame_double(p))
    return img


# =========================================================== nains
def dwarven_sword():
    img, px = neuf()
    p = NAIN
    poignee(px, p, (12, 52), (22, 42), demi=2.1, chevrons=3)
    d, nr = axe((12, 52), (22, 42))
    pommeau(px, p, 12, 52, -d[0], -d[1], r=3.0)
    garde_croix(px, p, 23.0, 41.0, d[0], d[1], demi=7.0, epais=1.6, courbe=1.0)
    lame = droite((24.5, 39.5), (54.0, 10.0))

    def large(t):
        if t < 0.06:
            return 3.0 + (t / 0.06) * 1.4
        if t < 0.80:
            return 4.4
        return max(0.5, 4.4 * pw(1.0 - (t - 0.80) / 0.20, 1.0))

    trait(px, lame, large, lame_double(p))
    return img


def dwarven_hammer():
    img, px = neuf()
    p = NAIN
    hampe(px, p, (8, 56), (40, 24), demi=2.0, anneaux=(0.32, 0.66))
    d, nr = axe((8, 56), (40, 24))
    c = (43.0, 21.0)
    # une masse carree, franche : on doit lire un marteau d'un coup d'oeil
    poly(px, loc(c, d, nr, [(-5.0, -6.5), (4.5, -6.5), (4.5, 6.5),
                            (-5.0, 6.5)]),
         rampe_fer(p), lum=d)
    # la face de frappe, cerclee de laiton
    poly(px, loc(c, d, nr, [(2.8, -6.6), (4.5, -6.6), (4.5, 6.6), (2.8, 6.6)]),
         rampe_metal(p), lum=nr)
    # le talon pointu a l'arriere
    poly(px, loc(c, d, nr, [(-5.0, -3.4), (-5.0, 3.4), (-9.2, 0.0)]),
         rampe_fer(p), lum=(-d[0], -d[1]))
    return img


def dwarven_axe():
    img, px = neuf()
    p = NAIN
    hampe(px, p, (8, 56), (40, 24), demi=2.0, anneaux=(0.30, 0.64))
    d, nr = axe((8, 56), (40, 24))
    c = (41.0, 23.0)
    vers = (-nr[0], -nr[1])          # la lumiere file vers le tranchant
    # hache barbue : corne en avant, long croissant, barbe qui revient
    # en creux vers la douille -- c'est ce creux qui fait lire une hache
    poly(px, loc(c, d, nr, [(3.5, -2.5), (5.8, -6.5), (9.0, -17.5),
                            (-11.0, -12.5), (-5.0, -9.0), (-4.0, -3.0)]),
         rampe_fer(p), lum=vers)
    # le fil, une arete vive sur tout le croissant
    poly(px, loc(c, d, nr, [(9.0, -17.5), (-11.0, -12.5), (-10.6, -10.9),
                            (8.4, -15.7)]),
         [p.clair, p.fil], lum=vers)
    # douille de laiton, courte : elle ne doit pas voler la vedette au fer
    poly(px, loc(c, d, nr, [(-3.2, -2.8), (3.2, -2.8), (3.2, 2.8),
                            (-3.2, 2.8)]),
         rampe_metal(p), lum=vers)
    return img


def dwarven_war_pick():
    img, px = neuf()
    p = NAIN
    hampe(px, p, (8, 56), (40, 24), demi=1.9, anneaux=(0.32, 0.66))
    d, nr = axe((8, 56), (40, 24))
    c = (42.5, 21.5)
    vers = (-nr[0], -nr[1])
    # le bec : une corne trapue qui part en avant et se recourbe
    poly(px, loc(c, d, nr, [(-2.6, -3.6), (2.6, -8.6), (7.4, -11.8),
                            (13.0, -16.4), (12.4, -12.2), (8.2, -7.0),
                            (4.0, -2.4), (1.6, 0.4)]),
         rampe_fer(p), lum=vers)
    # le marteau a l'oppose
    poly(px, loc(c, d, nr, [(-3.6, 2.6), (3.6, 2.6), (4.0, 4.4), (4.0, 8.2),
                            (-4.0, 8.2), (-4.0, 4.4)]),
         rampe_fer(p), lum=nr)
    poly(px, loc(c, d, nr, [(-3.4, -2.6), (3.4, -2.6), (3.4, 2.6),
                            (-3.4, 2.6)]),
         rampe_metal(p))
    return img


def man_sword():
    img, px = neuf()
    p = HOMME
    poignee(px, p, (10, 54), (20, 44), demi=1.8, chevrons=0)
    d, nr = axe((10, 54), (20, 44))
    pommeau(px, p, 10, 54, -d[0], -d[1], r=2.6)
    garde_croix(px, p, 21.0, 43.0, d[0], d[1], demi=6.6, epais=1.1)
    lame = droite((22.5, 41.5), (55.0, 9.0))

    def large(t):
        if t < 0.07:
            return 1.8 + (t / 0.07) * 1.2
        if t < 0.70:
            return 3.0 - (t - 0.07) / 0.63 * 0.5
        return max(0.5, 2.5 * pw(1.0 - (t - 0.70) / 0.30, 0.7))

    trait(px, lame, large, lame_double(p))
    return img


def man_greatsword():
    img, px = neuf()
    p = HOMME
    poignee(px, p, (5, 59), (19, 45), demi=1.9, chevrons=0)
    d, nr = axe((5, 59), (19, 45))
    pommeau(px, p, 5, 59, -d[0], -d[1], r=2.9)
    garde_croix(px, p, 20.5, 43.5, d[0], d[1], demi=8.6, epais=1.2, courbe=1.1)
    lame = droite((22.0, 42.0), (60.0, 4.0))

    def large(t):
        if t < 0.06:
            return 2.2 + (t / 0.06) * 1.4
        if t < 0.72:
            return 3.6 - (t - 0.06) / 0.66 * 0.7
        return max(0.5, 2.9 * pw(1.0 - (t - 0.72) / 0.28, 0.7))

    trait(px, lame, large, lame_double(p))
    return img


def man_dagger():
    img, px = neuf()
    p = HOMME
    poignee(px, p, (21, 43), (29, 35), demi=1.6, chevrons=0)
    d, nr = axe((21, 43), (29, 35))
    pommeau(px, p, 21, 43, -d[0], -d[1], r=2.0)
    garde_croix(px, p, 30.0, 34.0, d[0], d[1], demi=3.8, epais=0.9)
    lame = droite((31.0, 33.0), (49.0, 15.0))

    def large(t):
        if t < 0.10:
            return 1.3 + (t / 0.10) * 0.9
        if t < 0.66:
            return 2.2
        return max(0.5, 2.2 * pw(1.0 - (t - 0.66) / 0.34, 0.7))

    trait(px, lame, large, lame_double(p))
    return img


def man_spear():
    img, px = neuf()
    p = HOMME
    hampe(px, p, (5, 59), (41, 23), demi=1.8, anneaux=(0.30, 0.64))
    d, nr = axe((5, 59), (41, 23))
    bloc(px, 42.4, 21.6, d[0], d[1], 3.2, 2.2, metal(p), pointe=0.4)
    fer = droite((45.0, 19.0), (58.5, 5.5))

    def large(t):
        if t < 0.26:
            return 1.0 + (t / 0.26) * 1.9
        reste = max(0.0, 1.0 - (t - 0.26) / 0.74)
        return max(0.5, 2.9 * pw(reste, 0.68))

    trait(px, fer, large, lame_double(p))
    return img


# =========================================================== uruks
def uruk_scimitar():
    img, px = neuf()
    p = ORQUE
    poignee(px, p, (13, 51), (23, 41), demi=1.9, chevrons=5, ferree=False)
    d, nr = axe((13, 51), (23, 41))
    pommeau(px, p, 13, 51, -d[0], -d[1], r=2.3)
    garde_croix(px, p, 24.0, 40.0, d[0], d[1], demi=4.4, epais=1.1)
    lame = [(25.5, 38.5), (41.0, 31.0), (55.0, 23.0), (57.0, 6.0)]

    def large(t):
        if t < 0.10:
            return 1.8 + (t / 0.10) * 1.4
        if t < 0.70:
            return 3.2 + (t - 0.10) / 0.60 * 1.3    # le ventre s'elargit
        return max(0.7, 4.5 * pw(1.0 - (t - 0.70) / 0.30, 0.45))

    trait(px, lame, large, lame_simple(p, gorge=False))
    ebrecher(px, [(39, 29, 1.1), (47, 21, 0.9)])
    piquer(px, [(33, 33), (44, 25), (51, 14), (29, 36)], ROUILLE)
    return img


def uruk_cleaver():
    img, px = neuf()
    p = ORQUE
    poignee(px, p, (12, 52), (24, 40), demi=2.0, chevrons=5, ferree=False)
    d, nr = axe((12, 52), (24, 40))
    pommeau(px, p, 12, 52, -d[0], -d[1], r=2.4)
    c = (25.5, 38.5)

    # fendoir : dos droit et epais, tranchant qui s'evase, pointe tronquee.
    # On empile des aplats au lieu d'un degrade : a 64 pixels c'est plus net.
    dos_n = [(0.0, -3.0), (25.0, -4.4), (31.0, -1.0)]
    fil_n = [(0.0, 2.6), (26.0, 6.6), (33.0, 3.0)]

    def bande(h0, h1):
        """une bande entre deux hauteurs relatives (0 = dos, 1 = fil)"""
        haut = [(x, bd + (bf - bd) * h0)
                for (x, bd), (_, bf) in zip(dos_n, fil_n)]
        bas = [(x, bd + (bf - bd) * h1)
               for (x, bd), (_, bf) in zip(dos_n, fil_n)]
        return loc(c, d, nr, haut + bas[::-1])

    poly(px, bande(0.00, 0.16), [p.dos])
    poly(px, bande(0.16, 0.34), [p.gorge])
    poly(px, bande(0.34, 0.74), [p.moyen])
    poly(px, bande(0.74, 0.90), [p.clair])
    poly(px, bande(0.90, 1.00), [p.fil])
    ebrecher(px, [(44, 26, 1.1), (50, 20, 0.9)])
    piquer(px, [(33, 34), (41, 27), (47, 21), (37, 31)], ROUILLE)
    return img


def uruk_machete():
    img, px = neuf()
    p = ORQUE
    poignee(px, p, (18, 46), (28, 36), demi=1.8, chevrons=4, ferree=False)
    d, nr = axe((18, 46), (28, 36))
    pommeau(px, p, 18, 46, -d[0], -d[1], r=2.0)
    lame = [(29.5, 34.5), (39.0, 27.0), (49.0, 20.0), (54.0, 10.0)]

    def large(t):
        if t < 0.12:
            return 2.2 + (t / 0.12) * 1.3
        if t < 0.74:
            return 3.5 + (t - 0.12) / 0.62 * 0.9
        return max(0.7, 4.4 * pw(1.0 - (t - 0.74) / 0.26, 0.45))

    trait(px, lame, large, lame_simple(p, gorge=False))
    ebrecher(px, [(40, 25, 0.9)])
    piquer(px, [(34, 30), (44, 20), (38, 27)], ROUILLE)
    return img


def uruk_spear():
    img, px = neuf()
    p = ORQUE
    hampe(px, p, (5, 59), (41, 23), demi=1.8)
    c0 = droite((5, 59), (41, 23))
    # ligatures de cuir cru au lieu d'anneaux de fer
    for t in (0.24, 0.50, 0.76):
        x, y = bez(c0, t)
        dx, dy = tangente(c0, t)
        bloc(px, x, y, -dy, dx, 2.5, 0.9, cuir(p))
    d, nr = axe((5, 59), (41, 23))
    fer = droite((42.5, 21.5), (58.0, 6.0))

    def large(t):
        if t < 0.22:
            return 0.9 + (t / 0.22) * 1.7
        reste = max(0.0, 1.0 - (t - 0.22) / 0.78)
        return max(0.5, 2.6 * pw(reste, 0.55))

    trait(px, fer, large, lame_double(p))
    # barbelures : deux crochets a la base du fer
    c = (44.0, 20.0)
    poly(px, loc(c, d, nr, [(0.0, -2.2), (3.0, -6.0), (4.2, -4.0),
                            (1.6, -1.2)]), rampe_fer(p))
    poly(px, loc(c, d, nr, [(0.0, 2.2), (3.0, 6.0), (4.2, 4.0),
                            (1.6, 1.2)]), rampe_fer(p))
    piquer(px, [(48, 16), (52, 12)], ROUILLE)
    return img


def uruk_mace():
    img, px = neuf()
    p = ORQUE
    hampe(px, p, (8, 56), (41, 23), demi=1.9)
    c0 = droite((8, 56), (41, 23))
    for t in (0.22, 0.52, 0.80):
        x, y = bez(c0, t)
        dx, dy = tangente(c0, t)
        bloc(px, x, y, -dy, dx, 2.5, 0.9, cuir(p))
    d, nr = axe((8, 56), (41, 23))
    c = (44.0, 20.0)

    # masse a ailettes : une etoile d'un seul tenant, c'est la silhouette
    # qui doit parler. Un second passage plus petit creuse le biseau.
    import math as _m

    def etoile(dehors, dedans):
        pts = []
        for k in range(6):
            a1 = _m.radians(k * 60.0)
            pts.append((_m.cos(a1) * dehors, _m.sin(a1) * dehors))
            a2 = _m.radians(k * 60.0 + 30.0)
            pts.append((_m.cos(a2) * dedans, _m.sin(a2) * dedans))
        return pts

    poly(px, loc(c, d, nr, etoile(10.2, 4.8)), [p.dos, p.dos, p.gorge])
    poly(px, loc(c, d, nr, etoile(7.6, 3.4)),
         [p.gorge, p.moyen, p.clair, p.fil])
    piquer(px, [(43, 22), (48, 15), (45, 13)], ROUILLE)
    return img


ARMES = {
    "elven_dagger": elven_dagger,
    "elven_spear": elven_spear,
    "dwarven_sword": dwarven_sword,
    "dwarven_hammer": dwarven_hammer,
    "dwarven_axe": dwarven_axe,
    "dwarven_war_pick": dwarven_war_pick,
    "man_sword": man_sword,
    "man_greatsword": man_greatsword,
    "man_dagger": man_dagger,
    "man_spear": man_spear,
    "uruk_scimitar": uruk_scimitar,
    "uruk_cleaver": uruk_cleaver,
    "uruk_machete": uruk_machete,
    "uruk_spear": uruk_spear,
    "uruk_mace": uruk_mace,
}


def main():
    voulues = sys.argv[1:] or list(ARMES)
    faites = []
    for nom in voulues:
        if nom not in ARMES:
            print("inconnue :", nom)
            continue
        fin = reduire(ARMES[nom]())
        chemin = os.path.abspath(os.path.join(SORTIE, nom + ".png"))
        fin.save(chemin)
        faites.append((nom, fin))
        print("ecrit", nom)

    # planche de controle : 5 par ligne, sur fond de case d'inventaire
    if faites:
        col, z = 5, 5
        lig = (len(faites) + col - 1) // col
        pl = Image.new("RGBA", (col * S * z, lig * S * z), (139, 139, 139, 255))
        for i, (nom, im) in enumerate(faites):
            pl.alpha_composite(im.resize((S * z, S * z), Image.NEAREST),
                               ((i % col) * S * z, (i // col) * S * z))
        pl.save("/tmp/armes.png")
        print("planche /tmp/armes.png")


if __name__ == "__main__":
    main()
