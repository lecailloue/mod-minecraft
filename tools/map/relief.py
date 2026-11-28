"""Le relief de la Hautemarche en couleurs, calcule une fois pour toutes.

C'est ce que montre /anneaux map la ou le joueur n'a pas encore mis les pieds. Les
donnees ne changent jamais d'un monde a l'autre, alors plutot que de le recalculer en
jeu — ce qui coutait une fortune par pixel — on le dessine ici et on le livre tel quel.

    python3 tools/map/relief.py

Le resultat va dans assets/ringsofash/textures/gui/relief.png.
"""
import os
import struct
import zlib

import numpy as np
from PIL import Image

ICI = os.path.dirname(os.path.abspath(__file__))
RACINE = os.path.abspath(os.path.join(ICI, '..', '..'))
DATA = os.path.join(RACINE, 'src', 'main', 'resources', 'data', 'ringsofash', 'map')
SORTIE = os.path.join(RACINE, 'src', 'main', 'resources', 'assets', 'ringsofash', 'textures', 'gui', 'relief.png')

N = 2000          # la grille du monde
SEA = 63
TEX = 2048        # 2,44 blocs par pixel : le plus fin qu'on puisse livrer raisonnablement

# exactement la palette de MapScreen, zones peintes comprises
COLORS = [0x7FA850, 0xA9A858, 0x6E6A66, 0x4C7A3A, 0x7E7E7E, 0xE8ECEF, 0x33457A,
          0xD4C48E, 0x3C5BA8, 0x4E4440, 0x6B9448, 0x74A050, 0xD4541A,
          0x8CB85E, 0xC2963A, 0x3B5A2E, 0x4C5742, 0x426450]
B_SHIRE = 13      # les zones peintes commencent la


def lire_monde():
    brut = open(os.path.join(DATA, 'hautemarche.bin'), 'rb').read()
    assert brut[:4] == b'RAMP'
    n = struct.unpack('>i', brut[4:8])[0]
    corps = zlib.decompress(brut[8:])
    k = n * n
    h = np.frombuffer(corps, dtype='>u2', count=k).astype(np.int32).reshape(n, n) - 64
    bio = np.frombuffer(corps, dtype='u1', count=k, offset=4 * k).reshape(n, n)
    return h, bio


def lire_zones():
    p = os.path.join(DATA, 'zones.bin')
    if not os.path.exists(p):
        return np.zeros((N, N), dtype=np.uint8)
    brut = open(p, 'rb').read()
    n = struct.unpack('>i', brut[4:8])[0]
    g = np.frombuffer(zlib.decompress(brut[8:]), dtype='u1', count=n * n).reshape(n, n)
    idx = (np.arange(N) * n // N)
    return g[np.ix_(idx, idx)]


def main():
    h, bio = lire_monde()
    zones = lire_zones()

    # les zones peintes remplacent le biome, comme Zones.biomeFor le fait en jeu
    b = bio.astype(np.int16).copy()
    remplacable = np.isin(b, [0, 1, 3, 4, 10, 11])
    for z in range(1, 6):
        m = (zones == z) & remplacable
        if z == 2:
            b[m] = B_SHIRE - 1 + z                      # les monts ne deviennent forets que chez les elfes
        else:
            b[m & (bio != 4)] = B_SHIRE - 1 + z

    palette = np.array([[(c >> 16) & 255, (c >> 8) & 255, c & 255] for c in COLORS], dtype=np.float32)
    img = palette[np.clip(b, 0, len(COLORS) - 1)]

    # l'ombrage : la pente nord-sud plus la pente est-ouest, comme en jeu
    dx = np.roll(h, -3, axis=1).astype(np.float32) - np.roll(h, 3, axis=1)
    dz = np.roll(h, -3, axis=0).astype(np.float32) - np.roll(h, 3, axis=0)
    ombre = np.clip(0.95 + (dx + dz) * 0.012, 0.55, 1.35)
    sous_eau = h < SEA
    ombre = np.where(sous_eau, 0.6 + 0.4 * np.clip((h + 20) / 80.0, 0, 1), ombre)
    img *= ombre[..., None]

    out = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((TEX, TEX), Image.LANCZOS)
    os.makedirs(os.path.dirname(SORTIE), exist_ok=True)
    out.save(SORTIE)
    print('ecrit', SORTIE, out.size, os.path.getsize(SORTIE) // 1024, 'Ko')
    out.resize((1024, 1024), Image.LANCZOS).save('/tmp/relief_apercu.png')


if __name__ == '__main__':
    main()
