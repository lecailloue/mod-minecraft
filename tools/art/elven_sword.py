#!/usr/bin/env python3
"""Dessine l'epee elfique : lame courbe a un tranchant, garde et pommeau dores,
poignee de cuir cramoisi ceinte de chevrons. Sortie 64x64, pixel art net
(on rend en 4x puis on ramene par vote majoritaire, sans lissage)."""

import os
from PIL import Image

S = 64          # cote final
U = 4           # supersampling
N = S * U

# ---------------------------------------------------------------- palette
ACIER_FIL   = (247, 251, 255, 255)
ACIER_CLAIR = (196, 211, 226, 255)
ACIER       = (152, 169, 189, 255)
GORGE       = (101, 117, 139, 255)
DOS         = (58, 70, 87, 255)
OR_CLAIR    = (240, 219, 150, 255)
OR          = (201, 160, 74, 255)
OR_SOMBRE   = (138, 104, 40, 255)
CUIR        = (110, 31, 44, 255)
CUIR_CLAIR  = (142, 46, 60, 255)
CUIR_SOMBRE = (62, 14, 23, 255)

# variante lueur : la lame vire au bleu glacier
LUEUR = {
    (247, 251, 255, 255): (236, 253, 255, 255),
    (196, 211, 226, 255): (170, 236, 255, 255),
    (152, 169, 189, 255): (110, 206, 246, 255),
    (101, 117, 139, 255): (64, 157, 214, 255),
    (58, 70, 87, 255):    (34, 100, 160, 255),
}


def bez(p, t):
    """point d'une bezier cubique"""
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


# ------------------------------------------------------------ geometrie
# repere en coordonnees 64 ; pommeau en bas a gauche, pointe en haut a droite
LAME = [(23.0, 42.0), (40.0, 34.0), (55.5, 24.0), (59.0, 3.0)]
POIGNEE = [(23.0, 42.0), (18.0, 46.0), (13.0, 51.5), (7.0, 57.0)]


def largeur_lame(t):
    """demi-largeur de la lame : etroite au talon, ventre plein, longue pointe"""
    if t < 0.10:
        return 1.9 + (t / 0.10) * 1.5          # 1.9 -> 3.4
    if t < 0.60:
        return 3.4 - ((t - 0.10) / 0.50) * 0.3  # 3.4 -> 3.1
    reste = max(0.0, 1.0 - (t - 0.60) / 0.40)
    return max(0.95, 3.1 * reste ** 0.5)


def teinte_lame(s, t):
    """s = -1 (dos) .. +1 (tranchant)"""
    if t > 0.86:                      # la pointe est pleine, pas de gorge
        if s > 0.30:
            return ACIER_CLAIR
        return ACIER if s > -0.45 else GORGE
    if s > 0.86:
        return ACIER_FIL              # le fil, une ligne vive
    if s > 0.34:
        return ACIER_CLAIR
    if s > -0.10:
        return ACIER
    if s > -0.62:
        return GORGE                  # la gorge, creusee pres du dos
    return DOS


def teinte_poignee(s, t):
    if s > 0.62 or s < -0.62:
        return CUIR_SOMBRE
    if s > -0.1:
        return CUIR_CLAIR
    return CUIR


def trait(px, courbe, demi, couleur, t0=0.0, t1=1.0, pas=24000):
    """pose une bande le long d'une bezier"""
    for i in range(pas + 1):
        t = t0 + (t1 - t0) * i / pas
        x, y = bez(courbe, t)
        dx, dy = tangente(courbe, t)
        nx, ny = -dy, dx
        w = demi(t)
        k = int(w * U * 2) + 2
        for j in range(-k, k + 1):
            o = j / (U * 1.0)
            if abs(o) > w:
                continue
            s = o / w if w else 0.0
            cx, cy = x + nx * o, y + ny * o
            ix, iy = int(cx * U), int(cy * U)
            if 0 <= ix < N and 0 <= iy < N:
                px[ix, iy] = couleur(s, t)


def bloc(px, cx, cy, dx, dy, demi_long, demi_large, couleur, pointe=0.0):
    """un fer droit (garde, pommeau) : rectangle oriente, eventuellement effile"""
    nx, ny = -dy, dx
    pas = int(demi_long * U * 6)
    for i in range(-pas, pas + 1):
        a = demi_long * i / pas
        f = 1.0 - pointe * abs(a) / demi_long
        w = demi_large * f
        k = int(w * U * 2) + 2
        for j in range(-k, k + 1):
            o = j / (U * 1.0)
            if abs(o) > w:
                continue
            x, y = cx + dx * a + nx * o, cy + dy * a + ny * o
            ix, iy = int(x * U), int(y * U)
            if 0 <= ix < N and 0 <= iy < N:
                px[ix, iy] = couleur(o / w if w else 0.0, a / demi_long)


def or_relief(s, t):
    if s < -0.45:
        return OR_CLAIR
    if s > 0.55:
        return OR_SOMBRE
    return OR


def main():
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()

    # --- poignee de cuir
    trait(px, POIGNEE, lambda t: 2.0 + 0.35 * t, teinte_poignee)

    # --- chevrons dores sur la poignee
    for k in range(6):
        t = 0.12 + k * 0.148
        x, y = bez(POIGNEE, t)
        dx, dy = tangente(POIGNEE, t)
        # chevron : legerement incline par rapport a la normale
        ax, ay = -dy * 0.88 + dx * 0.47, dx * 0.88 + dy * 0.47
        bloc(px, x, y, ax, ay, 2.5, 0.40, or_relief)

    # --- lame
    trait(px, LAME, largeur_lame, teinte_lame)

    # --- garde : fer triangulaire qui embrasse le talon de la lame
    gx, gy = bez(LAME, 0.0)
    gdx, gdy = tangente(LAME, 0.0)
    bloc(px, gx + gdx * 1.2, gy + gdy * 1.2, gdx, gdy, 3.4, 2.3, or_relief, pointe=0.62)
    bloc(px, gx - gdx * 1.6, gy - gdy * 1.6, gdx, gdy, 1.6, 1.5, or_relief, pointe=0.35)

    # --- pommeau : feuille evasee
    pxp, pyp = bez(POIGNEE, 1.0)
    pdx, pdy = tangente(POIGNEE, 1.0)
    bloc(px, pxp + pdx * 0.9, pyp + pdy * 0.9, -pdy, pdx, 2.6, 1.5, or_relief, pointe=0.55)
    bloc(px, pxp - pdx * 0.9, pyp - pdy * 0.9, -pdy, pdx, 1.5, 1.1, or_relief, pointe=0.4)

    # ------------------------------------------------ reduction pixel art
    fin = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    fp = fin.load()
    for y in range(S):
        for x in range(S):
            votes = {}
            plein = 0
            for j in range(U):
                for i in range(U):
                    c = px[x * U + i, y * U + j]
                    if c[3] == 0:
                        continue
                    plein += 1
                    votes[c] = votes.get(c, 0) + 1
            if plein * 2 >= U * U and votes:
                fp[x, y] = max(votes.items(), key=lambda kv: kv[1])[0]

    racine = os.path.join(os.path.dirname(__file__), "..", "..",
                          "src", "main", "resources", "assets", "ringsofash",
                          "textures", "item")
    sortie = os.path.abspath(os.path.join(racine, "elven_sword.png"))
    fin.save(sortie)
    print("ecrit", sortie)

    # la meme lame, bleue, pour l'etat qui brille
    bleu = fin.copy()
    bp = bleu.load()
    for y in range(S):
        for x in range(S):
            c = bp[x, y]
            if c in LUEUR:
                bp[x, y] = LUEUR[c]
    chemin = os.path.abspath(os.path.join(racine, "elven_sword_glow.png"))
    bleu.save(chemin)
    print("ecrit", chemin)
    bleu.resize((S * 8, S * 8), Image.NEAREST).save("/tmp/elven_sword_glow_x8.png")

    # apercu agrandi pour relecture
    gros = fin.resize((S * 8, S * 8), Image.NEAREST)
    gros.save("/tmp/elven_sword_x8.png")
    planche = Image.new("RGBA", (S * 8 * 3, S * 8), (0, 0, 0, 255))
    for i, f in enumerate([(255, 255, 255, 255), (139, 139, 139, 255), (122, 168, 220, 255)]):
        c = Image.new("RGBA", gros.size, f)
        c.alpha_composite(gros)
        planche.paste(c, (i * S * 8, 0))
    planche.save("/tmp/elven_sword_fonds.png")


if __name__ == "__main__":
    main()
