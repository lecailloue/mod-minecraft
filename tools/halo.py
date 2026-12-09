#!/usr/bin/env python3
"""Le halo de l'Oeil de Sauron : un disque de braise qui s'eteint vers le bord.

Ce n'est pas un simple degre : le coeur est blanc-jaune (c'est la ou l'Oeil brule),
puis la couleur passe a l'orange, au rouge, et le rouge se perd dans le noir. Des
langues irregulieres mordent le bord pour que le halo ne soit pas un rond parfait.

    python3 tools/halo.py        -> ecrit assets/.../textures/entity/eye_halo.png
"""
import math
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'ringsofash',
                   'textures', 'entity', 'eye_halo.png')
N = 256


def bruit(h, w, seed, octaves=4):
    """bruit lisse par sommation d'octaves, interpole bilineairement"""
    rng = np.random.default_rng(seed)
    acc = np.zeros((h, w))
    amp, freq = 1.0, 4
    for _ in range(octaves):
        g = rng.random((freq + 1, freq + 1))
        yi = np.linspace(0, freq, h)
        xi = np.linspace(0, freq, w)
        y0 = np.floor(yi).astype(int).clip(0, freq - 1)
        x0 = np.floor(xi).astype(int).clip(0, freq - 1)
        fy = (yi - y0)[:, None]
        fx = (xi - x0)[None, :]
        fy = fy * fy * (3 - 2 * fy)
        fx = fx * fx * (3 - 2 * fx)
        a = g[y0][:, x0]
        b = g[y0][:, x0 + 1]
        c = g[y0 + 1][:, x0]
        d = g[y0 + 1][:, x0 + 1]
        acc += amp * ((a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy)
        amp *= 0.5
        freq *= 2
    return acc / acc.max()


def main():
    y, x = np.mgrid[0:N, 0:N]
    cx = cy = (N - 1) / 2.0
    dx = (x - cx) / cx
    dy = (y - cy) / cy
    r = np.sqrt(dx * dx + dy * dy)
    ang = np.arctan2(dy, dx)

    # le bord n'est pas un cercle : il ondule doucement, sans jamais faire d'etoile
    ondule = 1.0 + 0.045 * np.sin(ang * 6.0 + 0.7) + 0.03 * np.sin(ang * 11.0 - 1.9)
    rr = r / np.clip(ondule, 0.7, 1.4)
    # et des langues de flamme irregulieres le rongent
    rr = rr / np.clip(0.84 + 0.30 * bruit(N, N, 11, 3), 0.6, 1.3)

    # l'intensite : un coeur petit et violent, puis une longue trainee rouge
    coeur = np.clip(1.0 - rr / 0.20, 0, 1) ** 1.1
    corps = np.clip(1.0 - rr, 0, 1) ** 1.8
    inten = np.clip(coeur * 0.85 + corps * 0.80, 0, 1.3)
    inten *= 0.74 + 0.48 * bruit(N, N, 7)

    blanc = np.array([1.00, 0.90, 0.72])
    orange = np.array([1.00, 0.36, 0.06])
    rouge = np.array([0.62, 0.045, 0.012])

    # la couleur suit la chaleur, pas le rayon : c'est ainsi que brule une braise
    t = np.clip((inten - 0.10) / 0.40, 0, 1)[..., None]
    col = rouge * (1 - t) + orange * t
    t2 = np.clip((inten - 0.80) / 0.35, 0, 1)[..., None]
    col = col * (1 - t2) + blanc * t2

    alpha = np.clip(inten, 0, 1)
    alpha[rr > 1.04] = 0.0

    # Le halo est melange par addition pure (RenderType.eyes fait blendFunc(ONE, ONE)),
    # donc la couche alpha est ignoree a l'ecran : tout pixel dont le rouge n'est pas nul
    # s'ajoute, meme invisible dans un editeur d'image. On pre-multiplie donc la couleur
    # par l'alpha, sinon le carre entier du quad s'allume au lieu du seul disque.
    img = np.zeros((N, N, 4), dtype=np.uint8)
    img[..., :3] = np.clip(col * alpha[..., None] * 255.0, 0, 255).astype(np.uint8)
    img[..., 3] = np.clip(alpha * 255.0, 0, 255).astype(np.uint8)

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    Image.fromarray(img, 'RGBA').save(OUT)
    print('ecrit', os.path.normpath(OUT))

    # un apercu sur fond noir, pour voir ce que donne le melange additif
    prev = img[..., :3]
    Image.fromarray(prev, 'RGB').resize((N * 2, N * 2), Image.NEAREST).save('/tmp/halo.png')


if __name__ == '__main__':
    main()
