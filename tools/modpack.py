#!/usr/bin/env python3
"""Assemble le pack : le mod, les mods tiers de modpack/mods.tsv, le shaderpack.

Le resultat est un zip a decompresser dans .minecraft — mods/, config/, shaderpacks/ —
et non un .mrpack : il doit marcher avec le launcher officiel, qui ne sait rien importer.

Tourne en CI : l'atelier n'a pas le droit de joindre Modrinth, la forge si.

    python3 -I tools/modpack.py build/libs/le-mod.jar sortie.zip
"""

import hashlib
import io
import json
import os
import re
import sys
import urllib.parse
import urllib.request
import zipfile

MC = '1.21.1'
LOADER = 'neoforge'
API = 'https://api.modrinth.com/v2'
UA = 'lecailloue/mod-minecraft modpack builder (contact: github.com/lecailloue)'

RACINE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def joindre(url):
    r = urllib.request.Request(url, headers={'User-Agent': UA})
    with urllib.request.urlopen(r, timeout=120) as f:
        return f.read()


def jsonde(url):
    return json.loads(joindre(url))


def projet_info(projet):
    """Le titre, la licence et l'adresse d'un projet : de quoi crediter ses auteurs."""
    d = jsonde('%s/project/%s' % (API, projet))
    lic = d.get('license') or {}
    return {'titre': d.get('title') or projet,
            'licence': lic.get('name') or lic.get('id') or 'licence non declaree',
            'lien': 'https://modrinth.com/mod/%s' % (d.get('slug') or projet)}


def versions(projet):
    """Les versions d'un projet compatibles 1.21.1 / NeoForge, la plus recente d'abord."""
    q = urllib.parse.urlencode({'loaders': json.dumps([LOADER]),
                                'game_versions': json.dumps([MC])})
    return jsonde('%s/project/%s/version?%s' % (API, projet, q))


def choisir(projet, contrainte):
    v = versions(projet)
    if contrainte:
        rx = re.compile(contrainte)
        v = [x for x in v if rx.search(x['version_number'])]
    if not v:
        raise SystemExit('%s : aucune version %s / %s%s'
                         % (projet, MC, LOADER,
                            ' qui corresponde a /%s/' % contrainte if contrainte else ''))
    # Modrinth rend les versions de la plus recente a la plus ancienne, mais ne le promet pas
    v.sort(key=lambda x: x['date_published'], reverse=True)
    return v[0]


def lire_liste(chemin):
    """Le fichier des mods : identifiant, contrainte, raison."""
    liste = []
    for n, ligne in enumerate(open(chemin, encoding='utf-8'), 1):
        ligne = ligne.rstrip('\n')
        if not ligne.strip() or ligne.lstrip().startswith('#'):
            continue
        bouts = ligne.split('\t')
        if len(bouts) < 3:
            raise SystemExit('%s ligne %d : il faut trois colonnes separees par une tabulation'
                             % (chemin, n))
        slug, contrainte, raison = bouts[0].strip(), bouts[1].strip(), bouts[2].strip()
        if not raison:
            raise SystemExit('%s ligne %d : dis pourquoi ce mod est la' % (chemin, n))
        liste.append((slug, contrainte, raison))
    return liste


def resoudre(liste):
    """Les versions a installer, dependances obligatoires comprises.

    Un mod demande souvent une bibliotheque, qui en demande une autre. On suit la chaine
    plutot que de laisser le joueur decouvrir au lancement ce qui manque.
    """
    choisies = {}                      # id de projet -> (slug, version, raison)
    a_faire = list(liste)
    while a_faire:
        slug, contrainte, raison = a_faire.pop(0)
        v = choisir(slug, contrainte)
        pid = v['project_id']
        if pid in choisies:
            continue
        choisies[pid] = (slug, v, raison)
        for d in v.get('dependencies', []):
            if d.get('dependency_type') != 'required':
                continue
            dep = d.get('project_id')
            if d.get('version_id') and not dep:
                dep = jsonde('%s/version/%s' % (API, d['version_id']))['project_id']
            if not dep or dep in choisies:
                continue
            nom = jsonde('%s/project/%s' % (API, dep))['slug']
            a_faire.append((nom, '', 'exige par %s' % slug))
    return choisies


def fichier(v):
    """Le jar d'une version : celui marque principal, sinon le premier."""
    for f in v['files']:
        if f.get('primary'):
            return f
    return v['files'][0]


def telecharger(f):
    octets = joindre(f['url'])
    somme = f.get('hashes', {}).get('sha512')
    if somme and hashlib.sha512(octets).hexdigest() != somme:
        raise SystemExit('%s : empreinte sha512 differente de celle annoncee' % f['filename'])
    if f.get('size') and len(octets) != f['size']:
        raise SystemExit('%s : taille differente de celle annoncee' % f['filename'])
    return octets


LISEZ_MOI = """Anneaux de cendre — pack de mods
================================

A installer une fois :

1. Minecraft 1.21.1.
2. NeoForge {neo} : https://neoforged.net/ — telecharge l'installeur, lance-le,
   choisis « Install client ». Le pack ne demarrera pas sans lui.
3. Decompresse ce zip dans ton dossier .minecraft. Il y depose mods/, config/
   et shaderpacks/, sans rien effacer d'autre.
   - Windows : %APPDATA%\\.minecraft
   - macOS   : ~/Library/Application Support/minecraft
   - Linux   : ~/.minecraft
4. Dans le launcher, choisis le profil NeoForge {neo} et joue.

Le shaderpack s'active dans Options > Qualite graphique > Shaders :
choisis « anneaux ». Il demande une carte graphique, pas un rendu logiciel.

Ce qu'il y a dedans
-------------------
{liste}

Chaque mod reste l'oeuvre de ses auteurs, sous sa propre licence, rappelee ci-dessus
avec le lien vers sa page. Ce zip est monte pour ton usage : si tu veux le diffuser,
passe par un .mrpack, qui renvoie vers les mods au lieu de les emporter.

Si Minecraft refuse de demarrer, le fichier .minecraft/logs/latest.log dit pourquoi
a la derniere ligne qui commence par « Caused by ».
"""


def main():
    if len(sys.argv) != 3:
        raise SystemExit('usage: modpack.py <jar-du-mod> <sortie.zip>')
    jar, sortie = sys.argv[1], sys.argv[2]
    if not os.path.exists(jar):
        raise SystemExit('%s : introuvable' % jar)

    liste = lire_liste(os.path.join(RACINE, 'modpack', 'mods.tsv'))
    print('%d mod(s) demande(s)' % len(liste))
    choisies = resoudre(liste)

    lignes, rangees = [], []
    for slug, v, raison in sorted(choisies.values(), key=lambda x: x[0]):
        f = fichier(v)
        info = projet_info(slug)
        print('  %-24s %-28s %s' % (slug, v['version_number'], raison))
        rangees.append((f['filename'], telecharger(f)))
        lignes.append('- %s %s — %s\n  %s\n  %s'
                      % (info['titre'], v['version_number'], info['licence'], raison, info['lien']))

    neo = 'inconnue'
    for ligne in open(os.path.join(RACINE, 'gradle.properties'), encoding='utf-8'):
        if ligne.startswith('neo_version='):
            neo = ligne.split('=', 1)[1].strip()

    nom_jar = os.path.basename(jar)
    lignes.insert(0, '- %s\n  Le mod lui-meme : la Terre du Milieu, ses peuples et ses quetes.' % nom_jar)

    os.makedirs(os.path.dirname(os.path.abspath(sortie)), exist_ok=True)
    with zipfile.ZipFile(sortie, 'w', zipfile.ZIP_DEFLATED) as z:
        z.write(jar, 'mods/' + nom_jar)
        for nom, octets in rangees:
            z.writestr('mods/' + nom, octets)
        # le shaderpack, tel que le test client le fabrique
        sp = os.path.join(RACINE, 'shaderpack')
        tampon = io.BytesIO()
        with zipfile.ZipFile(tampon, 'w', zipfile.ZIP_DEFLATED) as s:
            for dossier, _, fichiers in os.walk(os.path.join(sp, 'shaders')):
                for n in sorted(fichiers):
                    p = os.path.join(dossier, n)
                    s.write(p, os.path.relpath(p, sp))
            if os.path.exists(os.path.join(sp, 'README.md')):
                s.write(os.path.join(sp, 'README.md'), 'README.md')
        z.writestr('shaderpacks/anneaux.zip', tampon.getvalue())
        z.writestr('config/iris.properties',
                   'shaderPack=anneaux.zip\nenableShaders=false\n')
        z.writestr('LISEZ-MOI.txt',
                   LISEZ_MOI.format(neo=neo, liste='\n'.join(lignes)))

    print('\n%s : %.1f Mo' % (sortie, os.path.getsize(sortie) / 1e6))


if __name__ == '__main__':
    main()
