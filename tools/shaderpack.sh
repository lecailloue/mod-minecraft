#!/usr/bin/env bash
# Fabrique le zip du pack de shaders, apres avoir verifie tout le GLSL.
set -e
cd "$(dirname "$0")/.."
python3 tools/shadercheck.py
rm -f /tmp/anneaux-de-cendre-shaders.zip
cd shaderpack
zip -qr /tmp/anneaux-de-cendre-shaders.zip shaders README.md
echo "zip : /tmp/anneaux-de-cendre-shaders.zip"
unzip -l /tmp/anneaux-de-cendre-shaders.zip | tail -1
