#!/usr/bin/env python3
"""L'armure de cuir amelioree : une apparence par peau.

Ecrit les calques d'armure dans le mod (hide_<peau>_layer_1.png et _2.png)
et sort un apercu /tmp/armures_cuir.png ou chaque jeu est montre porte, de
face, a cote du cuir nu.

Le decoupage est celui de Minecraft : le calque 1 porte le casque, le
plastron, les bras et les bottes ; le calque 2 ne porte que les jambieres.

Usage : python3 tools/armure_cuir.py
"""
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'ringsofash')
ARM = os.path.join(A, 'textures', 'models', 'armor')
os.makedirs(ARM, exist_ok=True)


def clamp(v):
    return max(0, min(255, int(v)))


def ombre(c, k):
    return tuple(clamp(v * k) for v in c)


def grain(c, r, n=6):
    return tuple(clamp(c[i] + r.randint(-n, n)) for i in range(3))


# ------------------------------------------------------- le decoupage vanilla
# (x, y, largeur, hauteur) de chaque face, calque 1
CASQUE = {'haut': (8, 0, 8, 8), 'bas': (16, 0, 8, 8), 'droite': (0, 8, 8, 8),
          'devant': (8, 8, 8, 8), 'gauche': (16, 8, 8, 8), 'derriere': (24, 8, 8, 8)}
TORSE = {'haut': (20, 16, 8, 4), 'bas': (28, 16, 8, 4), 'droite': (16, 20, 4, 12),
         'devant': (20, 20, 8, 12), 'gauche': (28, 20, 4, 12), 'derriere': (32, 20, 8, 12)}
BRAS = {'haut': (44, 16, 4, 4), 'bas': (48, 16, 4, 4), 'droite': (40, 20, 4, 12),
        'devant': (44, 20, 4, 12), 'gauche': (48, 20, 4, 12), 'derriere': (52, 20, 4, 12)}
JAMBE = {'haut': (4, 16, 4, 4), 'bas': (8, 16, 4, 4), 'droite': (0, 20, 4, 12),
         'devant': (4, 20, 4, 12), 'gauche': (8, 20, 4, 12), 'derriere': (12, 20, 4, 12)}

JOUR = {'haut': 1.12, 'bas': 0.74, 'devant': 1.0, 'derriere': 0.92,
        'droite': 0.88, 'gauche': 0.82}


def remplir(im, zone, base, r, motif=None, piece=''):
    """peint une face, puis y applique le motif du pelage"""
    x0, y0, w, h = zone
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            im.putpixel((x, y), grain(base, r, 7) + (255,))
    if motif:
        motif(im, zone, r, piece)


def piece(im, cases, base, k_face, r, motif=None, nom=''):
    for face, zone in cases.items():
        remplir(im, zone, ombre(base, k_face * JOUR[face]), r, motif, nom + ':' + face)


def coutures(im, zone, r, fil):
    """le fil qui ferme le cuir : un point sur deux, le long des bords"""
    x0, y0, w, h = zone
    for x in range(x0 + 1, x0 + w - 1, 2):
        im.putpixel((x, y0), fil + (255,))
        im.putpixel((x, y0 + h - 1), fil + (255,))
    for y in range(y0 + 1, y0 + h - 1, 2):
        im.putpixel((x0, y), fil + (255,))
        im.putpixel((x0 + w - 1, y), fil + (255,))


# ------------------------------------------------------------------ les peaux
def m_taches(clair):
    """cerf : des mouchetures claires"""
    def f(im, zone, r, nom):
        x0, y0, w, h = zone
        for _ in range(max(2, w * h // 14)):
            x, y = r.randint(x0, x0 + w - 1), r.randint(y0, y0 + max(1, h - 1) - 1)
            im.putpixel((x, y), grain(clair, r, 8) + (255,))
            if x + 1 < x0 + w:
                im.putpixel((x + 1, y), grain(clair, r, 8) + (255,))
    return f


def m_rayures(sombre):
    """sanglier : des soies raides en travers"""
    def f(im, zone, r, nom):
        x0, y0, w, h = zone
        for y in range(y0 + 1, y0 + h, 3):
            for x in range(x0, x0 + w):
                if r.random() < 0.8:
                    im.putpixel((x, y), grain(sombre, r, 7) + (255,))
    return f


def m_pointes(clair, sombre):
    """renard : le poitrail et le bas des membres plus clairs"""
    def f(im, zone, r, nom):
        x0, y0, w, h = zone
        if h >= 8:
            for y in range(y0 + h - 3, y0 + h):
                for x in range(x0, x0 + w):
                    im.putpixel((x, y), grain(sombre, r, 7) + (255,))
        if nom.endswith('devant') and h >= 12 and w >= 8:
            for y in range(y0 + 1, y0 + 8):
                for x in range(x0 + 2, x0 + w - 2):
                    im.putpixel((x, y), grain(clair, r, 7) + (255,))
    return f


def m_verrues(sombre):
    """troll : un cuir epais, bosselé"""
    def f(im, zone, r, nom):
        x0, y0, w, h = zone
        for _ in range(max(2, w * h // 11)):
            x, y = r.randint(x0, x0 + w - 1), r.randint(y0, y0 + h - 1)
            im.putpixel((x, y), grain(sombre, r, 6) + (255,))
    return f


def m_reflets(violet):
    """araignee : des reflets violets sur la chitine"""
    def f(im, zone, r, nom):
        x0, y0, w, h = zone
        for _ in range(max(2, w * h // 16)):
            x, y = r.randint(x0, x0 + w - 1), r.randint(y0, y0 + h - 1)
            im.putpixel((x, y), grain(violet, r, 14) + (255,))
        for y in range(y0, y0 + h, 4):                     # les anneaux de chitine
            for x in range(x0, x0 + w):
                im.putpixel((x, y), grain(ombre(violet, 0.5), r, 6) + (255,))
    return f


def m_ventre(clair):
    """lapin : un ventre clair et doux"""
    def f(im, zone, r, nom):
        x0, y0, w, h = zone
        if nom.endswith('devant'):
            for y in range(y0 + h // 2, y0 + h):
                for x in range(x0 + 1, x0 + w - 1):
                    im.putpixel((x, y), grain(clair, r, 8) + (255,))
    return f


def m_lisse(clair):
    """cheval : une robe lisse, juste un reflet sur le dessus"""
    def f(im, zone, r, nom):
        x0, y0, w, h = zone
        if nom.endswith('devant') or nom.endswith('derriere'):
            for y in range(y0, min(y0 + 3, y0 + h)):
                for x in range(x0, x0 + w):
                    im.putpixel((x, y), grain(clair, r, 7) + (255,))
    return f


def m_pieces(tons):
    """cuir parfait : sept peaux cousues, chacune son carre"""
    def f(im, zone, r, nom):
        x0, y0, w, h = zone
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                k = ((x - x0) // 3 + ((y - y0) // 4) * 2) % len(tons)
                im.putpixel((x, y), grain(tons[k], r, 7) + (255,))
        for y in range(y0 + 3, y0 + h, 4):
            for x in range(x0, x0 + w):
                im.putpixel((x, y), grain((214, 204, 176), r, 6) + (255,))
    return f


CUIR_NU = (150, 102, 62)

PEAUX = {
    'plain':   (CUIR_NU,         (104, 70, 42),  None,                                  'Cuir nu'),
    'horse':   ((132, 88, 52),   (92, 58, 32),   m_lisse((178, 134, 86)),                'Cheval'),
    'spider':  ((48, 44, 56),    (30, 27, 36),   m_reflets((112, 70, 140)),              'Araignée géante'),
    'deer':    ((158, 118, 72),  (112, 80, 46),  m_taches((222, 208, 180)),              'Cerf'),
    'fox':     ((186, 96, 38),   (134, 62, 22),  m_pointes((232, 224, 210), (58, 46, 40)), 'Renard'),
    'troll':   ((104, 120, 96),  (66, 80, 60),   m_verrues((70, 86, 62)),                'Troll'),
    'boar':    ((92, 70, 48),    (58, 42, 28),   m_rayures((54, 40, 26)),                'Sanglier'),
    'rabbit':  ((164, 142, 112), (120, 100, 76), m_ventre((228, 220, 204)),              'Lapin'),
    'perfect': ((150, 120, 84),  (100, 78, 52),
                m_pieces([(126, 84, 52), (52, 48, 58), (158, 124, 78), (186, 94, 38),
                          (96, 110, 84), (84, 64, 46), (196, 182, 158)]),                'Cuir parfait'),
}


def bandes(im, zone, peaux, r, nom_face, k_face):
    """
    Plusieurs peaux sur une meme piece : chacune prend sa bande, de haut en
    bas, dans l'ordre ou elle a ete posee. Une peau posee deux fois prend
    deux bandes, donc on voit qu'il y en a plus.
    """
    x0, y0, w, h = zone
    n = len(peaux)
    for k, (base, fil, motif, _t) in enumerate(peaux):
        ya = y0 + (h * k) // n
        yb = y0 + (h * (k + 1)) // n
        teinte = ombre(base, k_face * JOUR[nom_face.split(':')[-1]])
        for y in range(ya, yb):
            for x in range(x0, x0 + w):
                im.putpixel((x, y), grain(teinte, r, 7) + (255,))
        if motif:
            motif(im, (x0, ya, w, max(1, yb - ya)), r, nom_face)
        if k:                                   # la couture qui joint deux peaux
            for x in range(x0, x0 + w):
                im.putpixel((x, ya), ombre(fil, 1.25) + (255,))


def piece_melee(im, cases, peaux, k_face, r, nom=''):
    for face, zone in cases.items():
        bandes(im, zone, peaux, r, nom + ':' + face, k_face)


def calques(nom, base, fil, motif, graine, melange=None):
    if melange:                      # les epaulieres prennent la teinte de la premiere peau
        base = melange[0][0]
    r = random.Random(graine)
    un = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    if melange:
        piece_melee(un, CASQUE, melange, 1.0, r, 'casque')
        piece_melee(un, TORSE, melange, 1.0, r, 'torse')
        piece_melee(un, BRAS, melange, 0.96, r, 'bras')
        piece_melee(un, JAMBE, melange, 0.92, r, 'botte')
    else:
        piece(un, CASQUE, base, 1.0, r, motif, 'casque')
        piece(un, TORSE, base, 1.0, r, motif, 'torse')
        piece(un, BRAS, base, 0.96, r, motif, 'bras')
        piece(un, JAMBE, base, 0.92, r, motif, 'botte')
    # les bottes ne couvrent que le bas : on efface le haut de la jambe
    for face in ('droite', 'devant', 'gauche', 'derriere'):
        x0, y0, w, h = JAMBE[face]
        for y in range(y0, y0 + 7):
            for x in range(x0, x0 + w):
                un.putpixel((x, y), (0, 0, 0, 0))
    x0, y0, w, h = JAMBE['haut']
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            un.putpixel((x, y), (0, 0, 0, 0))
    # la calotte garde le crane : on n'ouvre que le regard
    x0, y0, w, h = CASQUE['devant']
    for y in range(y0 + 4, y0 + 7):
        for x in range(x0 + 1, x0 + w - 1):
            un.putpixel((x, y), (0, 0, 0, 0))
    # le bandeau qui ceint la calotte, c'est ce qui la fait lire comme un casque
    for face, zone in CASQUE.items():
        if face in ('haut', 'bas'):
            continue
        x0, y0, w, h = zone
        for x in range(x0, x0 + w):
            un.putpixel((x, y0 + 3), ombre(fil, 1.15) + (255,))

    # les bretelles sur le plastron, et la ceinture a la taille
    x0, y0, w, h = TORSE['devant']
    for x in (x0 + 2, x0 + 5):
        for y in range(y0, y0 + 8):
            un.putpixel((x, y), ombre(fil, 1.1) + (255,))
    for face in ('devant', 'derriere', 'droite', 'gauche'):
        x0, y0, w, h = TORSE[face]
        for x in range(x0, x0 + w):
            un.putpixel((x, y0 + 9), ombre(fil, 0.85) + (255,))
            un.putpixel((x, y0 + 10), ombre(fil, 1.2) + (255,))
    x0, y0, w, h = TORSE['devant']
    for x in range(x0 + 3, x0 + 5):                        # la boucle
        un.putpixel((x, y0 + 9), (196, 170, 96, 255))
        un.putpixel((x, y0 + 10), (168, 142, 74, 255))

    # les epaulieres : le haut du bras, plus epais
    for face in ('devant', 'derriere', 'droite', 'gauche'):
        x0, y0, w, h = BRAS[face]
        for y in range(y0, y0 + 3):
            for x in range(x0, x0 + w):
                un.putpixel((x, y), ombre(base, 0.76 * JOUR[face]) + (255,))
        for x in range(x0, x0 + w):
            un.putpixel((x, y0 + 3), ombre(fil, 1.1) + (255,))

    # le rebord des bottes
    for face in ('devant', 'derriere', 'droite', 'gauche'):
        x0, y0, w, h = JAMBE[face]
        for x in range(x0, x0 + w):
            un.putpixel((x, y0 + 7), ombre(fil, 1.15) + (255,))

    for cases in (CASQUE, TORSE, BRAS, JAMBE):
        for face, zone in cases.items():
            coutures(un, zone, r, fil)

    deux = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    if melange:
        piece_melee(deux, TORSE, melange, 0.94, r, 'ceinture')
        piece_melee(deux, JAMBE, melange, 0.90, r, 'jambiere')
    else:
        piece(deux, TORSE, base, 0.94, r, motif, 'ceinture')
        piece(deux, JAMBE, base, 0.90, r, motif, 'jambiere')
    for face in ('droite', 'devant', 'gauche', 'derriere'):    # la ceinture seule sur le torse
        x0, y0, w, h = TORSE[face]
        for y in range(y0, y0 + 8):
            for x in range(x0, x0 + w):
                deux.putpixel((x, y), (0, 0, 0, 0))
    # la couture laterale des jambieres, et le lacet de la ceinture
    for face in ('devant', 'derriere', 'droite', 'gauche'):
        x0, y0, w, h = JAMBE[face]
        for y in range(y0, y0 + h, 3):
            un_x = x0 + w - 1
            deux.putpixel((un_x, y), ombre(fil, 1.15) + (255,))
        x0, y0, w, h = TORSE[face]
        for x in range(x0, x0 + w, 2):
            deux.putpixel((x, y0 + 8), ombre(fil, 1.2) + (255,))
    for cases in (TORSE, JAMBE):
        for face, zone in cases.items():
            coutures(deux, zone, r, fil)

    if nom:
        un.save(os.path.join(ARM, 'hide_%s_layer_1.png' % nom))
        deux.save(os.path.join(ARM, 'hide_%s_layer_2.png' % nom))
    return un, deux


# ------------------------------------------------------------------ apercu
PEAU_NUE = (214, 170, 136)


def mannequin(un, deux, k=7):
    """
    Un bonhomme vu de face : on colle les faces 'devant' de chaque piece aux
    places du modele humanoide. C'est exactement ce que le joueur voit.
    """
    larg, haut = 16, 32
    im = Image.new('RGBA', (larg, haut), (0, 0, 0, 0))
    dr = ImageDraw.Draw(im)
    dr.rectangle([4, 0, 11, 7], fill=PEAU_NUE + (255,))        # la tete
    dr.rectangle([4, 8, 11, 19], fill=PEAU_NUE + (255,))       # le torse
    dr.rectangle([0, 8, 3, 19], fill=PEAU_NUE + (255,))        # les bras
    dr.rectangle([12, 8, 15, 19], fill=PEAU_NUE + (255,))
    dr.rectangle([4, 20, 7, 31], fill=PEAU_NUE + (255,))       # les jambes
    dr.rectangle([8, 20, 11, 31], fill=PEAU_NUE + (255,))

    def colle(src, zone, x, y, miroir=False):
        x0, y0, w, h = zone
        bout = src.crop((x0, y0, x0 + w, y0 + h))
        if miroir:
            bout = bout.transpose(Image.FLIP_LEFT_RIGHT)
        im.alpha_composite(bout, (x, y))

    colle(deux, TORSE['devant'], 4, 8)                         # la ceinture d'abord
    colle(deux, JAMBE['devant'], 4, 20)
    colle(deux, JAMBE['devant'], 8, 20, True)
    colle(un, TORSE['devant'], 4, 8)                           # puis le plastron par-dessus
    colle(un, BRAS['devant'], 0, 8)
    colle(un, BRAS['devant'], 12, 8, True)
    colle(un, JAMBE['devant'], 4, 20)
    colle(un, JAMBE['devant'], 8, 20, True)
    colle(un, CASQUE['devant'], 4, 0)
    return im.resize((larg * k, haut * k), Image.NEAREST)


def main():
    rendus = []
    for i, (nom, (base, fil, motif, titre)) in enumerate(PEAUX.items()):
        un, deux = calques(nom, base, fil, motif, 11 + i * 7)
        rendus.append((titre, mannequin(un, deux)))

    k = 8
    case, hm = 16 * k + 26, 32 * k
    pl = Image.new('RGBA', (case * len(rendus), hm + 22), (52, 54, 60, 255))
    dr = ImageDraw.Draw(pl)
    for i, (titre, im) in enumerate(rendus):
        pl.alpha_composite(im.resize((16 * k, hm), Image.NEAREST), (i * case + 13, 0))
        dr.text((i * case + 6, hm + 6), titre, fill=(228, 228, 228, 255))
    pl.save('/tmp/armures_cuir.png')
    print('%d jeux d\'armure ecrits dans %s' % (len(PEAUX), ARM))
    print('apercu : /tmp/armures_cuir.png')


if __name__ == '__main__':
    main()
