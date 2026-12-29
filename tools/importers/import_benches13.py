#!/usr/bin/env python3
"""Import the supplied bench exports without changing registry IDs or menu behavior."""
import json
from pathlib import Path
import shutil
import sys
ROOT = Path(__file__).resolve().parents[2]
SOURCE = Path(sys.argv[1]) if len(sys.argv) > 1 else Path('/home/yuri/Downloads/fix bug 13/bancada')
DEST = ROOT / 'model_sources/block/exported'
TEXTURES = ROOT / 'src/main/resources/assets/espiral_arsenal/textures/block'
# The two modification exports contain no display transforms. Preserve the existing item framing.
old = json.loads((ROOT / 'src/main/resources/assets/espiral_arsenal/models/block/bancada_modificadora.json').read_text())
for name, original, refs in [
    ('modificador', 'bancada modificadora', {'2': 'espiral_arsenal:block/modificador', 'particle':'espiral_arsenal:block/modificador'}),
    ('modificador_sb', 'bancada_modificadora_SB', {'0': 'espiral_arsenal:block/modificador_sb','particle':'espiral_arsenal:block/modificador_sb'}),
    ('maldicao', 'bancada_amaldicoadora', {'1': 'espiral_arsenal:block/maldicao', '3':'espiral_arsenal:item/frasco_elemental_energia','particle':'espiral_arsenal:block/maldicao'})
]:
    data = json.loads((SOURCE / (original + '.json')).read_text())
    data['textures'] = refs
    if 'display' not in data: data['display'] = old['display']
    (DEST / (name + '.json')).write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n')
    shutil.copyfile(SOURCE / (original + '.png'), TEXTURES / (name + '.png'))
    print(name, len(data['elements']), 'elements')

# The cup texture was supplied separately after the bench exports.
cup_texture = SOURCE.parent / 'armaimprovisada/copo.png'
if cup_texture.is_file():
    data = json.loads((SOURCE / 'copo.json').read_text())
    data['textures'] = {'0': 'espiral_arsenal:block/copo', 'particle': 'espiral_arsenal:block/copo'}
    (DEST / 'copo.json').write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n')
    shutil.copyfile(cup_texture, TEXTURES / 'copo.png')
