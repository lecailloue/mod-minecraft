#!/usr/bin/env python3
"""Les peaux a tanner : textures d'objet, dans le style de troll_hide.

Une peau tendue sur son cadre : quatre chevilles aux coins, un cadre de
bois, et la peau au milieu avec le pelage de la bete.

Autonome : N'EST PAS appele par build.py. Usage : python3 tools/peaux.py
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'ringsofash')
TEX = os.path.join(A, 'textures', 'item')
MOD = os.path.join(A, 'models', 'item')
os.makedirs(TEX, exist_ok=True)

BOIS = (72, 62, 46)
BOIS_CLAIR = (104, 90, 66)
NOIR = (28, 24, 20)


def clamp(v):
    return max(0, min(255, int(v)))


def grain(c, r, n=7):
    return tuple(clamp(c[i] + r.randint(-n, n)) for i in range(3))


def peau(fond, sombre, clair, motif, graine):
    """
    fond   : la couleur du poil
    sombre : les ombres et le bord de la peau
    clair  : les reflets, le ventre
    motif  : 'uni', 'taches', 'rayures', 'pointe', 'epais', 'soyeux', 'chatoyant'
    """
    r = random.Random(graine)
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))

    # le cadre de bois
    for y in range(1, 15):
        for x in range(1, 15):
            im.putpixel((x, y), grain(BOIS, r, 6) + (255,))
    for y in range(2, 14):
        for x in range(2, 14):
            im.putpixel((x, y), grain(BOIS_CLAIR, r, 7) + (255,))

    # la peau tendue
    for y in range(3, 13):
        for x in range(3, 13):
            c = fond
            if x in (3, 12) or y in (3, 12):
                c = sombre
            im.putpixel((x, y), grain(c, r, 8) + (255,))

    if motif == 'taches':                      # cerf : des mouchetures claires
        for (x, y) in ((5, 5), (8, 6), (6, 9), (9, 10), (10, 7)):
            im.putpixel((x, y), grain(clair, r, 6) + (255,))
            im.putpixel((x + 1, y), grain(clair, r, 6) + (255,))
    elif motif == 'rayures':                   # sanglier : des soies en travers
        for y in range(4, 12, 2):
            for x in range(4, 12):
                im.putpixel((x, y), grain(sombre, r, 7) + (255,))
    elif motif == 'pointe':                    # renard : le bout blanc de la queue
        for (x, y) in ((4, 11), (5, 11), (4, 10), (5, 12)):
            im.putpixel((x, y), grain(clair, r, 5) + (255,))
        for x in range(6, 12):
            im.putpixel((x, 11), grain(clair, r, 8) + (255,))
    elif motif == 'epais':                     # troll et compagnie : du cuir epais, verruqueux
        for _ in range(9):
            x, y = r.randint(4, 11), r.randint(4, 11)
            im.putpixel((x, y), grain(sombre, r, 6) + (255,))
    elif motif == 'soyeux':                    # lapin : doux, presque uni, ventre clair
        for y in range(8, 12):
            for x in range(5, 11):
                im.putpixel((x, y), grain(clair, r, 6) + (255,))
    elif motif == 'chatoyant':                 # araignee : des reflets violets sur le noir
        for (x, y) in ((5, 4), (9, 5), (6, 7), (10, 8), (7, 10), (4, 9)):
            im.putpixel((x, y), grain(clair, r, 10) + (255,))
    elif motif == 'patchwork':                 # le cuir parfait : les sept peaux cousues
        tons = [(126, 84, 52), (52, 48, 58), (158, 124, 78), (186, 94, 38),
                (96, 110, 84), (84, 64, 46), (196, 182, 158)]
        for y in range(4, 12):
            for x in range(4, 12):
                im.putpixel((x, y), grain(tons[(((x - 4) // 3) + ((y - 4) // 3) * 3) % 7], r, 7) + (255,))
        for x in range(4, 12):                 # les coutures
            im.putpixel((x, 7), grain((226, 220, 198), r, 5) + (255,))
        for y in range(4, 12):
            im.putpixel((7, y), grain((226, 220, 198), r, 5) + (255,))

    # les quatre chevilles
    for (cx, cy) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        for dy in range(2):
            for dx in range(2):
                im.putpixel((cx + dx, cy + dy), grain(NOIR, r, 5) + (255,))
    return im


PEAUX = {
    # nom                 fond              sombre            clair             motif
    'horse_hide':       ((132, 88, 52),   (92, 58, 32),     (178, 134, 86),   'uni', 'Peau de cheval', 'Horse Hide'),
    'giant_spider_hide': ((48, 44, 56),   (28, 25, 34),     (112, 70, 140),   'chatoyant', 'Peau d’araignée géante', 'Giant Spider Hide'),
    'deer_hide':        ((158, 118, 72),  (112, 80, 46),    (216, 200, 170),  'taches', 'Peau de cerf', 'Deer Hide'),
    'fox_hide':         ((186, 96, 38),   (134, 62, 22),    (226, 216, 200),  'pointe', 'Peau de renard', 'Fox Hide'),
    'boar_hide':        ((88, 66, 46),    (56, 40, 26),     (126, 100, 72),   'rayures', 'Peau de sanglier', 'Boar Hide'),
    'rabbit_hide':      ((164, 142, 112), (120, 100, 76),   (222, 212, 194),  'soyeux', 'Peau de lapin', 'Rabbit Hide'),
    'perfect_leather':  ((150, 120, 84),  (100, 78, 52),    (226, 220, 198),  'patchwork', 'Cuir parfait', 'Perfect Leather'),
}

for i, (nom, (fond, sombre, clair, motif, fr, en)) in enumerate(PEAUX.items()):
    peau(fond, sombre, clair, motif, 7 + i * 13).save(os.path.join(TEX, nom + '.png'))
    with open(os.path.join(MOD, nom + '.json'), 'w') as f:
        json.dump({'parent': 'minecraft:item/generated',
                   'textures': {'layer0': 'ringsofash:item/' + nom}}, f, separators=(',', ':'))

for fn, idx in (('fr_fr.json', 4), ('en_us.json', 5)):
    path = os.path.join(A, 'lang', fn)
    lang = json.load(open(path, encoding='utf-8'))
    for nom, t in PEAUX.items():
        lang['item.ringsofash.' + nom] = t[idx]
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(lang, f, ensure_ascii=False, separators=(',', ':'))

print('peaux : %d textures' % len(PEAUX))
