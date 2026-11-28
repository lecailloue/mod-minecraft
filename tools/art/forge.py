#!/usr/bin/env python3
"""Primitives de dessin partagees par toutes les armes du mod.

Tout est trace en 4x puis ramene en 64x64 par vote majoritaire : pas de
lissage, du vrai pixel art. Les armes vont toujours du coin bas-gauche
(pommeau, talon de hampe) au coin haut-droit (pointe, tranchant), comme
les outils de Minecraft en modele item/handheld.
"""

from PIL import Image

S = 64
U = 4
N = S * U

LUM = (-0.62, -0.78)


def pw(v, e):
    """puissance sure : on ne passe jamais sous zero"""
    return max(0.0, v) ** e        # la lumiere vient du haut-gauche


# ------------------------------------------------------------- palettes
class Pal:
    def __init__(self, **kw):
        self.__dict__.update(kw)


def acier(fil, clair, moyen, gorge, dos):
    return dict(fil=fil, clair=clair, moyen=moyen, gorge=gorge, dos=dos)


# acier elfique : poli, bleute
ELFE = Pal(
    **acier((247, 251, 255, 255), (196, 211, 226, 255), (152, 169, 189, 255),
            (101, 117, 139, 255), (58, 70, 87, 255)),
    or_clair=(240, 219, 150, 255), ferrure=(201, 160, 74, 255),
    or_sombre=(138, 104, 40, 255),
    cuir_clair=(142, 46, 60, 255), cuir=(110, 31, 44, 255),
    cuir_sombre=(62, 14, 23, 255),
    bois_clair=(150, 126, 88, 255), bois=(116, 94, 62, 255),
    bois_sombre=(74, 58, 36, 255),
)

# acier nain : sombre, bleui a la forge, ferrures de laiton
NAIN = Pal(
    **acier((226, 234, 240, 255), (171, 184, 196, 255), (124, 137, 150, 255),
            (82, 93, 105, 255), (45, 52, 61, 255)),
    or_clair=(226, 190, 112, 255), ferrure=(176, 134, 58, 255),
    or_sombre=(112, 80, 30, 255),
    cuir_clair=(120, 72, 42, 255), cuir=(88, 50, 28, 255),
    cuir_sombre=(50, 27, 15, 255),
    bois_clair=(128, 96, 58, 255), bois=(98, 71, 41, 255),
    bois_sombre=(62, 43, 24, 255),
)

# acier des hommes : gris franc, garnitures de fer, cuir fauve
HOMME = Pal(
    **acier((236, 242, 248, 255), (189, 199, 210, 255), (146, 157, 170, 255),
            (100, 110, 124, 255), (57, 64, 75, 255)),
    or_clair=(166, 170, 176, 255), ferrure=(122, 127, 134, 255),
    or_sombre=(76, 80, 87, 255),
    cuir_clair=(140, 102, 60, 255), cuir=(107, 74, 42, 255),
    cuir_sombre=(66, 44, 24, 255),
    bois_clair=(146, 114, 72, 255), bois=(112, 85, 51, 255),
    bois_sombre=(70, 52, 30, 255),
)

# fer orque : brut, noirci, piquete de rouille
ORQUE = Pal(
    **acier((178, 182, 180, 255), (134, 138, 136, 255), (98, 100, 98, 255),
            (68, 69, 68, 255), (38, 38, 38, 255)),
    or_clair=(150, 96, 54, 255), ferrure=(110, 66, 34, 255),
    or_sombre=(70, 40, 20, 255),
    cuir_clair=(66, 58, 48, 255), cuir=(46, 40, 33, 255),
    cuir_sombre=(27, 23, 19, 255),
    bois_clair=(96, 80, 58, 255), bois=(72, 59, 42, 255),
    bois_sombre=(44, 35, 24, 255),
)

ROUILLE = (122, 68, 32, 255)


def neuf():
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    return img, img.load()


# ------------------------------------------------------------- courbes
def bez(p, t):
    (x0, y0), (x1, y1), (x2, y2), (x3, y3) = p
    u = 1 - t
    a, b, c, d = u * u * u, 3 * u * u * t, 3 * u * t * t, t * t * t
    return (a * x0 + b * x1 + c * x2 + d * x3,
            a * y0 + b * y1 + c * y2 + d * y3)


def tangente(p, t):
    x1, y1 = bez(p, min(1.0, t + 1e-3))
    x0, y0 = bez(p, max(0.0, t - 1e-3))
    dx, dy = x1 - x0, y1 - y0
    n = (dx * dx + dy * dy) ** 0.5 or 1.0
    return dx / n, dy / n


def droite(a, b):
    """une bezier qui est en fait un segment"""
    (ax, ay), (bx, by) = a, b
    return [(ax, ay),
            (ax + (bx - ax) / 3, ay + (by - ay) / 3),
            (ax + 2 * (bx - ax) / 3, ay + 2 * (by - ay) / 3),
            (bx, by)]


def trait(px, courbe, demi, couleur, t0=0.0, t1=1.0, pas=16000):
    """pose une bande le long d'une courbe ; couleur(s, t) avec s dans [-1, 1]"""
    for i in range(pas + 1):
        t = t0 + (t1 - t0) * i / pas
        x, y = bez(courbe, t)
        dx, dy = tangente(courbe, t)
        nx, ny = -dy, dx
        w = demi(t) if callable(demi) else demi
        k = int(w * U * 2) + 2
        for j in range(-k, k + 1):
            o = j / float(U)
            if abs(o) > w:
                continue
            ix, iy = int((x + nx * o) * U), int((y + ny * o) * U)
            if 0 <= ix < N and 0 <= iy < N:
                px[ix, iy] = couleur(o / w if w else 0.0, t)


def bloc(px, cx, cy, dx, dy, demi_long, demi_large, couleur, pointe=0.0):
    """un fer droit oriente, eventuellement effile aux deux bouts"""
    nx, ny = -dy, dx
    pas = max(8, int(demi_long * U * 6))
    for i in range(-pas, pas + 1):
        a = demi_long * i / pas
        w = demi_large * (1.0 - pointe * abs(a) / demi_long)
        k = int(w * U * 2) + 2
        for j in range(-k, k + 1):
            o = j / float(U)
            if abs(o) > w:
                continue
            ix = int((cx + dx * a + nx * o) * U)
            iy = int((cy + dy * a + ny * o) * U)
            if 0 <= ix < N and 0 <= iy < N:
                px[ix, iy] = couleur(o / w if w else 0.0, a / demi_long)


def poly(px, pts, rampe, lum=LUM):
    """remplit un polygone avec un degrade oriente ; rampe du sombre au clair"""
    P = [(x * U, y * U) for x, y in pts]
    pr = [p[0] * lum[0] + p[1] * lum[1] for p in P]
    lo, hi = min(pr), max(pr)
    etendue = (hi - lo) or 1.0
    n = len(rampe)
    ys = [p[1] for p in P]
    for y in range(max(0, int(min(ys))), min(N - 1, int(max(ys))) + 1):
        yc = y + 0.5
        xs = []
        for i in range(len(P)):
            xa, ya = P[i]
            xb, yb = P[(i + 1) % len(P)]
            if (ya <= yc < yb) or (yb <= yc < ya):
                xs.append(xa + (yc - ya) * (xb - xa) / (yb - ya))
        xs.sort()
        for k in range(0, len(xs) - 1, 2):
            for x in range(max(0, int(xs[k])), min(N - 1, int(xs[k + 1])) + 1):
                p = (x * lum[0] + y * lum[1] - lo) / etendue
                px[x, y] = rampe[min(n - 1, max(0, int(p * n)))]


# --------------------------------------------------------- nuanciers
def lame_double(pal):
    """lame droite a deux tranchants, gorge au milieu, eclairee en haut a gauche"""
    def f(s, t):
        a = abs(s)
        if t > 0.90:
            return pal.clair if a < 0.5 else pal.fil
        if a > 0.84:
            return pal.fil if s < 0 else pal.clair
        if a > 0.50:
            return pal.clair if s < 0 else pal.moyen
        if a > 0.20:
            return pal.moyen if s < 0 else pal.gorge
        return pal.gorge
    return f


def lame_simple(pal, gorge=True):
    """lame a un tranchant : fil en bas a droite, dos sombre en haut a gauche"""
    def f(s, t):
        if t > 0.86:
            if s > 0.30:
                return pal.clair
            return pal.moyen if s > -0.45 else pal.gorge
        if s > 0.86:
            return pal.fil
        if s > 0.34:
            return pal.clair
        if s > -0.10:
            return pal.moyen
        if s > -0.62:
            return pal.gorge if gorge else pal.moyen
        return pal.dos
    return f


def cuir(pal):
    def f(s, t):
        if s > 0.62 or s < -0.62:
            return pal.cuir_sombre
        return pal.cuir_clair if s > -0.1 else pal.cuir
    return f


def bois(pal):
    def f(s, t):
        if s > 0.66:
            return pal.bois_sombre
        if s < -0.52:
            return pal.bois_clair
        # veinage : une rainure sombre qui court le long de la hampe
        if -0.18 < s < 0.06 and (int(t * 42) % 3) == 0:
            return pal.bois_sombre
        return pal.bois
    return f


def metal(pal):
    def f(s, t):
        if s < -0.45:
            return pal.or_clair
        if s > 0.55:
            return pal.or_sombre
        return pal.ferrure
    return f


def rampe_fer(pal):
    return [pal.dos, pal.gorge, pal.moyen, pal.clair, pal.fil]


def rampe_metal(pal):
    return [pal.or_sombre, pal.ferrure, pal.or_clair]


# --------------------------------------------------------- morceaux
def poignee(px, pal, a, b, demi=2.0, chevrons=0, ferree=True):
    """une poignee de cuir de a vers b, avec son pommeau"""
    c = droite(a, b)
    trait(px, c, lambda t: demi + 0.3 * t, cuir(pal))
    if chevrons:
        for k in range(chevrons):
            t = 0.12 + k * (0.76 / max(1, chevrons - 1))
            x, y = bez(c, t)
            dx, dy = tangente(c, t)
            ax = -dy * 0.88 + dx * 0.47
            ay = dx * 0.88 + dy * 0.47
            bloc(px, x, y, ax, ay, demi + 0.5, 0.40, metal(pal))
    if ferree:
        bx, by = b
        dx, dy = tangente(c, 1.0)
        bloc(px, bx + dx * 0.8, by + dy * 0.8, dx, dy, 2.2, demi - 0.2,
             metal(pal), pointe=0.5)


def hampe(px, pal, a, b, demi=1.7, anneaux=()):
    """une hampe de bois, avec d'eventuels anneaux de fer"""
    c = droite(a, b)
    trait(px, c, demi, bois(pal))
    for t in anneaux:
        x, y = bez(c, t)
        dx, dy = tangente(c, t)
        bloc(px, x, y, -dy, dx, demi + 0.7, 0.75, metal(pal))


def garde_croix(px, pal, x, y, dx, dy, demi=6.0, epais=1.1, courbe=0.0):
    """une garde en croix, droite ou legerement incurvee vers la lame"""
    nx, ny = -dy, dx
    pas = int(demi * U * 8)
    for i in range(-pas, pas + 1):
        a = demi * i / pas
        # la courbure pousse les quillons vers la pointe
        dec = courbe * (a / demi) ** 2
        w = epais * (1.0 - 0.45 * abs(a) / demi)
        k = int(w * U * 2) + 2
        for j in range(-k, k + 1):
            o = j / float(U)
            if abs(o) > w:
                continue
            ix = int((x + nx * a + dx * (o + dec)) * U)
            iy = int((y + ny * a + dy * (o + dec)) * U)
            if 0 <= ix < N and 0 <= iy < N:
                px[ix, iy] = metal(pal)(o / w if w else 0.0, a / demi)


def pommeau(px, pal, x, y, dx, dy, r=2.4):
    bloc(px, x + dx * 0.8, y + dy * 0.8, dx, dy, r, r * 0.62, metal(pal),
         pointe=0.55)
    bloc(px, x - dx * 0.8, y - dy * 0.8, dx, dy, r * 0.6, r * 0.46, metal(pal),
         pointe=0.35)


def piquer(px, pts, couleur, graine=7):
    """des pixels de rouille semes dans une zone (armes orques)"""
    a = graine
    for (x, y) in pts:
        a = (a * 1103515245 + 12345) & 0x7FFFFFFF
        ix, iy = int(x * U), int(y * U)
        for j in range(U):
            for i in range(U):
                if 0 <= ix + i < N and 0 <= iy + j < N:
                    if px[ix + i, iy + j][3]:
                        px[ix + i, iy + j] = couleur


# --------------------------------------------------------- reduction
def reduire(img):
    fin = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    src, dst = img.load(), fin.load()
    for y in range(S):
        for x in range(S):
            votes, plein = {}, 0
            for j in range(U):
                for i in range(U):
                    c = src[x * U + i, y * U + j]
                    if c[3] == 0:
                        continue
                    plein += 1
                    votes[c] = votes.get(c, 0) + 1
            if plein * 2 >= U * U and votes:
                dst[x, y] = max(votes.items(), key=lambda kv: kv[1])[0]
    return fin
