#!/usr/bin/env python3
"""Cranes, troisieme essai : sculptes, pas peints.

N'ECRIT RIEN DANS LE MOD : tout sort dans /tmp.

Les deux premiers essais etaient un cube avec un visage dessine dessus.
De pres ca reste un cube. Ici le visage est bati : l'arcade, les deux
pommettes et l'arete du nez forment un cadre, et les orbites sont les
trous qui restent entre eux. Au fond, une plaque sombre en retrait. Le
noir vient donc de l'ombre d'un vrai creux, pas d'un carre peint.

Le maxillaire avance sous les orbites, la machoire est une piece a part
posee dessous, et le crane s'arrondit par des chanfreins aux aretes.
"""

import json
import math
import os
import random

from PIL import Image, ImageDraw

SORTIE = '/tmp/cranes'
os.makedirs(SORTIE, exist_ok=True)

OS = (212, 207, 190)            # l'os au jour
OS_B = (203, 197, 178)          # une seconde coupe, pour casser la repetition
OMBRE = (164, 157, 138)         # ce qui est en retrait
CREUX = (46, 42, 36)            # le fond des orbites
VIEUX = (191, 177, 143)
VIEUX_OMBRE = (150, 137, 107)
CORNE = (158, 145, 118)
DENT = (226, 222, 206)


def clamp(v):
    return max(0, min(255, int(v)))


def grain(c, r, n=4):
    return tuple(clamp(c[i] + r.randint(-n, n)) for i in range(3))


def plaque(base, graine, fentes=2, piqures=5):
    """de l'os propre : grain fin, deux ou trois fentes, quelques piqures"""
    r = random.Random(graine)
    im = Image.new('RGB', (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), grain(base, r, 5))
    fonce = tuple(clamp(v * 0.66) for v in base)
    for _ in range(fentes):
        x, y = r.randint(2, 13), r.randint(0, 3)
        for _k in range(r.randint(5, 10)):
            if 0 <= x < 16 and 0 <= y < 16:
                im.putpixel((x, y), grain(fonce, r, 5))
            x += r.choice((-1, 0, 0, 1))
            y += 1
    for _ in range(piqures):
        im.putpixel((r.randint(0, 15), r.randint(0, 15)), grain(fonce, r, 7))
    return im


def sutures(base, graine):
    """le dessus du crane : la couture sagittale et la coronale"""
    im = plaque(base, graine, 1, 3)
    r = random.Random(graine + 50)
    trait = tuple(clamp(v * 0.58) for v in base)
    x = 8
    for y in range(16):
        im.putpixel((max(0, min(15, x)), y), grain(trait, r, 4))
        x += r.choice((-1, 0, 0, 1))
    y = 6
    for x in range(1, 15):
        im.putpixel((x, max(0, min(15, y))), grain(trait, r, 4))
        y += r.choice((-1, 0, 0, 1))
    return im


def fond_orbite(graine):
    """le fond d'une orbite : noir, avec juste un reste de relief"""
    r = random.Random(graine)
    im = Image.new('RGB', (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), grain(CREUX, r, 7))
    return im


def dents(base, graine, nb=6):
    """une rangee de dents : des colonnes claires separees de traits sombres"""
    r = random.Random(graine)
    im = Image.new('RGB', (16, 16))
    joint = tuple(clamp(v * 0.45) for v in base)
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), grain(base, r, 5))
    pas = 16 // nb
    for k in range(nb + 1):
        x = min(15, k * pas)
        for y in range(16):
            im.putpixel((x, y), grain(joint, r, 5))
    for x in range(16):                       # la gencive, plus sombre en haut
        for y in range(0, 3):
            im.putpixel((x, y), grain(joint, r, 6))
    return im


TEXTURES = {
    'os': plaque(OS, 1, 2, 6),
    'os_b': plaque(OS_B, 3, 3, 8),
    'os_ombre': plaque(OMBRE, 5, 2, 7),
    'os_vieux': plaque(VIEUX, 7, 3, 9),
    'os_vieux_ombre': plaque(VIEUX_OMBRE, 9, 2, 8),
    'orbite': fond_orbite(11),
    'dents': dents(DENT, 13, 6),
    'dents_vieux': dents(VIEUX, 15, 5),
    'corne': plaque(CORNE, 17, 3, 6),
    'dessus': sutures(OS, 19),
    'dessus_vieux': sutures(VIEUX, 21),
}
for n, im in TEXTURES.items():
    im.save(os.path.join(SORTIE, 'bone_' + n + '.png'))


# --------------------------------------------------------------- modeles
class M:
    def __init__(self, *noms):
        self.el = []
        self.t = {n: 'ringsofash:block/bone_' + n for n in noms}
        self.t['particle'] = 'ringsofash:block/bone_' + noms[0]

    def box(self, a, b, defaut, plaques=None, rot=None):
        f = {d: {'texture': '#' + defaut} for d in ('north', 'south', 'east', 'west', 'up', 'down')}
        for d, n in (plaques or {}).items():
            f[d] = {'texture': '#' + n, 'uv': [0, 0, 16, 16]}
        e = {'from': [round(v, 2) for v in a], 'to': [round(v, 2) for v in b], 'faces': f}
        if rot:
            e['rotation'] = {'origin': [round(v, 2) for v in rot[0]], 'axis': rot[1], 'angle': rot[2]}
        self.el.append(e)
        return self

    def paire(self, a, b, defaut, plaques=None, rot=None):
        """la boite et sa jumelle de l'autre cote de l'axe x = 8"""
        self.box(a, b, defaut, plaques, rot)
        r2 = None
        if rot:
            r2 = ([16 - rot[0][0], rot[0][1], rot[0][2]], rot[1],
                  rot[2] if rot[1] == 'x' else -rot[2])
        self.box((16 - b[0], a[1], a[2]), (16 - a[0], b[1], b[2]), defaut, plaques, r2)

    def json(self):
        return {'parent': 'minecraft:block/block', 'textures': self.t,
                'ambientocclusion': False, 'elements': self.el}


def crane_homme():
    """
    Le cadre du visage : arcade en haut, pommettes sur les cotes, arete du
    nez au milieu. Les orbites sont les deux trous qui restent, et la
    plaque sombre du fond se voit a travers.
    """
    m = M('os', 'os_b', 'os_ombre', 'orbite', 'dents', 'dessus')
    m.box((4, 2.0, 5.5), (12, 9.0, 12.5), 'os_b', {'up': 'dessus'})
    m.box((4.8, 9.0, 6.2), (11.2, 9.8, 11.8), 'os_b', {'up': 'dessus'})
    m.box((4.8, 1.4, 6.2), (11.2, 2.0, 11.8), 'os_ombre')
    m.paire((5.3, 3.6, 4.6), (7.2, 7.2, 5.7), 'orbite')                       # le fond de chaque orbite
    m.box((4.0, 7.0, 3.8), (12.0, 9.0, 5.8), 'os')                            # l'arcade
    m.paire((4.0, 2.6, 3.8), (5.7, 7.4, 5.8), 'os')                           # les pommettes
    m.box((6.9, 2.8, 3.9), (9.1, 7.4, 5.8), 'os')                             # l'arete du nez, de haut en bas
    m.box((7.4, 3.4, 3.6), (8.6, 5.0, 4.3), 'orbite')                         # la cavite nasale, creusee dans l'arete
    m.box((4.6, 1.2, 3.4), (11.4, 3.0, 6.0), 'os', {'north': 'dents'})        # le maxillaire
    m.box((4.8, 0.0, 4.2), (11.2, 1.4, 11.0), 'os_ombre', {'north': 'dents'})  # la machoire
    m.paire((3.6, 4.0, 5.6), (4.8, 5.6, 8.4), 'os_ombre')                     # les arcades zygomatiques
    return m


def crane_orque():
    """Plus bas, plus large, front fuyant, mandibule qui avance et deux crocs."""
    m = M('os_vieux', 'os_vieux_ombre', 'orbite', 'dents_vieux', 'dessus_vieux', 'corne')
    m.box((3, 2.4, 5.0), (13, 8.6, 13.0), 'os_vieux', {'up': 'dessus_vieux'})
    m.box((3.8, 8.6, 6.0), (12.2, 9.2, 12.2), 'os_vieux', {'up': 'dessus_vieux'})
    m.box((3.4, 7.4, 3.2), (12.6, 9.0, 5.4), 'os_vieux')                      # le bourrelet frontal
    m.paire((4.6, 3.8, 4.4), (7.2, 7.2, 5.5), 'orbite')
    m.paire((3.0, 2.6, 3.4), (5.2, 7.6, 5.6), 'os_vieux')                     # pommettes massives
    m.box((7.0, 3.0, 3.6), (9.0, 7.6, 5.6), 'os_vieux')
    m.box((7.4, 3.6, 3.3), (8.6, 5.2, 4.0), 'orbite')
    m.box((4.0, 0.6, 2.2), (12.0, 3.4, 6.2), 'os_vieux', {'north': 'dents_vieux'})
    m.box((4.4, 0.0, 3.0), (11.6, 1.0, 11.4), 'os_vieux_ombre')
    m.paire((3.9, 1.4, 1.6), (5.3, 5.2, 3.0), 'corne', rot=([4.6, 1.6, 2.3], 'z', -22.5))
    m.paire((3.0, 4.2, 5.4), (4.4, 6.0, 8.6), 'os_vieux_ombre')
    return m


def crane_bete():
    """Un long chanfrein, les orbites sur les cotes, et des cornes qui balaient."""
    m = M('os', 'os_b', 'os_ombre', 'orbite', 'dents', 'dessus', 'corne')
    m.box((4.2, 2.2, 8.0), (11.8, 8.4, 14.0), 'os_b', {'up': 'dessus'})
    m.box((4.8, 8.4, 8.6), (11.2, 9.0, 13.4), 'os_b', {'up': 'dessus'})
    m.paire((3.6, 4.4, 8.4), (4.4, 7.6, 11.4), 'orbite')                      # orbites de cote
    m.paire((3.4, 7.2, 8.0), (4.6, 8.6, 11.8), 'os')
    m.paire((3.4, 3.4, 8.2), (4.6, 4.6, 11.6), 'os')
    m.box((5.4, 2.6, 4.0), (10.6, 7.0, 8.4), 'os')                            # le chanfrein
    m.box((5.9, 2.8, 1.4), (10.1, 6.2, 4.2), 'os')
    m.paire((6.2, 3.6, 1.1), (7.3, 5.2, 1.6), 'orbite')                       # les naseaux
    m.box((6.0, 1.0, 1.6), (10.0, 2.8, 8.6), 'os_ombre', {'north': 'dents'})
    m.paire((5.2, 1.2, 7.0), (6.4, 4.0, 9.4), 'os_ombre')
    m.paire((3.8, 8.2, 9.6), (5.8, 12.0, 11.8), 'corne', rot=([4.8, 8.4, 10.7], 'z', 22.5))
    m.paire((2.6, 11.2, 9.8), (4.4, 14.6, 11.8), 'corne', rot=([3.5, 11.4, 10.8], 'x', -22.5))
    return m


MODELES = {'skull_man': crane_homme, 'skull_orc': crane_orque, 'skull_beast': crane_bete}
for nom, fab in MODELES.items():
    with open(os.path.join(SORTIE, nom + '.json'), 'w') as f:
        json.dump(fab().json(), f, indent=1)


# --------------------------------------------------------------- apercu
FACES = {
    'north': lambda a, b: [(b[0], a[1], a[2]), (a[0], a[1], a[2]), (a[0], b[1], a[2]), (b[0], b[1], a[2])],
    'south': lambda a, b: [(a[0], a[1], b[2]), (b[0], a[1], b[2]), (b[0], b[1], b[2]), (a[0], b[1], b[2])],
    'west': lambda a, b: [(a[0], a[1], a[2]), (a[0], a[1], b[2]), (a[0], b[1], b[2]), (a[0], b[1], a[2])],
    'east': lambda a, b: [(b[0], a[1], b[2]), (b[0], a[1], a[2]), (b[0], b[1], a[2]), (b[0], b[1], b[2])],
    'up': lambda a, b: [(a[0], b[1], b[2]), (b[0], b[1], b[2]), (b[0], b[1], a[2]), (a[0], b[1], a[2])],
    'down': lambda a, b: [(a[0], a[1], a[2]), (b[0], a[1], a[2]), (b[0], a[1], b[2]), (a[0], a[1], b[2])],
}
JOUR = {'up': 1.00, 'down': 0.48, 'north': 0.82, 'south': 0.74, 'east': 0.62, 'west': 0.62}


def tourne(p, o, axe, deg):
    if not deg:
        return p
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    if axe == 'x':
        y, z = y * c - z * s, y * s + z * c
    elif axe == 'y':
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def vue(p, lacet, tangage):
    x, y, z = p
    a = math.radians(lacet)
    x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
    b = math.radians(tangage)
    y, z = y * math.cos(b) - z * math.sin(b), y * math.sin(b) + z * math.cos(b)
    return (x, y, z)


MOY = {}


def moyenne(nom):
    if nom not in MOY:
        im = TEXTURES[nom]
        n = im.width * im.height
        s = [0, 0, 0]
        for y in range(im.height):
            for x in range(im.width):
                c = im.getpixel((x, y))
                for i in range(3):
                    s[i] += c[i]
        MOY[nom] = tuple(v // n for v in s)
    return MOY[nom]


def rendu(modele, lacet, tangage, cote=260, zoom=12.0):
    im = Image.new('RGBA', (cote, cote), (46, 48, 54, 255))
    quads = []
    for e in modele['elements']:
        a, b = e['from'], e['to']
        rot = e.get('rotation')
        for nom, coins in FACES.items():
            f = e['faces'][nom]
            pts = coins(a, b)
            if rot:
                pts = [tourne(p, rot['origin'], rot['axis'], rot['angle']) for p in pts]
            pts = [vue((p[0] - 8, p[1] - 8, p[2] - 8), lacet, tangage) for p in pts]
            ref = f['texture'].lstrip('#')
            quads.append((sum(p[2] for p in pts) / 4,
                          [(cote / 2 + p[0] * zoom, cote / 2 - p[1] * zoom) for p in pts],
                          ref, JOUR[nom]))
    dr = ImageDraw.Draw(im)
    for _, pts, nom, k in sorted(quads, key=lambda q: q[0]):
        dr.polygon(pts, fill=tuple(clamp(c * k) for c in moyenne(nom)))
    return im


z = 260
vues = [('de face', 180, 4), ('de trois quarts', 214, 24), ('de profil', 270, 10)]
planche = Image.new('RGBA', (z * 3, z * 3 + 20 * 3), (46, 48, 54, 255))
dr = ImageDraw.Draw(planche)
for j, (titre, la, ta) in enumerate(vues):
    for i, (nom, fab) in enumerate(MODELES.items()):
        v = rendu(fab().json(), la, ta, cote=z, zoom=z / 18.0)
        planche.paste(v, (i * z, j * (z + 20)))
        dr.text((i * z + 6, j * (z + 20) + z + 4), nom + ' ' + titre, fill=(215, 215, 215, 255))
planche.save('/tmp/cranes_essai.png')

pet = Image.new('RGBA', (96 * 3, 96), (46, 48, 54, 255))
for i, (nom, fab) in enumerate(MODELES.items()):
    pet.paste(rendu(fab().json(), 206, 22, cote=96, zoom=96 / 19.0), (i * 96, 0))
pet.resize((96 * 3 * 2, 96 * 2), Image.NEAREST).save('/tmp/cranes_petit.png')

ordre = ['os', 'os_b', 'os_ombre', 'os_vieux', 'os_vieux_ombre', 'orbite',
         'dents', 'dents_vieux', 'corne', 'dessus', 'dessus_vieux']
k = 10
tp = Image.new('RGB', (16 * k * 6, 16 * k * 2 + 16 * 2), (40, 40, 44))
dt = ImageDraw.Draw(tp)
for i, n in enumerate(ordre):
    tp.paste(TEXTURES[n].resize((16 * k, 16 * k), Image.NEAREST),
             ((i % 6) * 16 * k, (i // 6) * (16 * k + 16)))
    dt.text(((i % 6) * 16 * k + 4, (i // 6) * (16 * k + 16) + 16 * k + 2), n, fill=(215, 215, 215))
tp.save('/tmp/cranes_textures.png')

print("essai 3 ecrit dans %s (le mod n'est pas touche)" % SORTIE)
