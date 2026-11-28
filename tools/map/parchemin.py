"""La Hautemarche dessinee a la main, sur parchemin.

C'est la carte que le joueur a avant d'avoir rien exploré : un vieux plan a l'encre
sepia, trace a partir du vrai relief du monde. Cotes, fleuves, montagnes hachurees,
forets piquetees, marais, terres de cendre — tout vient de hautemarche.bin et de
zones.bin, donc tout colle au terrain. Le papier, le cadre et la rose des vents sont
repris du parchemin fourni.

    python3 tools/map/parchemin.py [chemin/du/parchemin.png]

Le resultat va dans assets/ringsofash/textures/gui/parchemin.png.
"""
import math
import os
import random
import struct
import sys
import zlib

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ICI = os.path.dirname(os.path.abspath(__file__))
RACINE = os.path.abspath(os.path.join(ICI, '..', '..'))
DATA = os.path.join(RACINE, 'src', 'main', 'resources', 'data', 'ringsofash', 'map')
SORTIE = os.path.join(RACINE, 'src', 'main', 'resources', 'assets', 'ringsofash', 'textures', 'gui', 'parchemin.png')

N = 2000              # la grille du monde : 2000 cases de 2,5 blocs
SEA = 63
TEX = 2048            # on dessine en grand, on reduit a la fin
FINAL = 1024
MARGE = 0.055         # part du cadre de chaque cote ; l'interieur est exactement le monde
INT = int(TEX * (1 - 2 * MARGE))

# les biomes, dans l'ordre de MapData
B_PLAINE, B_JAUNE, B_CENDRE, B_FORET, B_MONTS, B_CIMES = 0, 1, 2, 3, 4, 5
B_MER, B_RIVAGE, B_RIVIERE, B_MONTS_CENDRE, B_CLAIR, B_BOSQ, B_LAVE = 6, 7, 8, 9, 10, 11, 12
# les zones peintes
Z_SHIRE, Z_ELVEN, Z_FANGORN, Z_MARSH, Z_CYPRESS = 1, 2, 3, 4, 5

ENCRE = (74, 54, 38)
ENCRE_PALE = (122, 100, 76)


# ------------------------------------------------------------------ les donnees du monde

def lire_monde():
    """hauteurs, niveau d'eau et biome, tels que le jeu les lit"""
    brut = open(os.path.join(DATA, 'hautemarche.bin'), 'rb').read()
    assert brut[:4] == b'RAMP', 'hautemarche.bin : signature inattendue'
    n = struct.unpack('>i', brut[4:8])[0]
    corps = zlib.decompress(brut[8:])
    k = n * n
    h = np.frombuffer(corps, dtype='>u2', count=k).astype(np.int32).reshape(n, n) - 64
    wl = np.frombuffer(corps, dtype='>u2', count=k, offset=2 * k).astype(np.int32).reshape(n, n) - 64
    wl[wl == -64] = 0
    bio = np.frombuffer(corps, dtype='u1', count=k, offset=4 * k).reshape(n, n)
    return h, wl, bio


def lire_zones():
    """les grandes zones peintes, rééchantillonnées sur la grille du monde"""
    p = os.path.join(DATA, 'zones.bin')
    if not os.path.exists(p):
        return np.zeros((N, N), dtype=np.uint8)
    brut = open(p, 'rb').read()
    n = struct.unpack('>i', brut[4:8])[0]
    g = np.frombuffer(zlib.decompress(brut[8:]), dtype='u1', count=n * n).reshape(n, n)
    idx = (np.arange(N) * n // N)
    return g[np.ix_(idx, idx)]


# ------------------------------------------------------------------ le papier

def papier(source):
    """le parchemin : on garde le cadre et le grain, on vide l'interieur"""
    src = Image.open(source).convert('RGB').resize((TEX, TEX), Image.LANCZOS)
    base = src.copy()
    a = np.asarray(src, dtype=np.float32)

    # le grain du papier, pris dans un coin reste vierge
    marge = int(TEX * MARGE)
    coin = a[int(TEX * 0.80):int(TEX * 0.90), int(TEX * 0.08):int(TEX * 0.18)]
    moyenne = coin.reshape(-1, 3).mean(axis=0)
    grain = coin.reshape(-1, 3)[:, 0] - moyenne[0]

    rng = np.random.default_rng(7)
    interieur = np.empty((TEX - 2 * marge, TEX - 2 * marge, 3), dtype=np.float32)
    interieur[:] = moyenne
    bruit = rng.choice(grain, size=interieur.shape[:2])
    # quelques nuages tres doux, pour que le papier ne soit pas plat
    nuage = rng.normal(0, 1, (TEX // 16, TEX // 16)).astype(np.float32)
    nuage = np.asarray(Image.fromarray(nuage, mode='F').resize(interieur.shape[:2], Image.BICUBIC))
    nuage = nuage / (abs(nuage).max() + 1e-6) * 7.0
    for c in range(3):
        interieur[..., c] += bruit * 0.9 + nuage

    a[marge:TEX - marge, marge:TEX - marge] = interieur
    base = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))

    # on remet la rose des vents a sa place
    rose = src.crop((int(TEX * MARGE), int(TEX * MARGE), int(TEX * 0.21), int(TEX * 0.21)))
    base.paste(rose, (int(TEX * MARGE), int(TEX * MARGE)))
    return base, marge


# ------------------------------------------------------------------ le trace

def contour(masque):
    """le bord d'un masque : vrai la ou le masque change"""
    m = masque.astype(np.int8)
    bord = np.zeros_like(m, dtype=bool)
    bord[1:, :] |= m[1:, :] != m[:-1, :]
    bord[:, 1:] |= m[:, 1:] != m[:, :-1]
    return bord & masque


def pose(dr, masque, couleur, taille=1):
    """pose un pixel d'encre partout ou le masque est vrai, en coordonnees de texture"""
    ys, xs = np.nonzero(masque)
    e = INT / float(N)
    for y, x in zip(ys, xs):
        px, py = x * e, y * e
        dr.rectangle([px, py, px + taille, py + taille], fill=couleur)


def mer(dr, sea, h):
    """les vagues du large : des traits horizontaux qui s'espacent en s'eloignant du rivage"""
    e = INT / float(N)
    pas = 13
    for gy in range(0, N, pas):
        ligne = sea[gy]
        x = 0
        while x < N:
            if not ligne[x]:
                x += 1
                continue
            x1 = x
            while x1 < N and ligne[x1]:
                x1 += 1
            # un trait ondule, coupe en morceaux
            seg = x
            while seg < x1:
                lon = random.randint(14, 44)
                fin = min(x1, seg + lon)
                if fin - seg > 6:
                    oy = math.sin(seg * 0.05 + gy * 0.3) * 2.2
                    dr.line([seg * e, gy * e + oy, fin * e, gy * e + oy],
                            fill=ENCRE_PALE, width=2)
                seg = fin + random.randint(16, 46)
            x = x1


def fleuves(dr, riviere):
    """les cours d'eau : deux berges, comme sur les vieux plans"""
    pose(dr, contour(riviere), ENCRE_PALE, taille=2)


def cotes(dr, terre):
    """la cote : un trait franc, double d'un liseré plus pale au large"""
    bord = contour(terre)
    pose(dr, bord, ENCRE, taille=3)


def montagne(dr, cx, cy, taille, fonce):
    """un petit mont a l'ancienne : deux pentes et des hachures dans l'ombre"""
    g = (cx - taille, cy + taille * 0.55)
    d = (cx + taille, cy + taille * 0.55)
    s = (cx, cy - taille * 0.75)
    dr.line([g, s], fill=fonce, width=2)
    dr.line([s, d], fill=fonce, width=2)
    # hachures du versant droit, dans l'ombre
    n = max(2, int(taille / 2.2))
    for i in range(1, n + 1):
        t = i / float(n + 1)
        x0 = s[0] + (d[0] - s[0]) * t
        y0 = s[1] + (d[1] - s[1]) * t
        dr.line([x0, y0, x0 - taille * 0.22 * (1 - t), y0 + taille * 0.42 * (1 - t) + taille * 0.2],
                fill=ENCRE_PALE, width=1)


def reliefs(dr, h, bio, sea):
    """on seme des monts la ou le terrain est haut, d'autant plus gros qu'il l'est"""
    e = INT / float(N)
    rng = random.Random(11)
    # on balaie en quinconce pour eviter l'alignement en grille
    # seize pour cent du monde sont montagneux : c'est la seulement qu'on plante des monts
    pas = 13
    for gy in range(2, N - 2, pas):
        dec = (gy // pas % 2) * pas // 2
        for gx in range(2 + dec, N - 2, pas):
            if sea[gy, gx]:
                continue
            alt = h[gy, gx]
            b = bio[gy, gx]
            if b == B_CIMES:
                t, col, p = 11.0, ENCRE, 0.55
            elif b in (B_MONTS, B_MONTS_CENDRE):
                t, col, p = 7.8, ENCRE, 0.45
            elif alt > SEA + 34:
                t, col, p = 4.4, ENCRE_PALE, 0.18     # une colline de loin en loin
            else:
                continue
            if rng.random() > p:
                continue
            cx = (gx + rng.uniform(-2, 2)) * e
            cy = (gy + rng.uniform(-2, 2)) * e
            montagne(dr, cx, cy, t * rng.uniform(0.8, 1.25), col)


def arbre(dr, cx, cy, t, col):
    """un arbuste de carte ancienne : une touffe ronde sur un trait"""
    dr.line([cx, cy + t * 0.9, cx, cy + t * 0.2], fill=col, width=1)
    dr.ellipse([cx - t, cy - t * 0.8, cx + t, cy + t * 0.5], outline=col, width=1)


def forets(dr, bio, zones, sea):
    """les bois : des touffes, serrees dans les grandes forets, clairsemees ailleurs"""
    e = INT / float(N)
    rng = random.Random(23)
    densite = {B_FORET: 0.30, B_BOSQ: 0.15, B_CLAIR: 0.18}
    zone_dens = {Z_ELVEN: 0.30, Z_FANGORN: 0.38, Z_CYPRESS: 0.28}
    pas = 8
    for gy in range(1, N - 1, pas):
        dec = (gy // pas % 2) * pas // 2
        for gx in range(1 + dec, N - 1, pas):
            if sea[gy, gx]:
                continue
            z = zones[gy, gx]
            d = max(densite.get(bio[gy, gx], 0.0), zone_dens.get(z, 0.0))
            if d <= 0 or rng.random() > d:
                continue
            t = 3.4 if z == Z_FANGORN else 2.9
            arbre(dr, (gx + rng.uniform(-2, 2)) * e, (gy + rng.uniform(-2, 2)) * e,
                  t * rng.uniform(0.85, 1.2), ENCRE if z == Z_FANGORN else ENCRE_PALE)


def marais(dr, zones):
    """le marais : de courts traits horizontaux par paires"""
    e = INT / float(N)
    rng = random.Random(31)
    for gy in range(1, N - 1, 8):
        for gx in range(1, N - 1, 8):
            if zones[gy, gx] != Z_MARSH or rng.random() > 0.45:
                continue
            x, y = gx * e, gy * e
            dr.line([x - 5, y, x + 5, y], fill=ENCRE_PALE, width=1)
            dr.line([x - 2, y + 3, x + 7, y + 3], fill=ENCRE_PALE, width=1)


def comte(dr, zones, sea):
    """la Comte : des haies et des champs, pas une foret"""
    e = INT / float(N)
    rng = random.Random(53)
    for gy in range(1, N - 1, 10):
        for gx in range(1, N - 1, 10):
            if zones[gy, gx] != Z_SHIRE or sea[gy, gx] or rng.random() > 0.30:
                continue
            x, y = (gx + rng.uniform(-3, 3)) * e, (gy + rng.uniform(-3, 3)) * e
            lon = rng.uniform(5, 11)
            if rng.random() < 0.5:
                dr.line([x, y, x + lon, y], fill=ENCRE_PALE, width=1)
            else:
                dr.line([x, y, x, y + lon], fill=ENCRE_PALE, width=1)


def cendres(dr, bio, h):
    """les terres de cendre : un piquete sombre et irregulier"""
    e = INT / float(N)
    rng = random.Random(41)
    for gy in range(1, N - 1, 5):
        for gx in range(1, N - 1, 5):
            if bio[gy, gx] not in (B_CENDRE, B_MONTS_CENDRE) or rng.random() > 0.35:
                continue
            x, y = (gx + rng.uniform(-2, 2)) * e, (gy + rng.uniform(-2, 2)) * e
            dr.point([(x, y), (x + 1, y), (x, y + 1)], fill=ENCRE)


def lave(dr, bio):
    """les rivieres de lave : un trait plus epais, presque noir"""
    pose(dr, bio == B_LAVE, (58, 32, 24), taille=3)


# ------------------------------------------------------------------ tout ensemble

def main(source):
    h, wl, bio = lire_monde()
    zones = lire_zones()
    sea = (bio == B_MER) | (h < SEA)
    terre = ~sea
    riviere = (bio == B_RIVIERE) | (wl > 0)

    base, marge = papier(source)
    calque = Image.new('RGBA', (INT, INT), (0, 0, 0, 0))
    dr = ImageDraw.Draw(calque)

    random.seed(5)
    mer(dr, sea, h)
    cotes(dr, terre)
    fleuves(dr, riviere)
    reliefs(dr, h, bio, sea)
    forets(dr, bio, zones, sea)
    marais(dr, zones)
    comte(dr, zones, sea)
    cendres(dr, bio, h)
    lave(dr, bio)

    # l'encre boit un peu dans le papier
    calque = calque.filter(ImageFilter.GaussianBlur(0.4))

    base = base.convert('RGBA')
    base.alpha_composite(calque, (marge, marge))
    out = base.convert('RGB').resize((FINAL, FINAL), Image.LANCZOS)
    os.makedirs(os.path.dirname(SORTIE), exist_ok=True)
    out.save(SORTIE)
    print('ecrit', SORTIE, out.size)
    apercu = os.path.join('/tmp', 'parchemin_apercu.png')
    out.save(apercu)
    print('apercu', apercu)


if __name__ == '__main__':
    src = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ICI, 'parchemin_source.png')
    main(src)
