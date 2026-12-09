# Les Anneaux de Cendre — pack de shaders

Un pack pour **Iris** (ou OptiFine), taillé pour ce mod.

## Installation

1. Minecraft doit tourner avec **Iris** (ou OptiFine) pour 1.21.1.
2. Copier `anneaux-de-cendre-shaders.zip` dans `.minecraft/shaderpacks/`.
3. En jeu : *Options → Qualité graphique → Shader packs*, puis choisir le pack.

Le mod n'est pas obligatoire pour que le pack tourne, mais sans lui le Mordor
et Minas Morgul n'existent pas, donc leurs effets ne se déclenchent jamais.

## Ce qu'il fait

**Partout.** Ombres portées douces depuis une carte d'ombres, teintées quand la
lumière traverse du verre coloré ou des feuilles. Ciel calculé plutôt que
dégradé : horizon pâle, zénith profond, halo autour du soleil, étoiles la nuit.
Rayons de lumière à travers les branches. Reflets du ciel et du soleil sur
l'eau, avec une houle. Brouillard de distance qui tire vers la couleur du ciel
que l'on regarde — c'est lui qui donne la profondeur aux lointains. Courbe
filmique et étalonnage en fin de chaîne : froid dans les ombres, chaud dans les
lumières.

**En Mordor.** Le ciel perd tout bleu : orange sombre à l'horizon, presque noir
au zénith, traversé de cendre qui dérive. Le soleil n'est plus qu'un disque de
cuivre. L'air est épais et chaud, les rayons virent au rouge, et l'image entière
est tirée vers la braise.

**L'Œil de Sauron.** Le mod dessine deux disques de braise face à la caméra
derrière l'Œil ; le pack les reconnaît (`entity.properties`), les sort du calcul
d'éclairage et les envoie à pleine puissance dans l'étage d'aura. Le flou qui
suit fait déborder la lueur rouge sur des dizaines de blocs autour de la tour.

**Minas Morgul.** Même mécanique en vert : la lumière, le brouillard, les rayons
et l'étalonnage virent au vert de cadavre à mesure qu'on approche de la cité.

## Comment le pack sait où il est

Un shader ne voit ni les biomes ni les structures. Le mod lui parle par les deux
seules couleurs qu'il contrôle et que le shader reçoit :

- `skyColor` — le ciel des biomes de cendre est rouge sombre, et aucun biome de
  vanilla n'a un ciel plus rouge que bleu ;
- `fogColor` — le mod pousse le brouillard vers un vert franc aux pieds de Minas
  Morgul, et vers un rouge sombre sous Barad-dûr.

`lib/common.glsl` relit ces deux couleurs (`mordorAmount`, `morgulAmount`) et en
tire deux valeurs entre 0 et 1 qui pilotent tout le reste. Un coucher de soleil
ne déclenche pas le Mordor : son brouillard est rouge mais clair, et la fonction
exige rouge **et** sombre.

## Réglages

Dans l'écran des shaders : finesse et portée des ombres, inclinaison du soleil,
force de l'aura, exposition, vignettage.

Si ça rame : baisser *Finesse des ombres* à 1024 et *Portée des ombres* à 96.

## Pour bricoler le pack

Chaque fichier est commenté. L'ordre de passage :

```
shadow          -> carte d'ombres
gbuffers_*      -> le monde, éclairé directement (ombres comprises)
composite       -> brouillard aérien, rayons de lumière, cendre
composite1/2    -> flou de l'aura
final           -> courbe filmique, étalonnage, vignettage
```

`python3 tools/shadercheck.py` vérifie tout le GLSL sans lancer le jeu.
`bash tools/shaderpack.sh` refabrique le zip.
