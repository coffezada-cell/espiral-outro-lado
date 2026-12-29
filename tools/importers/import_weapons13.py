#!/usr/bin/env python3
"""Import only the two new weapons; retain the supplied geometry and animation tracks."""
import base64
import json
from pathlib import Path
import shutil
import sys

ROOT = Path(__file__).resolve().parents[2]
SOURCE = Path(sys.argv[1]) if len(sys.argv) > 1 else Path('/home/yuri/Downloads/fix bug 13/arma nova')
ASSETS = ROOT / 'src/main/resources/assets/espiral_arsenal'
SPECS = [('bate_bucha', 'bate bucha', 'espingarda bate bucha', 'espingarda_bate_bucha'),
         ('sinalizador', 'sinalizador', 'sinalizador', 'sinalizador')]
for key, folder, static, animated in SPECS:
    src = SOURCE / folder
    model = json.loads((src / (static + '.json')).read_text())
    model['textures'] = {k: 'espiral_arsenal:item/' + key for k in model['textures']}
    dest = ROOT / 'model_sources/item' / (key + '.json')
    dest.write_text(json.dumps(model, ensure_ascii=False, indent=2) + '\n')
    shutil.copyfile(src / (static + '.png'), ASSETS / 'textures/item' / (key + '.png'))
    for mode, suffix in [('first', 'primeira'), ('third', 'terceira')]:
        raw = json.loads((src / (animated + '_' + suffix + '_pessoa.bbmodel')).read_text())
        textures = []
        for texture in raw['textures']:
            name = texture['name']
            skin = name in ['player_skin.png', 'bracos_jogador.png']
            location = None if skin else 'textures/item/' + key + '.png'
            if name == 'gunpowder.png':
                location = 'textures/firearm/bate_bucha/gunpowder.png'
                target = ASSETS / location
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(base64.b64decode(texture['source'].split(',', 1)[1]))
            textures.append({'location': location, 'uv_width': texture['uv_width'], 'uv_height': texture['uv_height']})
        rig = {k: raw[k] for k in ['resolution', 'outliner', 'groups', 'elements', 'animations']}
        rig['textures'] = textures
        target = ASSETS / 'firearm_animations' / mode / (key + '.json')
        target.write_text(json.dumps(rig, ensure_ascii=False, separators=(',', ':')) + '\n')
        print(key, mode, len(rig['elements']), 'cubes;', len(rig['animations']), 'animations')
