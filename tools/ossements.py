#!/usr/bin/env python3
"""Ossements : textures, modeles, blockstates, items, loot et traductions.

Quatorze blocs : trois cranes, deux cages thoraciques, cinq bouts d'os,
trois squelettes entiers et une carcasse a moitie decharnee.

Autonome : N'EST PAS appele par build.py (qui efface assets/ et data/ avant
de tout regenerer) -> a relancer apres un build.py.
Usage : python3 tools/ossements.py
"""
import json
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'ringsofash')
D = os.path.join(ROOT, 'data', 'ringsofash')
TEX = os.path.join(A, 'textures', 'block')
for p in (TEX, A + '/models/block', A + '/models/item', A + '/blockstates', D + '/loot_table/blocks'):
    os.makedirs(p, exist_ok=True)


def wj(path, obj):
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, separators=(',', ':'))


# ---------------------------------------------------------------- textures
def clamp(v):
    return max(0, min(255, int(v)))


def bruit(c, r, n):
    return tuple(clamp(c[i] + r.randint(-n, n)) for i in range(3))


def os_tex(base, graine, usure=1.0):
    """Une plaque d'os qui a vecu : grain serre, fissures profondes, piqures,
    eclats sur les aretes et taches de terre. L'usure multiplie tout ca."""
    r = random.Random(graine)
    im = Image.new('RGB', (16, 16))
    sombre = tuple(clamp(v * 0.55) for v in base)
    tres = tuple(clamp(v * 0.34) for v in base)
    terre = (clamp(base[0] * 0.52), clamp(base[1] * 0.40), clamp(base[2] * 0.26))

    # le fond : du grain, plus clair en haut, plus creuse en bas
    for y in range(16):
        for x in range(16):
            c = bruit(base, r, 6)
            c = tuple(clamp(v + 10 - y * 1.1) for v in c)
            im.putpixel((x, y), c)

    # de larges nuances, pour que la surface ne soit pas uniforme
    for _ in range(int(3 * usure)):
        cx, cy = r.randint(0, 15), r.randint(0, 15)
        ry = r.randint(3, 6)
        ton = r.choice((-13, -8, 7, 11))
        for y in range(max(0, cy - ry), min(16, cy + ry)):
            for x in range(max(0, cx - ry), min(16, cx + ry)):
                if (x - cx) ** 2 + (y - cy) ** 2 <= ry * ry:
                    c = im.getpixel((x, y))
                    im.putpixel((x, y), tuple(clamp(v + ton) for v in c))

    # les fissures : elles partent d'un bord et serpentent
    for _ in range(int(7 * usure)):
        bord = r.randint(0, 3)
        x, y = (r.randint(0, 15), 0) if bord == 0 else (r.randint(0, 15), 15) if bord == 1 \
            else (0, r.randint(0, 15)) if bord == 2 else (15, r.randint(0, 15))
        dx, dy = (0, 1) if bord == 0 else (0, -1) if bord == 1 else (1, 0) if bord == 2 else (-1, 0)
        for k in range(r.randint(4, 11)):
            if not (0 <= x < 16 and 0 <= y < 16):
                break
            im.putpixel((x, y), bruit(tres if k % 3 else sombre, r, 9))
            if r.random() < 0.4:                       # la fissure s'elargit par endroits
                nx, ny = x + dy, y + dx
                if 0 <= nx < 16 and 0 <= ny < 16:
                    im.putpixel((nx, ny), bruit(sombre, r, 9))
            x += dx + (r.choice((-1, 0, 1)) if dx == 0 else 0)
            y += dy + (r.choice((-1, 0, 1)) if dy == 0 else 0)

    # les piqures : l'os se mange par petits trous
    for _ in range(int(16 * usure)):
        x, y = r.randint(0, 15), r.randint(0, 15)
        im.putpixel((x, y), bruit(sombre, r, 12))
        if r.random() < 0.28 and x < 15:
            im.putpixel((x + 1, y), bruit(sombre, r, 12))

    # les taches de terre et de vieux sang
    for _ in range(int(3 * usure)):
        cx, cy = r.randint(1, 14), r.randint(1, 14)
        for _k in range(r.randint(5, 12)):
            if 0 <= cx < 16 and 0 <= cy < 16:
                c = im.getpixel((cx, cy))
                im.putpixel((cx, cy), tuple(clamp(c[i] * 0.55 + terre[i] * 0.45) for i in range(3)))
            cx += r.choice((-1, 0, 1))
            cy += r.choice((-1, 0, 1))

    # les aretes ebrechees
    for x in range(16):
        if r.random() < 0.45 * usure:
            im.putpixel((x, 0), bruit(sombre, r, 10))
        if r.random() < 0.45 * usure:
            im.putpixel((x, 15), bruit(tres, r, 8))
    for y in range(16):
        if r.random() < 0.35 * usure:
            im.putpixel((0, y), bruit(sombre, r, 10))
        if r.random() < 0.35 * usure:
            im.putpixel((15, y), bruit(sombre, r, 10))
    return im


def sutures(base, graine):
    """le dessus d'un crane : les sutures cranniennes en zigzag"""
    im = os_tex(base, graine, 1.0)
    r = random.Random(graine + 100)
    trait = tuple(clamp(v * 0.42) for v in base)
    x = 8
    for y in range(1, 15):                               # la suture sagittale
        im.putpixel((max(0, min(15, x)), y), bruit(trait, r, 8))
        x += r.choice((-1, 0, 0, 1))
    y = 5                                                # la coronale, en travers
    for x in range(2, 14):
        im.putpixel((x, max(0, min(15, y))), bruit(trait, r, 8))
        y += r.choice((-1, 0, 0, 1))
    return im


def visage(base, graine, genre):
    """
    Le devant d'un crane, bati comme la tete du squelette vanilla : le visage
    est dessine dans la texture, pas empile en boites. C'est ce qui le rend
    lisible a trois blocs de distance.
    """
    im = os_tex(base, graine, 0.8)
    r = random.Random(graine + 7)
    noir = (16, 14, 12)
    creux = tuple(clamp(v * 0.30) for v in base)

    def bloc(x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1):
                if 0 <= x < 16 and 0 <= y < 16:
                    im.putpixel((x, y), bruit(c, r, 6))

    if genre == 'homme':
        bloc(3, 5, 7, 9, noir)                           # orbite gauche
        bloc(9, 5, 13, 9, noir)
        bloc(3, 4, 7, 5, creux)                          # l'ombre sous l'arcade
        bloc(9, 4, 13, 5, creux)
        bloc(7, 8, 9, 11, noir)                          # la cavite nasale
        bloc(4, 12, 12, 14, creux)                       # la rangee de dents
        for x in range(5, 12, 2):
            bloc(x, 12, x + 1, 14, noir)
    elif genre == 'orque':
        bloc(2, 5, 7, 8, noir)                           # orbites basses et larges
        bloc(9, 5, 14, 8, noir)
        bloc(3, 4, 13, 5, creux)                         # un front lourd
        bloc(7, 8, 9, 10, noir)
        bloc(3, 11, 13, 14, creux)                       # une gueule pleine de crocs
        for x in range(3, 13, 2):
            bloc(x, 11, x + 1, 14, noir)
        bloc(3, 12, 5, 16, base)                         # les deux defenses qui remontent
        bloc(11, 12, 13, 16, base)
    else:                                                # bete : museau etroit
        bloc(2, 3, 6, 7, noir)                           # orbites sur les cotes
        bloc(10, 3, 14, 7, noir)
        bloc(6, 9, 10, 12, creux)                        # les naseaux
        bloc(6, 9, 7, 11, noir)
        bloc(9, 9, 10, 11, noir)
        bloc(5, 13, 11, 15, creux)
        for x in range(5, 11, 2):
            bloc(x, 13, x + 1, 15, noir)
    return im


def chair_tex(graine):
    """de la viande qui a tourne : rouge sombre, veines plus claires, croutes"""
    r = random.Random(graine)
    im = Image.new('RGB', (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), bruit((104, 40, 38), r, 9))
    for _ in range(7):
        x, y = r.randint(0, 15), r.randint(0, 15)
        for k in range(r.randint(4, 9)):
            if 0 <= x < 16 and 0 <= y < 16:
                im.putpixel((x, y), bruit((148, 76, 62), r, 12))
            x += r.choice((-1, 0, 1, 1))
            y += r.choice((-1, 0, 1))
    for _ in range(14):                                  # les croutes sechees
        x, y = r.randint(0, 15), r.randint(0, 15)
        im.putpixel((x, y), bruit((58, 20, 20), r, 10))
    return im


def peau_tex(graine):
    """un cuir seche : poil ras, pliures et plaques pelees"""
    r = random.Random(graine)
    im = Image.new('RGB', (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), bruit((92, 70, 48), r, 8))
    for _ in range(6):                                   # les pliures
        y = r.randint(1, 14)
        for x in range(16):
            im.putpixel((x, max(0, min(15, y))), bruit((62, 46, 32), r, 9))
            y += r.choice((-1, 0, 0, 1))
    for _ in range(3):                                   # des plaques pelees
        cx, cy = r.randint(2, 13), r.randint(2, 13)
        for y in range(max(0, cy - 2), min(16, cy + 2)):
            for x in range(max(0, cx - 2), min(16, cx + 2)):
                im.putpixel((x, y), bruit((124, 98, 70), r, 10))
    return im


CLAIR, VIEUX = (222, 215, 192), (190, 175, 136)

TEXTURES = {
    'os': os_tex(CLAIR, 1, 1.0),
    'os_b': os_tex(CLAIR, 3, 1.3),               # une seconde coupe, pour casser la repetition
    'os_vieux': os_tex(VIEUX, 7, 1.5),
    'os_vieux_b': os_tex(VIEUX, 9, 1.8),
    'os_sombre': os_tex((74, 68, 56), 11, 0.7),
    'os_brule': os_tex((98, 90, 80), 17, 2.0),
    'crane_dessus': sutures(CLAIR, 21),
    'crane_dessus_vieux': sutures(VIEUX, 23),
    'visage_homme': visage(CLAIR, 31, 'homme'),
    'visage_orque': visage(VIEUX, 37, 'orque'),
    'visage_bete': visage(CLAIR, 41, 'bete'),
    'chair': chair_tex(23),
    'peau': peau_tex(29),
}
for n, im in TEXTURES.items():
    im.save(os.path.join(TEX, 'bone_%s.png' % n))


# ---------------------------------------------------------------- modeles
def tex(n):
    return 'ringsofash:block/bone_' + n


class M:
    """un petit assembleur de boites, comme pour le mobilier nain"""

    def __init__(self, *noms):
        self.el = []
        self.t = {n: tex(n) for n in noms}
        self.t['particle'] = tex(noms[0])

    PERMIS = (-45.0, -22.5, 0.0, 22.5, 45.0)

    @staticmethod
    def _angle(a):
        """Minecraft n'accepte que cinq angles : hors de cette liste, le modele
        est rejete et le bloc s'affiche en damier mauve."""
        return min(M.PERMIS, key=lambda v: abs(v - a))

    def box(self, a, b, n, rot=None):
        f = {d: {'texture': '#' + n} for d in ('north', 'south', 'east', 'west', 'up', 'down')}
        e = {'from': [round(v, 2) for v in a], 'to': [round(v, 2) for v in b], 'faces': f}
        if rot:
            e['rotation'] = {'origin': [round(v, 2) for v in rot[0]], 'axis': rot[1],
                             'angle': M._angle(rot[2])}
        self.el.append(e)
        return self

    def face(self, a, b, n, cotes, rot=None):
        """une boite dont certaines faces portent une autre texture, etalee en
        entier : c'est ainsi qu'on plaque un visage sur un crane"""
        f = {d: {'texture': '#' + n} for d in ('north', 'south', 'east', 'west', 'up', 'down')}
        for d, nc in cotes.items():
            f[d] = {'texture': '#' + nc, 'uv': [0, 0, 16, 16]}
        e = {'from': [round(v, 2) for v in a], 'to': [round(v, 2) for v in b], 'faces': f}
        if rot:
            e['rotation'] = {'origin': [round(v, 2) for v in rot[0]], 'axis': rot[1],
                             'angle': M._angle(rot[2])}
        self.el.append(e)
        return self

    def json(self):
        return {'parent': 'minecraft:block/block', 'textures': self.t,
                'ambientocclusion': False, 'elements': self.el}


def cote(m, a, b, n, rot=None, miroir=True):
    """pose une boite et sa jumelle de l'autre cote de l'axe x = 8"""
    m.box(a, b, n, rot)
    if miroir:
        r2 = None
        if rot:
            r2 = ([16 - rot[0][0], rot[0][1], rot[0][2]], rot[1], -rot[2] if rot[1] != 'x' else rot[2])
        m.box((16 - b[0], a[1], a[2]), (16 - a[0], b[1], b[2]), n, r2)


# ------------------------------------------------------------- les cranes
# Batis comme la tete du squelette vanilla : un cube, et le visage dans la
# texture. Empiler des boites pour les orbites ne se voyait pas a trois pas.
def crane_homme():
    m = M('os_b', 'visage_homme', 'crane_dessus', 'os_vieux')
    m.face((4.5, 1.2, 4), (11.5, 7.4, 11.5), 'os_b',
           {'north': 'visage_homme', 'up': 'crane_dessus'})
    m.box((5.0, 0, 4.6), (11.0, 1.4, 10.6), 'os_vieux')           # la machoire, tombee dessous
    m.box((5.2, 0.9, 4.2), (10.8, 1.9, 5.2), 'os_vieux')          # le menton qui avance
    return m


def crane_orque():
    m = M('os_vieux_b', 'visage_orque', 'crane_dessus_vieux', 'os')
    m.face((3.6, 1.4, 3.6), (12.4, 8.2, 12.4), 'os_vieux_b',
           {'north': 'visage_orque', 'up': 'crane_dessus_vieux'})
    m.box((4.4, 0, 4.2), (11.6, 1.6, 11.4), 'os_vieux_b')
    cote(m, (4.6, 1.6, 2.6), (6.0, 5.4, 3.9), 'os',
         rot=([5.3, 1.6, 3.3], 'z', -22.5))                       # les defenses
    return m


def crane_bete():
    m = M('os_b', 'visage_bete', 'crane_dessus', 'os_vieux')
    m.face((4.6, 1.0, 7.2), (11.4, 7.4, 13.4), 'os_b',
           {'up': 'crane_dessus'})                                # la boite cranienne
    m.face((6.0, 1.0, 1.0), (10.0, 5.2, 7.6), 'os_b',
           {'north': 'visage_bete'})                              # le long chanfrein
    m.box((6.2, 0, 1.4), (9.8, 1.2, 7.4), 'os_vieux')             # la machoire
    for k, (dy, dz, ang) in enumerate(((6.4, 9.0, 45), (9.2, 11.0, 22.5))):
        cote(m, (4.2 - k * 0.5, dy, dz), (5.8 - k * 0.5, dy + 3.4, dz + 1.6), 'os_vieux',
             rot=([5.0, dy, dz + 0.8], 'x', ang))                 # les cornes, en deux troncons
    return m


# ------------------------------------------------------- cages thoraciques
def _cote_thorax(m, z, haut, n, manquant=()):
    """une paire de cotes en arc : un montant incline puis une arche"""
    for s in (0, 1):
        if s in manquant:
            continue
        x0 = 3.2 if s == 0 else 11.4
        m.box((x0, 1.2, z), (x0 + 1.4, haut, z + 1.2), n,
              ([x0 + 0.7, haut, z], 'z', 22.5 if s == 0 else -22.5))
        xa = 4.2 if s == 0 else 8.0
        m.box((xa, haut - 0.6, z), (xa + 3.8, haut + 0.8, z + 1.2), n,
              ([xa + 3.8 if s == 0 else xa, haut, z], 'z', -22.5 if s == 0 else 22.5))


def thorax():
    m = M('os', 'os_vieux')
    m.box((7, 0, 2), (9, 1.8, 14), 'os_vieux')                    # la colonne
    for i in range(5):
        _cote_thorax(m, 3.0 + i * 2.1, 6.0 + (0.8 if i in (1, 2) else 0), 'os')
    m.box((6, 0, 1.2), (10, 2.4, 3.2), 'os_vieux')                # le bassin
    return m


def thorax_brise():
    m = M('os_vieux', 'os', 'os_sombre')
    m.box((7, 0, 3), (9, 1.6, 12), 'os_vieux')
    for i, (z, manq) in enumerate(((3.4, ()), (5.5, (1,)), (7.6, ()), (9.7, (0,)))):
        _cote_thorax(m, z, 5.4, 'os_vieux', manq)
    m.box((2.4, 0, 11.6), (7.0, 1.2, 12.9), 'os',                 # une cote cassee par terre
          ([4.7, 0.6, 12.2], 'y', 22.5))
    m.box((9.5, 0, 4.2), (13.4, 1.0, 5.2), 'os_sombre',
          ([11.4, 0.5, 4.7], 'y', -45))
    return m


# ---------------------------------------------------------- les bouts d'os
def femur():
    m = M('os')
    m.box((3.4, 0, 7.1), (12.6, 1.9, 8.9), 'os')
    for x in (2.6, 11.6):
        m.box((x, 0, 6.3), (x + 1.8, 2.5, 9.7), 'os')
    return m


def esquilles():
    r = random.Random(5)
    m = M('os', 'os_vieux')
    for i in range(6):
        x = 2 + r.randint(0, 9)
        z = 2 + r.randint(0, 10)
        lg = 2.2 + r.random() * 3.4
        m.box((x, 0, z), (x + lg, 0.8 + r.random() * 0.7, z + 1.0), 'os' if i % 2 else 'os_vieux',
              ([x + lg / 2, 0.4, z + 0.5], 'y', r.choice((0, 22.5, -22.5, 45, -45))))
    return m


def cotes_eparses():
    m = M('os', 'os_vieux')
    for i, (x, z, a) in enumerate(((2.6, 3.0, 22.5), (6.0, 7.4, -45), (8.4, 2.2, 45))):
        n = 'os' if i != 1 else 'os_vieux'
        m.box((x, 0, z), (x + 5.4, 1.0, z + 1.1), n, ([x + 2.7, 0.5, z + 0.5], 'y', a))
        m.box((x + 4.8, 0, z - 1.6), (x + 7.4, 1.0, z - 0.5), n,
              ([x + 4.8, 0.5, z - 0.5], 'y', a - 22.5))
    return m


def machoire():
    m = M('os', 'os_vieux')
    m.box((6.2, 0, 3.2), (9.8, 1.4, 4.6), 'os')                   # le menton
    for s in (0, 1):
        x = 4.0 if s == 0 else 9.4
        m.box((x, 0, 4.0), (x + 2.6, 1.4, 10.4), 'os',
              ([x + 1.3, 0.7, 4.6], 'y', 22.5 if s == 0 else -22.5))
    m.box((6.4, 1.3, 3.4), (9.6, 2.3, 4.3), 'os_vieux')           # les dents de devant
    return m


def corne():
    m = M('os_vieux', 'os')
    pas = [(3.0, 11.0, 3.2, 0), (6.0, 9.2, 2.6, 22.5), (8.6, 7.8, 2.0, 45), (10.6, 6.8, 1.4, 45)]
    for (x, z, e, a) in pas:
        m.box((x, 0, z), (x + 3.4, e * 0.6, z + e), 'os_vieux',
              ([x + 1.7, 0.3, z + e / 2], 'y', a))
    return m


# ----------------------------------------------------------- les squelettes
def squelette_homme():
    m = M('os', 'os_vieux', 'os_sombre')
    m.box((6.2, 0, 1.4), (9.8, 3.2, 4.8), 'os')                   # le crane
    cote(m, (6.6, 1.6, 1.15), (7.6, 2.6, 1.6), 'os_sombre')
    m.box((7.2, 0, 4.8), (8.8, 1.2, 6.2), 'os_vieux')             # les vertebres du cou
    m.box((7.0, 0, 6.2), (9.0, 1.4, 11.4), 'os_vieux')            # la colonne
    for i in range(3):                                            # les cotes, a plat
        z = 6.6 + i * 1.6
        cote(m, (3.6, 0, z), (7.2, 0.9, z + 1.0), 'os',
             rot=([7.2, 0.45, z + 0.5], 'y', 22.5))
    m.box((6.0, 0, 11.0), (10.0, 1.6, 12.8), 'os_vieux')          # le bassin
    cote(m, (1.8, 0, 6.0), (4.0, 1.0, 11.2), 'os',                # les bras ouverts
         rot=([4.0, 0.5, 6.0], 'y', -22.5))
    cote(m, (5.6, 0, 12.6), (7.4, 1.2, 15.6), 'os')               # les jambes
    return m


def squelette_orque():
    m = M('os_vieux', 'os', 'os_sombre')
    m.box((5.6, 0, 1.2), (10.4, 3.8, 5.4), 'os_vieux')
    cote(m, (6.0, 2.0, 0.95), (7.2, 3.1, 1.45), 'os_sombre')
    cote(m, (6.0, 0, 0.6), (7.0, 1.6, 1.4), 'os', rot=([6.5, 0.8, 1.0], 'y', 22.5))
    m.box((6.8, 0, 5.4), (9.2, 1.6, 11.8), 'os_vieux')
    for i in range(3):
        z = 5.8 + i * 1.8
        cote(m, (3.0, 0, z), (7.0, 1.0, z + 1.2), 'os_vieux',
             rot=([7.0, 0.5, z + 0.6], 'y', 22.5))
    m.box((5.4, 0, 11.4), (10.6, 1.8, 13.4), 'os_vieux')
    m.box((11.0, 0, 4.0), (13.2, 1.2, 9.6), 'os',                 # un bras arrache, pose a cote
          ([12.1, 0.6, 6.8], 'y', -45))
    m.box((5.0, 0, 13.2), (7.2, 1.4, 15.8), 'os_vieux')
    m.box((8.8, 0, 13.2), (11.0, 1.4, 15.8), 'os_vieux')
    return m


def squelette_bete():
    m = M('os', 'os_vieux', 'os_sombre')
    m.box((6.4, 0, 1.0), (9.6, 2.8, 4.0), 'os')                   # le crane
    cote(m, (5.4, 1.6, 2.2), (6.6, 3.8, 3.4), 'os_vieux',         # les cornes
         rot=([6.0, 1.6, 2.8], 'x', 45))
    m.box((7.0, 0, 4.0), (9.0, 1.4, 13.6), 'os_vieux')            # une longue echine
    for i in range(4):
        z = 5.0 + i * 1.9
        cote(m, (3.4, 0, z), (7.2, 0.9, z + 1.0), 'os',
             rot=([7.2, 0.45, z + 0.5], 'y', 22.5))
    for z in (5.2, 12.0):                                         # quatre pattes ecartees
        cote(m, (2.0, 0, z), (3.6, 1.1, z + 3.4), 'os',
             rot=([3.6, 0.55, z], 'y', -22.5))
    m.box((6.6, 0, 13.4), (9.4, 1.6, 15.4), 'os_vieux')
    return m


def carcasse():
    """a moitie decharnee : les cotes a nu d'un cote, la viande de l'autre"""
    m = M('chair', 'os', 'os_vieux', 'peau', 'os_sombre')
    m.box((4.0, 0, 8.0), (12.0, 4.2, 15.2), 'chair')              # la masse encore pleine
    m.box((3.6, 3.6, 8.4), (12.4, 4.8, 14.6), 'peau')             # un lambeau de peau par-dessus
    m.box((7.0, 0, 3.0), (9.0, 1.8, 9.0), 'os_vieux')             # la colonne qui sort
    for i in range(3):
        z = 3.4 + i * 1.7
        _cote_thorax(m, z, 4.6 - i * 0.4, 'os')
    m.box((6.0, 0, 1.0), (10.0, 3.4, 4.0), 'os')                  # le crane au bout
    cote(m, (6.4, 1.8, 0.75), (7.5, 2.9, 1.25), 'os_sombre')
    m.box((2.2, 0, 10.0), (4.6, 0.9, 13.0), 'chair',              # ce que les charognards ont traine
          ([3.4, 0.45, 11.5], 'y', 45))
    return m


# ---------------------------------------------------------------- le lot
BLOCS = {
    'skull_man': (crane_homme, (8, 8, 8), 'Crâne humain', 'Human Skull'),
    'skull_orc': (crane_orque, (9, 9, 9), 'Crâne d’orque', 'Orc Skull'),
    'skull_beast': (crane_bete, (7, 10, 13), 'Crâne de bête', 'Beast Skull'),
    'ribcage': (thorax, (12, 9, 14), 'Cage thoracique', 'Ribcage'),
    'ribcage_broken': (thorax_brise, (12, 8, 11), 'Cage thoracique brisée', 'Broken Ribcage'),
    'bone_femur': (femur, (12, 3, 4), 'Fémur', 'Femur'),
    'bone_shards': (esquilles, (14, 2, 13), 'Esquilles d’os', 'Bone Shards'),
    'bone_ribs': (cotes_eparses, (14, 2, 13), 'Côtes éparses', 'Scattered Ribs'),
    'bone_jaw': (machoire, (11, 3, 8), 'Mâchoire', 'Jawbone'),
    'bone_horn': (corne, (12, 3, 9), 'Corne', 'Horn'),
    'skeleton_man': (squelette_homme, (14, 4, 15), 'Squelette humain', 'Human Skeleton'),
    'skeleton_orc': (squelette_orque, (14, 4, 15), 'Squelette d’orque', 'Orc Skeleton'),
    'skeleton_beast': (squelette_bete, (14, 4, 15), 'Squelette de bête', 'Beast Skeleton'),
    'carcass': (carcasse, (14, 5, 15), 'Carcasse', 'Carcass'),
}

for nom, (fab, _, _, _) in BLOCS.items():
    wj(A + '/models/block/%s.json' % nom, fab().json())
    wj(A + '/models/item/%s.json' % nom, {'parent': 'ringsofash:block/' + nom})
    wj(A + '/blockstates/%s.json' % nom, {'variants': {
        'facing=%s,waterlogged=%s' % (f, w): {'model': 'ringsofash:block/' + nom, 'y': y}
        for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))
        for w in ('false', 'true')}})
    wj(D + '/loot_table/blocks/%s.json' % nom, {
        'type': 'minecraft:block', 'random_sequence': 'ringsofash:blocks/' + nom,
        'pools': [{'rolls': 1.0, 'bonus_rolls': 0.0,
                   'entries': [{'type': 'minecraft:item', 'name': 'ringsofash:' + nom}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})

for fn, idx in (('fr_fr.json', 2), ('en_us.json', 3)):
    path = A + '/lang/' + fn
    lang = json.load(open(path, encoding='utf-8'))
    for nom, t in BLOCS.items():
        lang['block.ringsofash.' + nom] = t[idx]
    wj(path, lang)

# le Java veut connaitre l'emprise de chaque bloc : on la lui ecrit ici
lignes = []
for nom, (_, (lx, ly, lz), _, _) in BLOCS.items():
    lignes.append('    public static final DeferredBlock<Block> %s = BLOCKS.register("%s",'
                  ' () -> new BonesBlock(bonesProps(), %d, %d, %d));' % (nom.upper(), nom, lx, ly, lz))
lignes.append('')
for nom in BLOCS:
    lignes.append('    public static final DeferredItem<BlockItem> BI_%s ='
                  ' ITEMS.registerSimpleBlockItem("%s", %s);' % (nom.upper(), nom, nom.upper()))
open('/tmp/ossements_reg.java', 'w').write('\n'.join(lignes))

mauvais = []
for nom in BLOCS:
    d = json.load(open(A + '/models/block/%s.json' % nom))
    for e in d['elements']:
        r = e.get('rotation')
        if r and r['angle'] not in (-45, -22.5, 0, 22.5, 45):
            mauvais.append((nom, r['angle']))
if mauvais:
    raise SystemExit('angles interdits : %s' % mauvais)

print('ossements : %d blocs, %d textures' % (len(BLOCS), len(TEXTURES)))
print('extrait Java dans /tmp/ossements_reg.java')
