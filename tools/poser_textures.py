#!/usr/bin/env python3
"""Pose des textures d'arme fournies a la main dans le mod.

Une image exportee d'un editeur ne remplit presque jamais sa case : celle de la dague
n'occupait que le quart inferieur gauche de ses 128 pixels, et l'icone serait donc
apparue deux fois plus petite que les autres dans l'inventaire. On recadre donc chaque
image sur ce qu'elle contient vraiment, puis on la repose au centre d'une case carree
avec une marge constante. L'orientation du dessin n'est jamais touchee.

    python3 tools/poser_textures.py <source.png>:<nom_dans_le_mod> ...
"""
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
DEST = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'ringsofash', 'textures', 'item')

COTE = 128      # la case finale
MARGE = 4       # pixels laisses tout autour


def poser(src, nom):
    im = Image.open(src).convert('RGBA')
    bbox = im.split()[3].point(lambda a: 255 if a > 40 else 0).getbbox()
    if bbox is None:
        raise SystemExit('%s : image vide' % src)
    coupe = im.crop(bbox)
    large = COTE - 2 * MARGE
    k = min(large / coupe.width, large / coupe.height)
    taille = (max(1, round(coupe.width * k)), max(1, round(coupe.height * k)))
    coupe = coupe.resize(taille, Image.LANCZOS)
    case = Image.new('RGBA', (COTE, COTE), (0, 0, 0, 0))
    case.paste(coupe, ((COTE - taille[0]) // 2, (COTE - taille[1]) // 2), coupe)
    out = os.path.join(DEST, nom + '.png')
    case.save(out)
    print('%-18s %s -> %dx%d, contenu %dx%d' % (nom, os.path.basename(src), COTE, COTE, *taille))
    return case


def lueur(base, nom):
    """La variante qui brille : meme dessin, l'acier vire au bleu et s'allume."""
    px = base.load()
    out = Image.new('RGBA', base.size, (0, 0, 0, 0))
    o = out.load()
    for y in range(base.height):
        for x in range(base.width):
            r, g, b, a = px[x, y]
            if a < 10:
                continue
            clair = max(r, g, b)
            # seules les parties claires (la lame) prennent la lueur ; le manche reste sombre
            t = max(0.0, min(1.0, (clair - 90) / 120.0))
            nr = int(r * (1 - t) + min(255, r * 0.45 + 40) * t)
            ng = int(g * (1 - t) + min(255, g * 0.95 + 90) * t)
            nb = int(b * (1 - t) + 255 * t)
            o[x, y] = (nr, ng, nb, a)
    p = os.path.join(DEST, nom + '.png')
    out.save(p)
    print('%-18s variante lumineuse' % nom)


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    faites = {}
    for arg in sys.argv[1:]:
        src, nom = arg.rsplit(':', 1)
        faites[nom] = poser(src, nom)
    if 'elven_sword' in faites:
        # le modele de l'epee elfe renvoie vers une variante lumineuse : elle doit suivre le nouveau dessin
        lueur(faites['elven_sword'], 'elven_sword_glow')


if __name__ == '__main__':
    main()
