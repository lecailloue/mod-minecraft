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


# acier elfique : blanc bleute, presque lunaire
ELFE = Pal(
    **acier((255, 255, 252, 255), (222, 232, 240, 255), (182, 198, 214, 255),
            (128, 148, 170, 255), (74, 92, 114, 255)),
    or_clair=(246, 224, 152, 255), ferrure=(214, 176, 86, 255),
    or_sombre=(150, 114, 44, 255),
    cuir_clair=(198, 176, 140, 255), cuir=(160, 138, 104, 255),
    cuir_sombre=(104, 88, 66, 255),
    bois_clair=(198, 176, 140, 255), bois=(158, 136, 102, 255),
    bois_sombre=(102, 86, 64, 255),
)

# acier nain : sombre, bleui a la forge ; laiton chaud, bois de noyer
NAIN = Pal(
    **acier((214, 222, 230, 255), (158, 172, 186, 255), (112, 126, 140, 255),
            (72, 84, 98, 255), (38, 46, 56, 255)),
    or_clair=(232, 188, 104, 255), ferrure=(176, 130, 54, 255),
    or_sombre=(106, 74, 26, 255),
    cuir_clair=(116, 58, 36, 255), cuir=(86, 40, 24, 255),
    cuir_sombre=(48, 20, 12, 255),
    bois_clair=(96, 66, 38, 255), bois=(70, 47, 26, 255),
    bois_sombre=(44, 28, 15, 255),
)

# acier des hommes : gris neutre, ferrures de fer, cuir fauve
HOMME = Pal(
    **acier((238, 240, 240, 255), (192, 196, 200, 255), (148, 152, 158, 255),
            (102, 106, 112, 255), (58, 61, 66, 255)),
    or_clair=(176, 180, 184, 255), ferrure=(126, 131, 137, 255),
    or_sombre=(74, 78, 84, 255),
    cuir_clair=(154, 112, 64, 255), cuir=(114, 79, 44, 255),
    cuir_sombre=(66, 43, 23, 255),
    bois_clair=(152, 118, 74, 255), bois=(116, 88, 53, 255),
    bois_sombre=(72, 53, 30, 255),
)

# fer orque : noir verdatre, brut, piquete de rouille
ORQUE = Pal(
    **acier((160, 158, 150, 255), (120, 117, 111, 255), (88, 86, 81, 255),
            (59, 57, 53, 255), (33, 32, 29, 255)),
    or_clair=(138, 88, 48, 255), ferrure=(96, 58, 30, 255),
    or_sombre=(58, 34, 18, 255),
    cuir_clair=(102, 86, 64, 255), cuir=(68, 56, 42, 255),
    cuir_sombre=(32, 26, 20, 255),
    bois_clair=(84, 74, 60, 255), bois=(58, 50, 40, 255),
    bois_sombre=(34, 29, 23, 255),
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


# --------------------------------------------------------- formes
def disque(px, cx, cy, r, rampe, lum=LUM):
    import math
    pts = [(cx + math.cos(k * math.pi / 8) * r,
            cy + math.sin(k * math.pi / 8) * r) for k in range(16)]
    poly(px, pts, rampe, lum)


def forme(px, x, y, dx, dy, pts, rampe, lum=LUM):
    """un polygone donne en coordonnees locales (le long de l'axe, en travers)"""
    nx, ny = -dy, dx
    poly(px, [(x + dx * a + nx * b, y + dy * a + ny * b) for a, b in pts],
         rampe, lum)


def _plat(c):
    return lambda s, t: c


def contour(px, pts, couleur, ep=0.55):
    """cerne un polygone d'un trait sombre : a 64 pixels, c'est le contour
    qui fait lire la forme, pas le degrade"""
    n = len(pts)
    r = max(1, int(ep * U))
    for i in range(n):
        x0, y0 = pts[i]
        x1, y1 = pts[(i + 1) % n]
        lg = ((x1 - x0) ** 2 + (y1 - y0) ** 2) ** 0.5
        pas = max(2, int(lg * U * 2))
        for k in range(pas + 1):
            x, y = x0 + (x1 - x0) * k / pas, y0 + (y1 - y0) * k / pas
            cx, cy = int(x * U), int(y * U)
            for j in range(-r, r + 1):
                for i2 in range(-r, r + 1):
                    if i2 * i2 + j * j > r * r:
                        continue
                    ix, iy = cx + i2, cy + j
                    if 0 <= ix < N and 0 <= iy < N:
                        px[ix, iy] = couleur


def forme_plate(px, x, y, dx, dy, pts, fond, bord=None, ep=0.55):
    """un polygone local en aplat, eventuellement cerne"""
    nx, ny = -dy, dx
    monde = [(x + dx * a + nx * b, y + dy * a + ny * b) for a, b in pts]
    poly(px, monde, [fond])
    if bord is not None:
        contour(px, monde, bord, ep)
    return monde


# --------------------------------------------------------- pommeaux
def pommeau_feuille(px, pal, x, y, dx, dy, r=2.4):
    """elfes : une feuille effilee"""
    bloc(px, x + dx * 0.9, y + dy * 0.9, dx, dy, r, r * 0.62, metal(pal),
         pointe=0.58)
    bloc(px, x - dx * 0.9, y - dy * 0.9, dx, dy, r * 0.7, r * 0.42, metal(pal),
         pointe=0.3)


def pommeau_bloc(px, pal, x, y, dx, dy, r=3.0):
    """nains : un contrepoids a pans coupes"""
    forme(px, x, y, dx, dy,
          [(-r, -r * 0.52), (-r * 0.42, -r), (r * 0.42, -r), (r, -r * 0.52),
           (r, r * 0.52), (r * 0.42, r), (-r * 0.42, r), (-r, r * 0.52)],
          rampe_metal(pal))


def pommeau_roue(px, pal, x, y, dx, dy, r=2.9):
    """hommes : le pommeau en roue, signature des epees d'armes"""
    disque(px, x, y, r, rampe_metal(pal))
    disque(px, x, y, r * 0.40, [pal.or_sombre])


def pommeau_pointe(px, pal, x, y, dx, dy, r=2.4):
    """uruks : un contrepoids grossier termine en pointe"""
    forme(px, x, y, dx, dy,
          [(r * 0.5, -r * 0.85), (r * 0.5, r * 0.85), (-r * 0.5, r * 0.6),
           (-r * 2.2, 0.0), (-r * 0.5, -r * 0.6)],
          rampe_fer(pal))


# --------------------------------------------------------- gardes
def garde_feuille(px, pal, x, y, dx, dy, env=5.8):
    """elfes : deux ailes de feuille qui balaient vers la lame"""
    for sens in (1, -1):
        forme(px, x, y, dx, dy,
              [(-1.2, 0.5 * sens), (1.0, 1.1 * sens),
               (env * 0.74, 0.60 * env * sens), (env, 0.92 * env * sens),
               (env * 0.46, 0.76 * env * sens), (0.2, 2.0 * sens)],
              rampe_metal(pal))
    bloc(px, x + dx * 1.5, y + dy * 1.5, dx, dy, 2.6, 2.0, metal(pal),
         pointe=0.5)


def garde_bloc(px, pal, x, y, dx, dy, demi=6.5, epais=1.9):
    """nains : un bloc trapezoidal, plus large du cote de la lame"""
    forme(px, x, y, dx, dy,
          [(-epais, -demi * 0.72), (epais, -demi), (epais, demi),
           (-epais, demi * 0.72)], rampe_metal(pal))
    for s in (-1, 1):
        forme(px, x, y, dx, dy,
              [(-epais * 0.1, s * demi * 0.54), (epais * 0.95, s * demi * 0.64),
               (epais * 0.95, s * demi * 0.40), (-epais * 0.1, s * demi * 0.32)],
              [pal.or_sombre])


def garde_croix(px, pal, x, y, dx, dy, demi=6.0, epais=1.1, courbe=0.0):
    """hommes : une barre droite et mince"""
    nx, ny = -dy, dx
    pas = int(demi * U * 8)
    for i in range(-pas, pas + 1):
        a = demi * i / pas
        dec = courbe * (a / demi) ** 2
        w = epais * (1.0 - 0.40 * abs(a) / demi)
        k = int(w * U * 2) + 2
        for j in range(-k, k + 1):
            o = j / float(U)
            if abs(o) > w:
                continue
            ix = int((x + nx * a + dx * (o + dec)) * U)
            iy = int((y + ny * a + dy * (o + dec)) * U)
            if 0 <= ix < N and 0 <= iy < N:
                px[ix, iy] = metal(pal)(o / w if w else 0.0, a / demi)


def garde_tordue(px, pal, x, y, dx, dy, demi=4.6):
    """uruks : un bout de ferraille plie, plus long d'un cote"""
    forme(px, x, y, dx, dy,
          [(-1.2, -demi * 0.50), (0.8, -demi * 0.80), (2.8, -demi * 1.30),
           (3.8, -demi * 1.00), (1.2, -demi * 0.22), (1.2, demi * 0.85),
           (2.6, demi * 1.50), (0.9, demi * 1.65), (-1.4, demi * 0.75)],
          rampe_fer(pal))


# --------------------------------------------------------- poignees
def poignee_elfe(px, pal, a, b, demi=1.8, chevrons=5):
    """elfes : bois clair poli, sinueux, cercle de fines feuilles d'or"""
    (ax, ay), (bx, by) = a, b
    dx, dy = bx - ax, by - ay
    n = (dx * dx + dy * dy) ** 0.5 or 1.0
    nx, ny = -dy / n, dx / n
    c = [(ax, ay),
         (ax + dx / 3 + nx * 1.4, ay + dy / 3 + ny * 1.4),
         (ax + 2 * dx / 3 - nx * 1.4, ay + 2 * dy / 3 - ny * 1.4),
         (bx, by)]
    trait(px, c, lambda t: demi + 0.35 * t, bois(pal))
    for k in range(chevrons):
        t = 0.12 + k * (0.76 / max(1, chevrons - 1))
        x, y = bez(c, t)
        tx, ty = tangente(c, t)
        bloc(px, x, y, -ty * 0.86 + tx * 0.50, tx * 0.86 + ty * 0.50,
             demi + 0.8, 0.34, metal(pal))
    return c


def poignee_naine(px, pal, a, b, demi=2.5):
    """nains : cuir sombre croise, une seule virole sous la garde"""
    c = droite(a, b)
    trait(px, c, demi, cuir(pal))
    # le croisillon du laçage
    for sens in (1, -1):
        t, k = 0.12, 0
        while t < 0.90:
            x, y = bez(c, t)
            dx, dy = tangente(c, t)
            bloc(px, x, y, -dy * 0.80 + dx * 0.60 * sens,
                 dx * 0.80 + dy * 0.60 * sens, demi + 0.2, 0.30,
                 _plat(pal.cuir_sombre))
            t += 0.17
            k += 1
    x, y = bez(c, 0.97)
    dx, dy = tangente(c, 0.97)
    bloc(px, x, y, dx, dy, 1.2, demi + 0.5, metal(pal))
    return c


def poignee_homme(px, pal, a, b, demi=1.7):
    """hommes : une cordelette enroulee, viroles de fer aux deux bouts"""
    c = droite(a, b)
    trait(px, c, demi, cuir(pal))
    t, k = 0.10, 0
    while t < 0.90:
        x, y = bez(c, t)
        dx, dy = tangente(c, t)
        teinte = pal.cuir_clair if k % 2 == 0 else pal.cuir_sombre
        bloc(px, x, y, -dy * 0.90 + dx * 0.44, dx * 0.90 + dy * 0.44,
             demi + 0.5, 0.50, _plat(teinte))
        t += 0.090
        k += 1
    for t in (0.03, 0.97):
        x, y = bez(c, t)
        dx, dy = tangente(c, t)
        bloc(px, x, y, dx, dy, 0.9, demi + 0.5, metal(pal))
    return c


def poignee_uruk(px, pal, a, b, demi=2.1):
    """uruks : des lanieres de cuir cru inegales, nouees a la va-vite"""
    c = droite(a, b)
    trait(px, c, demi, cuir(pal))
    t = 0.07
    for i, w in enumerate((1.5, 0.8, 1.7, 0.9, 1.6)):
        x, y = bez(c, t)
        dx, dy = tangente(c, t)
        teinte = pal.cuir_sombre if i % 2 == 0 else pal.cuir_clair
        bloc(px, x, y, -dy * 0.82 + dx * 0.57, dx * 0.82 + dy * 0.57,
             demi + 1.0, w, _plat(teinte))
        t += 0.19
    return c


# --------------------------------------------------------- hampes
def hampe_elfe(px, pal, a, b, demi=1.3, anneaux=()):
    """elfes : une hampe fine et nue, qui s'affine vers le talon"""
    c = droite(a, b)
    trait(px, c, lambda t: demi * (0.62 + 0.38 * t), bois(pal))
    for t in anneaux:
        x, y = bez(c, t)
        dx, dy = tangente(c, t)
        bloc(px, x, y, -dy, dx, demi + 0.5, 0.32, metal(pal))
    return c


def hampe_naine(px, pal, a, b, demi=2.3):
    """nains : bois epais, gaine de cuir au milieu, une virole sous le fer"""
    c = droite(a, b)
    trait(px, c, demi, bois(pal))
    t, k = 0.10, 0
    while t < 0.62:
        x, y = bez(c, t)
        dx, dy = tangente(c, t)
        teinte = pal.cuir_clair if k % 2 == 0 else pal.cuir_sombre
        bloc(px, x, y, -dy * 0.86 + dx * 0.50, dx * 0.86 + dy * 0.50,
             demi + 0.4, 0.60, _plat(teinte))
        t += 0.064
        k += 1
    for t, lg in ((0.02, 1.4), (0.96, 1.6)):
        x, y = bez(c, t)
        dx, dy = tangente(c, t)
        bloc(px, x, y, dx, dy, lg, demi + 0.6, metal(pal))
    return c


def hampe_homme(px, pal, a, b, demi=1.7):
    c = droite(a, b)
    trait(px, c, demi, bois(pal))
    t, k = 0.04, 0
    while t < 0.34:
        x, y = bez(c, t)
        dx, dy = tangente(c, t)
        teinte = pal.cuir_clair if k % 2 == 0 else pal.cuir
        bloc(px, x, y, -dy * 0.90 + dx * 0.44, dx * 0.90 + dy * 0.44,
             demi + 0.5, 0.50, _plat(teinte))
        t += 0.052
        k += 1
    x, y = bez(c, 0.92)
    dx, dy = tangente(c, 0.92)
    bloc(px, x, y, dx, dy, 1.1, demi + 0.5, metal(pal))
    return c


def hampe_uruk(px, pal, a, b, demi=1.9):
    """tordue, liee de cuir cru, sans une seule ferrure"""
    (ax, ay), (bx, by) = a, b
    dx, dy = bx - ax, by - ay
    n = (dx * dx + dy * dy) ** 0.5 or 1.0
    nx, ny = -dy / n, dx / n
    c = [(ax, ay),
         (ax + dx / 3 + nx * 1.9, ay + dy / 3 + ny * 1.9),
         (ax + 2 * dx / 3 - nx * 1.3, ay + 2 * dy / 3 - ny * 1.3),
         (bx, by)]
    trait(px, c, demi, bois(pal))
    for t, w in ((0.20, 1.2), (0.46, 0.6), (0.74, 1.4)):
        x, y = bez(c, t)
        tx, ty = tangente(c, t)
        bloc(px, x, y, -ty * 0.84 + tx * 0.54, tx * 0.84 + ty * 0.54,
             demi + 1.0, w, cuir(pal))
    return c


def piquer(px, pts, couleur, graine=7):
    """des pixels de rouille semes dans une zone (armes orques)"""
    for (x, y) in pts:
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
