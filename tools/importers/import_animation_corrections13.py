#!/usr/bin/env python3
"""Replace only the nine requested animation rigs, retaining the registered texture paths."""
import json
from pathlib import Path
import sys
ROOT = Path(__file__).resolve().parents[2]
SOURCE = Path(sys.argv[1]) if len(sys.argv) > 1 else Path('/home/yuri/Downloads/fix bug 13/correção de animações')
ASSETS = ROOT / 'src/main/resources/assets/espiral_arsenal'
SPECS = [
    ('1911', 'third'), ('arcabuz', 'first'), ('espingarda_serrada', 'first'),
    ('espingarda_serrada', 'third'), ('pistoladara', 'third'), ('pistola', 'third'),
    ('revolver', 'third'), ('rifle', 'first'), ('uzi', 'third')]
for key, view in SPECS:
    suffix = 'primeira' if view == 'first' else 'terceira'
    raw = json.loads((SOURCE / (key + '_' + suffix + '_pessoa.bbmodel')).read_text())
    textures = []
    for texture in raw['textures']:
        skin = texture['name'] in ['player_skin.png', 'bracos_jogador.png']
        location = None if skin else 'textures/item/' + key + '.png'
        if location and not (ASSETS / location).is_file(): raise FileNotFoundError(location)
        textures.append({'location': location, 'uv_width': texture['uv_width'], 'uv_height': texture['uv_height']})
    rig = {k: raw[k] for k in ['resolution', 'outliner', 'groups', 'elements', 'animations']}
    rig['textures'] = textures
    target = ASSETS / 'firearm_animations' / view / (key + '.json')
    target.write_text(json.dumps(rig, ensure_ascii=False, separators=(',', ':')) + '\n')
    print(view, key, len(rig['animations']), 'clips')
