#!/usr/bin/env python3
"""Valide le GLSL du pack de shaders sans lancer Minecraft.

On resout les #include nous-memes (comme le fait Iris), on declare les uniformes
que le jeu fournit d'office, puis on passe chaque programme a glslangValidator.
Une erreur ici est une erreur en jeu ; l'inverse n'est pas garanti, mais cela
attrape toutes les fautes de frappe et de type.

    python3 tools/shadercheck.py            -> verifie et resume
    python3 tools/shadercheck.py -v         -> montre les sources assemblees
"""
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, '..', 'shaderpack', 'shaders')

INC = re.compile(r'^\s*#include\s+"([^"]+)"\s*$', re.M)
# Iris lit ces directives dans les commentaires : glslang ne doit pas les voir
DRAW = re.compile(r'/\*\s*(DRAWBUFFERS|RENDERTARGETS):[^*]*\*/')
# Iris lit les formats de tampon puis retire la ligne avant de compiler : RGBA16F
# n'existe pas en GLSL. On fait pareil pour que la verification reflete le jeu.
FORMAT = re.compile(r'^[ \t]*const[ \t]+int[ \t]+\w+Format[ \t]*=[ \t]*\w+[ \t]*;.*$', re.M)


def resolve(path, seen=None):
    """colle le contenu des #include, en evitant les boucles"""
    seen = seen if seen is not None else set()
    src = open(path, encoding='utf-8').read()

    def sub(m):
        inc = m.group(1).lstrip('/')
        full = os.path.normpath(os.path.join(PACK, inc))
        if full in seen:
            return ''
        seen.add(full)
        return resolve(full, seen)

    return INC.sub(sub, src)


def main():
    verbose = '-v' in sys.argv
    files = sorted(f for f in os.listdir(PACK) if f.endswith(('.vsh', '.fsh')))
    bad = 0

    # Iris lit « const int colortexNFormat = RGBA16F » dans la source brute mais ne
    # la retire pas : laissee a nu, elle arrive au compilateur GLSL, pour qui RGBA16F
    # n'existe pas, et tout le pack est refuse. Elle doit vivre sous un #if 0.
    libdir = os.path.join(PACK, 'lib')
    for d, pref in ((libdir, 'lib/'), (PACK, '')):
        for f in sorted(os.listdir(d)):
            if not f.endswith(('.glsl', '.vsh', '.fsh')):
                continue
            txt = open(os.path.join(d, f), encoding='utf-8').read()
            for m in FORMAT.finditer(txt):
                avant = txt[:m.start()]
                if avant.count('#if 0') <= avant.count('#endif'):
                    print('--- %s%s : directive de format a nu, a mettre sous #if 0' % (pref, f))
                    bad += 1

    # la finesse de la carte d'ombres est ecrite a deux endroits : ils doivent concorder
    res = re.search(r'const\s+int\s+shadowMapResolution\s*=\s*(\d+)',
                    open(os.path.join(PACK, 'final.fsh'), encoding='utf-8').read())
    sr = re.search(r'#define\s+SHADOW_RES\s+([0-9.]+)',
                   open(os.path.join(libdir, 'common.glsl'), encoding='utf-8').read())
    if res and sr and float(res.group(1)) != float(sr.group(1)):
        print('--- shadowMapResolution (%s) et SHADOW_RES (%s) ne concordent pas' % (res.group(1), sr.group(1)))
        bad += 1
    with tempfile.TemporaryDirectory() as tmp:
        for f in files:
            src = resolve(os.path.join(PACK, f))
            src = DRAW.sub('', src)
            src = FORMAT.sub('', src)
            stage = 'vert' if f.endswith('.vsh') else 'frag'
            out = os.path.join(tmp, f.replace('.', '_') + ('.vert' if stage == 'vert' else '.frag'))
            open(out, 'w', encoding='utf-8').write(src)
            if verbose:
                print('=' * 70, f)
                print(src)
            r = subprocess.run(['glslangValidator', out], capture_output=True, text=True)
            if r.returncode != 0:
                bad += 1
                print('--- %s' % f)
                for line in (r.stdout + r.stderr).splitlines():
                    if line.strip() and not line.startswith(out):
                        print('   ', line)
    print('%d programmes, %d en erreur' % (len(files), bad))
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
