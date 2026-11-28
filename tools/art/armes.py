#!/usr/bin/env python3
"""Dessine les armes du mod en 64x64.

On doit reconnaitre le peuple avant meme de lire le nom. Ce qui le dit,
ce n'est pas la couleur, c'est la monture :

  elfes   poignee sinueuse, garde en deux ailes de feuille, pommeau effile,
          lames courbes, acier blanc-bleu et or
  nains   poignee courte prise entre deux viroles, garde en bloc, pommeau
          a pans coupes, fers trapus, acier bleui et laiton
  hommes  cordelette enroulee bien visible, croisiere droite et mince,
          pommeau en roue, lames longues et droites, tout en fer gris
  uruks   lanieres de cuir cru inegales, garde tordue ou pas de garde,
          hampes gauchies, lames ebrechees et rouillees

Usage :  python3 tools/art/armes.py [nom_d_arme ...]
"""

import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import (ELFE, NAIN, HOMME, ORQUE, ROUILLE, S, U, N, pw,      # noqa
                   neuf, reduire, bez, tangente, droite, trait, bloc, poly,
                   forme, disque, lame_double, lame_simple, cuir, bois, metal,
                   rampe_fer, rampe_metal,
                   pommeau_feuille, pommeau_bloc, pommeau_roue, pommeau_pointe,
                   garde_feuille, garde_bloc, garde_croix, garde_tordue,
                   poignee_elfe, poignee_naine, poignee_homme, poignee_uruk,
                   hampe_elfe, hampe_naine, hampe_homme, hampe_uruk, piquer)

SORTIE = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                      "..", "..", "src", "main", "resources", "assets",
                      "ringsofash", "textures", "item")

# la lame elfique vire au bleu glacier quand des orques rodent
LUEUR = {ELFE.fil: (236, 253, 255, 255), ELFE.clair: (170, 236, 255, 255),
         ELFE.moyen: (110, 206, 246, 255), ELFE.gorge: (64, 157, 214, 255),
         ELFE.dos: (34, 100, 160, 255)}


def axe(a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    n = (dx * dx + dy * dy) ** 0.5 or 1.0
    d = (dx / n, dy / n)
    return d, (-d[1], d[0])


def bout(c):
    """direction et normale au bout d'une courbe"""
    d = tangente(c, 1.0)
    return d, (-d[1], d[0])


def loc(c, d, nrm, pts):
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
def elven_sword():
    img, px = neuf()
    p = ELFE
    poignee_elfe(px, p, (8, 56), (23, 42), demi=1.9, chevrons=6)
    d, _ = axe((8, 56), (23, 42))
    pommeau_feuille(px, p, 8, 56, -d[0], -d[1], r=2.6)
    garde_feuille(px, p, 24.0, 41.0, d[0], d[1], env=5.8)
    lame = [(26.0, 39.0), (42.0, 32.0), (56.0, 23.0), (59.5, 3.5)]

    def large(t):
        if t < 0.10:
            return 1.9 + (t / 0.10) * 1.5
        if t < 0.60:
            return 3.4 - ((t - 0.10) / 0.50) * 0.3
        return max(0.95, 3.1 * pw(1.0 - (t - 0.60) / 0.40, 0.5))

    trait(px, lame, large, lame_simple(p))
    return img


def elven_dagger():
    img, px = neuf()
    p = ELFE
    poignee_elfe(px, p, (18, 48), (29, 38), demi=1.6, chevrons=4)
    d, _ = axe((18, 48), (29, 38))
    pommeau_feuille(px, p, 18, 48, -d[0], -d[1], r=2.1)
    garde_feuille(px, p, 30.0, 37.0, d[0], d[1], env=3.9)
    lame = [(31.5, 35.5), (40.0, 30.0), (49.0, 24.0), (52.0, 11.0)]

    def large(t):
        if t < 0.14:
            return 1.4 + (t / 0.14) * 1.2
        if t < 0.58:
            return 2.6
        return max(0.8, 2.6 * pw(1.0 - (t - 0.58) / 0.42, 0.5))

    trait(px, lame, large, lame_simple(p))
    return img


def elven_spear():
    img, px = neuf()
    p = ELFE
    hampe_elfe(px, p, (5, 59), (39, 25), demi=1.5)
    d, nr = axe((5, 59), (39, 25))
    # douille en calice
    forme(px, 40.5, 23.5, d[0], d[1],
          [(-2.4, -2.4), (2.6, -1.4), (2.6, 1.4), (-2.4, 2.4)],
          rampe_metal(p))
    fer = droite((42.5, 21.5), (58.5, 5.5))

    def large(t):
        if t < 0.28:
            return 0.9 + (t / 0.28) * 2.5
        return max(0.5, 3.4 * pw(1.0 - (t - 0.28) / 0.72, 0.62))

    trait(px, fer, large, lame_double(p))
    # nervure d'or au coeur de la feuille
    trait(px, fer, lambda t: 0.55 if 0.14 < t < 0.68 else 0.0, metal(p))
    return img


# =========================================================== nains
def dwarven_sword():
    img, px = neuf()
    p = NAIN
    poignee_naine(px, p, (12, 52), (22.5, 41.5), demi=2.4)
    d, _ = axe((12, 52), (22.5, 41.5))
    pommeau_bloc(px, p, 10.8, 53.2, -d[0], -d[1], r=3.0)
    garde_bloc(px, p, 24.0, 40.0, d[0], d[1], demi=5.8, epais=1.7)
    lame = droite((25.6, 38.4), (53.0, 11.0))

    def large(t):
        if t < 0.05:
            return 3.0 + (t / 0.05) * 1.3
        if t < 0.82:
            return 4.3
        return max(0.5, 4.3 * pw(1.0 - (t - 0.82) / 0.18, 1.0))

    trait(px, lame, large, lame_double(p))
    return img


def dwarven_hammer():
    img, px = neuf()
    p = NAIN
    hampe_naine(px, p, (8, 56), (40, 24), demi=2.3)
    d, nr = axe((8, 56), (40, 24))
    c = (43.0, 21.0)
    forme(px, c[0], c[1], d[0], d[1],
          [(-5.0, -6.6), (4.6, -6.6), (4.6, 6.6), (-5.0, 6.6)],
          rampe_fer(p), lum=d)
    forme(px, c[0], c[1], d[0], d[1],
          [(2.8, -6.7), (4.6, -6.7), (4.6, 6.7), (2.8, 6.7)],
          rampe_metal(p), lum=nr)
    forme(px, c[0], c[1], d[0], d[1],
          [(-5.0, -3.4), (-5.0, 3.4), (-9.2, 0.0)],
          rampe_fer(p), lum=(-d[0], -d[1]))
    return img


def dwarven_axe():
    img, px = neuf()
    p = NAIN
    hampe_naine(px, p, (8, 56), (40, 24), demi=2.3)
    d, nr = axe((8, 56), (40, 24))
    c = (41.0, 23.0)
    vers = (-nr[0], -nr[1])
    # hache barbue : coin franc, tranchant presque droit, barbe en retrait
    forme(px, c[0], c[1], d[0], d[1],
          [(3.5, -2.5), (5.8, -6.5), (9.0, -17.5), (-11.0, -12.5),
           (-5.0, -9.0), (-4.0, -3.0)], rampe_fer(p), lum=vers)
    forme(px, c[0], c[1], d[0], d[1],
          [(9.0, -17.5), (-11.0, -12.5), (-10.6, -10.9), (8.4, -15.7)],
          [p.clair, p.fil], lum=vers)
    forme(px, c[0], c[1], d[0], d[1],
          [(-3.2, -2.8), (3.2, -2.8), (3.2, 2.8), (-3.2, 2.8)],
          rampe_metal(p), lum=vers)
    return img


def dwarven_war_pick():
    img, px = neuf()
    p = NAIN
    hampe_naine(px, p, (8, 56), (39, 25), demi=2.2)
    d, nr = axe((8, 56), (39, 25))
    c = (42.0, 22.0)
    vers = (-nr[0], -nr[1])
    forme(px, c[0], c[1], d[0], d[1],
          [(-2.6, -3.6), (2.6, -8.6), (7.4, -11.8), (13.0, -16.4),
           (12.4, -12.2), (8.2, -7.0), (4.0, -2.4), (1.6, 0.4)],
          rampe_fer(p), lum=vers)
    forme(px, c[0], c[1], d[0], d[1],
          [(-3.6, 2.6), (3.6, 2.6), (4.0, 4.4), (4.0, 8.2), (-4.0, 8.2),
           (-4.0, 4.4)], rampe_fer(p), lum=nr)
    forme(px, c[0], c[1], d[0], d[1],
          [(-3.4, -2.6), (3.4, -2.6), (3.4, 2.6), (-3.4, 2.6)],
          rampe_metal(p))
    return img


# =========================================================== hommes
def man_sword():
    img, px = neuf()
    p = HOMME
    poignee_homme(px, p, (12, 52), (21, 43), demi=1.7)
    d, _ = axe((12, 52), (21, 43))
    pommeau_roue(px, p, 10.6, 53.4, -d[0], -d[1], r=2.9)
    garde_croix(px, p, 22.0, 42.0, d[0], d[1], demi=6.8, epais=1.0)
    lame = droite((23.5, 40.5), (55.0, 9.0))

    def large(t):
        if t < 0.06:
            return 1.8 + (t / 0.06) * 1.2
        if t < 0.72:
            return 3.0 - (t - 0.06) / 0.66 * 0.6
        return max(0.5, 2.4 * pw(1.0 - (t - 0.72) / 0.28, 0.7))

    trait(px, lame, large, lame_double(p))
    return img


def man_greatsword():
    img, px = neuf()
    p = HOMME
    poignee_homme(px, p, (7, 57), (20, 44), demi=1.8)
    d, _ = axe((7, 57), (20, 44))
    pommeau_roue(px, p, 5.6, 58.4, -d[0], -d[1], r=3.2)
    garde_croix(px, p, 21.0, 43.0, d[0], d[1], demi=9.0, epais=1.1, courbe=1.2)
    lame = droite((22.5, 41.5), (60.0, 4.0))

    def large(t):
        if t < 0.05:
            return 2.2 + (t / 0.05) * 1.4
        if t < 0.74:
            return 3.6 - (t - 0.05) / 0.69 * 0.8
        return max(0.5, 2.8 * pw(1.0 - (t - 0.74) / 0.26, 0.7))

    trait(px, lame, large, lame_double(p))
    return img


def man_dagger():
    img, px = neuf()
    p = HOMME
    poignee_homme(px, p, (22, 42), (29, 35), demi=1.5)
    d, _ = axe((22, 42), (29, 35))
    pommeau_roue(px, p, 21.0, 43.0, -d[0], -d[1], r=2.2)
    garde_croix(px, p, 30.0, 34.0, d[0], d[1], demi=3.9, epais=0.9)
    lame = droite((31.0, 33.0), (49.0, 15.0))

    def large(t):
        if t < 0.10:
            return 1.3 + (t / 0.10) * 0.9
        if t < 0.68:
            return 2.2
        return max(0.5, 2.2 * pw(1.0 - (t - 0.68) / 0.32, 0.7))

    trait(px, lame, large, lame_double(p))
    return img


def man_spear():
    img, px = neuf()
    p = HOMME
    hampe_homme(px, p, (5, 59), (41, 23), demi=1.8)
    d, nr = axe((5, 59), (41, 23))
    bloc(px, 42.4, 21.6, d[0], d[1], 3.0, 2.2, metal(p), pointe=0.35)
    fer = droite((45.0, 19.0), (58.5, 5.5))

    def large(t):
        if t < 0.24:
            return 1.0 + (t / 0.24) * 1.8
        return max(0.5, 2.8 * pw(1.0 - (t - 0.24) / 0.76, 0.66))

    trait(px, fer, large, lame_double(p))
    return img


# =========================================================== uruks
def uruk_scimitar():
    img, px = neuf()
    p = ORQUE
    poignee_uruk(px, p, (13, 51), (24, 40), demi=2.1)
    d, _ = axe((13, 51), (24, 40))
    pommeau_pointe(px, p, 13, 51, -d[0], -d[1], r=2.4)
    garde_tordue(px, p, 25.0, 39.0, d[0], d[1], demi=4.2)
    lame = [(26.5, 37.5), (41.0, 30.0), (55.0, 22.0), (57.0, 6.0)]

    def large(t):
        if t < 0.10:
            return 1.8 + (t / 0.10) * 1.4
        if t < 0.70:
            return 3.2 + (t - 0.10) / 0.60 * 1.3
        return max(0.7, 4.5 * pw(1.0 - (t - 0.70) / 0.30, 0.45))

    trait(px, lame, large, lame_simple(p, gorge=False))
    ebrecher(px, [(39, 29, 1.1), (47, 20, 0.9)])
    piquer(px, [(33, 33), (44, 24), (51, 13), (29, 35)], ROUILLE)
    return img


def uruk_cleaver():
    img, px = neuf()
    p = ORQUE
    poignee_uruk(px, p, (12, 52), (24, 40), demi=2.2)
    d, nr = axe((12, 52), (24, 40))
    pommeau_pointe(px, p, 12, 52, -d[0], -d[1], r=2.5)
    c = (25.5, 38.5)
    dos_n = [(0.0, -3.0), (25.0, -4.4), (31.0, -1.0)]
    fil_n = [(0.0, 2.6), (26.0, 6.6), (33.0, 3.0)]

    def bande(h0, h1):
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
    poignee_uruk(px, p, (18, 46), (28, 36), demi=1.9)
    d, _ = axe((18, 46), (28, 36))
    pommeau_pointe(px, p, 18, 46, -d[0], -d[1], r=2.1)
    lame = [(29.5, 34.5), (39.0, 27.0), (49.0, 20.0), (54.0, 10.0)]

    def large(t):
        if t < 0.12:
            return 2.2 + (t / 0.12) * 1.3
        if t < 0.74:
            return 3.5 + (t - 0.12) / 0.62 * 0.9
        return max(0.7, 4.4 * pw(1.0 - (t - 0.74) / 0.26, 0.45))

    trait(px, lame, large, lame_simple(p, gorge=False))
    ebrecher(px, [(41, 25, 0.9)])
    piquer(px, [(34, 30), (45, 20), (38, 26)], ROUILLE)
    return img


def uruk_spear():
    img, px = neuf()
    p = ORQUE
    c0 = hampe_uruk(px, p, (5, 59), (41, 23), demi=1.9)
    d, nr = bout(c0)
    c = (43.0, 21.0)
    fer = droite((42.5, 21.5), (58.0, 6.0))

    def large(t):
        if t < 0.22:
            return 0.9 + (t / 0.22) * 1.8
        return max(0.5, 2.7 * pw(1.0 - (t - 0.22) / 0.78, 0.55))

    trait(px, fer, large, lame_double(p))
    for s in (-1, 1):
        forme(px, c[0], c[1], d[0], d[1],
              [(0.0, 2.2 * s), (3.2, 6.2 * s), (4.4, 4.0 * s), (1.6, 1.2 * s)],
              rampe_fer(p))
    piquer(px, [(48, 16), (52, 12)], ROUILLE)
    return img


def uruk_mace():
    img, px = neuf()
    p = ORQUE
    c0 = hampe_uruk(px, p, (8, 56), (41, 23), demi=1.9)
    d, nr = bout(c0)
    c = (44.0, 20.0)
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
    "elven_sword": elven_sword,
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
        fin.save(os.path.abspath(os.path.join(SORTIE, nom + ".png")))
        faites.append((nom, fin))
        if nom == "elven_sword":
            # la variante qui brille, tiree de la meme geometrie
            bleu = fin.copy()
            bp = bleu.load()
            for y in range(S):
                for x in range(S):
                    if bp[x, y] in LUEUR:
                        bp[x, y] = LUEUR[bp[x, y]]
            bleu.save(os.path.abspath(
                os.path.join(SORTIE, "elven_sword_glow.png")))
        print("ecrit", nom)

    if faites:
        col, z = 4, 5
        lig = (len(faites) + col - 1) // col
        pl = Image.new("RGBA", (col * S * z, lig * S * z), (139, 139, 139, 255))
        for i, (nom, im) in enumerate(faites):
            pl.alpha_composite(im.resize((S * z, S * z), Image.NEAREST),
                               ((i % col) * S * z, (i // col) * S * z))
        pl.save("/tmp/armes.png")
        print("planche /tmp/armes.png")


if __name__ == "__main__":
    main()
